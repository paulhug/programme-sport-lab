package com.programmesport.topology

import com.programmesport.GeoPoint
import com.programmesport.OsmAccessState
import com.programmesport.OsmTopologyEvidence
import com.programmesport.OsmTopologyProblem
import com.programmesport.OsmWayRef
import com.programmesport.RunMode
import com.programmesport.RunningRoute
import com.programmesport.TravelMode
import com.programmesport.map.RouteIndex
import com.programmesport.safety.EvidenceSource
import com.programmesport.safety.SafetyMode
import com.programmesport.safety.SegmentConfidence
import com.programmesport.safety.SegmentVerdict
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.double
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Fixture RÉELLE : extrait OSM de Ceillac (voir src/test/resources/osm/README.md : © contributeurs
 * OpenStreetMap, ODbL 1.0, API 0.6 /map, 11/10/2026). La chaîne testée est celle que la relation
 * Via Alpina R133 (4267461) traverse dans la boîte : Place du Marché → Rue du Sarret (2 voies) →
 * Rue du Claus → Rue de la Gravière, avec les sens imposés par les nœuds partagés.
 */
class OsmTopologyEvidenceLabTest {
    private val text = javaClass.getResource("/osm/ceillac-2026-10-11.json")!!.readText()
    private val osm = OsmTopologyEvidence.parse(text)
    private val chain = listOf(OsmWayRef(316793530), OsmWayRef(1172715313, true), OsmWayRef(605869383, true), OsmWayRef(1172715314), OsmWayRef(1003624452))

    /** Géométrie de la chaîne, lue dans la fixture (pas inventée), sans doublon aux jonctions. */
    private fun chainGeometry(): List<GeoPoint> {
        val ways = Json.parseToJsonElement(text).jsonObject["elements"]!!.jsonArray.map { it.jsonObject }.filter { it["type"]!!.jsonPrimitive.content == "way" }
            .associateBy { it["id"]!!.jsonPrimitive.long }
        val out = mutableListOf<GeoPoint>()
        chain.forEach { ref ->
            val g = ways.getValue(ref.id)["geometry"]!!.jsonArray.map { p -> GeoPoint(p.jsonObject["lat"]!!.jsonPrimitive.double, p.jsonObject["lon"]!!.jsonPrimitive.double) }
            val pts = if (ref.reversed) g.reversed() else g
            if (out.isNotEmpty()) { assertEquals(out.last(), pts.first()); out += pts.drop(1) } else out += pts
        }
        return out
    }

    private fun route(points: List<GeoPoint>, travel: TravelMode = TravelMode.WALK) =
        RunningRoute("osm", "osm", points.first(), points, 0.0, null, null, mode = RunMode.EASY, computedAt = 0, segments = listOf(points), travel = travel, imported = true)

    @Test
    fun `chaine reelle prouvee par noeuds partages`() {
        val e = osm.assess(chain, TravelMode.WALK)
        assertTrue(e.issues.toString(), e.topologyProven)
        assertEquals(64, e.sourceSha256.length)
        assertEquals(chain.map { it.id }, e.ways.map { it.id })
        // Appartenance réelle à la relation Via Alpina R133, sans en déduire une autorisation.
        assertTrue(e.ways.all { 4267461L in it.walkingRelations })
        // Aucun tag foot/access sur ces rues : accès INCONNU, pas autorisé par défaut.
        assertTrue(e.ways.all { it.access.state == OsmAccessState.UNKNOWN && "regulatory_access" in it.unknown })
        assertTrue(e.ways.all { "current_conditions" in it.unknown && "traffic" in it.unknown })
        assertTrue(e.ways.all { it.highway == "residential" && it.surface == "asphalt" })
    }

