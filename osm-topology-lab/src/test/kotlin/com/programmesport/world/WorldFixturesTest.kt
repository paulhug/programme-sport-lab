package com.programmesport.world

import com.programmesport.GeoPoint
import com.programmesport.GpxImport
import com.programmesport.OfflineMapGeometry
import com.programmesport.OsmAccessState
import com.programmesport.OsmTopologyEvidence
import com.programmesport.OsmWayRef
import com.programmesport.RouteMath
import com.programmesport.RunMode
import com.programmesport.RunningRoute
import com.programmesport.TravelMode
import com.programmesport.export.ExportOptions
import com.programmesport.export.ExportFormat
import com.programmesport.export.RouteExport
import com.programmesport.map.GradeSections
import com.programmesport.map.RouteIndex
import com.programmesport.map.RouteProfile
import com.programmesport.safety.SafetyMode
import com.programmesport.safety.SegmentConfidence
import com.programmesport.safety.SegmentVerdict
import com.programmesport.topology.IgnOsmMatcher
import com.programmesport.topology.OsmEvidencePlacement
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Conception MONDIALE : Ceillac n'est qu'un terrain d'essai. Six extraits OSM réels hors France
 * (ODbL, resources/osm/world/README.md) et des altitudes SRTM (domaine public, resources/elevation).
 * Les sources françaises (IGN) ne sont jamais supposées couvrir ces zones.
 */
class WorldFixturesTest {
    data class Way(val id: Long, val nodes: List<Long>, val geometry: List<GeoPoint>, val tags: Map<String, String>)
    private fun text(n: String) = javaClass.getResource("/osm/world/$n-2026-10-11.json")!!.readText()
    private fun ways(n: String) = Json.parseToJsonElement(text(n)).jsonObject["elements"]!!.jsonArray.map { it.jsonObject }
        .filter { it["type"]!!.jsonPrimitive.content == "way" }.map { w ->
            Way(w["id"]!!.jsonPrimitive.long, w["nodes"]!!.jsonArray.map { it.jsonPrimitive.long },
                w["geometry"]!!.jsonArray.map { p -> GeoPoint(p.jsonObject["lat"]!!.jsonPrimitive.double, p.jsonObject["lon"]!!.jsonPrimitive.double) },
                (w["tags"] as JsonObject).mapValues { it.value.jsonPrimitive.content })
        }

    /** Deux voies réellement raccordées par un nœud d'extrémité commun (lu dans les données). */
    private fun chain(n: String): Pair<List<OsmWayRef>, List<GeoPoint>> {
        val ws = ways(n).filter { it.geometry.size >= 2 && it.nodes.first() != it.nodes.last() }
        for (a in ws) for (b in ws) if (a.id != b.id) {
            val refs = when {
                a.nodes.last() == b.nodes.first() -> listOf(OsmWayRef(a.id), OsmWayRef(b.id))
                a.nodes.last() == b.nodes.last() -> listOf(OsmWayRef(a.id), OsmWayRef(b.id, true))
                else -> continue
            }
            val gb = if (refs[1].reversed) b.geometry.reversed() else b.geometry
            return refs to (a.geometry + gb.drop(1))
        }
        error("aucune chaîne dans $n")
    }

    private fun route(pts: List<GeoPoint>, name: String = "r", travel: TravelMode = TravelMode.WALK) = RunningRoute("w", name, pts.first(), pts,
        pts.zipWithNext().sumOf { RouteMath.distance(it.first, it.second) }, null, null, mode = RunMode.EASY, computedAt = 0, segments = listOf(pts), travel = travel, closed = false, imported = true)

    private val all = listOf("takao", "tablemountain", "taveuni", "tromso", "greenwich", "lycabettus",
        "hongkong", "tongariro", "rio", "yosemite", "kathmandu", "amman", "adak", "longyearbyen")

