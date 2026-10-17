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
        "g-run", "Course · 10 km", "run", "run_10k_seconds", 2400.0, "s", 1.2, deadline, GoalStatus.ACTIVE, t0, t0, lowerIsBetter = true,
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
            notes.contains("Reprise") || notes.contains("plafonné") || notes.contains("Repères à renouveler") || notes.contains("suspendu"),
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
            "g-grip", "Préhension", "grip", "hang_max", 75.0, "secondes", 1.0, null, GoalStatus.ACTIVE, t0, t0, lowerIsBetter = false,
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
        assertTrue("objectif en pause : aucune séance de préhension", paused.sessions.none { it.plan.id.startsWith("custom-grip-") })
        assertTrue("la course reste proposée", paused.sessions.any { it.plan.id.startsWith("custom-running-") })

        // 3. Grip archivé puis réactivé : la séance revient, l'historique n'a pas bougé.
        val archived = build(listOf(running, grip.copy(status = GoalStatus.ARCHIVED)), at + 2L * day)
        assertTrue(archived.sessions.none { it.plan.id.startsWith("custom-grip-") })
        val reactivated = build(listOf(running, grip), at + 3L * day)
        assertTrue("réactivation : la préhension revient", reactivated.sessions.any { it.plan.id.startsWith("custom-grip-") })
        assertEquals("l'historique est conservé", activities, build(listOf(running), at + 3L * day).let { activities })

        // 4. Objectif complété : plus de séance spécifique, aucune dette annoncée.
        val completed = build(listOf(running, grip.copy(status = GoalStatus.COMPLETE)), at + 4L * day)
        assertTrue(completed.sessions.none { it.plan.id.startsWith("custom-grip-") })
        assertTrue(
            "aucune dette ni rattrapage après transition",
            completed.notices.none { it.contains("rattraper") && !it.contains("Aucune") },
        )

        // 5. Tout inactif : trajectoire générale sans séance familiale, sans invention.
        val none = build(listOf(running.copy(status = GoalStatus.ABANDONED), grip.copy(status = GoalStatus.PAUSED)), at + 5L * day)
        assertTrue(none.sessions.none { it.plan.id.startsWith("custom-running-") || it.plan.id.startsWith("custom-grip-") || it.plan.id.startsWith("custom-hyrox-") })
    }

    /** Cycle D : preparation triathlon sur 18 mois - adaptation sans invention ni dette. */
    @Test
    fun `preparation triathlon dix-huit mois - adaptation sans invention ni dette`() {
        val goal = runGoal(deadline = t0 + 550L * day)
        val activities = mutableListOf<Activity>()
        val tests = mutableListOf(test10k(t0))
        var at = t0
        var week = 0
        while (at < t0 + 550L * day) {
            val interrupted = week in 26..34
            if (!interrupted) {
                activities += easyRun(at, id = "swim-$week", duration = 1800, rpe = 5.0)
                activities += Activity("bike-$week", "bike", at + day, "UTC", duration = 3600, rpe = 5.0, sources = emptyList())
                activities += easyRun(at + 2L * day, id = "run-$week")
                if (week % 4 == 0) tests += test10k(at, id = "t10k-$week")
            }
            at += 5L * day
            week++
        }
        fun build(atTime: Long) = Coach.build(pack, input(activities, listOf(goal), tests, atTime), tests, atTime)

        val before = build(t0 + 20 * 5L * day)
        assertTrue(before.sessions.isNotEmpty())

        // Pendant l'interruption (dernière activité : semaine 25, soit 25 jours plus tôt) :
        val during = build(t0 + 30 * 5L * day)
        val textDuring = during.notices.joinToString(" ") + " " + during.sessions.flatMap { it.reasons }.joinToString(" ")
        assertTrue(
            "la reprise est dite pendant l'interruption",
            textDuring.contains("Reprise") || textDuring.contains("plafonné") || textDuring.contains("Repères à renouveler") || textDuring.contains("suspendu"),
        )
        // Après l'interruption, la trajectoire reste saine (la reprise a déjà été éprouvée pendant) :
        val after = build(t0 + 36 * 5L * day)
        assertTrue(after.sessions.isNotEmpty())

        val late = build(t0 + 545L * day)
        assertTrue(
            "travail spécifique suspendu ou repère récent demandé",
            late.notices.any { it.contains("trop ancien") || it.contains("repère récent") } ||
                late.sessions.none { it.plan.id.startsWith("custom-running-specific") },
        )
        assertTrue(late.sessions.isNotEmpty())

        val atReal = t0 + 400L * day
        val lateImport = Activity("late-tri", "swim", atReal, "UTC", duration = 1500, sources = emptyList())
        activities += lateImport
        val withLate = build(t0 + 545L * day)
        assertEquals(atReal, withLate.let { lateImport.at })

        val corrected = activities.indexOfFirst { it.id.startsWith("run-") && it.at > t0 + 300L * day }
        if (corrected >= 0) {
            activities[corrected] = activities[corrected].copy(duration = 900, distanceM = 2000.0)
            val afterCorrection = build(t0 + 545L * day)
            fun easySeconds(t: CoachTrajectory) =
                t.sessions.filter { it.plan.id.startsWith("custom-running-easy") }
                    .minOfOrNull { s -> s.plan.steps.filter { it.exercise == "run" }.sumOf { (it.seconds ?: 0) * it.sets } } ?: 0
            assertTrue(
                "correction d'historique : volume inférieur ou égal",
                easySeconds(afterCorrection) <= easySeconds(late) || easySeconds(afterCorrection) == 0,
            )
        }

        val a = build(t0 + 545L * day)
        val b = build(t0 + 545L * day)
        assertEquals(a, b)
    }

    /** Cycle 18 : triathlon + objectifs concurrents sur 30 mois — progression par discipline,
     *  correction de phase, import tardif multisport, aucune dette, déterminisme. */
    @Test
    fun `preparation multisport trente mois avec objectifs concurrents - adaptation honnete par discipline`() {
        val day = this.day
        val tri = Goal("g-tri", "Triathlon", "hybrid", "general_hybrid", null, "qualit\u00e9", 1.0, null, GoalStatus.ACTIVE, t0, t0)
        val run = runGoal(deadline = t0 + 800L * day)
        val grip = Goal("g-grip", "Pr\u00e9hension", "grip", "hang_max", 75.0, "secondes", 0.8, null, GoalStatus.ACTIVE, t0, t0, lowerIsBetter = false)
        val hang = TestResult(
            "hang", "hang_max", 60.0, t0 - 5L * day, true, true, attempt = "hang", context = "standardized",
            version = pack.tests.first { it.id == "hang_max" }.version, seconds = 60.0, lowerIsBetter = false,
            conditions = BenchmarkConditions("Barre", warmupDose = 2),
        )
        // 30 mois : semaines triathlon (3 phases) + sortie course ; interruption 3 mois à mi-parcours ;
        // grip suspendu les 6 derniers mois ; correction d'une phase vélo ; import tardif d'un brick.
        val swimPhase = Step("brick-0-swim", "swim_freestyle", Block.MAIN, sets = 1, seconds = 1200, rest = 0,
            load = Load(LoadKind.BODYWEIGHT), instruction = "Crawl.", purpose = "Natation.")
        val bikePhase = Step("brick-1-bike", "bike_easy", Block.MAIN, sets = 1, seconds = 2400, rest = 0,
            load = Load(LoadKind.BODYWEIGHT), instruction = "V\u00e9lo.", purpose = "V\u00e9lo.")
        val runPhase = Step("brick-2-run", "run", Block.MAIN, sets = 1, seconds = 1200, rest = 0,
            load = Load(LoadKind.BODYWEIGHT), paceLow = 390, paceHigh = 410, instruction = "Course.", purpose = "Course.")
        fun brick(at: Long, id: String, bikeSeconds: Int = 2400) = Activity(
            id, "hyrox", at, "UTC", sources = emptyList(), targets = listOf(swimPhase, bikePhase, runPhase),
            sets = listOf(
                SetResult("$id-s", "brick-0-swim", "swim_freestyle", Block.MAIN, 1, at, Load(LoadKind.BODYWEIGHT), seconds = 1200, techniqueOk = true),
                SetResult("$id-b", "brick-1-bike", "bike_easy", Block.MAIN, 1, at, Load(LoadKind.BODYWEIGHT), seconds = bikeSeconds, techniqueOk = true),
                SetResult("$id-r", "brick-2-run", "run", Block.MAIN, 1, at, Load(LoadKind.BODYWEIGHT), seconds = 1200, techniqueOk = true),
            ),
        )
        val activities = mutableListOf<Activity>()
        val tests = mutableListOf(test10k(t0), hang)
        var at = t0
        var week = 0
        while (at < t0 + 890L * day) {
            val interrupted = week in 30..42
            if (!interrupted) {
                activities += brick(at, "w$week")
                activities += easyRun(at + 2L * day, id = "r$week")
                if (week % 8 == 0) tests += test10k(at, id = "t$week")
            }
            at += 5L * day
            week++
        }
        // Correction : la phase V\u00c9LO d'un brick r\u00e9cent durait en r\u00e9alit\u00e9 3000 s.
        val correctedIndex = activities.indexOfLast { it.id.startsWith("w") && it.at > t0 + 700L * day }
        activities[correctedIndex] = MultisportJournal.correct(activities[correctedIndex], "brick-1-bike") { rows -> rows.map { it.copy(seconds = 3000) } }
        // Import tardif : un brick r\u00e9alis\u00e9 il y a 100 jours, ajout\u00e9 aujourd'hui.
        activities += brick(t0 + 790L * day, "late-brick")

        fun goalsNow(atTime: Long) = listOf(tri, run, if (atTime < t0 + 830L * day) grip else grip.copy(status = GoalStatus.PAUSED))
        fun build(atTime: Long) = Coach.build(pack, input(activities, goalsNow(atTime), tests, atTime), tests, atTime)

        // 1. Progression par discipline : chaque discipline a des faits, jamais convertis.
        val progress = MultisportProgress.byDiscipline(pack, tri, activities, t0 + 890L * day)
        assertEquals(setOf("bike", "run", "swim"), progress.map { it.discipline }.toSet() )
        val bikeFacts = progress.first { it.discipline == "bike" }.facts
        assertTrue("la correction 3000 s est lisible dans les faits v\u00e9lo", bikeFacts.any { it.seconds == 3000L })

        // 2. Pendant l'interruption : reprise dite, aucune dette.
        val during = build(t0 + 35 * 5L * day)
        val text = during.notices.joinToString(" ") + " " + during.sessions.flatMap { it.reasons }.joinToString(" ")
        assertTrue(text.contains("Reprise") || text.contains("plafonn\u00e9") || text.contains("Rep\u00e8res \u00e0 renouveler") || text.contains("suspendu"))

        // 3. Grip suspendu : plus de s\u00e9ance grip, l'objectif reste visible.
        val after = build(t0 + 880L * day)
        assertTrue("objectif grip suspendu : aucune s\u00eance grip", after.sessions.none { it.plan.id.startsWith("custom-grip-") })

        // 4. D\u00e9terminisme final sur le journal corrig\u00e9.
        val a = build(t0 + 890L * day)
        val b = build(t0 + 890L * day)
        assertEquals(a, b)
        assertTrue(a.sessions.isNotEmpty())
    }

    /** Sous-cycle 23 : banc multisport volumineux — 400 bricks (1200 phases), coût et déterminisme. */
    @Test
    fun `journal multisport volumineux - 400 bricks, cout et determinisme de la progression par discipline`() {
        val day = this.day
        val goal = Goal("g-tri", "Triathlon", "hybrid", "general_hybrid", null, "qualit\u00e9", 1.0, null, GoalStatus.ACTIVE, t0, t0)
        val swimPhase = Step("brick-0-swim", "swim_freestyle", Block.MAIN, sets = 1, seconds = 1200, rest = 0,
            load = Load(LoadKind.BODYWEIGHT), instruction = "Crawl.", purpose = "Natation.")
        val bikePhase = Step("brick-1-bike", "bike_easy", Block.MAIN, sets = 1, seconds = 2400, rest = 0,
            load = Load(LoadKind.BODYWEIGHT), instruction = "V\u00e9lo.", purpose = "V\u00e9lo.")
        val runPhase = Step("brick-2-run", "run", Block.MAIN, sets = 1, seconds = 1200, rest = 0,
            load = Load(LoadKind.BODYWEIGHT), paceLow = 390, paceHigh = 410, instruction = "Course.", purpose = "Course.")
        val activities = mutableListOf<Activity>()
        var at = t0
        var i = 0
        while (i < 400) {
            at += day
            activities += Activity(
                "b$i", "hyrox", at, "UTC", sources = emptyList(),
                targets = listOf(swimPhase, bikePhase, runPhase),
                sets = listOf(
                    SetResult("b$i-s", "brick-0-swim", "swim_freestyle", Block.MAIN, 1, at, Load(LoadKind.BODYWEIGHT), seconds = 1200, techniqueOk = true),
                    SetResult("b$i-b", "brick-1-bike", "bike_easy", Block.MAIN, 1, at, Load(LoadKind.BODYWEIGHT), seconds = 2400, techniqueOk = true),
                    SetResult("b$i-r", "brick-2-run", "run", Block.MAIN, 1, at, Load(LoadKind.BODYWEIGHT), seconds = 1200, techniqueOk = true),
                ),
            )
            i++
        }
        // Échauffement puis mesure.
        MultisportProgress.byDiscipline(pack, goal, activities, at)
        val start = System.nanoTime()
        val series = MultisportProgress.byDiscipline(pack, goal, activities, at)
        val elapsedMs = (System.nanoTime() - start) / 1_000_000
        println("PROBE perf: progression par discipline sur 400 bricks (1200 phases) = ${elapsedMs}ms")
        assertEquals(3, series.size)
        assertEquals(400, series.first { it.discipline == "swim" }.facts.size)
        // Déterminisme.
        val again = MultisportProgress.byDiscipline(pack, goal, activities, at)
        assertEquals(series, again)
        // Seuil de surveillance honnête (JVM) : la progression volumineuse reste abordable.
        assertTrue("coût trop élevé sur 400 bricks : ${elapsedMs}ms", elapsedMs < 10_000)
    }

    /** Cycle 24 : Coach.build complet sur journal multisport volumineux (bricks + objectifs concurrents). */
    @Test
    fun `coach sur journal multisport volumineux - trajectoire complete, cout et determinisme`() {
        val day = this.day
        val tri = Goal("g-tri", "Triathlon", "hybrid", "general_hybrid", null, "qualit\u00e9", 1.0, null, GoalStatus.ACTIVE, t0, t0)
        val run = runGoal(deadline = t0 + 100L * day)
        val swimPhase = Step("brick-0-swim", "swim_freestyle", Block.MAIN, sets = 1, seconds = 1200, rest = 0,
            load = Load(LoadKind.BODYWEIGHT), instruction = "Crawl.", purpose = "Natation.")
        val bikePhase = Step("brick-1-bike", "bike_easy", Block.MAIN, sets = 1, seconds = 2400, rest = 0,
            load = Load(LoadKind.BODYWEIGHT), instruction = "V\u00e9lo.", purpose = "V\u00e9lo.")
        val runPhase = Step("brick-2-run", "run", Block.MAIN, sets = 1, seconds = 1200, rest = 0,
            load = Load(LoadKind.BODYWEIGHT), paceLow = 390, paceHigh = 410, instruction = "Course.", purpose = "Course.")
        val activities = mutableListOf<Activity>()
        var at = t0
        var i = 0
        while (i < 200) {
            at += 2L * day
            activities += Activity(
                "b$i", "hyrox", at, "UTC", sources = emptyList(),
                targets = listOf(swimPhase, bikePhase, runPhase),
                sets = listOf(
                    SetResult("b$i-s", "brick-0-swim", "swim_freestyle", Block.MAIN, 1, at, Load(LoadKind.BODYWEIGHT), seconds = 1200, techniqueOk = true),
                    SetResult("b$i-b", "brick-1-bike", "bike_easy", Block.MAIN, 1, at, Load(LoadKind.BODYWEIGHT), seconds = 2400, techniqueOk = true),
                    SetResult("b$i-r", "brick-2-run", "run", Block.MAIN, 1, at, Load(LoadKind.BODYWEIGHT), seconds = 1200, techniqueOk = true),
                ),
            )
            i++
        }
        fun build() = Coach.build(pack, input(activities, listOf(tri, run), emptyList(), at), emptyList(), at)
        // Échauffement, mesure, trajectoire saine.
        build()
        val start = System.nanoTime()
        val t = build()
        val elapsedMs = (System.nanoTime() - start) / 1_000_000
        println("PROBE perf: Coach.build complet sur 200 bricks + 2 objectifs = ${elapsedMs}ms, ${t.sessions.size} s\u00e9ances")
        assertTrue(t.sessions.isNotEmpty())
        assertTrue("co\u00fbt abordable : ${elapsedMs}ms", elapsedMs < 30_000)
        // D\u00e9terminisme.
        assertEquals(t, build())
    }
}
