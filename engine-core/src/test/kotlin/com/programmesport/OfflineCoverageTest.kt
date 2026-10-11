package com.programmesport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OfflineCoverageTest {
    private val o = GeoPoint(44.6702, 6.7742)
    private val stop = RouteWaypoint("lac", "Lac", GeoPoint(44.6343, 6.7919))
    private fun route(pts: List<GeoPoint>, w: List<RouteWaypoint> = listOf(stop)) = RunningRoute("r", "r", pts.first(), pts, pts.zipWithNext().sumOf { RouteMath.distance(it.first, it.second) }, null, null,
        mode = RunMode.EASY, computedAt = 0, segments = listOf(pts), waypoints = w, shape = RouteShape.ORDERED, travel = TravelMode.WALK, closed = false)
    private val base = route(listOf(o, GeoPoint(44.65, 6.78), stop.point))
    private val manifest = OfflineMapManifest(route = base, bounds = OfflineMapGeometry.area(base, 500), marginM = 500, pages = emptyList(), layerCounts = emptyMap(), downloadedAt = 0, storedBytes = 0)

    @Test
    fun `meme trace - couvert, sans promesse de contenu`() {
        val r = OfflineCoverage.check(manifest, base)
        assertEquals(OfflineCoverage.Status.COVERED_SAME_ROUTE, r.status)
        assertTrue(r.noticeFr.contains("non garantis"))
    }

    @Test
    fun `etape deplacee dans l emprise - paquet prepare pour un autre trace`() {
        val moved = stop.copy(point = GeoPoint(44.636, 6.790))
        val r = OfflineCoverage.check(manifest, route(listOf(o, GeoPoint(44.65, 6.78), moved.point), listOf(moved)))
        assertEquals(OfflineCoverage.Status.COVERED_ROUTE_CHANGED, r.status)
    }

    @Test
    fun `etape ajoutee hors emprise - portion non couverte situee`() {
        val far = RouteWaypoint("stv", "Saint-Véran", GeoPoint(44.7001, 6.8676))
        val pts = listOf(o, GeoPoint(44.65, 6.78), stop.point, far.point)
        val r = OfflineCoverage.check(manifest, route(pts, listOf(stop, far)))
        assertEquals(OfflineCoverage.Status.PARTIAL, r.status)
        val first = RouteMath.distance(pts[0], pts[1]) + RouteMath.distance(pts[1], pts[2])
        val p = r.uncovered.single()
        assertTrue("${p.fromM} vs $first", p.fromM >= first - 1 && p.fromM < first + RouteMath.distance(pts[2], pts[3]))
        assertEquals(first + RouteMath.distance(pts[2], pts[3]), p.toM, 1.0)
        assertTrue(r.coveredFraction in 0.0..1.0)
    }

    @Test
    fun `antimeridien - jamais annonce couvert au-dela de 180`() {
        val east = route(listOf(GeoPoint(-17.0, 179.990), GeoPoint(-17.0, 179.999)), emptyList())
        // Constat : OfflineMapGeometry.area refuse une marge qui dépasse 180° (« zone trop étendue ») ; emprise posée à la main.
        val m = manifest.copy(route = east, bounds = MapBounds(179.98, -17.01, 180.0, -16.99))
        val crossing = route(listOf(GeoPoint(-17.0, 179.990), GeoPoint(-17.0, 179.999), GeoPoint(-17.0, -179.995)), emptyList())
        val r = OfflineCoverage.check(m, crossing)
        assertEquals(OfflineCoverage.Status.PARTIAL, r.status)
        assertEquals(OfflineCoverage.Status.NOT_COVERED, OfflineCoverage.check(manifest, crossing).status)
    }

    @Test
    fun `arete qui franchit 180 - jamais couverte par une carte autour de 0 degre`() {
        val crossing = route(listOf(GeoPoint(-17.0, 179.995), GeoPoint(-17.0, -179.995)), emptyList())
        // Emprise autour du méridien 0 : l'ancienne interpolation naïve traversait 0° et la croyait couverte au milieu.
        val m = manifest.copy(route = crossing, bounds = MapBounds(-1.0, -18.0, 1.0, -16.0))
        val r = OfflineCoverage.check(m, crossing, stepM = 50.0)
        assertEquals(OfflineCoverage.Status.NOT_COVERED, r.status)
        assertEquals(0.0, r.coveredFraction, 0.0)
    }
}