    @Test
    fun `sens oublie, voie absente - jonction non prouvee`() {
        val wrong = chain.toMutableList().also { it[1] = OsmWayRef(1172715313, false) }
        val e = osm.assess(wrong, TravelMode.WALK)
        assertFalse(e.topologyProven)
        assertTrue(e.issues.any { it.problem == OsmTopologyProblem.UNPROVEN_JUNCTION && it.ordinal == 1 })
        val missing = osm.assess(chain + OsmWayRef(9_999_999_999), TravelMode.WALK)
        assertEquals(OsmTopologyProblem.MISSING_WAY, missing.issues.single().problem)
    }

    @Test
    fun `memes coordonnees sans noeud commun - proximite n est pas identite`() {
        val j = """{"elements":[
          {"type":"way","id":1,"nodes":[10,11],"geometry":[{"lat":44.0,"lon":6.0},{"lat":44.001,"lon":6.0}],"tags":{"highway":"path"}},
          {"type":"way","id":2,"nodes":[12,13],"geometry":[{"lat":44.001,"lon":6.0},{"lat":44.002,"lon":6.0}],"tags":{"highway":"path","foot":"no"}},
          {"type":"way","id":3,"nodes":[11,14],"geometry":[{"lat":44.0011,"lon":6.0},{"lat":44.003,"lon":6.0}],"tags":{"highway":"path"}}]}"""
        val t = OsmTopologyEvidence.parse(j)
        val e = t.assess(listOf(OsmWayRef(1), OsmWayRef(2)), TravelMode.WALK)
        assertFalse(e.topologyProven)
        assertEquals(OsmAccessState.RESTRICTED_BY_TAG, e.ways[1].access.state)
        // Nœud 11 partagé mais à deux positions différentes : conflit, pas de certification.
        val c = t.assess(listOf(OsmWayRef(1), OsmWayRef(3)), TravelMode.WALK)
        assertTrue(c.issues.any { it.problem == OsmTopologyProblem.CONFLICTING_NODE_GEOMETRY })
        assertFalse(OsmEvidencePlacement.place(e, 0.0, 222.0).placed.positional)
    }

    @Test
    fun `placement - seule une chaine prouvee et de bonne longueur est situee`() {
        val geometry = chainGeometry()
        val length = RouteIndex(route(geometry)).lengthM
        val ok = OsmEvidencePlacement.place(osm.assess(chain, TravelMode.WALK), 0.0, length)
        assertNull(ok.refusal); assertTrue(ok.placed.positional)
        assertEquals(length, ok.sumLengthM!!, 0.01)
        ok.placed.evidence.zipWithNext().forEach { (a, b) -> assertEquals(a.toM, b.fromM, 1e-9) }
        assertTrue(ok.placed.evidence.all { it.source == EvidenceSource.OSM && "name" !in it.tags })
        assertEquals(OsmEvidencePlacement.Refusal.LENGTH_MISMATCH, OsmEvidencePlacement.place(osm.assess(chain, TravelMode.WALK), 0.0, length * 1.2).refusal)
        val bad = OsmEvidencePlacement.place(osm.assess(chain.reversed(), TravelMode.WALK), 0.0, length)
        assertEquals(OsmEvidencePlacement.Refusal.TOPOLOGY_NOT_PROVEN, bad.refusal); assertFalse(bad.placed.positional)
    }

    @Test
    fun `route-safety - une rue n est ni bannie ni verte par defaut`() {
        val geometry = chainGeometry()
        val r = route(geometry)
        val placed = OsmEvidencePlacement.place(osm.assess(chain, TravelMode.WALK), 0.0, RouteIndex(r).lengthM).placed
        val a = SegmentConfidence().assess(SegmentConfidence.Input(r, SafetyMode(TravelMode.WALK), listOf(placed)))
        assertTrue(a.positional)
        println("OSM->ROUTE-SAFETY verdicts=" + a.segments.map { it.verdict } + " raisons=" + a.segments.flatMap { s -> s.reasons.map { it.code } }.distinct())
        assertTrue(a.segments.isNotEmpty())
        assertTrue(a.segments.none { it.verdict == SegmentVerdict.INCOMPATIBLE || it.verdict == SegmentVerdict.RESTRICTED })
    }
}
