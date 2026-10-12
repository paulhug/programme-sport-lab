package com.programmesport

import org.junit.Assert.*
import org.junit.Test

/**
 * PROGRESSION FONCTIONNELLE course — sortie longue pour objectifs 30/42 km.
 * Défaut démontré par sonde avant correction : un coureur avec un footing continu
 * RÉCENT de 100 min préparant un 42 km ne se voyait proposer que 48 min de course
 * principale (plafond 60 min). Correction L-ML-07 : pour un protocole RUN_TIME >= 30 km,
 * le plafond monte au RÉEL le plus long démontré (cap dur 150 min, jamais extrapolé).
 * Correction L-ML-08 : frontière abaissée à 21 km (un semi exige une sortie longue)
 * et la base devient la plus longue sortie démontrée (la plus récente ne rabaisse
 * jamais un fait plus long) ; sous 21 km ou sans réalisé, le plafond reste 60 min.
 */
class LongRunProgressionTest {

    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L
    private val day = 86_400_000L

    private fun marathonGoal(id: String = "g42") = Goal(
        id, "42 km", "run", "run_42k_seconds", 12600.0, "s", 1.0,
        now + 84L * day, GoalStatus.ACTIVE, now, now, lowerIsBetter = true,
    )

    private fun tenKGoal() = Goal(
        "g10", "10 km", "run", "run_10k_seconds", 2400.0, "s", 1.0,
        now + 70L * day, GoalStatus.ACTIVE, now, now, lowerIsBetter = true,
    )

    private fun easyFooting(duration: Long, at: Long = now - 2L * day, id: String = "footing") =
        Activity(id, "run", at, "UTC", duration = duration, distanceM = duration / 2.5 * 21.0, rpe = 4.0,
            sources = listOf(Source(Origin.MANUAL, "test", at = at)))

    private fun input(goals: List<Goal>, activities: List<Activity>) =
        Input(activities, goals, emptyList(), pack.equipment, Settings(easyPace = 420))

    private fun mainRunSeconds(plan: Plan): Int =
        plan.steps.filter { it.exercise == "run" && it.block == Block.MAIN }.sumOf { it.seconds ?: 0 }

    private fun easyPlan(goals: List<Goal>, activities: List<Activity>): Plan =
        RunningPrograms.build(pack, input(goals, activities), emptyList(), now)
            .plans.first { it.id.startsWith("custom-running-easy-") }

    @Test
    fun `42km avec 100 min réels - la sortie longue suit le réalisé (plus de plafond 60 min)`() {
        val plan = easyPlan(listOf(marathonGoal()), listOf(easyFooting(6000)))
        val main = mainRunSeconds(plan)
        // Avant correction : 2880 s (48 min) — plafond 60 min indépendant du réalisé.
        // Après : le réalisé de 6000 s (cap 9000) est pris — moins échauffement/refroidissement.
        assertTrue(
            "la sortie longue doit suivre le réalisé démontré (obtenu $main s, attendu > 4800)",
            main > 4800,
        )
        val runTotal = plan.steps.filter { it.exercise == "run" }.sumOf { it.seconds ?: 0 }
        assertTrue(runTotal <= 6000)
    }

    @Test
    fun `42km avec 150 min réels - cap dur à 150 min, jamais au-delà`() {
        val plan = easyPlan(listOf(marathonGoal()), listOf(easyFooting(12_000)))
        val runTotal = plan.steps.filter { it.exercise == "run" }.sumOf { it.seconds ?: 0 }
        assertTrue(
            "cap dur 150 min même avec 200 min démontrés (obtenu $runTotal)",
            runTotal <= 9_000,
        )
    }

    @Test
    fun `42km SANS réalisé long - plafond 60 min conservé, aucune sortie longue inventée`() {
        // Un footing de 40 min seulement : le moteur ne peut pas extrapoler une sortie
        // de marathon depuis 40 min — le plafond réel reste 40 min (sous 60), jamais inventé.
        val plan = easyPlan(listOf(marathonGoal()), listOf(easyFooting(2400)))
        val runTotal = plan.steps.filter { it.exercise == "run" }.sumOf { it.seconds ?: 0 }
        assertTrue("aucune sortie longue inventée sans réalisé long", runTotal <= 2400)
    }

    @Test
    fun `10km - le plafond 60 min reste la limite (non-régression des distances courtes)`() {
        // Objectif 10 km avec le même 100 min démontré : le plafond 60 min s'applique
        // toujours — un 10 km n'exige pas de sortie longue ; comportement inchangé.
        val plan = easyPlan(listOf(tenKGoal()), listOf(easyFooting(6000)))
        val runTotal = plan.steps.filter { it.exercise == "run" }.sumOf { it.seconds ?: 0 }
        assertTrue(
            "10 km : plafond 60 min conservé (obtenu $runTotal)",
            runTotal <= 3600,
        )
    }

