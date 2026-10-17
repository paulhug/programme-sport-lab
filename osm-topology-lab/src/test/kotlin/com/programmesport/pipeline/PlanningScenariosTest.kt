package com.programmesport.pipeline

import com.programmesport.BicycleRoutes
import com.programmesport.GeoPoint
import com.programmesport.OfflineCoverage
import com.programmesport.OfflineMapGeometry
import com.programmesport.OfflineMapManifest
import com.programmesport.RouteRequest
import com.programmesport.RunMode
import com.programmesport.RunningRoute
import com.programmesport.TravelMode
import com.programmesport.export.ExportOptions
import com.programmesport.export.RouteExport
import com.programmesport.map.RouteIndex
import com.programmesport.relief.ElevationQuality.Source
import com.programmesport.safety.EvidenceSources
import java.io.File
import java.time.Instant
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Scénarios de planification reproductibles (mandat §3.B/§3.C, directive jalon 7 C) sur fixtures réelles du
 * corpus : boucle, aller simple, multi-étapes, vélo 210 km, recalcul après édition. Aucun appel de calcul
 * d'itinéraire : les tracés sont ceux déjà enregistrés ; un recalcul réel reste à `RouteController` (Work).
 */
class PlanningScenariosTest {
    private val root = generateSequence(File(System.getProperty("user.dir")).absoluteFile) { it.parentFile }.first { File(it, "settings.gradle.kts").isFile }
    private val at = Instant.parse("2026-10-11T12:00:00Z")
    private fun text(p: String) = File(root, p).readText()
    private fun coords(t: String) = Json.parseToJsonElement(t).jsonObject["geometry"]!!.jsonObject["coordinates"]!!.jsonArray
        .map { GeoPoint(it.jsonArray[1].jsonPrimitive.double, it.jsonArray[0].jsonPrimitive.double) }
    private fun route(legs: List<List<GeoPoint>>, closed: Boolean, travel: TravelMode = TravelMode.WALK) = RunningRoute("s", "scénario", legs[0][0], legs.flatten(), legs.sumOf { l -> l.zipWithNext().sumOf { com.programmesport.RouteMath.distance(it.first, it.second) } }, null, null,
        mode = RunMode.TRAIL, computedAt = 0, segments = legs, travel = travel, closed = closed, source = "IGN")
    private fun manifest(r: RunningRoute) = OfflineMapManifest(route = r, bounds = OfflineMapGeometry.area(r, 500), marginM = 500, pages = emptyList(), layerCounts = emptyMap(), downloadedAt = 0, storedBytes = 0)
    private fun ign(paths: List<String>) = { r: RunningRoute -> RouteIndex(r).legs.mapIndexed { k, l -> EvidenceSources.ign(text(paths[k]), l.startM, l.lengthM) } }

    private fun scenario(label: String, r: RunningRoute, evidence: (RunningRoute) -> List<EvidenceSources.Placed>, travel: TravelMode = TravelMode.WALK, offline: Boolean = true): OutdoorPipeline.Report {
        val t0 = System.nanoTime()
        val rep = OutdoorPipeline.run(OutdoorPipeline.Input(RouteExport.export(r, ExportOptions()).bytes, at, Source.UNKNOWN, travel, evidence, if (offline) manifest(r) else null)).single()
        println("SCENARIO $label : ${"%.1f".format(rep.lengthM / 1000)} km, ${rep.legs} tronçon(s), relief ${"%.0f".format(rep.reliefCoverage * 100)} %, praticabilité ${"%.0f".format((rep.practicabilityCoverage ?: 0.0) * 100)} %, " +
            "verdicts ${rep.practicability.groupBy { it.verdict }.mapValues { (_, z) -> z.sumOf { it.toM - it.fromM }.toInt() }}, hors ligne ${rep.offline?.status}, anomalies ${rep.anomalies.groupBy { it.kind }.mapValues { it.value.size }}, ${"%.0f".format((System.nanoTime() - t0) / 1e6)} ms")
        assertTrue(label, rep.exportRoundTripStable)
        if (offline) assertEquals(label, OfflineCoverage.Status.COVERED_SAME_ROUTE, rep.offline!!.status)
        return rep
    }

    @Test
    fun `boucle IGN - fermee, sans relief recu, duree non fiable`() {
        val p = "engine-core/src/test/resources/ign-public-loop.json"
        val rep = scenario("boucle IGN", route(listOf(coords(text(p))), closed = true), ign(listOf(p)))
        assertFalse(rep.durationReliable)
        assertEquals(0.0, rep.reliefCoverage, 0.0)
    }

    @Test
    fun `aller simple IGN Ceillac - Lac Sainte-Anne`() {
        val p = "engine-core/src/test/resources/ign-ceillac-oneway-public.json"
        val rep = scenario("A→B IGN", route(listOf(coords(text(p))), closed = false), ign(listOf(p)))
        assertTrue(rep.practicability.isNotEmpty())
    }

    @Test
    fun `multi-etapes run52 Guillestre - Ceillac - Lac Sainte-Anne, trois troncons`() {
        val ps = (0..2).map { "connectors/src/test/resources/run52-public-trek/leg-$it.json" }
        val rep = scenario("multi-étapes run52", route(ps.map { coords(text(it)) }, closed = false), ign(ps))
        assertEquals(3, rep.legs)
    }

    @Test
    fun `velo 210 km BRouter - bout en bout, paquet hors ligne unique refuse`() {
        val t = text("engine-core/src/test/resources/brouter-public-long-loop.json")
        val r = BicycleRoutes.parse(t, RouteRequest(GeoPoint(48.8674, 2.3637), mode = RunMode.ROAD, distanceM = 200000.0, travel = TravelMode.BIKE, speedKmh = 20.0), 0)
        println("SCENARIO vélo 210 km : ${r.points.size} points")
        assertTrue(r.points.size <= 20_000)
        // Limite réelle : un seul paquet hors ligne est plafonné à 500 km² (OfflineMapGeometry.area).
        try { manifest(r); throw AssertionError("zone acceptée") } catch (e: IllegalArgumentException) { assertTrue(e.message!!.contains("trop étendue")) }
        val rep = scenario("vélo 210 km", r, { rt -> listOf(EvidenceSources.brouter(t, 0.0, RouteIndex(rt).lengthM)) }, TravelMode.BIKE, offline = false)
        assertTrue(rep.reliefCoverage > 0.9 && rep.practicability.isNotEmpty())
    }

    @Test
    fun `recalcul apres edition - la variante remplace le trace, la carte hors ligne devient perimee`() {
        val oneway = route(listOf(coords(text("engine-core/src/test/resources/ign-ceillac-oneway-public.json"))), closed = false)
        val viaMiroir = route((1..2).map { coords(text("connectors/src/test/resources/run52-public-trek/leg-$it.json")) }, closed = false)
        val status = OfflineCoverage.check(manifest(oneway), viaMiroir)
        println("SCENARIO recalcul : carte de la variante directe pour le passage par le Lac Miroir → ${status.status} (${"%.0f".format(status.coveredFraction * 100)} %)")
        assertTrue(status.status in setOf(OfflineCoverage.Status.COVERED_ROUTE_CHANGED, OfflineCoverage.Status.PARTIAL))
        assertTrue(status.noticeFr.isNotBlank())
    }
}
