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
import com.programmesport.nav.LiveGuidance.State
import kotlin.math.cos
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Préqualification famille 6, campagne A/E : contre-exemples D-NAV-01, D-NAV-02, D-PRIV-01 (rouges sur 64aaee4). */
class NavRejoinQualifTest {
    private fun route(pts: List<GeoPoint>) = RunningRoute("r", "r", pts.first(), pts, 0.0, null, null, mode = RunMode.ROAD, computedAt = 0, segments = listOf(pts), travel = TravelMode.RUN, closed = false, source = "t", shape = RouteShape.ORDERED)
    private val r = route((0..250).map { GeoPoint(44.0 + it * 20.0 / 111_195.0, 6.0) }); private val idx = RouteIndex(r)
    private var t = 1_000_000L
    private fun at(d: Double, off: Double = 0.0) = idx.pointAt(d)!!.point.let { Fix(it.lat, it.lon + off / (111_195.0 * cos(Math.toRadians(44.0))), t.also { t += 3000 }, 5.0) }

    @Test fun `D-NAV-01 - raccourci de 2 km - le guidage reprend plus loin au lieu de rester hors itineraire`() {
        val g = LiveGuidance(r); var d = 0.0; while (d < 1000) { g.feed(at(d)); d += 9 }
        (1..30).forEach { k -> g.feed(at(1000.0 + k * 66.0, 150.0)) }
        val after = (0..40).map { g.feed(at(3000.0 + it * 9)) }
        assertEquals(1, after.count { Alert.REJOINED in it.alerts })
        assertEquals(State.ON_ROUTE, after.last().state); assertEquals(3360.0, after.last().alongM!!, 30.0)
        assertTrue("le raccourci n'est pas compté comme parcouru sur l'itinéraire", after.last().movingM < 1500)
    }

    @Test fun `D-NAV-02 - demi-tour reel sur l'itineraire - position vraie, pas d'alerte hors itineraire`() {
        val g = LiveGuidance(r); var d = 0.0; while (d < 2000) { g.feed(at(d)); d += 9 }
        val back = mutableListOf<LiveGuidance.Update>(); d = 2000.0; while (d > 1400) { back += g.feed(at(d)); d -= 9 }
        assertTrue(back.none { Alert.OFF_ROUTE in it.alerts }); assertEquals(State.ON_ROUTE, back.last().state)
        assertEquals(1409.0, back.last().alongM!!, 25.0); assertEquals(5000.0 - 1409.0, back.last().remainingM!!, 30.0)
    }

    @Test fun `contre-epreuve - un saut isole ou deux positions loin ne re-accrochent pas`() {
        val g = LiveGuidance(r); var d = 0.0; while (d < 1000) { g.feed(at(d)); d += 9 }
        g.feed(at(3000.0)); g.feed(at(3009.0)); val u = g.feed(at(1009.0))
        assertTrue(u.alerts.none { it == Alert.REJOINED }); assertEquals(1009.0, u.alongM!!, 25.0)
        // Positions éparpillées le long du parcours (incohérentes entre elles) : jamais de ré-accrochage.
        val g2 = LiveGuidance(r); d = 0.0; while (d < 500) { g2.feed(at(d)); d += 9 }
        listOf(3000.0, 4500.0, 2200.0, 3900.0).forEach { assertTrue(Alert.REJOINED !in g2.feed(at(it)).alerts) }
    }

    @Test fun `D-PRIV-01 - aucune coordonnee dans toString des positions`() {
        val s = Fix(44.123456, 6.654321, 1, 5.0).toString(); assertFalse(s.contains("44.12") || s.contains("6.65"))
    }
}
