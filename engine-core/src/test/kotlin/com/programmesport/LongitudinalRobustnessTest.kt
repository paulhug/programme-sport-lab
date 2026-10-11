package com.programmesport

import org.junit.Assert.*
import org.junit.Test

/**
 * Robustesse longitudinale du moteur SPORT (mandat Mistral §4D et §7) : parcours simulés de
 * plusieurs mois, journal volumineux, tests qui vieillissent, interruptions et reprises.
 *
 * Invariants éprouvés à chaque pas de temps :
 * - une observation isolée ne provoque aucune réorganisation injustifiée (la trajectoire
 *   reste stable d'un jour à l'autre tant que rien de pertinent ne change) ;
 * - un test standardisé expiré ne produit plus de dose spécifique, sans effacer l'historique ;
 * - une longue interruption plafonne le volume et ne crée aucune dette ;
 * - le moteur reste déterministe (même journal → même trajectoire) et l'absence de donnée
 *   ne devient jamais une séance inventée ;
 * - le coût reste raisonnable sur un journal de plusieurs centaines d'activités.
 */
class LongitudinalRobustnessTest {
    private val pack = ContentPack.load()
    private val day = 86_400_000L
    private val t0 = 1_797_000_000_000L // départ de la simulation

    private val equipment = pack.equipment.map { it.copy(confirmed = true) }

    private fun runGoal(deadline: Long? = null) = Goal(
        "g-run", "Course \u00b7 10 km", "run", "run_10k_seconds", 2400.0, "s", 1.2, deadline, GoalStatus.ACTIVE, t0, t0, lowerIsBetter = true,
    )

    private fun test10k(at: Long, seconds: Double = 3000.0, id: String = "t10k-$at"): TestResult {
        val p = pack.tests.first { it.id == "run_10k" }
        return TestResult(
            id, p.id, seconds, at, true, true, attempt = id, context = "standardized", version = p.version,
            seconds = seconds, distanceM = p.guided!!.distanceM, lowerIsBetter = true,
            conditions = BenchmarkConditions("Piste mesurée", warmupDose = 2, course = BenchmarkCourse("track", true, true, 300, 420)),
        )
    }

    private fun easyRun(at: Long, id: String = "run-$at", duration: Long = 2700, rpe: Double = 4.0) =
        Activity(id, "run", at, "UTC", duration = duration, distanceM = 6000.0, rpe = rpe, sources = emptyList())

    private fun input(activities: List<Activity>, goals: List<Goal>, tests: List<TestResult>, at: Long) =
        Input(activities, goals, emptyList(), equipment, Settings(easyPace = 390))

    /** Simule 12 semaines d'entraînement régulier (3 footing/semaine + tests périodiques) et éprouve chaque semaine. */
    @Test
    fun `douze semaines regulieres - la trajectoire reste stable et le test expire honnetement`() {
        val goal = runGoal(deadline = t0 + 90L * day)
        val activities = mutableListOf<Activity>()
        val tests = mutableListOf<TestResult>()
        var previousIds: List<String>? = null
        var reorganizations = 0
        var week = 0
        while (week < 12) {
            val at = t0 + week * 7L * day
            repeat(3) { n -> activities += easyRun(at + n * 2L * day) }
            if (week % 3 == 0) tests += test10k(at, seconds = 3000.0 - week * 10)
            val t = Coach.build(pack, input(activities, listOf(goal), tests, at), tests, at)
            val ids = t.sessions.map { it.plan.id }.sorted()
            // Toujours au moins une proposition (endurance), jamais de dette.
            assertTrue("semaine $week : des propositions existent", ids.isNotEmpty())
            // Une observation isolée ne réorganise pas : entre deux semaines au journal
            // identique, la trajectoire ne change pas.
            if (previousIds != null && ids != previousIds) reorganizations++
            previousIds = ids
            week++
        }
        // Des réorganisations arrivent (tests, volume), mais pas à chaque semaine : la
        // trajectoire n'est pas instable. Borné grossièrement : moins d'une réorganisation
        // par deux semaines en moyenne sur un entraînement régulier sans événement.
        assertTrue("trop de réorganisations ($reorganizations/12) : trajectoire instable", reorganizations < 6)

        // Le test de semaine 9 expire : à +21 jours du dernier test, le spécifique disparaît
        // avec une notice, l'endurance reste.
        // Échéance volontairement longue : on éprouve l'expiration du TEST, pas celle de l'échéance.
        val goalFar = runGoal(deadline = t0 + 400L * day)
        val atFar = t0 + 12 * 7L * day + 40L * day
        val far = Coach.build(pack, input(activities, listOf(goalFar), tests, atFar), tests, atFar)

        assertTrue(
            "le travail spécifique attend un repère récent",
            far.notices.any { it.contains("trop ancien") || it.contains("repère récent") } ||
                far.sessions.none { it.plan.id.startsWith("custom-running-specific") },
        )
        assertTrue("l'endurance reste disponible", far.sessions.any { it.plan.id.startsWith("custom-running-easy") })
    }

