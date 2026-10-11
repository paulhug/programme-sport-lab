package com.programmesport.qualif

import com.programmesport.GeoPoint
import com.programmesport.RouteShape
import com.programmesport.RunMode
import com.programmesport.RunningRoute
import com.programmesport.TravelMode
import com.programmesport.nav.LiveGuidance
import com.programmesport.offline.RouteOverlay
import com.programmesport.offline.TileCoverage
import com.programmesport.offline.PmTiles
import com.programmesport.track.DistanceExplain
import com.programmesport.track.TrackAlignment
import java.io.File
import kotlin.random.Random
import org.junit.Assert.assertTrue
import org.junit.Test

/** Campagne D : géométries limites sur TOUS les composants famille 6 — aucune exception non typée, aucun NaN, aucun résultat silencieux faux. */
class GeoEdgeQualifTest {
    private fun route(pts: List<GeoPoint>, segs: List<List<GeoPoint>> = listOf(pts)) = RunningRoute("r", "r", pts.first(), pts, 0.0, null, null, mode = RunMode.ROAD,
        computedAt = 0, segments = segs, travel = TravelMode.RUN, closed = false, source = "t", shape = RouteShape.ORDERED)
    private val tiles by lazy { PmTiles.open(File(javaClass.getResource("/tiles/synthetic-leaves-antimeridian.pmtiles")!!.toURI())) }

    private fun cases(): Map<String, RunningRoute> {
        val p = GeoPoint(44.0, 6.0)
        return mapOf(
            "deux points identiques" to route(listOf(p, p)),
            "points répétés" to route(listOf(p, p, p, GeoPoint(44.001, 6.0), GeoPoint(44.001, 6.0), GeoPoint(44.002, 6.0))),
            "5 m" to route(listOf(p, GeoPoint(44.000045, 6.0))),
            "84,9° N" to route((0..100).map { GeoPoint(84.9, 10.0 + it * 0.01) }),
            "84,9° S ±180" to route((0..100).map { GeoPoint(-84.9, (179.5 + it * 0.01).let { l -> if (l > 180) l - 360 else l }) }),
            "aller-retour immédiat" to route(listOf(p, GeoPoint(44.001, 6.0), p)),
            "tronçon d'un point" to route(listOf(p, GeoPoint(44.01, 6.0), GeoPoint(44.02, 6.0)), listOf(listOf(p), listOf(GeoPoint(44.01, 6.0), GeoPoint(44.02, 6.0)))),
            "zigzag dense 30 000 pts" to route((0..30_000).map { GeoPoint(44.0 + it * 1e-5, 6.0 + (it % 2) * 2e-5) }),
        )
    }

    @Test fun `limites - guidage, surcouche, couverture, alignement, explication`() {
        cases().forEach { (name, r) ->
            val g = LiveGuidance(r)
            assertTrue("$name manœuvres finies", g.maneuvers.all { it.atM.isFinite() && (it.angleDeg?.isFinite() ?: true) })
            val rnd = Random(name.hashCode()); var t = 1_000L
            r.points.forEachIndexed { i, p -> if (i % maxOf(1, r.points.size / 200) == 0) {
                val u = g.feed(LiveGuidance.Fix(p.lat + rnd.nextDouble(-2e-5, 2e-5), p.lon, t.also { t += 2000 }, 5.0))
                listOfNotNull(u.alongM, u.remainingM, u.offsetM, u.toNextM).forEach { v -> assertTrue("$name valeur $v", v.isFinite()) } } }
            assertTrue(name, RouteOverlay.geoJson(r).toString().let { "NaN" !in it && "Infinity" !in it })
            val c = TileCoverage.check(r, listOf(tiles), 8); assertTrue(name, c.coveredFraction in 0.0..1.0)
            val a = TrackAlignment.align(r, r.points); assertTrue(name, a.coveredFraction in 0.0..1.0001)
            val e = DistanceExplain.explain(r, r.points); assertTrue(name, e.planned2dM.isFinite())
        }
    }
}
