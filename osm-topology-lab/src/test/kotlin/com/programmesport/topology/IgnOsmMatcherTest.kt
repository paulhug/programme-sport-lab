package com.programmesport.topology

import com.programmesport.GeoPoint
import com.programmesport.topology.IgnOsmMatcher.Kind
import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Données RÉELLES : itinéraire IGN `ign-ceillac-oneway-public.json` (engine-core, bdtopo-pgr 2026-09-26)
 * contre l'extrait OSM Ceillac (ODbL, 11/10/2026, emprise 6.776–6.781 E / 44.664–44.668 N).
 */
class IgnOsmMatcherTest {
    private val root = generateSequence(File(System.getProperty("user.dir")).absoluteFile) { it.parentFile }.first { File(it, "settings.gradle.kts").isFile }
    private val coverage = IgnOsmMatcher.Coverage(44.664, 6.776, 44.668, 6.781)

    private val steps by lazy {
        val d = Json.parseToJsonElement(File(root, "engine-core/src/test/resources/ign-ceillac-oneway-public.json").readText()).jsonObject
        d["portions"]!!.jsonArray.flatMap { it.jsonObject["steps"]!!.jsonArray }.map { it.jsonObject }.map { s ->
            val a = s["attributes"]!!.jsonObject
            fun str(k: String) = a[k]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
            IgnOsmMatcher.IgnStep(str("cleabs")!!, str("nature"), str("acces_pieton"),
                s["geometry"]!!.jsonObject["coordinates"]!!.jsonArray.map { c -> GeoPoint(c.jsonArray[1].jsonPrimitive.double, c.jsonArray[0].jsonPrimitive.double) })
        }
    }
    private val ways by lazy {
        Json.parseToJsonElement(javaClass.getResource("/osm/ceillac-2026-10-11.json")!!.readText()).jsonObject["elements"]!!.jsonArray
            .map { it.jsonObject }.filter { it["type"]!!.jsonPrimitive.content == "way" }.map { w ->
                IgnOsmMatcher.OsmWay(w["id"]!!.jsonPrimitive.long,
                    w["geometry"]!!.jsonArray.map { p -> GeoPoint(p.jsonObject["lat"]!!.jsonPrimitive.double, p.jsonObject["lon"]!!.jsonPrimitive.double) },
                    (w["tags"] as JsonObject).mapValues { it.value.jsonPrimitive.content })
            }
    }

    @Test
    fun `donnees reelles - aucune identite deduite de la proximite`() {
        val m = IgnOsmMatcher.match(steps, ways, coverage)
        val summary = m.groupingBy { it.kind }.eachCount()
        println("IGN-OSM ${steps.size} étapes : $summary")
        m.filter { it.candidates.isNotEmpty() }.forEach { println("  ${it.step.cleabs} ${it.step.nature} -> " + it.candidates.map { c -> "${c.wayId}/${c.osmCategory}/max ${"%.1f".format(c.maxOffsetM)} m" }) }
        assertTrue(m.none { it.identityProven })
        // Les étapes hors emprise ne sont ni « sans correspondance » ni appariées : inconnues.
        assertEquals(Kind.OUT_OF_COVERAGE, m[0].kind)
        assertTrue(m.count { it.kind == Kind.OUT_OF_COVERAGE } > steps.size / 2)
        // Au moins une étape réelle dans l'emprise a une candidate géométrique (la D260 traverse Ceillac).
        assertTrue(m.any { it.kind == Kind.GEOMETRIC_CANDIDATE || it.kind == Kind.AMBIGUOUS })
        m.flatMap { it.candidates }.forEach { assertTrue(it.maxOffsetM <= 8.0) }
    }

    @Test
    fun `reference explicite - seule identite admise`() {
        val step = steps[12]
        val tagged = ways + IgnOsmMatcher.OsmWay(1, listOf(GeoPoint(0.0, 0.0), GeoPoint(0.0, 0.001)), mapOf("highway" to "residential", "ref:FR:BDTOPO" to step.cleabs))
        val m = IgnOsmMatcher.match(listOf(step), tagged, coverage).single()
        assertEquals(Kind.EXPLICIT_REFERENCE, m.kind); assertEquals(1L, m.referencedWay); assertTrue(m.identityProven)
    }

    @Test
    fun `voies paralleles - ambigu, et conflit de nature signale`() {
        val cov = IgnOsmMatcher.Coverage(43.9, 5.9, 44.1, 6.1)
        val line = listOf(GeoPoint(44.0, 6.0), GeoPoint(44.0, 6.002))
        fun shifted(m: Double) = line.map { it.copy(lat = it.lat + m / 111_195.0) }
        val step = IgnOsmMatcher.IgnStep("TRONROUT_TEST", "Sentier", null, line)
        val m = IgnOsmMatcher.match(listOf(step), listOf(
            IgnOsmMatcher.OsmWay(10, shifted(3.0), mapOf("highway" to "path")),
            IgnOsmMatcher.OsmWay(11, shifted(-5.0), mapOf("highway" to "secondary")),
            IgnOsmMatcher.OsmWay(12, shifted(30.0), mapOf("highway" to "path"))), cov).single()
        assertEquals(Kind.AMBIGUOUS, m.kind); assertFalse(m.identityProven)
        assertEquals(listOf(10L, 11L), m.candidates.map { it.wayId })
        assertEquals(listOf(false, true), m.candidates.map { it.categoryConflict })
        assertEquals(Kind.NO_CANDIDATE, IgnOsmMatcher.match(listOf(step), listOf(IgnOsmMatcher.OsmWay(12, shifted(30.0), emptyMap())), cov).single().kind)
        // Une voie qui ne recouvre qu'une partie de l'étape n'est pas candidate (écart MAXIMAL, pas minimal).
        val partial = IgnOsmMatcher.OsmWay(13, listOf(GeoPoint(44.0, 6.0), GeoPoint(44.0, 6.0005)), mapOf("highway" to "path"))
        assertEquals(Kind.NO_CANDIDATE, IgnOsmMatcher.match(listOf(step), listOf(partial), cov).single().kind)
    }

