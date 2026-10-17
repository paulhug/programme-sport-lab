package com.programmesport.track

import com.programmesport.GeoPoint
import com.programmesport.RouteShape
import com.programmesport.RunMode
import com.programmesport.RunningRoute
import com.programmesport.TravelMode
import com.programmesport.map.RouteIndex
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DistanceExplainTest {
    private fun route(pts: List<GeoPoint>) = RunningRoute("r", "r", pts.first(), pts, 0.0, null, null, mode = RunMode.ROAD, computedAt = 0,
        segments = listOf(pts), travel = TravelMode.RUN, closed = false, source = "test", shape = RouteShape.ORDERED)
    // Montée réelle simulée : 3 km, 300 m de dénivelé.
    private val climb = (0..300).map { GeoPoint(44.65 + it * 9e-5, 6.78, 1500.0 + it) }

    @Test fun `planifie seul - 2D, 3D mesures, annonce comparee sans inventer d'origine`() {
        val r = DistanceExplain.explain(route(climb), null, declaredM = 3000.0)
        assertTrue(r.planned3dM!! > r.planned2dM); assertNull(r.observed2dM)
        assertTrue(r.explanationsFr.any { "origine de l'annonce inconnue" in it })
        val flat = DistanceExplain.explain(route(climb.map { it.copy(elevation = null) }), null)
        assertNull(flat.planned3dM); assertTrue(flat.explanationsFr.any { "3D non calculée" in it })
    }

    @Test fun `observe bruite - le bruit allonge, le lissage le retire, sous-echantillonnage raccourcit les virages`() {
        val idx = RouteIndex(route(climb)); val rnd = Random(3)
        val obs = generateSequence(0.0) { it + 3.0 }.takeWhile { it <= idx.lengthM }.map { d -> val p = idx.pointAt(d)!!.point
            GeoPoint(p.lat + (rnd.nextDouble() - .5) * 1e-4, p.lon + (rnd.nextDouble() - .5) * 1.4e-4) }.toList()
        val r = DistanceExplain.explain(route(climb), obs)
        assertTrue("observé ${r.observed2dM} > planifié ${r.planned2dM}", r.observed2dM!! > r.planned2dM * 1.2)
        assertTrue(r.noiseShareM!! > 0.5 * (r.observed2dM!! - r.planned2dM))
        assertTrue(r.observedDecimatedM!! < r.observed2dM!!)
        assertNull("trace sans altitude : 3D observée inconnue", r.observed3dM)
        assertEquals(0.0, r.offRouteM!!, 1e-9)
    }

    @Test fun `contre-epreuve - trace identique au plan, aucun ecart invente`() {
        val r = DistanceExplain.explain(route(climb), climb)
        assertEquals(r.planned2dM, r.observed2dM!!, 1e-6); assertEquals(r.planned3dM!!, r.observed3dM!!, 1e-6)
        assertEquals(0.0, r.offRouteM!!, 1e-9); assertEquals(0.0, r.skippedPlannedM!!, 1e-9)
    }

    @Test fun `detour mesure en metres hors itineraire`() {
        val base = climb.map { it.copy(elevation = null) }; val k = 150
        val obs = base.take(k) + (1..20).map { GeoPoint(base[k].lat, base[k].lon + it * 2e-4) } + (20 downTo 1).map { GeoPoint(base[k].lat + 9e-5, base[k].lon + it * 2e-4) } + base.drop(k + 1)
        val r = DistanceExplain.explain(route(base), obs)
        assertTrue("hors itinéraire ${r.offRouteM}", r.offRouteM!! in 500.0..800.0)
    }
}
