package com.programmesport.pipeline

import com.programmesport.GeoPoint
import com.programmesport.GpxImport
import com.programmesport.OfflineCoverage
import com.programmesport.OfflineMapGeometry
import com.programmesport.OfflineMapManifest
import com.programmesport.OsmTopologyEvidence
import com.programmesport.OsmWayRef
import com.programmesport.RouteFreshness
import com.programmesport.RouteShape
import com.programmesport.RouteWaypoint
import com.programmesport.RunMode
import com.programmesport.RunningRoute
import com.programmesport.TravelMode
import com.programmesport.export.ExportOptions
import com.programmesport.export.RouteExport
import com.programmesport.map.RouteIndex
import com.programmesport.relief.ElevationQuality.Source
import com.programmesport.safety.EvidenceSources
import com.programmesport.safety.SegmentVerdict
import com.programmesport.topology.OsmEvidencePlacement
import com.programmesport.track.GpxReceivedTimes
import java.io.File
import java.time.Instant
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Bout en bout sur données réelles : aucune géométrie ni donnée modifiée en silence entre les étapes. */
class OutdoorPipelineTest {
    private val root = generateSequence(File(System.getProperty("user.dir")).absoluteFile) { it.parentFile }.first { File(it, "settings.gradle.kts").isFile }
    private val at = Instant.parse("2026-10-11T12:00:00Z")
    private fun legText(i: Int) = File(root, "connectors/src/test/resources/run52-public-trek/leg-$i.json").readText()
    private fun coords(t: String) = Json.parseToJsonElement(t).jsonObject["geometry"]!!.jsonObject["coordinates"]!!.jsonArray
        .map { GeoPoint(it.jsonArray[1].jsonPrimitive.double, it.jsonArray[0].jsonPrimitive.double) }

    private val trek: RunningRoute by lazy {
        val z = Json.parseToJsonElement(File(root, "map-v2/src/test/resources/rge-alti/run52-legs-1-2-2026-10-11.json").readText()).jsonObject["legs"]!!.jsonObject
        val legs = (1..2).map { i -> coords(legText(i)).zip(z["$i"]!!.jsonArray.map { it.jsonPrimitive.double }) { p, h -> p.copy(elevation = h) } }
        RunningRoute("run52", "Ceillac → Lac Sainte-Anne", legs[0][0], legs.flatten(), 7956.0, null, null, mode = RunMode.TRAIL, computedAt = 0,
            segments = legs, travel = TravelMode.WALK, closed = false, source = "IGN", shape = RouteShape.ORDERED)
    }
    private fun ignEvidence(r: RunningRoute) = RouteIndex(r).legs.mapIndexed { k, leg -> EvidenceSources.ign(legText(k + 1), leg.startM, leg.lengthM) }

    @Test
    fun `GPX reel multi-troncons - import, pentes, praticabilite IGN, export stable, hors ligne couvert`() {
        val gpx = RouteExport.export(trek, ExportOptions()).bytes
        val manifest = OfflineMapManifest(route = trek, bounds = OfflineMapGeometry.area(trek, 500), marginM = 500, pages = emptyList(), layerCounts = emptyMap(), downloadedAt = 0, storedBytes = 0)
        val t0 = System.nanoTime()
        val r = OutdoorPipeline.run(OutdoorPipeline.Input(gpx, at, Source.DEM_IGN_RGE_ALTI, evidence = ::ignEvidence, offline = manifest)).single()
        val ms = (System.nanoTime() - t0) / 1e6
        println("PIPELINE run52 : ${"%.0f".format(r.lengthM)} m, ${r.legs} tronçons, ${r.slopeZones.size} zones raides, D+ ${r.ascentBandM}, praticabilité ${r.practicability.map { it.verdict }.distinct()} (${"%.2f".format(r.practicabilityCoverage)}), hors ligne ${r.offline?.status}, ${"%.0f".format(ms)} ms")
        assertEquals(2, r.legs)
        assertEquals(OfflineCoverage.geometryKey(trek), r.geometryKey)       // import = tracé d'origine
        assertTrue(r.exportRoundTripStable)
        assertEquals(OfflineCoverage.Status.COVERED_SAME_ROUTE, r.offline!!.status)
        assertEquals(setOf(GpxReceivedTimes.Flag.NONE_RECEIVED), r.receivedTimeFlags)
        assertTrue(r.slopeZones.isNotEmpty() && r.slopeZones.none { it.probableArtefact })
        assertTrue(r.durationReliable && r.reliefGaps.isEmpty())
        assertTrue(r.practicability.isNotEmpty())
        // Constat réel : les deux tronçons IGN ne se touchent pas (3,4 m) ; rapporté, jamais recollé.
        val g = r.anomalies.filter { it.kind != com.programmesport.track.TrackAnomalies.Kind.DUPLICATE }.single()
        assertEquals(com.programmesport.track.TrackAnomalies.Kind.SEGMENT_GAP, g.kind); assertEquals(3.4, g.valueM, 0.1)
    }