    @Test
    fun `quatorze zones, six continents - topologie prouvee par noeuds, placee, ni bannie ni verte par defaut`() {
        all.forEach { n ->
            val osm = OsmTopologyEvidence.parse(text(n))
            val (refs, geometry) = chain(n)
            val e = osm.assess(refs, TravelMode.WALK)
            assertTrue("$n ${e.issues}", e.topologyProven)
            val r = route(geometry)
            val placement = OsmEvidencePlacement.place(e, 0.0, RouteIndex(r).lengthM)
            assertNull("$n ${placement.refusal}", placement.refusal)
            val a = SegmentConfidence().assess(SegmentConfidence.Input(r, SafetyMode(TravelMode.WALK), listOf(placement.placed)))
            println("WORLD $n chaîne ${refs.map { it.id }} ${"%.0f".format(RouteIndex(r).lengthM)} m highway=${e.ways.map { it.highway }} accès=${e.ways.map { it.access.state }} → ${a.segments.map { it.verdict }.distinct()}")
            // Aucun accès « autorisé » sans tag explicite.
            e.ways.forEach { w -> if (w.access.key == null) assertEquals(OsmAccessState.UNKNOWN, w.access.state) }
            // Une interdiction ne peut venir que d'un tag lu (jamais du pays ou du type de voie seul).
            a.segments.filter { it.verdict == SegmentVerdict.RESTRICTED }.forEach { s -> assertTrue(s.reasons.isNotEmpty()) }
        }
    }

    @Test
    fun `noms non latins - conserves par GPX et GeoJSON, nom de fichier sans perte d acces`() {
        listOf("takao" to "自然研究路1号路", "lycabettus" to "Χρύσανθου Σερρών", "kathmandu" to "स्वयम्भू परिकर्मा", "amman" to "شارع صلاح الدين الأيوبي", "hongkong" to "石澳道 Shek O Road").forEach { (n, name) ->
            assertTrue(text(n).contains(name))
            val r = route(chain(n).second, name = "$name — trace <test> & \"essai\"")
            val gpx = RouteExport.export(r, ExportOptions())
            assertEquals(r.name, GpxImport.parse(gpx.bytes, 0).single().name)
            assertTrue(RouteExport.export(r, ExportOptions(format = ExportFormat.GEOJSON)).text.contains(name))
            // ASCII (contrat) + empreinte du nom : deux noms non latins ne retombent plus sur le même fichier.
            println("WORLD fichier pour « $name » : ${gpx.fileName}")
            assertTrue(gpx.fileName, Regex("^[a-z0-9-]+-[0-9a-f]{6}\\.gpx$").matches(gpx.fileName))
        }
    }

    @Test
    fun `greenwich - voies a cheval sur 0 degre, decimales sans notation scientifique`() {
        val crossing = ways("greenwich").filter { w -> w.geometry.any { it.lon < 0 } && w.geometry.any { it.lon > 0 } }
        assertTrue(crossing.isNotEmpty())
        crossing.forEach { w ->
            val r = route(w.geometry)
            assertEquals(w.geometry.zipWithNext().sumOf { RouteMath.distance(it.first, it.second) }, RouteIndex(r).lengthM, 1e-6)
            val t = RouteExport.export(r, ExportOptions()).text
            assertFalse(Regex("l(at|on)=\"[^\"]*[eE]").containsMatchIn(t))
        }
    }

    @Test
    fun `taveuni - antimeridien - longueur juste, une emprise refusee, plusieurs emprises petites`() {
        val ws = ways("taveuni")
        assertTrue(ws.all { w -> w.geometry.all { it.lon < -179.9 } || w.geometry.all { it.lon > 179.9 } })
        val (_, g) = chain("taveuni")
        val r = route(g)
        assertEquals(g.zipWithNext().sumOf { RouteMath.distance(it.first, it.second) }, RouteIndex(r).lengthM, 1e-6)
        val prepared = r.copy(distanceM = maxOf(r.distanceM, 100.0), imported = true)
        val refused = assertThrows(IllegalArgumentException::class.java) { OfflineMapGeometry.area(prepared, 500) }
        assertTrue(refused.message, refused.message!!.contains("180"))
        val boxes = OfflineMapGeometry.areas(prepared, 500)
        fun km2(b: com.programmesport.MapBounds) = (b.east - b.west) * (b.north - b.south) * 111000 * 111000 * Math.cos(Math.toRadians((b.south + b.north) / 2)) / 1e6
        println("WORLD Taveuni hors ligne : ${boxes.size} emprises, ${"%.3f".format(boxes.sumOf { km2(it) })} km²")
        assertTrue(boxes.size >= 2 && boxes.all { it.valid() && km2(it) <= 500 })
        assertTrue(boxes.sumOf { km2(it) } < 20)
        assertTrue(prepared.points.all { p -> boxes.any { it.contains(p) } })
        assertTrue(boxes.any { it.east > 179 })
        assertEquals(g, prepared.points)
        // Tracé synthétique franchissant 180° (deux points réels de part et d'autre) : ~1 km, pas 40 000 km.
        val across = route(listOf(GeoPoint(-16.80, -179.995), GeoPoint(-16.80, 179.995)))
        assertTrue(RouteIndex(across).lengthM < 1_200)
        assertThrows(IllegalArgumentException::class.java) { OfflineMapGeometry.area(across, 500) }
        val acrossBoxes = OfflineMapGeometry.areas(across, 500)
        assertTrue(acrossBoxes.any { it.west > 170 } && acrossBoxes.any { it.east < -170 })
        assertTrue(acrossBoxes.none { it.west < 0 && it.east > 0 })
        assertTrue(across.points.all { p -> acrossBoxes.any { it.contains(p) } })
    }

