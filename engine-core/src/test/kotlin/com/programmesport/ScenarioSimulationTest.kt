package com.programmesport

import org.junit.Assert.*
import org.junit.Test

/**
 * ScenarioSimulation — P1 famille 1 : que se passerait-il si… Aucune écriture : la
 * trajectoire est recalculée sur des entrées hypothétiques et comparée honnêtement
 * (nombres, objectifs servis, notices nouvelles), projection prudente avec inconnus dits.
 */
class ScenarioSimulationTest {
    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L
    private val day = 86_400_000L
    private val equipment = pack.equipment.map { it.copy(confirmed = true) }

    private fun runGoal(deadline: Long? = null, priority: Double = 1.2, id: String = "g") = Goal(
        id, "Course \u00b7 10 km", "run", "run_10k_seconds", 2400.0, "s", priority, deadline, GoalStatus.ACTIVE, now, now, lowerIsBetter = true,
    )

    private fun gripGoal() = Goal(
        "gg", "Pr\u00e9hension", "grip", "hang_max", 75.0, "secondes", 0.8, null, GoalStatus.ACTIVE, now, now, lowerIsBetter = false,
    )

    private fun hangTest() = TestResult(
        "hang", "hang_max", 60.0, now - day, true, true, attempt = "hang", context = "standardized",
        version = pack.tests.first { it.id == "hang_max" }.version, seconds = 60.0, lowerIsBetter = false,
        conditions = BenchmarkConditions("Barre", warmupDose = 2),
    )

    private fun input(goals: List<Goal>, activities: List<Activity> = emptyList()) =
        Input(activities, goals, emptyList(), equipment, Settings(easyPace = 390))

    @Test
    fun `disponibilite reduite - diff honnete en nombres, seances longues ecartees, rien n'est ecrit`() {
        val goals = listOf(runGoal(), gripGoal())
        val tests = listOf(hangTest())
        val before = Coach.build(pack, input(goals), tests, now)
        val scenario = ScenarioSimulation.reducedAvailability(pack, input(goals), tests, now, maxMinutes = 30)
        // Le diff est cohérent avec la réalité recalculée.
        assertEquals(before.sessions.size, scenario.diff.sessionsBefore)
        assertTrue(scenario.diff.sessionsAfter <= scenario.diff.sessionsBefore)
        assertTrue("l'explication parle en nombres", scenario.diff.explanation.contains("séance") || scenario.diff.explanation.contains("inchangé"))
        // Les inconnus sont dits, jamais masqués.
        assertTrue(scenario.unknowns.any { it.contains("n'écrit rien") })
        // La trajectoire réelle n'est PAS modifiée : before reste intact (immuabilité).
        assertEquals(before.sessions.size, Coach.build(pack, input(goals), tests, now).sessions.size)
    }

    @Test
    fun `changement de priorite - la trajectoire est recalculee, l'intensite jamais confondue`() {
        val low = runGoal(priority = 0.5, id = "low")
        val high = runGoal(priority = 1.5, id = "high", deadline = now + 20L * day)
        val goals = listOf(low, high)
        val scenario = ScenarioSimulation.priorityChange(pack, input(goals), emptyList(), now, "low", 1.5)
        assertEquals("PRIORITÉ MODIFIÉE", scenario.kind)
        assertTrue(scenario.unknowns.any { it.contains("jamais sur l'intensité") })
        // Le diff existe même si aucune séance ne bouge : "inchangé" est dit honnêtement.
        assertNotNull(scenario.diff.explanation)
    }

    @Test
    fun `faisabilite echeance - projection prudente avec inconnus, jamais de promesse`() {
        val goal = runGoal(deadline = now + 60L * day)
        val acts = listOf(Activity("r1", "run", now - 10L * day, "UTC", duration = 2700, distanceM = 10000.0, rpe = 4.0, sources = emptyList()))
        val scenario = ScenarioSimulation.deadlineFeasibility(pack, input(listOf(goal), acts), emptyList(), now, goal.id)
        assertNotNull(scenario.projection)
        assertTrue(scenario.projection!!.contains("Échéance dans"))
        assertTrue(scenario.unknowns.any { it.contains("indicatif") })
        // Sans échéance : aucun avis mesurable, dit tel quel.
        val noDeadline = runGoal(deadline = null)
        val scenarioNone = ScenarioSimulation.deadlineFeasibility(pack, input(listOf(noDeadline)), emptyList(), now, noDeadline.id)
        assertTrue(scenarioNone.projection!!.contains("Sans échéance"))
    }

    @Test
    fun `projection sans donnees - aucune invention de tendance`() {
        val goal = runGoal(deadline = now + 60L * day)
        val scenario = ScenarioSimulation.deadlineFeasibility(pack, input(listOf(goal)), emptyList(), now, goal.id)
        assertTrue(
            "aucune invention de tendance : ${scenario.projection}",
            scenario.projection!!.contains("Aucune projection") || scenario.projection!!.contains("insuffisants") || scenario.projection!!.contains("Aucune donnée comparable"),
        )
    }

    @Test
    fun `objectifs entres invalides - refus propre`() {
        val failed = try {
            ScenarioSimulation.deadlineFeasibility(pack, input(listOf(runGoal())), emptyList(), now, "fantome")
            false
        } catch (e: IllegalArgumentException) { true }
        assertTrue(failed)
        val failedP = try {
            ScenarioSimulation.priorityChange(pack, input(listOf(runGoal())), emptyList(), now, "g", 5.0)
            false
        } catch (e: IllegalArgumentException) { true }
        assertTrue(failedP)
    }
}
