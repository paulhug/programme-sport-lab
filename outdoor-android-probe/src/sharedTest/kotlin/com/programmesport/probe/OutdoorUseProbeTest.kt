package com.programmesport.probe

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.programmesport.BicycleRoutes
import com.programmesport.GeoPoint
import com.programmesport.OutingFigures
import com.programmesport.RouteRequest
import com.programmesport.RunMode
import com.programmesport.TravelMode
import com.programmesport.offline.OfflinePreparation
import com.programmesport.outing.GpxIntake
import com.programmesport.outing.OutdoorKind
import com.programmesport.outing.OutdoorUse
import com.programmesport.outing.RecorderPhase
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Même surface que la JVM, compilée dans le module Android de test.
 * Ce n'est pas un GPS de téléphone ni une carte MapLibre.
 */
@RunWith(AndroidJUnit4::class)
class OutdoorUseProbeTest {
    @Test
    fun surface_lue_sous_robolectric_sans_gps() {
        Env.log("environnement : ${Env.label}")
        val plan = OutdoorUse.plan(Env.run52())
        assertEquals(7956.0, plan.distance.value!!, 0.0)
        assertEquals(OutingFigures.Kind.NOT_CALCULABLE, plan.duration.kind)
        assertTrue(plan.ascent.value != null && plan.ascent.value!! > 0.0)
        val bike = BicycleRoutes.parse(
            Env.asset("brouter-public-long-loop.json"),
            RouteRequest(GeoPoint(48.8674, 2.3637), mode = RunMode.ROAD, distanceM = 200000.0, travel = TravelMode.BIKE, speedKmh = 20.0),
            0,
        )
        val bikePlan = Env.measure("OutdoorUse.plan vélo fixture") { OutdoorUse.plan(bike) }
        assertTrue(bikePlan.distance.value!! > 200_000.0)
        assertEquals(OutingFigures.Kind.UNCERTAIN, bikePlan.duration.kind)
        val start = Instant.parse("2026-10-17T09:00:00Z")
        val session = OutdoorUse.Session("probe", OutdoorKind.HIKE, 15_000.0)
        assertEquals(RecorderPhase.IDLE, session.phase)
        session.start(start)
        session.accept(45.0, 6.0, start, 5.0, null)
        session.accept(45.0004, 6.0, start.plusSeconds(20), 5.0, null)
        val done = session.stop(start.plusSeconds(20))
        assertTrue(done.recordedM in 30.0..80.0)
        assertEquals(15_000.0, done.plannedM!!, 0.0)
        assertTrue(done.recordedM != done.plannedM)
        assertNull(done.ascentM)
        assertTrue(OutdoorUse.intake("<gpx></gpx>") is GpxIntake.Rejected)
        val offline = OutdoorUse.offline(Env.run52())
        assertFalse(offline.announceMapReady)
        assertEquals(OfflinePreparation.MapTiles.NOT_INSTALLED, offline.map)
        assertFalse(offline.gps.permissionVerified)
        assertEquals(5, OutdoorUse.modes().size)
        Env.log("pas un téléphone : ${Env.label}")
    }
}
