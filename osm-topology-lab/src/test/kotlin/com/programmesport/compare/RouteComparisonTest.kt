package com.programmesport.compare

import com.programmesport.GeoPoint
import com.programmesport.RouteShape
import com.programmesport.RunMode
import com.programmesport.RunningRoute
import com.programmesport.TravelMode
import com.programmesport.map.RouteIndex
import com.programmesport.safety.EvidenceSources
import com.programmesport.safety.SafetyMode
import com.programmesport.safety.SegmentConfidence
import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Deux variantes RÉELLES Ceillac → Lac Sainte-Anne : IGN aller simple (bdtopo-pgr) et trek run52 par le Lac Miroir (avec RGE ALTI). */
class RouteComparisonTest {
    private val root = generateSequence(File(System.getProperty("user.dir")).absoluteFile) { it.parentFile }.first { File(it, "settings.gradle.kts").isFile }
    private fun coords(p: String) = Json.parseToJsonElement(File(root, p).readText()).jsonObject["geometry"]!!.jsonObject["coordinates"]!!.jsonArray
        .map { GeoPoint(it.jsonArray[1].jsonPrimitive.double, it.jsonArray[0].jsonPrimitive.double) }
    private fun route(legs: List<List<GeoPoint>>, source: String) = RunningRoute("c", "c", legs[0][0], legs.flatten(), 1000.0, null, null,
        mode = RunMode.TRAIL, computedAt = 0, segments = legs, travel = TravelMode.WALK, closed = false, source = source, shape = RouteShape.ORDERED)

    @Test
    fun `deux variantes reelles - differences expliquees, inconnus dits, aucun choix automatique`() {
        val ignText = File(root, "engine-core/src/test/resources/ign-ceillac-oneway-public.json").readText()
        val direct = route(listOf(coords("engine-core/src/test/resources/ign-ceillac-oneway-public.json")), "IGN · BD TOPO (aller simple)")
        val directPlaced = EvidenceSources.ign(ignText, 0.0, RouteIndex(direct).lengthM)
        val directAssess = SegmentConfidence().assess(SegmentConfidence.Input(direct, SafetyMode(TravelMode.WALK), listOf(directPlaced)))
        val z = Json.parseToJsonElement(File(root, "map-v2/src/test/resources/rge-alti/run52-legs-1-2-2026-10-11.json").readText()).jsonObject["legs"]!!.jsonObject
        val legs = (1..2).map { i -> coords("connectors/src/test/resources/run52-public-trek/leg-$i.json").zip(z["$i"]!!.jsonArray.map { it.jsonPrimitive.double }) { p, h -> p.copy(elevation = h) } }
        val viaMiroir = route(legs, "IGN · trek run52 + RGE ALTI")
        val c = RouteComparison.compare(RouteComparison.Variant("Directe IGN", direct, directAssess), RouteComparison.Variant("Par le Lac Miroir", viaMiroir, null))
        (c.differencesFr + c.unknownsFr + c.toVerifyFr).forEach { println("COMPARE $it") }
        assertTrue(c.endpointsMatch)
        assertNull(c.recommended)
        // La variante directe n'a pas de relief : aucun dénivelé comparé, et c'est dit.
        assertTrue(c.differencesFr.none { it.startsWith("Dénivelé") })
        assertTrue(c.unknownsFr.any { it.contains("Directe IGN") && it.contains("relief inconnu") })
        assertTrue(c.unknownsFr.any { it.contains("Par le Lac Miroir") && it.contains("praticabilité non évaluée") })
        assertEquals(RouteIndex(direct).lengthM, c.facts[0].lengthM, 1e-6)
        assertTrue(c.toVerifyFr.last().contains("à vérifier sur place"))
    }

    @Test
    fun `extremites differentes - comparaison indicative seulement`() {
        val a = route(listOf(listOf(GeoPoint(-33.96, 18.40), GeoPoint(-33.961, 18.401))), "x")
        val b = route(listOf(listOf(GeoPoint(35.62, 139.24), GeoPoint(35.621, 139.241))), "x")
        val c = RouteComparison.compare(RouteComparison.Variant("Le Cap", a, null), RouteComparison.Variant("Takao", b, null))
        assertTrue(!c.endpointsMatch && c.differencesFr.first().contains("indicative"))
    }
}