    @Test
    fun `relief SRTM - hemisphere sud et Japon mesures, Tromso hors couverture reste inconnu`() {
        val z = Json.parseToJsonElement(javaClass.getResource("/elevation/srtm30m-world-2026-10-11.json")!!.readText()).jsonObject["ways"]!!.jsonObject
        fun elevated(n: String): RunningRoute {
            val o = z[n]!!.jsonObject; val id = o["way"]!!.jsonPrimitive.long
            val w = ways(n).single { it.id == id }
            val e = o["elevations"]!!.jsonArray.map { if (it is JsonNull) null else it.jsonPrimitive.double }
            assertEquals(w.geometry.size, e.size)
            return route(w.geometry.zip(e) { p, h -> p.copy(elevation = h) })
        }
        val table = GradeSections.analyse(RouteProfile(RouteIndex(elevated("tablemountain"))))
        val takao = GradeSections.analyse(RouteProfile(RouteIndex(elevated("takao"))))
        val tromso = GradeSections.analyse(RouteProfile(RouteIndex(elevated("tromso"))))
        println("WORLD SRTM Table Mountain : ${table.sections.map { "${it.startM.toInt()}-${it.endM.toInt()} ${"%.0f".format(it.steepestWindowPercent)}%" }} couverture ${"%.2f".format(table.coverage)}")
        println("WORLD SRTM Takao : maxUp ${takao.maxUphillPercent} maxDown ${takao.maxDownhillPercent} couverture ${"%.2f".format(takao.coverage)}")
        assertTrue(table.coverage > 0.95 && table.sections.isNotEmpty())
        assertTrue(takao.coverage > 0.9)
        assertEquals(0.0, tromso.analysedM, 0.0)
        assertEquals(GradeSections.GapReason.LEG_WITHOUT_RELIEF, tromso.gaps.single().reason)
    }

    @Test
    fun `une source nationale ne devient pas mondiale - IGN hors de France`() {
        // Emprise de l'extrait OSM Ceillac : toute étape mondiale est « hors couverture », jamais « sans correspondance ».
        val france = IgnOsmMatcher.Coverage(44.664, 6.776, 44.668, 6.781)
        all.forEach { n ->
            val (_, g) = chain(n)
            val step = IgnOsmMatcher.IgnStep("TRONROUT_FICTIF", "Sentier", null, g)
            val m = IgnOsmMatcher.match(listOf(step), ways(n).map { IgnOsmMatcher.OsmWay(it.id, it.geometry, it.tags) }, france).single()
            assertEquals(n, IgnOsmMatcher.Kind.OUT_OF_COVERAGE, m.kind)
        }
    }

    private fun elevated2(n: String): RunningRoute {
        val o = Json.parseToJsonElement(javaClass.getResource("/elevation/srtm30m-world-2-2026-10-11.json")!!.readText()).jsonObject["ways"]!!.jsonObject[n]!!.jsonObject
        val w = ways(n).single { it.id == o["way"]!!.jsonPrimitive.long }
        val e = o["elevations"]!!.jsonArray.map { it.jsonPrimitive.double }
        assertEquals(w.geometry.size, e.size)
        return route(w.geometry.zip(e) { p, h -> p.copy(elevation = h) })
    }

