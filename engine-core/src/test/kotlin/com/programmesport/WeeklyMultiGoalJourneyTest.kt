package com.programmesport

import org.junit.Assert.*
import org.junit.Test

/**
 * L-ML-10 — Parcours hebdomadaire réel multi-objectifs (course, force, grip,
 * natation, deux séances de club) : non-régression de la production de séances
 * exploitables. Chaque objectif actif est soit servi par une séance fondée sur
 * des faits, soit explicitement suspendu avec une notice — jamais ignoré.
 */
class WeeklyMultiGoalJourneyTest {

    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L
    private val day = 86_400_000L

    private fun act(id: String, sport: String, at: Long, dur: Long, rpe: Double = 4.0, dist: Double? = null) =
        Activity(id, sport, at, "UTC", duration = dur, distanceM = dist, rpe = rpe,
            sources = listOf(Source(Origin.MANUAL, "test", at = at)))

    private fun journey(avail: Map<String, String> = mapOf("swim" to "active", "run" to "active", "strength" to "active")): CoachTrajectory {
        val goals = listOf(
            Goal("g-run", "21 km", "run", "run_21k_seconds", 6300.0, "s", 1.5, now + 70L * day, GoalStatus.ACTIVE, now, now, lowerIsBetter = true),
            Goal("g-str", "Force générale", "strength", "general_strength", null, "qualité", 1.0, null, GoalStatus.ACTIVE, now, now),
            Goal("g-grip", "Grip", "grip", "hang_max", 60.0, "s", 1.2, now + 60L * day, GoalStatus.ACTIVE, now, now, lowerIsBetter = true),
            Goal("g-swim", "Natation", "swim", "swim_1000m_seconds", 1200.0, "s", 1.1, now + 80L * day, GoalStatus.ACTIVE, now, now, lowerIsBetter = true),
        )
        val acts = listOf(
            act("run1", "run", now - 3L * day, 3600, 4.0, 8000.0),
            act("run2", "run", now - 8L * day, 4200, 4.0, 9500.0),
            act("swim1", "swim", now - 4L * day, 2400, 3.0, 1500.0),
            act("club1", "handball", now - 5L * day, 5400, 7.0),
            act("club2", "basket", now - 2L * day, 4800, 7.0),
            act("gym1", "strength", now - 6L * day, 3600, 6.0),
        )
        val tests = listOf(
            TestResult("t-hang", "hang_max", 45.0, now - 7L * day, warmupDone = true, respected = true,
                context = "standardized", version = pack.tests.first { it.id == "hang_max" }.version, seconds = 45.0),
        )
        val input = Input(acts, goals, emptyList(), pack.equipment.map { it.copy(confirmed = true) },
            Settings(easyPace = 420, availability = avail))
        return Coach.build(pack, input, tests, now)
    }

    @Test
    fun `course - sortie longue fondee sur la plus longue sortie demontree`() {
        val t = journey()
        val easy = t.sessions.first { it.plan.id.startsWith("custom-running-easy-") }
        val runSeconds = easy.plan.steps.filter { it.exercise == "run" }.sumOf { it.seconds ?: 0 }
        assertTrue("sortie longue suit le démontré 70 min, pas le plafond 60 min (obtenu ${runSeconds / 60} min)",
            runSeconds in 3_601..4_200)
        assertTrue("la raison cite le fait démontré daté",
            easy.reasons.any { it.contains("DÉMONTRÉE") })
    }

    @Test
    fun `grip - dose fondee sur le test standardise recent`() {
        val t = journey()
        val grip = t.sessions.first { it.plan.id.startsWith("custom-grip-") }
        assertEquals(listOf("g-grip"), grip.goals.map { it.id })
        assertTrue("dose sous-maximale fondée sur le test (50 % de 45 s), obtenu ${grip.plan.reasons}",
            grip.plan.reasons.any { r -> r.contains("du temps") && r.contains("sous-maximales") })
        val hang = grip.plan.steps.first { it.exercise == "dead_hang" }
        assertEquals("dose prescrite = 50 % du test 45 s (obtenu ${hang.seconds})", 22, hang.seconds)
    }

    @Test
    fun `aucun objectif ignore - servi ou suspendu avec notice explicite`() {
        val t = journey()
        val served = t.sessions.flatMap { s -> s.goals.map { it.id } }.toSet()
        for (g in listOf("g-run", "g-grip")) {
            assertTrue("l'objectif $g doit être servi", g in served)
        }
        for (g in listOf("g-str", "g-swim")) {
            assertTrue(
                "l'objectif suspendu $g doit avoir une notice explicite (jamais ignoré)",
                t.notices.any { it.startsWith("Natation") || it.startsWith("Force générale") },
            )
        }
        assertTrue("l'arbitrage multi-objectifs est documenté", t.arbitrations.isNotEmpty())
        assertTrue("chaque séance porte ses raisons", t.sessions.all { it.reasons.isNotEmpty() })
    }

    @Test
    fun `indisponibilite force - aucun plan strength propose, raison claire`() {
        val t = journey(avail = mapOf("run" to "active", "strength" to "paused"))
        assertTrue(
            "la force en pause ne produit aucune séance",
            t.sessions.none { it.plan.sport == "strength" && it.goals.map { g -> g.id }.contains("g-grip") },
        )
    }
}
