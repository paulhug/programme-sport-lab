package com.programmesport.probe

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.programmesport.nav.LiveGuidance
import com.programmesport.outdoor.OutdoorFacade
import com.programmesport.outdoor.OutdoorFacade.Outcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Façade v4 sur runtime Android (Robolectric) : guidage run52 de bout en bout, interruption puis reprise. Aucun GPS réel. */
@RunWith(AndroidJUnit4::class)
class GuidanceProbeTest {
    @Test fun guidage_run52_interruption_reprise() {
        val trek = Env.run52(); val pts = trek.points
        val g = Env.measure("startGuidance run52") { (OutdoorFacade.startGuidance(trek) as Outcome.Ok).value }
        val fixes = pts.mapIndexed { i, p -> LiveGuidance.Fix(p.lat, p.lon, 1_000_000L + i * 4000L, 6.0) }
        val half = fixes.size / 2
        Env.measure("feed ${half} positions") { fixes.take(half).forEach { g.feed(it) } }
        val snap = g.snapshot()
        val g2 = (OutdoorFacade.startGuidance(trek, resumeFrom = snap) as Outcome.Ok).value
        val last = fixes.drop(half).map(g2::feed).last()
        assertEquals(LiveGuidance.State.FINISHED, last.state)
        assertTrue(OutdoorFacade.startGuidance(trek.copy(points = pts.drop(1), segments = listOf(pts.drop(1))), resumeFrom = snap) is Outcome.Refused)
    }
}