    @Test
    fun `relief SRTM - Ameriques, Oceanie, Asie - escaliers raides de Yosemite, Tongariro mesure`() {
        val mist = GradeSections.analyse(RouteProfile(RouteIndex(elevated2("yosemite"))))
        val tongariro = GradeSections.analyse(RouteProfile(RouteIndex(elevated2("tongariro"))))
        val hk = GradeSections.analyse(RouteProfile(RouteIndex(elevated2("hongkong"))))
        val ktm = GradeSections.analyse(RouteProfile(RouteIndex(elevated2("kathmandu"))))
        listOf("Mist Trail" to mist, "Tongariro" to tongariro, "Hong Kong" to hk, "Katmandou" to ktm).forEach { (n, g) ->
            println("WORLD SRTM $n : ${"%.0f".format(g.analysedM)} m, maxUp ${g.maxUphillPercent} maxDown ${g.maxDownhillPercent}, sections ${g.sections.size}, couverture ${"%.2f".format(g.coverage)}")
        }
        // Mist Trail : 139 m de dénivelé (1 467 → 1 606) sur une voie d'escaliers : portion raide détectée.
        assertTrue(mist.coverage > 0.9 && mist.sections.isNotEmpty())
        assertTrue(tongariro.coverage > 0.9 && hk.coverage > 0.5)
        // Katmandou : voie de ~100 m, plus courte que la fenêtre de pente : rien d'analysé, et c'est dit (pas de 0 %).
        assertEquals(0.0, ktm.analysedM, 0.0)
        assertTrue(ktm.maxUphillPercent == null)
    }

    @Test
    fun `controles de tags mondiaux - escaliers de Yosemite, velo interdit au Tongariro`() {
        val ref = java.time.LocalDate.of(2026, 10, 11)
        val y = OsmTopologyEvidence.parse(text("yosemite")); val yr = listOf(OsmWayRef(850278013))
        val yf = com.programmesport.topology.OsmTagChecks.check(y.assess(yr, TravelMode.WALK), yr, TravelMode.WALK, ref)
        assertTrue(yf.toString(), yf.any { it.detail == "highway=steps" })
        val t = OsmTopologyEvidence.parse(text("tongariro")); val tr = listOf(OsmWayRef(464603364))
        val bike = t.assess(tr, TravelMode.BIKE)
        val r = route(ways("tongariro").single { it.id == 464603364L }.geometry, travel = TravelMode.BIKE)
        val a = SegmentConfidence().assess(SegmentConfidence.Input(r, SafetyMode(TravelMode.BIKE), listOf(OsmEvidencePlacement.place(bike, 0.0, RouteIndex(r).lengthM).placed)))
        println("WORLD Tongariro vélo : ${a.segments.map { it.verdict }.distinct()}")
        assertTrue(a.segments.any { it.verdict == SegmentVerdict.RESTRICTED || it.verdict == SegmentVerdict.INCOMPATIBLE })
    }

    @Test
    fun `adak - longitudes ouest proches de 180, carte hors ligne possible, matcher sans faux repli`() {
        val (_, g) = chain("adak")
        assertTrue(g.all { it.lon in -176.7..-176.6 })
        val r = route(g).let { it.copy(distanceM = maxOf(it.distanceM, 100.0)) }
        val area = OfflineMapGeometry.area(r, 500)
        assertTrue(area.west < -176.6 && area.east > area.west)
    }

    @Test
    fun `longyearbyen 78 N - carte hors ligne et corridor justes, relief absent reste inconnu`() {
        val (_, g) = chain("longyearbyen")
        val r = route(g).let { it.copy(distanceM = maxOf(it.distanceM, 100.0)) }
        val box = OfflineMapGeometry.area(r, 500)
        // À 78° N, 500 m de marge = ~0,0045° de latitude mais ~0,021° de longitude (1/cos 78°).
        assertEquals(500 / 111_000.0, g.minOf { it.lat } - box.south, 1e-3)
        assertTrue(g.minOf { it.lon } - box.west > 4 * (g.minOf { it.lat } - box.south))
        val plan = com.programmesport.offline.OfflineCorridor.plan(r, 500)
        assertEquals(1.0, com.programmesport.offline.OfflineCorridor.coveredFraction(r, plan.parts.map { it.bounds }), 0.0)
        val q = com.programmesport.relief.ElevationQuality.assess(RouteProfile(RouteIndex(r)), com.programmesport.relief.ElevationQuality.Source.DEM_SRTM)
        assertTrue(q.bands == null && !q.durationReliable)
    }
}
