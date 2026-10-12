package com.programmesport.probe

import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.programmesport.BicycleRoutes
import com.programmesport.GeoPoint
import com.programmesport.GpxImport
import com.programmesport.OfflineCoverage
import com.programmesport.OfflineMapGeometry
import com.programmesport.OfflineMapManifest
import com.programmesport.OsmTopologyEvidence
import com.programmesport.OsmWayRef
import com.programmesport.RouteFreshness
import com.programmesport.RouteRequest
import com.programmesport.RouteWaypoint
import com.programmesport.RunMode
import com.programmesport.RunningRoute
import com.programmesport.TravelMode
import com.programmesport.compare.RouteComparison
import com.programmesport.export.ExportFormat
import com.programmesport.export.ExportOptions
import com.programmesport.export.RouteExport
import com.programmesport.map.GradeSections
import com.programmesport.map.RouteIndex
import com.programmesport.map.RouteProfile
import com.programmesport.offline.OfflineCorridor
import com.programmesport.pipeline.OutdoorPipeline
import com.programmesport.relief.ElevationQuality
import com.programmesport.safety.EvidenceSources
import com.programmesport.safety.SegmentVerdict
import com.programmesport.topology.IgnOsmMatcher
import com.programmesport.topology.OsmEvidencePlacement
import com.programmesport.track.GpxReceivedTimes
import java.io.File
import java.time.Instant
import java.util.Locale
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Validation Android des moteurs Outdoor RÉELS du labo. Les mêmes tests s'exécutent sous Robolectric
 * (niveau 3) et en instrumentation (niveau 4/5) ; chaque mesure porte l'étiquette de son environnement.
 */
@RunWith(AndroidJUnit4::class)
class OutdoorProbeTest {
    private val at = Instant.parse("2026-10-11T12:00:00Z")
    private val dir: File get() = File(Env.targetContext.cacheDir, "probe").apply { deleteRecursively(); mkdirs() }

    private fun viaResolver(f: File) = AndroidGpxFiles.read(Env.targetContext.contentResolver, Uri.fromFile(f), at.toEpochMilli())

    @Test
    fun gpx_fichiers_Android_aller_retour_sans_changement_silencieux() {
        Env.log("environnement : ${Env.label}")
        val d = dir
        val trek = Env.run52().copy(name = "石澳道 — Χρύσανθου « شارع » <&>", waypoints = listOf(RouteWaypoint("w", "Lac Miroir", Env.run52().segments[0].last())))
        val file = AndroidGpxFiles.write(d, RouteExport.export(trek, ExportOptions()))
        assertTrue(file.name, Regex("^[a-z0-9-]+-[0-9a-f]{6}\\.gpx$").matches(file.name))
        assertTrue(d.listFiles()!!.none { it.name.endsWith(".part") })
        val back = (viaResolver(file) as AndroidGpxFiles.Outcome.Imported).routes.single()
        assertEquals(trek.name, back.name)
        assertEquals(OfflineCoverage.geometryKey(trek), OfflineCoverage.geometryKey(back))
        Env.log("aller-retour : points ${trek.points.size} → ${back.points.size}, segments ${trek.segments.map { it.size }} → ${back.segments.map { it.size }}, premiers z ${trek.points.take(3).map { it.elevation }} → ${back.points.take(3).map { it.elevation }}")
        // Constat : route-export-v2 arrondit l'altitude à 0,1 m (non écrit dans ROUTE-EXPORT-V2) ; écart ≤ 5 cm, jamais plus.
        trek.points.zip(back.points).forEach { (a, b) -> assertEquals(a.elevation!!, b.elevation!!, 0.05 + 1e-9) }
        assertEquals(listOf("Lac Miroir"), back.waypoints.map { it.label })
        assertEquals(2, back.segments.size)
        // GeoJSON via fichiers Android : noms non latins intacts.
        val gj = AndroidGpxFiles.write(d, RouteExport.export(trek, ExportOptions(format = ExportFormat.GEOJSON)))
        assertTrue(gj.readText().contains("石澳道"))
    }