    @Test
    fun `edition puis resultat tardif - perime, hors ligne prepare pour un autre trace, heures inapplicables`() {
        val wp = RouteWaypoint("w1", "Lac Miroir", trek.segments[0].last())
        val computed = trek.copy(waypoints = listOf(wp))
        // L'utilisateur déplace l'étape pendant le calcul : le résultat arrivé ensuite ne doit pas être publié.
        val moved = RouteFreshness.Request.of(computed).copy(waypoints = listOf(wp.copy(point = GeoPoint(wp.point.lat + 0.002, wp.point.lon))))
        assertNull(RouteFreshness.publishable(computed, moved))
        assertEquals(computed, RouteFreshness.publishable(computed, RouteFreshness.Request.of(computed)))
        // Géométrie raccourcie : la carte hors ligne couvre encore l'emprise mais pour un autre tracé.
        val edited = trek.copy(segments = listOf(trek.segments[0], trek.segments[1].dropLast(20)), points = trek.segments[0] + trek.segments[1].dropLast(20))
        val manifest = OfflineMapManifest(route = trek, bounds = OfflineMapGeometry.area(trek, 500), marginM = 500, pages = emptyList(), layerCounts = emptyMap(), downloadedAt = 0, storedBytes = 0)
        assertEquals(OfflineCoverage.Status.COVERED_ROUTE_CHANGED, OfflineCoverage.check(manifest, edited).status)
        val gpx = RouteExport.export(trek, ExportOptions()).bytes
        val times = GpxReceivedTimes.read(gpx, GpxImport.parse(gpx, 0), at)
        assertNull(times.forRoute(0, edited))
        assertNotEquals(OfflineCoverage.geometryKey(trek), OfflineCoverage.geometryKey(edited))
    }

    @Test
    fun `monde - Tongariro a velo - restriction lue dans OSM, relief SRTM, pas de praticabilite inventee ailleurs`() {
        val text = javaClass.getResource("/osm/world/tongariro-2026-10-11.json")!!.readText()
        val way = Json.parseToJsonElement(text).jsonObject["elements"]!!.jsonArray.map { it.jsonObject }.single { it["id"]!!.jsonPrimitive.long == 464603364L }
        val z = Json.parseToJsonElement(javaClass.getResource("/elevation/srtm30m-world-2-2026-10-11.json")!!.readText()).jsonObject["ways"]!!.jsonObject["tongariro"]!!.jsonObject["elevations"]!!.jsonArray.map { it.jsonPrimitive.double }
        val pts = way["geometry"]!!.jsonArray.map { GeoPoint(it.jsonObject["lat"]!!.jsonPrimitive.double, it.jsonObject["lon"]!!.jsonPrimitive.double) }.zip(z) { p, h -> p.copy(elevation = h) }
        val route = RunningRoute("t", "Tongariro Alpine Crossing", pts[0], pts, 1.0, null, null, mode = RunMode.EASY, computedAt = 0, segments = listOf(pts), travel = TravelMode.BIKE, closed = false, imported = true)
        val gpx = RouteExport.export(route, ExportOptions()).bytes
        val osm = OsmTopologyEvidence.parse(text)
        // Constat jalon 7 : sans mode explicite, la trace importée prend le mode par défaut `RUN` et la restriction vélo disparaît.
        val r = OutdoorPipeline.run(OutdoorPipeline.Input(gpx, at, Source.DEM_SRTM, travel = TravelMode.BIKE, evidence = { rt ->
            listOf(OsmEvidencePlacement.place(osm.assess(listOf(OsmWayRef(464603364)), TravelMode.BIKE), 0.0, RouteIndex(rt).lengthM).placed) })).single()
        println("PIPELINE Tongariro vélo : ${r.practicability.map { it.verdict to it.reasonCodes }} ; ${r.noticesFr.size} messages")
        assertTrue(r.practicability.any { it.verdict == SegmentVerdict.RESTRICTED })
        assertTrue(r.exportRoundTripStable)
        assertTrue(r.noticesFr.any { it.contains("SRTM") })
        val again = OutdoorPipeline.run(OutdoorPipeline.Input(gpx, at, Source.DEM_SRTM)).single()
        assertTrue(again.practicability.isEmpty() && again.noticesFr.any { it.contains("non évaluée") })
    }

    @Test
    fun `entree hostile - refus avant tout calcul`() {
        val bad = "<?xml version=\"1.0\"?><!DOCTYPE gpx [<!ENTITY x SYSTEM \"file:///etc/passwd\">]><gpx version=\"1.1\">&x;</gpx>".toByteArray()
        try { OutdoorPipeline.run(OutdoorPipeline.Input(bad, at, Source.UNKNOWN)); throw AssertionError("accepté") } catch (_: IllegalArgumentException) {}
        assertFalse(false)
    }
}