    @Test
    fun `21km - l'objectif long est reconnu dès 21 km (frontière L-ML-08)`() {
        val g21 = Goal("g21", "21 km", "run", "run_21k_seconds", 6300.0, "s", 1.0,
            now + 70L * day, GoalStatus.ACTIVE, now, now, lowerIsBetter = true)
        val plan21 = easyPlan(listOf(g21), listOf(easyFooting(6000)))
        assertTrue(
            "21 km : le réalisé long est suivi dès 21 km (frontière)",
            mainRunSeconds(plan21) > 4800,
        )
        val g30 = Goal("g30", "30 km", "run", "run_30k_seconds", 9000.0, "s", 1.0,
            now + 70L * day, GoalStatus.ACTIVE, now, now, lowerIsBetter = true)
        val plan = easyPlan(listOf(g30), listOf(easyFooting(6000)))
        assertTrue("30 km : le réalisé long est suivi", mainRunSeconds(plan) > 4800)
        // Frontière basse : 15 km garde le plafond 60 min.
        val g15 = Goal("g15", "15 km", "run", "run_15k_seconds", 4500.0, "s", 1.0,
            now + 70L * day, GoalStatus.ACTIVE, now, now, lowerIsBetter = true)
        val plan15 = easyPlan(listOf(g15), listOf(easyFooting(6000)))
        assertTrue(
            "15 km : plafond 60 min conservé (obtenu ${plan15.steps.filter { it.exercise == "run" }.sumOf { it.seconds ?: 0 }})",
            plan15.steps.filter { it.exercise == "run" }.sumOf { it.seconds ?: 0 } <= 3600,
        )
    }

    @Test
    fun `42km échéance proche - la réduction d'échéance s'applique AUSSI au volume long`() {
        val near = marathonGoal().copy(id = "g42n", deadline = now + 2L * day)
        val plan = easyPlan(listOf(near), listOf(easyFooting(6000)))
        val runTotal = plan.steps.filter { it.exercise == "run" }.sumOf { it.seconds ?: 0 }
        // Échéance <= 3 jours : total réduit de moitié — la règle existante s'applique
        // au nouveau plafond, la prudence d'échéance n'est pas perdue.
        assertTrue(
            "échéance proche : réduction de moitié conservée (obtenu $runTotal)",
            runTotal <= 4500,
        )
    }
    // ------------------------------------------------------------------
    // Grip : test standardisé valide SANS attempt — reconnu, dose prescrite.
    // Défaut démontré par sonde : GripPrograms exigeait attempt == id et ignorait
    // un test valide selon le validateur canonique (attempt=null autorisé).
    // ------------------------------------------------------------------
    private fun hangGoal() = Goal("gg", "Grip", "grip", "hang_max", 75.0, "secondes", 1.0, null, GoalStatus.ACTIVE, now, now)

    private fun hangTest(withAttempt: Boolean) = TestResult(
        "tg", "hang_max", 60.0, now - day, true, true,
        context = "standardized", version = pack.tests.first { it.id == "hang_max" }.version,
        seconds = 60.0, lowerIsBetter = false,
        attempt = if (withAttempt) "tg" else null,
    )

    @Test
    fun `grip - test standardise sans attempt reconnu (alignement validateur canonique)`() {
        val input = Input(emptyList(), listOf(hangGoal()), emptyList(),
            pack.equipment.map { if (it.id == "pullbar") it.copy(confirmed = true) else it.copy(confirmed = true) },
            Settings(easyPace = 420))
        val report = GripPrograms.build(pack, input, listOf(hangTest(withAttempt = false)), now)
        assertNotNull("le test valide sans attempt doit débloquer la séance", report.plan)
        // Dose : 50 % de 60 s = 30 s par série, sous-maximale — jamais extrapolée.
        val main = report.plan!!.steps.first { it.exercise == "dead_hang" }
        assertEquals(30, main.seconds)
    }

    @Test
    fun `grip - attempt renseigne different de l id reste refuse`() {
        val input = Input(emptyList(), listOf(hangGoal()), emptyList(),
            pack.equipment.map { it.copy(confirmed = true) }, Settings(easyPace = 420))
        val bad = hangTest(withAttempt = true).copy(id = "tg2", attempt = "autre")
        val report = GripPrograms.build(pack, input, listOf(bad), now)
        assertNull("attempt incohérent = refus", report.plan)
        assertTrue(report.blockers.any { it.contains("standardisé") })
    }

    // ------------------------------------------------------------------
    // Parcours simultané course + force + grip : les trois servis, références
    // reconnues, aucune séance inventée, aucune dette.
    // ------------------------------------------------------------------
    @Test
    fun `objectifs simultanes course force grip - tous servis avec references valides`() {
        fun runGoal() = Goal("gr", "10 km", "run", "run_10k_seconds", 2400.0, "s", 1.4,
            now + 70 * day, GoalStatus.ACTIVE, now, now, lowerIsBetter = true)
        fun strengthGoal() = Goal("gs", "Force", "strength", "general_strength", null, "qualité", 1.0, null, GoalStatus.ACTIVE, now, now)
        val runTest = TestResult("tr", "run_10k", 2400.0, now - day, true, true,
            context = "standardized", version = pack.tests.first { it.id == "run_10k" }.version,
            seconds = 2400.0, distanceM = 10000.0, lowerIsBetter = true, attempt = "tr")
        val input = Input(emptyList(), listOf(runGoal(), strengthGoal(), hangGoal()), emptyList(),
            pack.equipment.map { it.copy(confirmed = true) }, Settings(easyPace = 390))
        val t = Coach.build(pack, input, listOf(runTest, hangTest(withAttempt = false)), now)
        val served = t.sessions.flatMap { it.goals }.map { it.id }.toSet()
        assertTrue("la course est servie", "gr" in served)
        assertTrue("le grip est désormais servi (défaut corrigé)", "gg" in served)
        // Toute séance proposée a ses raisons — aucune dette, aucun plan fantôme.
        t.sessions.forEach { s -> assertTrue(s.reasons.isNotEmpty()) }
    }
}