    @Test
    fun gpx_hostile_ou_illisible_refus_ou_erreur_ES_distincts() {
        val d = dir
        fun write(n: String, s: String) = File(d, n).apply { writeText(s) }
        val head = "<?xml version=\"1.0\"?><gpx version=\"1.1\" creator=\"t\" xmlns=\"http://www.topografix.com/GPX/1/1\">"
        val cases = mapOf(
            "dtd" to "<?xml version=\"1.0\"?><!DOCTYPE gpx [<!ENTITY x SYSTEM \"file:///etc/hosts\">]><gpx version=\"1.1\">&x;</gpx>",
            "tronque" to head + "<trk><trkseg><trkpt lat=\"44\" lon=\"6\"/><trkpt lat=\"44.1\"",
            "nan" to head + "<trk><trkseg><trkpt lat=\"NaN\" lon=\"6\"/><trkpt lat=\"44\" lon=\"6\"/></trkseg></trk></gpx>",
            "vide" to "",
        )
        cases.forEach { (n, s) -> val o = viaResolver(write("$n.gpx", s)); Env.log("hostile $n → $o"); assertTrue(n, o is AndroidGpxFiles.Outcome.Refused) }
        File(d, "latin1.gpx").writeBytes((head + "<trk><name>caf\u00e9</name></trk></gpx>").toByteArray(Charsets.ISO_8859_1))
        assertTrue(viaResolver(File(d, "latin1.gpx")) is AndroidGpxFiles.Outcome.Refused)
        // Fichier géant : lecture interrompue au plafond, sans tout charger.
        val big = File(d, "big.gpx"); big.outputStream().use { o -> val blk = ByteArray(1_000_000) { ' '.code.toByte() }; repeat(5) { o.write(blk) } }
        assertTrue(viaResolver(big) is AndroidGpxFiles.Outcome.Refused)
        // Flux interrompu en cours de lecture (fournisseur distant, carte retirée) : erreur d'E/S, pas un refus de contenu.
        val broken = object : java.io.InputStream() { var n = 0; var closed = false
            override fun read(): Int { if (++n > 1000) throw java.io.IOException("coupure"); return ' '.code }
            override fun close() { closed = true } }
        assertTrue(AndroidGpxFiles.read(broken, 0) is AndroidGpxFiles.Outcome.IoFailure)
        assertTrue("flux non fermé", broken.closed)
        // Fichier disparu entre la sélection et la lecture.
        assertTrue(viaResolver(File(d, "absent.gpx")) is AndroidGpxFiles.Outcome.IoFailure)
    }

    @Test
    fun heures_recues_et_modes_apres_import() {
        val d = dir
        val head = "<?xml version=\"1.0\"?><gpx version=\"1.1\" creator=\"t\" xmlns=\"http://www.topografix.com/GPX/1/1\">"
        val f = File(d, "t.gpx").apply { writeText(head + "<trk><trkseg><trkpt lat=\"-39.13\" lon=\"175.65\"><time>2026-01-02T21:00:00+13:00</time></trkpt>" +
            "<trkpt lat=\"-39.131\" lon=\"175.651\"><time>2026-01-02T08:05:00Z</time></trkpt></trkseg></trk></gpx>") }
        val o = viaResolver(f) as AndroidGpxFiles.Outcome.Imported
        val t = GpxReceivedTimes.read(o.bytes, o.routes, at)
        assertEquals(listOf("2026-01-02T08:00:00Z", "2026-01-02T08:05:00Z"), t.forRoute(0, o.routes.single())!![0].map { it.toString() })
        // Le GPX ne porte pas le mode : GpxImport applique le défaut du modèle (RUN). Le mode doit être fourni explicitement.
        assertEquals(TravelMode.RUN, o.routes.single().travel)
    }

    @Test
    fun gros_volume_20000_points_import_profil_pentes() {
        val sb = StringBuilder("<?xml version=\"1.0\"?><gpx version=\"1.1\" creator=\"t\" xmlns=\"http://www.topografix.com/GPX/1/1\"><trk><trkseg>")
        for (i in 0 until 20_000) sb.append("<trkpt lat=\"${"%.6f".format(Locale.ROOT, 44.0 + i * 0.00005)}\" lon=\"6.0\"><ele>${"%.1f".format(Locale.ROOT, 1000 + 600 * Math.sin(i / 400.0))}</ele></trkpt>")
        sb.append("</trkseg></trk></gpx>")
        val f = File(dir, "big20k.gpx").apply { writeText(sb.toString()) }
        Env.log("GPX 20 000 points : ${f.length() / 1024} Ko")
        val r = Env.measure("import GPX 20 000 points (ContentResolver)") { (viaResolver(f) as AndroidGpxFiles.Outcome.Imported).routes.single() }
        val g = Env.measure("RouteIndex+RouteProfile+GradeSections 20 000 points") { GradeSections.analyse(RouteProfile(RouteIndex(r))) }
        Env.measure("ElevationQuality 20 000 points") { ElevationQuality.assess(RouteProfile(RouteIndex(r)), ElevationQuality.Source.RECEIVED_GPS, g) }
        assertEquals(20_000, r.points.size)
        Env.log("20k : couverture ${g.coverage}, sections ${g.sections.size}, lacunes ${g.gaps.take(3)}, profil ${r.elevationProfile?.size}")
        assertTrue(g.coverage > 0.99 && g.sections.isNotEmpty())
    }