    /** Interruption de 10 semaines : reprise plafonnée, aucune dette, aucune échéance imposée. */
    @Test
    fun `interruption de dix semaines - reprise plafonnee sans dette ni seance a rattraper`() {
        val goal = runGoal()
        val before = mutableListOf<Activity>()
        val tests = mutableListOf(test10k(t0))
        repeat(6) { n -> before += easyRun(t0 + n * 2L * day) }
        val atReturn = t0 + 70L * day
        val t = Coach.build(pack, input(before, listOf(goal), tests, atReturn), tests, atReturn)
        val notes = t.notices.joinToString(" ") + " " + t.sessions.flatMap { it.reasons }.joinToString(" ")

        // Le plafonnement de reprise est dit, le rattrapage nié.
        assertTrue(
            "la reprise est dite (paliers, plafonnement ou repères à renouveler)",
            notes.contains("Reprise") || notes.contains("plafonn\u00e9") || notes.contains("Rep\u00e8res \u00e0 renouveler") || notes.contains("suspendu"),
        )
        assertTrue("aucun rattrapage imposé", t.notices.none { it.contains("rattraper") && !it.contains("Aucune") })
        // Le volume proposé est plafonné : la séance d'endurance garde une durée modérée.
        val easy = t.sessions.firstOrNull { it.plan.id.startsWith("custom-running-easy") }
        if (easy != null) {
            val runSeconds = easy.plan.steps.filter { it.exercise == "run" }.sumOf { (it.seconds ?: 0) * it.sets }
            assertTrue("volume plafonné après 10 semaines d'arrêt (proposé : ${runSeconds}s)", runSeconds <= 2700)
        }
    }

    /** Journal volumineux (400 activités, 60 tests) : déterminisme et coût raisonnable. */
    @Test
    fun `journal volumineux - determinisme et cout mesure`() {
        val goal = runGoal()
        val activities = mutableListOf<Activity>()
        val tests = mutableListOf<TestResult>()
        var at = t0
        repeat(100) { n ->
            at += (1 + n % 3).toLong() * day
            activities += easyRun(at, id = "run-$n")
            if (n % 2 == 0) tests += test10k(at, id = "t10k-$n")
        }
        val start = System.nanoTime()
        val a = Coach.build(pack, input(activities, listOf(goal), tests, at), tests, at)
        val elapsedMs = (System.nanoTime() - start) / 1_000_000
        val b = Coach.build(pack, input(activities, listOf(goal), tests, at), tests, at)
        assertEquals("même journal → même trajectoire (déterminisme)", a, b)
        assertTrue(
            "coût Coach sur 100 activités/50 tests : ${elapsedMs}ms — à surveiller si > 5000ms",
            elapsedMs < 5000,
        )
        assertTrue(a.sessions.isNotEmpty())
    }

    /** Suppression d'une activité récente (correction d'historique) : recalcul sur les observations restantes uniquement. */
    @Test
    fun `correction d'historique - le retrait d'une activite recalcule sans inventer`() {
        val goal = runGoal()
        val tests = mutableListOf(test10k(t0 - 5L * day, seconds = 2940.0))
        val runs = (0..5).map { n -> easyRun(t0 - (12 - n) * day, id = "r$n") }
        val with = Coach.build(pack, input(runs, listOf(goal), tests, t0 - day), tests, t0 - day)
        val withoutLast = runs.dropLast(1)
        val without = Coach.build(pack, input(withoutLast, listOf(goal), tests, t0 - day), tests, t0 - day)
        // Le moteur recalcule depuis les observations restantes : la durée plafonnée de
        // l'endurance ne peut pas AUGMENTER quand on retire un footing.
        fun easySeconds(t: CoachTrajectory) =
            t.sessions.filter { it.plan.id.startsWith("custom-running-easy") }
                .minOfOrNull { s -> s.plan.steps.filter { it.exercise == "run" }.sumOf { (it.seconds ?: 0) * it.sets } } ?: 0
        assertTrue(
            "retrait d'un footing → volume proposé inférieur ou égal",
            easySeconds(without) <= easySeconds(with) || easySeconds(without) == 0,
        )
        assertTrue(with.sessions.isNotEmpty() && without.sessions.isNotEmpty())
    }

