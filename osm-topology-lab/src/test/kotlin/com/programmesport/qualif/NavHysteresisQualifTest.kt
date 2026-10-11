package com.programmesport.qualif

import com.programmesport.GeoPoint
import com.programmesport.RouteShape
import com.programmesport.RunMode
import com.programmesport.RunningRoute
import com.programmesport.TravelMode
import com.programmesport.map.RouteIndex
import com.programmesport.nav.LiveGuidance
import com.programmesport.nav.LiveGuidance.Alert
import com.programmesport.nav.LiveGuidance.Fix
import kotlin.math.cos
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tests ajoutés après mutants survivants (seuils d'hystérésis, durée minimale, conseil de retour) : chaque test tue un mutant documenté. */
class NavHysteresisQualifTest {
    private fun route(pts: List<GeoPoint>) = RunningRoute("r", "r", pts.first(), pts, 0.0, null, null, mode = RunMode.ROAD, computedAt = 0, segments = listOf(pts), travel = TravelMode.RUN, closed = false, source = "t", shape = RouteShape.ORDERED)
    private val r = route((0..250).map { GeoPoint(44.0 + it * 20.0 / 111_195.0, 6.0) }); private val idx = RouteIndex(r)
    private var t = 1_000_000L
    private fun at(d: Double, off: Double = 0.0, dt: Long = 3000) = idx.pointAt(d)!!.point.let { Fix(it.lat, it.lon + off / (111_195.0 * cos(Math.toRadians(44.0))), t.also { t += dt }, 8.0) }
    private fun start(g: LiveGuidance) { var d = 0.0; while (d < 900) { g.feed(at(d)); d += 9 } }

    @Test fun `deux positions eloignees en 3 s - pas d'alerte (duree minimale)`() {
        val g = LiveGuidance(r); start(g); val u = listOf(g.feed(at(909.0, 120.0)), g.feed(at(918.0, 120.0)), g.feed(at(927.0)))
        assertTrue(u.none { Alert.OFF_ROUTE in it.alerts })
    }
    @Test fun `nombre minimal de positions configurable respecte`() {
        val g = LiveGuidance(r, LiveGuidance.Options(offEnterFixes = 4)); start(g)
        val u = (1..3).map { g.feed(at(900.0 + it * 9, 120.0, dt = 10_000)) }; assertTrue(u.none { Alert.OFF_ROUTE in it.alerts })
        assertTrue(Alert.OFF_ROUTE in g.feed(at(940.0, 120.0, dt = 10_000)).alerts)
    }
    @Test fun `entre seuil de sortie et seuil d'entree - reste hors itineraire (pas de retour premature)`() {
        val g = LiveGuidance(r); start(g); (1..10).forEach { g.feed(at(900.0 + it * 9, 100.0)) }
        val hover = (1..20).map { g.feed(at(990.0 + it * 9, if (it % 2 == 0) 35.0 else 44.0)) }
        assertTrue(hover.none { Alert.BACK_ON_ROUTE in it.alerts }); assertEquals(LiveGuidance.State.OFF_ROUTE, hover.last().state)
        assertTrue(Alert.BACK_ON_ROUTE in (1..3).map { g.feed(at(1200.0 + it * 9)) }.flatMap { it.alerts })
    }
    @Test fun `retour au depart sur une boucle peu avancee - revenir, pas continuer`() {
        val loop = route((0..120).map { k -> val a = 2 * Math.PI * k / 120; GeoPoint(44.65 + 500 * sin(a) / 111_195.0, 6.78 + 500 * cos(a) / (111_195.0 * cos(Math.toRadians(44.65)))) })
        val li = RouteIndex(loop); val g = LiveGuidance(loop); var tt = 1_000_000L; var d = 0.0; var u: LiveGuidance.Update? = null
        while (d < li.lengthM * 0.2) { val p = li.pointAt(d)!!.point; u = g.feed(Fix(p.lat, p.lon, tt.also { tt += 3000 }, 5.0)); d += 9 }
        val rts = u!!.returnToStart!!; assertTrue(rts.backAlongRouteM < rts.forwardLoopM!!); assertTrue("Revenir" in rts.recommendFr)
    }
}
