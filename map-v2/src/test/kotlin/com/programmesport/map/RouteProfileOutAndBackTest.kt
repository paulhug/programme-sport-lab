package com.programmesport.map

import com.programmesport.GeoPoint
import com.programmesport.RouteMath
import com.programmesport.RunMode
import com.programmesport.RunningRoute
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Contre-épreuve (cycle C) : profil échantillonné d'un ALLER-RETOUR (cas réel Guillestre ↔ Mont-Dauphin). */
class RouteProfileOutAndBackTest {
    @Test fun `aller-retour - echantillons du retour places sur le retour`() {
        val out = List(400) { i -> GeoPoint(44.0 + i * 0.0001, 6.0, null) }
        val pts = out + out.reversed().drop(1)
        val z = { p: GeoPoint -> 1000 + (p.lat - 44.0) * 10_000 }   // +400 m à l'aller, -400 m au retour
        val profile = RouteMath.sampled(pts).map { it.copy(elevation = z(it)) }
        val r = RunningRoute("o", "o", pts[0], pts, 0.0, null, null, mode = RunMode.EASY, computedAt = 0, elevationProfile = profile)
        val p = RouteProfile(RouteIndex(r))
        val s = p.legs.single().samples
        assertEquals(profile.size, s.size)
        assertTrue("distances croissantes", s.zipWithNext().all { (a, b) -> b.distanceM >= a.distanceM })
        assertTrue("échantillons jusqu'au bout", s.last().distanceM > 0.99 * RouteIndex(r).lengthM)
        assertEquals(p.stats.ascentM!!, p.stats.descentM!!, 5.0)
        assertEquals(400.0, p.stats.ascentM!!, 15.0)
        assertTrue(GradeSections.analyse(p).coverage > 0.95)
    }
}