    @Test
    fun pipeline_bout_en_bout_run52_et_velo_210_km() {
        val trek = Env.run52()
        val legText = (1..2).map { Env.asset("leg-$it.json") }
        val manifest = OfflineMapManifest(route = trek, bounds = OfflineMapGeometry.area(trek, 500), marginM = 500, pages = emptyList(), layerCounts = emptyMap(), downloadedAt = 0, storedBytes = 0)
        val rep = Env.measure("OutdoorPipeline run52 (7,9 km, IGN + RGE ALTI)") {
            OutdoorPipeline.run(OutdoorPipeline.Input(RouteExport.export(trek).bytes, at, ElevationQuality.Source.DEM_IGN_RGE_ALTI,
                evidence = { r -> RouteIndex(r).legs.mapIndexed { k, l -> EvidenceSources.ign(legText[k], l.startM, l.lengthM) } }, offline = manifest)).single()
        }
        assertTrue(rep.exportRoundTripStable && rep.durationReliable)
        assertEquals(OfflineCoverage.Status.COVERED_SAME_ROUTE, rep.offline!!.status)
        val bt = Env.asset("brouter-public-long-loop.json")
        val bike = Env.measure("BicycleRoutes.parse 210 km") { BicycleRoutes.parse(bt, RouteRequest(GeoPoint(48.8674, 2.3637), mode = RunMode.ROAD, distanceM = 200000.0, travel = TravelMode.BIKE, speedKmh = 20.0), 0) }
        val brep = Env.measure("OutdoorPipeline vélo 210 km (BRouter)") {
            OutdoorPipeline.run(OutdoorPipeline.Input(RouteExport.export(bike).bytes, at, ElevationQuality.Source.UNKNOWN, TravelMode.BIKE,
                evidence = { r -> listOf(EvidenceSources.brouter(bt, 0.0, RouteIndex(r).lengthM)) })).single()
        }
        assertTrue(brep.reliefCoverage > 0.9 && brep.practicability.isNotEmpty())
        val plan = Env.measure("OfflineCorridor 210 km") { OfflineCorridor.plan(bike, 500) }
        assertEquals(1.0, OfflineCorridor.coveredFraction(bike, plan.parts.map { it.bounds }), 0.0)
        val cmp = Env.measure("RouteComparison run52 vs IGN direct") {
            RouteComparison.compare(RouteComparison.Variant("Direct", RunningRoute("d", "d", trek.origin, Env.coords(Env.asset("ign-ceillac-oneway-public.json")), 7403.0, null, null, mode = RunMode.TRAIL, computedAt = 0), null),
                RouteComparison.Variant("Miroir", trek, null))
        }
        assertNull(cmp.recommended)
    }

