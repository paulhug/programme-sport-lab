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
    fun `antimeridien - deux cotes couverts, aucune emprise mondiale, mise a jour stable`() {
        val pts = listOf(GeoPoint(-16.8, 179.95), GeoPoint(-16.8, 179.99), GeoPoint(-16.8, -179.99), GeoPoint(-16.8, -179.95))
        val r = RunningRoute("a", "a", pts[0], pts, pts.zipWithNext().sumOf { RouteMath.distance(it.first, it.second) }, null, null, mode = RunMode.EASY, computedAt = 0, imported = true)
        val before = r.points.toList()
        val plan = OfflineCorridor.plan(r, 250)
        println("CORRIDOR antiméridien : ${plan.parts.size} paquets, arêtes non couvrables ${plan.uncrossableEdges}")
        assertTrue(plan.uncrossableEdges.isEmpty())
        assertEquals(before, r.points)
        val crossing = plan.parts.filter { it.fromPoint == 1 && it.toPoint == 2 }
        assertTrue(crossing.size >= 2)
        assertTrue(crossing.none { it.bounds.east - it.bounds.west > 2 })
        assertTrue(crossing.any { it.bounds.west > 170 } && crossing.any { it.bounds.east < -170 })
        assertTrue(plan.parts.none { it.bounds.west < -170 && it.bounds.east > 170 })
        assertEquals(1.0, OfflineCorridor.coveredFraction(r, plan.parts.map { it.bounds }), 0.0)
        val again = OfflineCorridor.update(r, plan.parts.map { it.bounds }, 250)
        assertTrue("ajoutes=${again.added.parts.size} obsoletes=${again.obsolete.size} nonCouverts=${again.uncoveredPoints} gardes=${again.keep.size}/${plan.parts.size}", again.added.parts.isEmpty() && again.obsolete.isEmpty() && again.uncoveredPoints == 0)
        val near = listOf(GeoPoint(-16.8, -179.999), GeoPoint(-16.8, -179.995))
        val edge = RunningRoute("n", "n", near[0], near, near.zipWithNext().sumOf { RouteMath.distance(it.first, it.second) }.coerceAtLeast(1.0), null, null, mode = RunMode.EASY, computedAt = 0, imported = true)
        val spill = OfflineCorridor.plan(edge, 500)
        assertTrue(spill.uncrossableEdges.isEmpty() && spill.parts.size >= 2)
        assertTrue(spill.parts.any { it.bounds.east > 179 })
        assertEquals(1.0, OfflineCorridor.coveredFraction(edge, spill.parts.map { it.bounds }), 0.0)
        val spillAgain = OfflineCorridor.update(edge, spill.parts.map { it.bounds }, 500)
        assertTrue("débordement ajoutes=${spillAgain.added.parts.size} obsoletes=${spillAgain.obsolete.size} nonCouverts=${spillAgain.uncoveredPoints}", spillAgain.added.parts.isEmpty() && spillAgain.obsolete.isEmpty() && spillAgain.uncoveredPoints == 0)
    }
}
