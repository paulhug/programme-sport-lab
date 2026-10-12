package com.programmesport.privacy

import com.programmesport.GeoPoint
import com.programmesport.OutdoorLocationFix
import com.programmesport.OutdoorProgress
import com.programmesport.nav.LiveGuidance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Contre-épreuves d'admission. JVM seulement : pas un GPS, pas un émulateur. */
class LocationIntakeTest {
    private val now = 100_000_000_000L
    private val point = GeoPoint(44.1, 6.2)
    private fun fix(at: Long = now, accuracy: Double? = 8.0) = OutdoorLocationFix(point, accuracy, at)

    @Test fun permissionRevokedDropsThePreviousFix() {
        val previous = fix(at = now - 1_000_000_000L)
        assertNull(LocationIntake.retained(previous, fix(), LocationPolicy.Permission.DENIED, now))
        assertEquals(
            LocationIntake.Verdict.PERMISSION_REVOKED,
            LocationIntake.verdict(LocationPolicy.Session.GUIDANCE, LocationPolicy.Permission.DENIED, previous, now),
        )
    }

    @Test fun noSessionAndNoFixDoNotInventAPosition() {
        assertEquals(
            LocationIntake.Verdict.NO_SESSION,
            LocationIntake.verdict(LocationPolicy.Session.NONE, LocationPolicy.Permission.PRECISE, fix(), now),
        )
        assertEquals(
            LocationIntake.Verdict.ABSENT,
            LocationIntake.verdict(LocationPolicy.Session.GUIDANCE, LocationPolicy.Permission.PRECISE, null, now),
        )
        assertNull(LocationIntake.retained(null, null, LocationPolicy.Permission.PRECISE, now))
    }

    @Test fun staleOrUncertainFixIsNotAccepted() {
        val stale = fix(at = now - OutdoorProgress.MAX_FIX_AGE_MILLIS * 1_000_000L - 1)
        assertEquals(
            LocationIntake.Verdict.STALE,
            LocationIntake.verdict(LocationPolicy.Session.RECORDING, LocationPolicy.Permission.PRECISE, stale, now),
        )
        assertNull(LocationIntake.retained(stale, null, LocationPolicy.Permission.PRECISE, now))
        for (accuracy in listOf(null, 80.0)) {
            assertEquals(
                LocationIntake.Verdict.UNCERTAIN,
                LocationIntake.verdict(LocationPolicy.Session.GUIDANCE, LocationPolicy.Permission.PRECISE, fix(accuracy = accuracy), now),
            )
        }
        assertEquals(
            LocationIntake.Verdict.UNCERTAIN,
            LocationIntake.verdict(LocationPolicy.Session.GUIDANCE, LocationPolicy.Permission.APPROXIMATE, fix(accuracy = 5.0), now),
        )
    }

    @Test fun aFreshPreciseFixIsAcceptedAndALateOneDoesNotRewind() {
        val fresh = fix()
        assertEquals(
            LocationIntake.Verdict.ACCEPTED,
            LocationIntake.verdict(LocationPolicy.Session.GUIDANCE, LocationPolicy.Permission.PRECISE, fresh, now),
        )
        val older = fix(at = now - 2_000_000_000L)
        assertEquals(fresh, LocationIntake.retained(fresh, older, LocationPolicy.Permission.PRECISE, now))
    }

    @Test fun resumeRestoresDistanceWithoutInventingAFix() {
        val pts = (0..40).map { GeoPoint(44.0 + it * 20.0 / 111_195.0, 6.0) }
        val route = com.programmesport.RunningRoute(
            "r", "r", pts.first(), pts, 0.0, null, null,
            mode = com.programmesport.RunMode.ROAD, computedAt = 0, segments = listOf(pts),
            travel = com.programmesport.TravelMode.RUN, closed = false, source = "test",
            shape = com.programmesport.RouteShape.ORDERED,
        )
        val g = LiveGuidance(route)
        pts.take(8).forEachIndexed { i, p -> g.feed(LiveGuidance.Fix(p.lat, p.lon, 1_000L + i * 5_000, 6.0)) }
        val snap = g.snapshot()
        val along = snap.alongM
        assertTrue(along != null && along > 0.0)
        assertFalse(snap.toString().contains("44.0"))
        val restored = LiveGuidance.restore(route, snap)!!
        assertEquals(LiveGuidance.State.PAUSED, restored.snapshot().state)
        assertEquals(snap.movingM, restored.snapshot().movingM, 0.001)
        assertEquals(
            LocationIntake.Verdict.ABSENT,
            LocationIntake.verdict(LocationPolicy.Session.GUIDANCE, LocationPolicy.Permission.PRECISE, null, now),
        )
        val decision = LocationPolicy.decide(LocationPolicy.Session.GUIDANCE, false, LocationPolicy.Permission.PRECISE)
        assertTrue(decision.requestUpdates)
        assertTrue("hors écran, le service de premier plan est exigé", decision.foregroundServiceLocation)
    }
}
