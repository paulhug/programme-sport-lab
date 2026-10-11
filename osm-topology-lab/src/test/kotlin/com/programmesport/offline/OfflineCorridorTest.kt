package com.programmesport.offline

import com.programmesport.BicycleRoutes
import com.programmesport.GeoPoint
import com.programmesport.RouteMath
import com.programmesport.RouteRequest
import com.programmesport.RunMode
import com.programmesport.RunningRoute
import com.programmesport.TravelMode
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OfflineCorridorTest {
    private val root = generateSequence(File(System.getProperty("user.dir")).absoluteFile) { it.parentFile }.first { File(it, "settings.gradle.kts").isFile }
    private fun area(b: com.programmesport.MapBounds) = (b.east - b.west) * (b.north - b.south) * 111000 * 111000 * Math.cos(Math.toRadians((b.south + b.north) / 2))

    @Test
    fun `velo 210 km reel - plusieurs paquets valides, couverture complete, chaque paquet accepte par area`() {
        val r = BicycleRoutes.parse(File(root, "engine-core/src/test/resources/brouter-public-long-loop.json").readText(),
            RouteRequest(GeoPoint(48.8674, 2.3637), mode = RunMode.ROAD, distanceM = 200000.0, travel = TravelMode.BIKE, speedKmh = 20.0), 0)
        val t0 = System.nanoTime()
        val plan = OfflineCorridor.plan(r, 500)
        val ms = (System.nanoTime() - t0) / 1e6
        val total = plan.parts.sumOf { area(it.bounds) } / 1e6
        println("CORRIDOR vélo 210 km : ${plan.parts.size} paquets, ${"%.0f".format(total)} km² cumulés (max ${"%.0f".format(plan.parts.maxOf { area(it.bounds) } / 1e6)}), ${"%.0f".format(ms)} ms")
        assertTrue(plan.parts.size >= 2)
        assertTrue(plan.parts.all { area(it.bounds) <= 500_000_000 })
        assertEquals(1.0, OfflineCorridor.coveredFraction(r, plan.parts.map { it.bounds }), 0.0)
        plan.parts.zipWithNext().forEach { (a, b) -> assertEquals(a.toPoint, b.fromPoint) }
        assertTrue(plan.uncrossableEdges.isEmpty())
    }

    @Test
    fun `antimeridien - arete de franchissement rapportee, jamais couverte`() {
        val pts = listOf(GeoPoint(-16.8, 179.95), GeoPoint(-16.8, 179.99), GeoPoint(-16.8, -179.99), GeoPoint(-16.8, -179.95))
        val r = RunningRoute("a", "a", pts[0], pts, pts.zipWithNext().sumOf { RouteMath.distance(it.first, it.second) }, null, null, mode = RunMode.EASY, computedAt = 0, imported = true)
        val plan = OfflineCorridor.plan(r, 250)
        println("CORRIDOR antiméridien : ${plan.parts.size} paquets, arêtes non couvrables ${plan.uncrossableEdges}")
        assertEquals(listOf(1), plan.uncrossableEdges)
        assertTrue(plan.parts.none { it.fromPoint <= 1 && it.toPoint >= 2 })
    }
}
