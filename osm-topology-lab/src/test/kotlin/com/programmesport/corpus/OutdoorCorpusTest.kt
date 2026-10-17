package com.programmesport.corpus

import com.programmesport.BicycleRoutes
import com.programmesport.GeoPoint
import com.programmesport.GpxImport
import com.programmesport.RouteDuration
import com.programmesport.RouteMath
import com.programmesport.RouteRequest
import com.programmesport.RouteShape
import com.programmesport.RunMode
import com.programmesport.RunningRoute
import com.programmesport.TravelMode
import com.programmesport.export.ExportOptions
import com.programmesport.export.RouteExport
import com.programmesport.map.GradeSections
import com.programmesport.map.RouteIndex
import com.programmesport.map.RouteProfile
import com.programmesport.safety.EvidenceSources
import com.programmesport.safety.SafetyMode
import com.programmesport.safety.SegmentConfidence
import com.programmesport.safety.SegmentVerdict
import java.io.File
import java.security.MessageDigest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Corpus Outdoor vérifiable (docs/grok/corpus/corpus.tsv) : chaque fichier a source, licence, date,
 * taille et SHA-256 ; chaîne complète index → relief → praticabilité → export GPX → réimport.
 * Les résultats sont des faits de fichiers publics, pas une validation des conditions réelles.
 */
class OutdoorCorpusTest {
    private val root = generateSequence(File(System.getProperty("user.dir")).absoluteFile) { it.parentFile }.first { File(it, "settings.gradle.kts").isFile }
    private fun file(p: String) = File(root, p)
    private fun sha(f: File) = MessageDigest.getInstance("SHA-256").digest(f.readBytes()).joinToString("") { "%02x".format(it) }
    private fun coords(p: String) = Json.parseToJsonElement(file(p).readText()).jsonObject["geometry"]!!.jsonObject["coordinates"]!!.jsonArray
        .map { GeoPoint(it.jsonArray[1].jsonPrimitive.double, it.jsonArray[0].jsonPrimitive.double) }
    private inline fun <T> timed(label: String, out: MutableList<String>, block: () -> T): T {
        val t = System.nanoTime(); val r = block(); out += "$label ${(System.nanoTime() - t) / 1_000_000} ms"; return r
    }

    @Test
    fun `manifeste - empreintes, tailles, licences`() {
        val rows = file("docs/grok/corpus/corpus.tsv").readLines().filter { it.isNotBlank() && !it.startsWith("#") }.map { it.split('\t') }
        assertTrue(rows.size >= 19)
        rows.forEach { r ->
            assertEquals(6, r.size)
            val f = file(r[2])
            assertEquals(r[2], r[1].toLong(), f.length())
            assertEquals(r[2], r[0], sha(f))
            assertTrue(r[4], r[4].contains("ODbL") || r[4].contains("Licence Ouverte") || r[4].startsWith("Domaine public") || r[4].startsWith("CC BY 4.0"))
            assertTrue(r[2], f.isFile)
        }
    }

    @Test
    fun `Queyras - Ceillac vers Lac Sainte-Anne avec relief reel, de bout en bout`() {
        val z = Json.parseToJsonElement(file("map-v2/src/test/resources/rge-alti/run52-legs-1-2-2026-10-11.json").readText()).jsonObject["legs"]!!.jsonObject
        val legs = (1..2).map { i -> coords("connectors/src/test/resources/run52-public-trek/leg-$i.json").zip(z["$i"]!!.jsonArray.map { it.jsonPrimitive.double }) { p, h -> p.copy(elevation = h) } }
        val ascent = legs.sumOf { RouteMath.ascent(it)!! }
        val dist = legs.sumOf { l -> l.zipWithNext().sumOf { RouteMath.distance(it.first, it.second) } }
        val route = RunningRoute("q", "Ceillac – Lac Sainte-Anne", legs[0][0], legs.flatten(), dist, null, null, ascentM = ascent,
            mode = RunMode.TRAIL, computedAt = 0, segments = legs, closed = false, travel = TravelMode.WALK, shape = RouteShape.ORDERED)
        val grades = GradeSections.analyse(RouteProfile(RouteIndex(route)))
        assertEquals(1.0, grades.coverage, 0.02)
        // Durée de marche (Naismith, RouteDuration existant) : dépend du relief réel.
        val walk = RouteDuration.apply(route, RouteRequest(route.origin, travel = TravelMode.WALK, shape = RouteShape.ORDERED))
        val expected = dist / 1000 * 900 + ascent * 6
        assertEquals(expected, walk.durationEstimateSeconds!!.toDouble(), 1.0)
        // Course trail en montagne : pas d'allure plate transformée en durée.
        val run = RouteDuration.apply(route.copy(travel = TravelMode.RUN), RouteRequest(route.origin, mode = RunMode.TRAIL, paceSecondsPerKm = 360, travel = TravelMode.RUN))
        assertNull(run.durationEstimateSeconds)
        // GPX : tronçons, altitudes reçues, aucune date de passage.
        val gpx = RouteExport.export(route, ExportOptions())
        val back = GpxImport.parse(gpx.bytes, 0).single()
        assertEquals(2, back.segments.size)
        assertEquals(route.points.size, back.points.count { it.elevation != null })
        // Altitudes écrites au dixième de mètre : l'hystérésis de 3 m peut bouger de quelques décimètres.
        assertEquals(ascent, back.ascentM!!, 2.0)
        assertTrue("<time>" !in gpx.text)
        println("CORPUS Queyras ${"%.0f".format(dist)} m, D+ ${"%.0f".format(ascent)} m, marche ${walk.durationEstimateSeconds!! / 60} min, sections raides ${grades.sections.size}")
    }