    @Test
    fun `antimeridien - voie OSM de l autre cote de 180 reste candidate, emprise qui franchit 180`() {
        // Étape synthétique de 180 m centrée sur 180° (Taveuni, Fidji), voie décalée de 3 m au nord.
        val step = IgnOsmMatcher.IgnStep("X", "Sentier", null, listOf(GeoPoint(-16.8, 179.999), GeoPoint(-16.8, -179.9993)))
        val way = IgnOsmMatcher.OsmWay(1, step.geometry.map { it.copy(lat = it.lat + 3 / 111_195.0) }, mapOf("highway" to "path"))
        val cov = IgnOsmMatcher.Coverage(-16.9, 179.9, -16.7, -179.9)
        assertTrue(cov.contains(GeoPoint(-16.8, 179.95)) && cov.contains(GeoPoint(-16.8, -179.95)))
        assertFalse(cov.contains(GeoPoint(-16.8, 0.0)))
        val m = IgnOsmMatcher.match(listOf(step), listOf(way), cov).single()
        assertEquals(Kind.GEOMETRIC_CANDIDATE, m.kind)
        assertTrue(m.candidates.single().maxOffsetM < 4.0)
        assertFalse(m.identityProven)
    }

    // ---- Contre-épreuves de fausse identité (directive coordinateur, commentaire PR #3 6108800434) ----
    private fun far(id: Long, tags: Map<String, String>) = IgnOsmMatcher.OsmWay(id, listOf(GeoPoint(0.0, 0.0), GeoPoint(0.0, 0.001)), tags)

    @Test
    fun `contre-epreuve - cleabs dans name, note, ref ou cle inconnue n est jamais une identite`() {
        val step = steps[12]
        listOf("name", "note", "ref", "description", "ref:FR:IGN", "source", "fixme").forEach { k ->
            val m = IgnOsmMatcher.match(listOf(step), ways + far(1, mapOf("highway" to "path", k to step.cleabs)), coverage).single()
            assertFalse("$k → ${m.kind}", m.identityProven)
            assertTrue(k, m.referencedWay == null)
        }
        // Valeur multiple « a;b » acceptée seulement sous la clé documentée.
        val multi = IgnOsmMatcher.match(listOf(step), ways + far(1, mapOf("ref:FR:BDTOPO" to "TRONROUT0000000000000001;${step.cleabs}")), coverage).single()
        assertTrue(multi.identityProven)
    }

    @Test
    fun `contre-epreuve - identifiant IGN mal forme jamais rapproche`() {
        listOf("", " ", "1", "TRONROUT", "tronrout0000000075750853", "TRONROUT000000007575085", "TRONROUT_TEST").forEach { bad ->
            val step = steps[12].copy(cleabs = bad)
            val m = IgnOsmMatcher.match(listOf(step), ways + far(1, mapOf("ref:FR:BDTOPO" to bad)), coverage).single()
            assertFalse("« $bad » → ${m.kind}", m.identityProven)
        }
        assertTrue(IgnOsmMatcher.wellFormedCleabs("TRONROUT0000000075750853"))
    }

    @Test
    fun `contre-epreuve - meme reference sur deux voies - ambigu, pas identite`() {
        val step = steps[12]
        val m = IgnOsmMatcher.match(listOf(step), ways + far(1, mapOf("ref:FR:BDTOPO" to step.cleabs)) + far(2, mapOf("ref:FR:BDTOPO" to step.cleabs)), coverage).single()
        assertEquals(Kind.AMBIGUOUS_REFERENCE, m.kind)
        assertFalse(m.identityProven)
        assertEquals(null, m.referencedWay)
        assertEquals(listOf(1L, 2L), m.referencingWays)
    }

    @Test
    fun `pont au-dessus de l etape - croisement ponctuel jamais candidat, voie parallele sous le pont oui`() {
        val cov = IgnOsmMatcher.Coverage(43.9, 5.9, 44.1, 6.1)
        val road = listOf(GeoPoint(44.0, 6.0), GeoPoint(44.0, 6.003))                      // ~240 m d'est en ouest
        val step = IgnOsmMatcher.IgnStep("TRONROUT0000000000000042", "Route à 1 chaussée", null, road)
        val bridge = IgnOsmMatcher.OsmWay(1, listOf(GeoPoint(43.999, 6.0015), GeoPoint(44.001, 6.0015)), mapOf("highway" to "path", "bridge" to "yes", "layer" to "1"))
        val same = IgnOsmMatcher.OsmWay(2, road.map { it.copy(lat = it.lat + 2 / 111_195.0) }, mapOf("highway" to "tertiary"))
        val m = IgnOsmMatcher.match(listOf(step), listOf(bridge, same), cov).single()
        assertEquals(Kind.GEOMETRIC_CANDIDATE, m.kind)
        assertEquals(2L, m.candidates.single().wayId)
        assertFalse(m.identityProven)
        val only = IgnOsmMatcher.match(listOf(step), listOf(bridge), cov).single()
        assertEquals(Kind.NO_CANDIDATE, only.kind)
    }
}