    @Test
    fun milliers_de_voies_matcher_et_topologie_monde() {
        val ways = (0 until 6_000).map { i -> val la = 44.0 + (i / 100) * 0.001; val lo = 6.0 + (i % 100) * 0.001
            IgnOsmMatcher.OsmWay(i.toLong(), listOf(GeoPoint(la, lo), GeoPoint(la, lo + 0.0008)), mapOf("highway" to "path")) }
        val steps = (0 until 300).map { k -> val i = k * 20; val la = 44.0 + (i / 100) * 0.001 + 2 / 111_195.0; val lo = 6.0 + (i % 100) * 0.001
            IgnOsmMatcher.IgnStep("TRONROUT%016d".format(k), "Sentier", null, listOf(GeoPoint(la, lo + 0.0001), GeoPoint(la, lo + 0.0007))) }
        val m = Env.measure("IgnOsmMatcher 300 étapes × 6 000 voies") { IgnOsmMatcher.match(steps, ways, IgnOsmMatcher.Coverage(43.9, 5.9, 44.2, 6.2)) }
        assertTrue(m.all { it.kind == IgnOsmMatcher.Kind.GEOMETRIC_CANDIDATE && !it.identityProven })
        // Monde : Tongariro à vélo (bicycle=no lu), Taveuni à ±180°, Longyearbyen 78° N.
        val tt = Env.asset("osm/world/tongariro-2026-10-11.json")
        val way = Json.parseToJsonElement(tt).jsonObject["elements"]!!.jsonArray.map { it.jsonObject }.single { it["id"]!!.jsonPrimitive.long == 464603364L }
        val pts = way["geometry"]!!.jsonArray.map { GeoPoint(it.jsonObject["lat"]!!.jsonPrimitive.double, it.jsonObject["lon"]!!.jsonPrimitive.double) }
        val route = RunningRoute("t", "Tongariro", pts[0], pts, 1.0, null, null, mode = RunMode.EASY, computedAt = 0, segments = listOf(pts), travel = TravelMode.BIKE, imported = true)
        val ev = OsmTopologyEvidence.parse(tt).assess(listOf(OsmWayRef(464603364)), TravelMode.BIKE)
        val rep = OutdoorPipeline.run(OutdoorPipeline.Input(RouteExport.export(route).bytes, at, ElevationQuality.Source.UNKNOWN, TravelMode.BIKE,
            evidence = { r -> listOf(OsmEvidencePlacement.place(ev, 0.0, RouteIndex(r).lengthM).placed) })).single()
        assertTrue(rep.practicability.any { it.verdict == SegmentVerdict.RESTRICTED })
        val across = listOf(GeoPoint(-16.8, 179.95), GeoPoint(-16.8, 179.99), GeoPoint(-16.8, -179.99), GeoPoint(-16.8, -179.95))
        val ar = RunningRoute("a", "a", across[0], across, 8500.0, null, null, mode = RunMode.EASY, computedAt = 0, imported = true)
        Env.log("antiméridien sans segments explicites : ${RouteIndex(ar).lengthM} m, legs ${RouteIndex(ar).legs.size}")
        assertEquals(10_645.0, RouteIndex(ar).lengthM, 5.0)   // 4,27 + 2,13 + 4,27 km, jamais ~40 000 km
        val dateline = OfflineCorridor.plan(ar, 250)
        assertTrue(dateline.uncrossableEdges.isEmpty())
        assertTrue(dateline.parts.any { it.bounds.west > 170 } && dateline.parts.any { it.bounds.east < -170 })
        assertTrue(dateline.parts.none { it.bounds.west < -170 && it.bounds.east > 170 })
        assertEquals(1.0, OfflineCorridor.coveredFraction(ar, dateline.parts.map { it.bounds }), 0.0)
    }

    @Test
    fun annulation_resultat_perime_editions_successives() {
        val trek = Env.run52()
        val gpx = RouteExport.export(trek).bytes
        val input = OutdoorPipeline.Input(gpx, at, ElevationQuality.Source.DEM_IGN_RGE_ALTI)
        assertEquals(CancellablePipeline.Result.Cancelled, CancellablePipeline.run(input, null, { true }, { null }))
        var calls = 0
        assertEquals(CancellablePipeline.Result.Cancelled, CancellablePipeline.run(input, null, { ++calls > 2 }, { null }))
        // Demande modifiée pendant le calcul : résultat non publié.
        val edited = RouteFreshness.Request.of(trek.copy(waypoints = listOf(RouteWaypoint("w", "x", GeoPoint(44.65, 6.79)))))
        assertTrue(CancellablePipeline.run(input, CancellablePipeline.fingerprintOf(RouteFreshness.Request.of(trek)), { false }, { CancellablePipeline.fingerprintOf(edited) }) is CancellablePipeline.Result.Stale)
        // 30 exécutions successives : pas de croissance anormale du tas.
        val h0 = Env.heapUsedKb()
        repeat(30) { assertTrue(CancellablePipeline.run(input, null, { false }, { null }) is CancellablePipeline.Result.Done) }
        val h1 = Env.heapUsedKb()
        Env.log("[${Env.label}] tas avant/après 30 pipelines : $h0 → $h1 Ko")
        assertTrue("croissance du tas ${h1 - h0} Ko", h1 - h0 < 32_000)
    }
}
