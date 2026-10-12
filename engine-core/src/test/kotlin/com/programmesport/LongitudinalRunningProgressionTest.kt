package com.programmesport

import org.junit.Assert.*
import org.junit.Test

/**
 * L-ML-08 — SIMULATIONS LONGITUDINALES course : démontrer qu'un coureur préparant
 * 15/21/30/42 km progresse réellement sur plusieurs semaines avec les moteurs existants
 * (RunningPrograms, LongDistanceCalibration, CoachRecovery), sans surcharge automatique,
 * sans dette de séances, sans performance fictive.
 *
 * Prévoir une séance n'est pas l'avoir réalisée : chaque semaine ne compte dans le moteur
 * que les séances RÉELLEMENT enregistrées. La progression proposée suit le démontré,
 * jamais un pourcentage mécanique.
 */
class LongitudinalRunningProgressionTest {

    private val pack = ContentPack.load()
    private val start = 1_800_000_000_000L
    private val day = 86_400_000L
    private val week = 7L * day

    private fun goal(id: String, metric: String, target: Double, weeks: Long) = Goal(
        id, id, "run", metric, target, "s", 1.5,
        start + weeks * week + 84L * day - 84L * day, GoalStatus.ACTIVE, start, start,
        lowerIsBetter = true,
    )

    private fun marathonGoal(weeks: Long = 12) =
        goal("g42", "run_42k_seconds", 12_600.0, weeks)

    private fun semiGoal(weeks: Long = 10) =
        goal("g21", "run_21k_seconds", 6_300.0, weeks)

    private fun easyRun(seconds: Long, at: Long, id: String) =
        Activity(id, "run", at, "UTC", duration = seconds, distanceM = seconds / 4.0 * 14.0,
            rpe = 4.0, sources = listOf(Source(Origin.MANUAL, "test", at = at)))

    private fun input(goals: List<Goal>, activities: List<Activity>) =
        Input(activities, goals, emptyList(), pack.equipment, Settings(easyPace = 420))

    private fun easyPlan(goals: List<Goal>, activities: List<Activity>, now: Long): Plan =
        RunningPrograms.build(pack, input(goals, activities), emptyList(), now)
            .plans.first { it.id.startsWith("custom-running-easy-") }

    private fun runTotal(plan: Plan): Int =
        plan.steps.filter { it.exercise == "run" }.sumOf { it.seconds ?: 0 }

    /**
     * Semaine simulée : l'athlète étend SA sortie longue (+ ~9 %/sem, son propre fait),
     * réalise un footing, et la prescription suivante est réévaluée sur les faits.
     * Le moteur n'invente pas la progression : il suit le démontré, plafonné.
     */
    private fun performWeek(
        goals: List<Goal>, activities: MutableList<Activity>, now0: Long, weekIndex: Int,
        growthPercent: Int,
    ): Int {
        val now = now0 + weekIndex * week
        val plan = easyPlan(goals, activities.toList(), now)
        val longest = activities.filter { it.sport == "run" }.maxOfOrNull { it.duration ?: 0L } ?: 0L
        val athleteLong = (longest * growthPercent / 100).coerceAtMost(11_700L)
        activities += easyRun(athleteLong, now + 2L * day, "wk${weekIndex}-long")
        activities += easyRun(1800L, now + 5L * day, "wk${weekIndex}-easy")
        return runTotal(plan)
    }

    // ------------------------------------------------------------------
    // 1. Semi-marathon 10 semaines : le moteur suit le réalisé croissant —
    //    la prescription dépasse 60 min dès que le démontré le dépasse,
    //    sans jamais extrapoler au-delà du fait le plus long.
    // ------------------------------------------------------------------
    @Test
    fun `semi 10 semaines - la prescription suit le realise croissant sans plafond 60 min`() {
        val goals = listOf(semiGoal(10))
        val activities = mutableListOf(easyRun(3600L, start - 2L * day, "seed"))
        val totals = (0 until 10).map { w -> performWeek(goals, activities, start, w, 109) }
        // Dès que le démontré dépasse 60 min, la prescription le suit : plus de plafond 60 min.
        assertTrue(
            "la prescription doit dépasser 60 min dès la semaine 1 (obtenu ${totals[1]})",
            totals[1] > 3_600,
        )
        // La prescription suit exactement le démontré (jamais au-delà), plafonné au cap.
        totals.forEachIndexed { w, t ->
            val demonstrated = activities.filter { it.sport == "run" && it.duration != null }
                .filter { it.at <= start + w * week }.maxOf { it.duration!! }
            assertTrue(
                "semaine $w : prescription $t s doit suivre le démontré $demonstrated sans le dépasser",
                t <= demonstrated.toInt() && t >= (demonstrated * 19L / 20L).toInt(),
            )
        }
        // Progression réelle sur la période : le volume final dépasse nettement le seed.
        assertTrue("progression réelle sur 10 semaines (final ${totals.last()})",
            totals.last() > 5_400)
    }