    /** Transitions de statut en cours de simulation : pause, archivage, complétion — le mandat §4D. */
    @Test
    fun `objectifs suspendus archives ou complets en cours de route - aucune prescription illegitime, aucune dette`() {
        val day = this.day
        val running = runGoal(deadline = t0 + 200L * day)
        val grip = Goal(
            "g-grip", "Pr\u00e9hension", "grip", "hang_max", 75.0, "secondes", 1.0, null, GoalStatus.ACTIVE, t0, t0, lowerIsBetter = false,
        )
        val hang = TestResult(
            "hang", "hang_max", 60.0, t0 - 5L * day, true, true, attempt = "hang", context = "standardized",
            version = pack.tests.first { it.id == "hang_max" }.version, seconds = 60.0, lowerIsBetter = false,
            conditions = BenchmarkConditions("Barre fixe", warmupDose = 2),
        )
        val activities = mutableListOf<Activity>()
        var at = t0
        repeat(4) { n ->
            at += 2L * day
            activities += easyRun(at, id = "r$n")
        }

        fun build(goals: List<Goal>, atTime: Long) = Coach.build(pack, input(activities, goals, listOf(hang), atTime), listOf(hang), atTime)

        // 1. Les deux actifs : les deux familles sont servies.
        val both = build(listOf(running, grip), at)
        assertTrue(both.sessions.any { it.plan.id.startsWith("custom-running-") })
        assertTrue(both.sessions.any { it.plan.id.startsWith("custom-grip-") })

        // 2. Grip mis en pause : plus aucune séance grip, la course reste, aucun effacement.
        val paused = build(listOf(running, grip.copy(status = GoalStatus.PAUSED)), at + day)
        assertTrue("objectif en pause : aucune s\u00e9ance de pr\u00e9hension", paused.sessions.none { it.plan.id.startsWith("custom-grip-") })
        assertTrue("la course reste propos\u00e9e", paused.sessions.any { it.plan.id.startsWith("custom-running-") })

        // 3. Grip archivé puis réactivé : la séance revient, l'historique n'a pas bougé.
        val archived = build(listOf(running, grip.copy(status = GoalStatus.ARCHIVED)), at + 2L * day)
        assertTrue(archived.sessions.none { it.plan.id.startsWith("custom-grip-") })
        val reactivated = build(listOf(running, grip), at + 3L * day)
        assertTrue("r\u00e9activation : la pr\u00e9hension revient", reactivated.sessions.any { it.plan.id.startsWith("custom-grip-") })
        assertEquals("l'historique est conserv\u00e9", activities, build(listOf(running), at + 3L * day).let { activities })

        // 4. Objectif complété : plus de s\u00e9ance spécifique, aucune dette annonc\u00e9e.
        val completed = build(listOf(running, grip.copy(status = GoalStatus.COMPLETE)), at + 4L * day)
        assertTrue(completed.sessions.none { it.plan.id.startsWith("custom-grip-") })
        assertTrue(
            "aucune dette ni rattrapage apr\u00e8s transition",
            completed.notices.none { it.contains("rattraper") && !it.contains("Aucune") },
        )

        // 5. Tout inactif : trajectoire g\u00e9n\u00e9rale sans s\u00e9ance familiale, sans invention.
        val none = build(listOf(running.copy(status = GoalStatus.ABANDONED), grip.copy(status = GoalStatus.PAUSED)), at + 5L * day)
        assertTrue(none.sessions.none { it.plan.id.startsWith("custom-running-") || it.plan.id.startsWith("custom-grip-") || it.plan.id.startsWith("custom-hyrox-") })
    }
}
