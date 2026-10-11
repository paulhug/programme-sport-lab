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

    private val all = listOf("takao", "tablemountain", "taveuni", "tromso", "greenwich", "lycabettus")

    @Test
    fun `six zones - topologie prouvee par noeuds, placee, ni bannie ni verte par defaut`() {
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
        listOf("takao" to "自然研究路1号路", "lycabettus" to "Χρύσανθου Σερρών").forEach { (n, name) ->
            assertTrue(text(n).contains(name))
            val r = route(chain(n).second, name = "$name — trace <test> & \"essai\"")
            val gpx = RouteExport.export(r, ExportOptions())
            assertEquals(r.name, GpxImport.parse(gpx.bytes, 0).single().name)
            assertTrue(RouteExport.export(r, ExportOptions(format = ExportFormat.GEOJSON)).text.contains(name))
            // Constat : le nom de fichier ASCII perd entièrement un nom non latin (« trace-test-essai.gpx »).
            println("WORLD fichier pour « $name » : ${gpx.fileName}")
            assertTrue(gpx.fileName.endsWith(".gpx") && gpx.fileName.length > 4)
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
    fun `taveuni - antimeridien - aucune voie OSM ne franchit 180, longueur juste, hors ligne refuse`() {
        val ws = ways("taveuni")
        assertTrue(ws.all { w -> w.geometry.all { it.lon < -179.9 } || w.geometry.all { it.lon > 179.9 } })
        val (_, g) = chain("taveuni")
        val r = route(g)
        assertEquals(g.zipWithNext().sumOf { RouteMath.distance(it.first, it.second) }, RouteIndex(r).lengthM, 1e-6)
        // Tracé synthétique franchissant 180° (deux points réels de part et d'autre) : ~1 km, pas 40 000 km.
        val across = route(listOf(GeoPoint(-16.80, -179.995), GeoPoint(-16.80, 179.995)))
        assertTrue(RouteIndex(across).lengthM < 1_200)
        // Limite prouvée : la zone hors ligne ne peut pas être préparée à moins de la marge de 180°.
        assertThrows(IllegalArgumentException::class.java) { OfflineMapGeometry.area(r.copy(distanceM = maxOf(r.distanceM, 100.0), imported = true), 500) }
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
}