    // ------------------------------------------------------------------
    // 2. Marathon 12 semaines depuis 45 min : le réalisé croissant est suivi
    //    jusqu'au cap dur 150 min, jamais au-delà — aucune extrapolation.
    // ------------------------------------------------------------------
    @Test
    fun `marathon 12 semaines - le realise croissant est suivi jusqu au cap 150 min`() {
        val goals = listOf(marathonGoal(12))
        val activities = mutableListOf(easyRun(2700L, start - 3L * day, "seed"))
        val totals = (0 until 12).map { performWeek(goals, activities, start, it, 110) }
        totals.forEachIndexed { w, t ->
            assertTrue("semaine $w : cap dur 150 min (obtenu $t)", t <= 9_000)
            val demonstrated = activities.filter { it.sport == "run" && it.duration != null }
                .filter { it.at <= start + w * week }.maxOf { it.duration!! }
            assertTrue(
                "semaine $w : prescription $t s ne dépasse jamais le démontré $demonstrated",
                t <= demonstrated.toInt(),
            )
        }
        // Progression réelle : le volume final dépasse nettement le seed de 45 min.
        assertTrue("progression réelle depuis 45 min (final ${totals.last()})",
            totals.last() > 5_400)
    }

    // ------------------------------------------------------------------
    // 3. Interruption de 2 semaines : le retour est réduit et repart du réalisé
    //    récent — aucune dette de séances, aucun rattrapage.
    // ------------------------------------------------------------------
    @Test
    fun `interruption 2 semaines - reprise reduite, aucune dette de seances`() {
        val goals = listOf(marathonGoal(12))
        val activities = mutableListOf(easyRun(6000L, start - 3L * day, "seed"))
        val before = runTotal(easyPlan(goals, activities.toList(), start))
        assertTrue("base 100 min reconnue avant interruption", before > 4_800)
        // Deux semaines sans séance : la fenêtre 28 jours glisse.
        val afterGap = runTotal(easyPlan(goals, activities.toList(), start + 2L * week))
        val reasons = easyPlan(goals, activities.toList(), start + 2L * week).reasons
        assertTrue(
            "après 2 semaines sans course : reprise réduite, jamais un retour immédiat au volume antérieur (avant $before, après $afterGap)",
            afterGap < before,
        )
        assertTrue(
            "aucun rattrapage inventé : la reprise est explicitement plafonnée au réalisé exploitable restant",
            reasons.any { it.contains("plafond", ignoreCase = true) },
        )
    }

    // ------------------------------------------------------------------
    // 4. Semaine contrainte (natation, 2 sports en club, musculation) :
    //    la disponibilité course reste honnête — pas de séance course
    //    supplémentaire inventée au-delà du plan.
    // ------------------------------------------------------------------
    @Test
    fun `semaine contrainte natation club musculation - la course n invente pas de seance en plus`() {
        val goals = listOf(marathonGoal(12))
        val activities = mutableListOf(
            easyRun(6000L, start - 2L * day, "seed"),
            Activity("swim1", "swim", start - 1L * day, "UTC", duration = 3600L, distanceM = 2000.0,
                rpe = 5.0, sources = listOf(Source(Origin.MANUAL, "test", at = start))),
            Activity("club1", "handball", start - 1L * day, "UTC", duration = 5400L, rpe = 7.0,
                sources = listOf(Source(Origin.MANUAL, "test", at = start))),
            Activity("club2", "basket", start - 4L * day, "UTC", duration = 4800L, rpe = 7.0,
                sources = listOf(Source(Origin.MANUAL, "test", at = start))),
            Activity("gym", "strength", start - 3L * day, "UTC", duration = 3600L, rpe = 6.0,
                sources = listOf(Source(Origin.MANUAL, "test", at = start))),
        )
        val plan = easyPlan(goals, activities.toList(), start)
        val run = runTotal(plan)
        assertTrue(
            "la sortie longue course reste plafonnée au réalisé course, les autres sports ne la gonflent pas (obtenu $run)",
            run in 1..9_000,
        )
    }