    @Test
    fun `Queyras - itineraire IGN reel place sur la geometrie, route jamais bannie par principe`() {
        val text = file("engine-core/src/test/resources/ign-ceillac-oneway-public.json").readText()
        val d = Json.parseToJsonElement(text).jsonObject
        val g = d["geometry"]!!.jsonObject["coordinates"]!!.jsonArray.map { GeoPoint(it.jsonArray[1].jsonPrimitive.double, it.jsonArray[0].jsonPrimitive.double) }
        val route = RunningRoute("o", "o", g[0], g, 0.0, null, null, mode = RunMode.EASY, computedAt = 0, segments = listOf(g), travel = TravelMode.WALK, closed = false)
        val len = RouteIndex(route).lengthM
        assertEquals(d["distance"]!!.jsonPrimitive.double, len, len * 0.01)
        val placed = EvidenceSources.ign(text, 0.0, len)
        assertTrue("brouter non placé", placed.positional)
        val a = SegmentConfidence().assess(SegmentConfidence.Input(route, SafetyMode(TravelMode.WALK), listOf(placed)))
        val byVerdict = a.lengthByVerdict.mapValues { it.value.toInt() }
        println("CORPUS IGN Ceillac aller simple : $byVerdict")
        val roads = placed.evidence.filter { it.tags["nature"]?.startsWith("route") == true }
        assertTrue(roads.isNotEmpty())
        roads.forEach { r ->
            a.segments.filter { it.fromM >= r.fromM - 0.5 && it.toM <= r.toM + 0.5 }.forEach { s ->
                assertTrue("route bannie par principe à ${s.fromM}", s.verdict != SegmentVerdict.RESTRICTED && s.verdict != SegmentVerdict.INCOMPATIBLE || s.reasons.any { it.source.name == "IGN" && it.impact != null })
            }
        }
    }

    @Test
    fun `banc velo 210 km reel - BRouter public, temps hote par etape`() {
        val text = file("engine-core/src/test/resources/brouter-public-long-loop.json").readText()
        val times = mutableListOf<String>()
        val request = RouteRequest(GeoPoint(48.8674, 2.3637), mode = RunMode.ROAD, distanceM = 200000.0, travel = TravelMode.BIKE, speedKmh = 20.0)
        val route = timed("parse", times) { BicycleRoutes.parse(text, request, 0) }
        val index = timed("index", times) { RouteIndex(route) }
        assertEquals(210354.0, index.lengthM, 210354.0 * 0.005)
        val profile = timed("profil", times) { RouteProfile(index) }
        val grades = timed("pentes", times) { GradeSections.analyse(profile) }
        val placed = timed("brouter-evidence", times) { EvidenceSources.brouter(text, 0.0, index.lengthM) }
        val safety = timed("praticabilite", times) { SegmentConfidence().assess(SegmentConfidence.Input(route, SafetyMode(TravelMode.BIKE), listOf(placed))) }
        val gpx = timed("export-gpx", times) { RouteExport.export(route, ExportOptions()) }
        val back = timed("import-gpx", times) { GpxImport.parse(gpx.bytes, 0).single() }
        val rt = Runtime.getRuntime()
        println("BENCH velo 210 km / ${route.points.size} pts : " + times.joinToString(", ") +
            " ; GPX ${gpx.bytes.size / 1024} Kio ; tas utilisé ${(rt.totalMemory() - rt.freeMemory()) / 1_048_576} Mio ; segments praticabilité ${safety.segments.size} ; couverture relief ${"%.3f".format(grades.coverage)}")
        assertEquals(route.points.size, back.points.size)
        assertNotNull(grades.maxUphillPercent)
        assertTrue("couverture relief ${grades.coverage}", grades.coverage > 0.9)
        // Le reste : arêtes BRouter de plus de 250 m sans sommet intermédiaire, déclarées trous, pas interpolées.
        assertTrue(grades.gaps.map { it.reason }.toSet().toString(), grades.gaps.all { it.reason == GradeSections.GapReason.SAMPLE_GAP || it.reason == GradeSections.GapReason.RUN_SHORTER_THAN_WINDOW })
        assertTrue("brouter non placé", placed.positional)
        assertTrue("couverture praticabilité ${safety.coverage}", safety.coverage > 0.9)
    }
}
