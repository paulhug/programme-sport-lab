package com.programmesport

import org.junit.Assert.*
import org.junit.Test

/**
 * Contre-tests famille 5 P2 : calibrage longue distance Ironman.
 * Distances et volumes uniquement dérivés de faits ; palier unique explicite ;
 * sans exposition = découverte, jamais une ambition.
 */
class LongDistanceCalibrationTest {

    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L
    private val day = 86_400_000L

    private fun act(id: String, sport: String, daysAgo: Long, seconds: Long, distanceM: Double? = null): Activity =
        Activity(id, sport, now - daysAgo * day, "UTC", duration = seconds, distanceM = distanceM, rpe = 4.0, sources = emptyList())

    @Test
    fun `calibrage - faits reels par discipline, palier unique 10 pourcents, distances plafonnees aux faits`() {
        val acts = listOf(
            act("b1", "bike", 50, 2 * 3600, 60000.0),
            act("b2", "bike", 40, 2 * 3600, 55000.0),
            act("b3", "bike", 20, 2 * 3600, 58000.0),
            act("b4", "bike", 6, 2 * 3600, 60000.0),
            act("r1", "run", 45, 40 * 60, 8000.0),
            act("r2", "run", 30, 42 * 60, 8100.0),
            act("r3", "run", 10, 44 * 60, 8200.0),
        )
        val input = Input(acts, emptyList(), emptyList(), emptyList(), Settings())
        val cal = LongDistanceCalibration.calibrate(pack, input, now)
        val bike = cal.calibrations.first { it.discipline == "bike" }
        val run = cal.calibrations.first { it.discipline == "run" }
        val swim = cal.calibrations.first { it.discipline == "swim" }
        assertEquals(110, bike.weeklyVolumePercent)
        assertEquals(110, run.weeklyVolumePercent)
        assertTrue("natation sans exposition = découverte", swim.weeklyVolumePercent == 100 && swim.recentExposureSeconds == null)
        assertTrue("distance vélo proposée mais plafonnée par le fait", bike.proposedDistanceM!! <= 60000.0 * 1.10)
        assertTrue("distance course proposée mais plafonnée par le fait", run.proposedDistanceM!! <= 8200.0 * 1.10)
        assertTrue(bike.reason.contains("un seul palier"))
        assertTrue(bike.reason.contains("Aucune prédiction physiologique"))
        assertTrue(cal.notes.any { it.contains("jamais activée implicitement") })
    }

    @Test
    fun `calibrage - aucune exposition = decouverte, aucune distance inventee`() {
        val input = Input(emptyList(), emptyList(), emptyList(), emptyList(), Settings())
        val cal = LongDistanceCalibration.calibrate(pack, input, now)
        cal.calibrations.forEach {
            assertEquals("sans fait, aucun palier", 100, it.weeklyVolumePercent)
            assertNull(it.recentExposureSeconds)
            assertNull(it.proposedDistanceM)
            assertTrue(it.reason.contains("aucune distance ni allure inventée"))
        }
    }

    @Test
    fun `calibrage - distances non derivees avec moins de 3 expositions mesurees`() {
        val acts = listOf(
            act("b1", "bike", 20, 3600, 30000.0),
            act("b2", "bike", 10, 3600, null),
            act("r1", "run", 15, 30 * 60, 6000.0),
            act("r2", "run", 5, 30 * 60, null),
        )
        val input = Input(acts, emptyList(), emptyList(), emptyList(), Settings())
        val cal = LongDistanceCalibration.calibrate(pack, input, now)
        cal.calibrations.forEach {
            assertNull("moins de 3 distances mesurées = pas de distance proposée", it.proposedDistanceM)
        }
    }

    @Test
    fun `calibrage - activities annulees ou futures ne comptent pas`() {
        val acts = listOf(
            act("ok", "bike", 10, 3600, 30000.0),
            act("cancelled", "bike", 8, 3600, 30000.0).copy(state = ActivityState.CANCELLED),
            act("planned", "bike", -5, 3600, 30000.0).copy(state = ActivityState.PLANNED),
        )
        val input = Input(acts, emptyList(), emptyList(), emptyList(), Settings())
        val cal = LongDistanceCalibration.calibrate(pack, input, now)
        val bike = cal.calibrations.first { it.discipline == "bike" }
        assertEquals("seule l'exposition réelle compte", 1, bike.exposures)
        assertNull(bike.proposedDistanceM)
    }

    @Test
    fun `calibrage - determinisme`() {
        val acts = listOf(
            act("b1", "bike", 20, 3600, 30000.0),
            act("b2", "bike", 12, 3600, 32000.0),
            act("b3", "bike", 4, 3600, 31000.0),
        )
        val input = Input(acts, emptyList(), emptyList(), emptyList(), Settings())
        val a = LongDistanceCalibration.calibrate(pack, input, now)
        val b = LongDistanceCalibration.calibrate(pack, input, now)
        assertEquals(a.calibrations.map { it.reason }, b.calibrations.map { it.reason })
        assertEquals(a.calibrations.map { it.proposedDistanceM }, b.calibrations.map { it.proposedDistanceM })
    }
    @Test
    fun `raccord coach - un objectif hybride actif expose le calibrage longue distance en notices nommees`() {
        val acts = listOf(
            act("b1", "bike", 20, 3600, 30000.0),
            act("b2", "bike", 12, 3600, 32000.0),
            act("b3", "bike", 4, 3600, 31000.0),
        )
        val goal = Goal(
            "g-long", "Ironman", "hybrid", "general_hybrid", null, "qualité", 1.0, null,
            GoalStatus.ACTIVE, now, now,
        )
        val input = Input(acts, listOf(goal), emptyList(), pack.equipment.map { it.copy(confirmed = true) }, Settings())
        val t = Coach.build(pack, input, emptyList(), now)
        assertTrue(
            "la trajectoire porte le calibrage vélo de l'objectif longue distance",
            t.notices.any { it.startsWith("Ironman · bike : ") && it.contains("un seul palier") },
        )
        assertTrue(
            "l'eau libre n'est jamais activée implicitement",
            t.notices.any { it.startsWith("Ironman :") && it.contains("jamais activée implicitement") },
        )
    }
}