    // ------------------------------------------------------------------
    // 5. Échéance rapprochée (<= 3 jours) : allègement appliqué à la sortie
    //    longue — la prudence d'échéance n'est pas perdue.
    // ------------------------------------------------------------------
    @Test
    fun `echeance rapprochee - allegement conserve sur le volume long`() {
        val goals = listOf(marathonGoal(12).copy(id = "g42n", deadline = start + 3L * day))
        val activities = mutableListOf(easyRun(6000L, start - 2L * day, "seed"))
        val total = runTotal(easyPlan(goals, activities.toList(), start))
        assertTrue(
            "échéance <= 3 jours : volume réduit de moitié (obtenu $total)",
            total <= 3_000,
        )
    }

    // ------------------------------------------------------------------
    // 6. Débutant : références limitées (footing 25 min) — la proposition reste
    //    modeste, aucune extrapolation marathon depuis 25 min.
    // ------------------------------------------------------------------
    @Test
    fun `debutant references limitees - proposition modeste, aucune extrapolation`() {
        val goals = listOf(semiGoal(16))
        val activities = mutableListOf(easyRun(1500L, start - 2L * day, "seed"))
        val total = runTotal(easyPlan(goals, activities.toList(), start))
        assertTrue(
            "débutant 25 min : proposition proche du réalisé, pas de sortie longue inventée (obtenu $total s)",
            total <= 1500,
        )
    }

    // ------------------------------------------------------------------
    // 7. LongDistanceCalibration : palier unique +10 % sur le volume avéré,
    //    sortie longue plafonnée à 110 % du démontré — jamais plus.
    // ------------------------------------------------------------------
    @Test
    fun `calibration - palier 10 pourcent unique et sortie longue plafonnee a 110 pourcent`() {
        val cal = LongDistanceCalibration.calibrate(
            pack, input(listOf(marathonGoal()), listOf(
                easyRun(6000L, start - 2L * day, "l1"),
                easyRun(5400L, start - 9L * day, "l2"),
            )), start,
        )
        val run = cal.calibrations.first { it.discipline == "run" }
        assertNotNull("expositions course reconnues", run.recentExposureSeconds)
        assertTrue(
            "palier explicite +10 % (obtenu ${run.weeklyVolumePercent})",
            run.weeklyVolumePercent <= 110,
        )
        val proposed = run.proposedDistanceM
        if (proposed != null) {
            val longest = 6000 / 4.0 * 14.0
            assertTrue(
                "distance proposée plafonnée au démontré (obtenu $proposed, démontré $longest)",
                proposed <= longest * 1.11,
            )
        }
        assertTrue("aucune inconnue cachée : au moins une note explicite", run.reason.isNotBlank())
    }

    // ------------------------------------------------------------------
    // 8. Aucune performance fictive : une séance PRESCRITE non enregistrée
    //    ne compte jamais comme réalisée — le plan suivant n'en tient pas compte.
    // ------------------------------------------------------------------
    @Test
    fun `seance prescrite non realisee - jamais comptee comme fait`() {
        val goals = listOf(marathonGoal(12))
        val seed = mutableListOf(easyRun(3600L, start - 2L * day, "seed"))
        val plan = easyPlan(goals, seed.toList(), start)
        val prescribed = runTotal(plan)
        // La séance prescrite n'est PAS enregistrée : une semaine passe sans réalisé nouveau.
        val planLater = easyPlan(goals, seed.toList(), start + week)
        val later = runTotal(planLater)
        assertTrue(
            "sans nouvel enregistrement, le moteur ne progresse pas sur une prescription non réalisée ($prescribed -> $later)",
            later <= prescribed * 11 / 10 + 60,
        )
    }
}
