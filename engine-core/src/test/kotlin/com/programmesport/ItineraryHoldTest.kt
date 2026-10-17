package com.programmesport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** La demande change sans créer de géométrie. Un calcul ancien ne remplace pas le parcours courant. */
class ItineraryHoldTest {
    private val origin = GeoPoint(44.6567, 6.6500)
    private val a = RouteWaypoint("a", "Ceillac", GeoPoint(44.6669, 6.7790))
    private val b = RouteWaypoint("b", "Lac", GeoPoint(44.6420, 6.8080))
    private val c = RouteWaypoint("c", "Saint-Véran", GeoPoint(44.7010, 6.8680))
    private val stops = listOf(a, b, c)

    private fun received(
        w: List<RouteWaypoint> = stops,
        shape: RouteShape = RouteShape.ORDERED,
        travel: TravelMode = TravelMode.WALK,
        imported: Boolean = false,
    ) = RunningRoute(
        "r", "reçu", origin, listOf(origin, w.first().point, w.last().point), 1.0, null, null,
        mode = RunMode.TRAIL, computedAt = 0, waypoints = w, shape = shape, travel = travel, imported = imported,
    )

    @Test
    fun `modifier, annuler un calcul, ou défaire une édition ne publie pas l ancien resultat`() {
        val hold = ItineraryHold(origin, stops, RouteShape.ORDERED, TravelMode.WALK)
        assertEquals(ItineraryHold.Status.NEEDS_RECALC, hold.status())
        assertNull(hold.current())
        val launched = hold.revision
        assertNotNull(hold.offer(received(), launched))
        assertEquals(ItineraryHold.Status.CURRENT, hold.status())
        assertEquals(3, hold.current()!!.points.size)

        val duringEdit = hold.revision
        val removed = hold.remove("b")
        assertTrue(hold.revision > duringEdit)
        assertNull(hold.offer(received(), duringEdit))
        assertNull(hold.current())
        assertEquals(3, hold.archivedPoints!!.size)
        assertEquals(ItineraryHold.Status.NEEDS_RECALC, hold.status())
        assertNotNull(hold.offer(received(removed.after), hold.revision))
        assertEquals(listOf("a", "c"), hold.current()!!.waypoints.map { it.id })

        val duringUndo = hold.revision
        hold.undo(removed)
        assertNull(hold.offer(received(removed.after), duringUndo))
        assertNull(hold.current())
        assertEquals(ItineraryHold.Status.NEEDS_RECALC, hold.status())
    }

    @Test
    fun `annuler le calcul garde le parcours courant et refuse le resultat en vol`() {
        val hold = ItineraryHold(origin, stops, RouteShape.ORDERED, TravelMode.WALK)
        assertNotNull(hold.offer(received(), hold.revision))
        val inflight = hold.revision
        hold.cancel()
        assertNull(hold.offer(received(), inflight))
        assertNotNull(RouteFreshness.publishable(received(), hold.request()))
        assertEquals(ItineraryHold.Status.CURRENT, hold.status())
        assertNotNull(hold.offer(received(), hold.revision))
    }

    @Test
    fun `forme, mode, import, source absente et demande impossible`() {
        val hold = ItineraryHold(origin, stops, RouteShape.ORDERED, TravelMode.WALK)
        assertNotNull(hold.offer(received(), 0))
        hold.setShape(RouteShape.CIRCUIT)
        assertEquals(ItineraryHold.Status.NEEDS_RECALC, hold.status())
        assertNull(hold.current())
        hold.setShape(RouteShape.ORDERED)
        assertEquals(ItineraryHold.Status.CURRENT, hold.status())
        hold.setTravel(TravelMode.RUN)
        assertEquals(ItineraryHold.Status.NEEDS_RECALC, hold.status())
        hold.setTravel(TravelMode.WALK)
        assertEquals(ItineraryHold.Status.CURRENT, hold.status())

        val renamed = hold.revision
        hold.replace("b", "Lac Miroir", b.point)
        assertEquals(ItineraryHold.Status.CURRENT, hold.status())
        assertNull(hold.offer(received(), renamed))

        val originRev = hold.revision
        hold.setOrigin(GeoPoint(origin.lat + 1e-6, origin.lon))
        assertEquals(originRev, hold.revision)

        val duplicated = hold.insert(1, RouteWaypoint("dup", "double", a.point))
        assertEquals(ItineraryHold.Status.RECALC_IMPOSSIBLE, hold.status())
        assertNull(hold.current())
        assertTrue(hold.archivedPoints!!.isNotEmpty())
        hold.undo(duplicated)
        assertEquals(ItineraryHold.Status.CURRENT, hold.status())

        hold.setSourceAvailable(false)
        hold.remove("c")
        assertEquals(ItineraryHold.Status.SOURCE_INSUFFICIENT, hold.status())
        assertNull(hold.current())
        assertTrue(!hold.recalculable())

        val imported = ItineraryHold(origin, stops, RouteShape.ORDERED, TravelMode.WALK, route = received(imported = true))
        assertEquals(ItineraryHold.Status.CURRENT, imported.status())
        assertTrue(!imported.recalculable())
        val kept = imported.archivedPoints!!.toList()
        imported.remove("a")
        assertEquals(ItineraryHold.Status.IMPORTED_NOT_RECALCULABLE, imported.status())
        assertNull(imported.current())
        assertEquals(kept, imported.archivedPoints)
        assertNull(imported.offer(received(listOf(b, c)), imported.revision))
        assertEquals(kept, imported.archivedPoints)
    }

    @Test
    fun `etapes, boucle, aller-retour et parcours ordonne restent des demandes`() {
        val hold = ItineraryHold(origin, listOf(c), RouteShape.POINT_TO_POINT, TravelMode.WALK)
        assertEquals(ItineraryHold.Status.NEEDS_RECALC, hold.status())
        hold.insert(1, b)
        assertEquals(ItineraryHold.Status.RECALC_IMPOSSIBLE, hold.status())
        hold.setShape(RouteShape.ORDERED)
        assertEquals(ItineraryHold.Status.NEEDS_RECALC, hold.status())
        hold.setShape(RouteShape.OUT_AND_BACK)
        assertEquals(ItineraryHold.Status.NEEDS_RECALC, hold.status())
        hold.setShape(RouteShape.CIRCUIT)
        assertEquals(ItineraryHold.Status.NEEDS_RECALC, hold.status())
        hold.setShape(RouteShape.GENERATED_LOOP)
        assertEquals(ItineraryHold.Status.RECALC_IMPOSSIBLE, hold.status())
        assertNull(hold.current())
        assertNull(hold.archivedPoints)
    }
}
