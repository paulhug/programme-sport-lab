package com.programmesport

import org.junit.Assert.*
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

/**
 * MIROIR EXACT du banc Work (tools/lab-compatibility/SportCounterexamples.kt, campagne J/O,
 * blob e680d0c7) exécuté comme suite JUnit contre le HEAD courant — chaque invariant du
 * banc devient une assertion indépendante. Les faits (fixtures) sont identiques au banc :
 * mêmes dates, mêmes valeurs. Si Work rejoue son banc, chaque case doit rendre passed=true.
 * Le test rouge historique O (« seance multisport ») est également couvert ci-dessous par
 * la même logique que SportDecisionsTest (dose par phase, aucune cause fabriquée).
 */
class WorkCounterexamplesMirrorTest {

    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L
    private val day = 86_400_000L

    private val goal = Goal("g", "10 km", "run", "run_10k_seconds", 2400.0, "s", 1.2, null,
        GoalStatus.ACTIVE, now - 90 * day, now - 90 * day, lowerIsBetter = true)
    private val step = Step("bench-work", "bench", Block.MAIN, 3, reps = 8,
        load = Load(LoadKind.BODYWEIGHT), rest = 60, rir = 3, instruction = "Fixture", purpose = "Fixture")

    private fun row(at: Long) = SetResult("row", "bench-work", "bench", Block.MAIN, 1, at, step.load,
        reps = 8, rir = 3, techniqueOk = true)
    private val early = Activity("early", "strength", now - 4 * day, "UTC", duration = 900,
        sources = emptyList(), sets = listOf(row(now - 4 * day)), targets = listOf(step))
    private val late = early.copy(id = "late", at = now - day, sets = listOf(row(now - day).copy(id = "row-late")))
    private val pain = Pain("pain", "epaule", "left", 3, now - 2 * day, "effort", setOf("zone"))
    private val equipment = Equipment("fixture", "Fixture", LoadKind.PAIR, values = listOf(10.0, 15.0), confirmed = true)
    private val base = Input(listOf(early, late), listOf(goal), listOf(pain), listOf(equipment), Settings(easyPace = 390))
    private val test = TestResult("test", "run_10k_seconds", 3000.0, now - day, true, true)

    private fun digest(input: Input = base, tests: List<TestResult> = listOf(test)) =
        SportDecisions.inputsDigest(pack, input, tests, now)
    private val original = digest()

    private fun changeRow(transform: (SetResult) -> SetResult) =
        base.copy(activities = listOf(early.copy(sets = early.sets.map(transform)), late))

    // ---------- digest : invariants J ----------

    @Test
    fun `digest same_inputs - determinisme`() {
        assertEquals(original, digest())
    }

    @Test
    fun `digest recorded_distance_control`() {
        assertNotEquals(original, digest(base.copy(activities = listOf(early.copy(distanceM = 500.0), late))))
    }

    @Test
    fun `digest goal_target`() {
        assertNotEquals(original, digest(base.copy(goals = listOf(goal.copy(target = 2700.0)))))
    }

    @Test
    fun `digest goal_priority`() {
        assertNotEquals(original, digest(base.copy(goals = listOf(goal.copy(priority = 2.0)))))
    }

    @Test
    fun `digest pain_resolved`() {
        assertNotEquals(original, digest(base.copy(pain = listOf(pain.copy(status = "resolved")))))
    }

    @Test
    fun `digest pain_expiry`() {
        assertNotEquals(original, digest(base.copy(pain = listOf(pain.copy(until = now - day)))))
    }

    @Test
    fun `digest pain_red_flag`() {
        assertNotEquals(original, digest(base.copy(pain = listOf(pain.copy(redFlag = true)))))
    }

    @Test
    fun `digest equipment_values`() {
        assertNotEquals(original, digest(base.copy(equipment = listOf(equipment.copy(values = listOf(12.0, 18.0))))))
    }

    @Test
    fun `digest easy_pace`() {
        assertNotEquals(original, digest(base.copy(settings = base.settings.copy(easyPace = 450))))
    }

    @Test
    fun `digest row_technique`() {
        assertNotEquals(original, digest(changeRow { it.copy(techniqueOk = false) }))
    }

    @Test
    fun `digest row_rir`() {
        assertNotEquals(original, digest(changeRow { it.copy(rir = 1) }))
    }

    @Test
    fun `digest row_laterality`() {
        assertNotEquals(original, digest(changeRow { it.copy(perSide = true) }))
    }

    @Test
    fun `digest original_prescription`() {
        assertNotEquals(original, digest(base.copy(activities = listOf(early.copy(targets = listOf(step.copy(reps = 10))), late))))
    }

    @Test
    fun `digest activity_context`() {
        assertNotEquals(original, digest(base.copy(activities = listOf(early.copy(context = "illness"), late))))
    }

    @Test
    fun `digest test_respected et test_protocol`() {
        assertNotEquals(original, digest(tests = listOf(test.copy(respected = false))))
        assertNotEquals(original, digest(tests = listOf(test.copy(protocol = "other-protocol"))))
    }

    // ---------- baseline / evidence : invariants J ----------

    private val baseline = DoseReference(step.sets, step.reps, load = step.load, rest = step.rest, rir = 3)
    private val adjusted = step.copy(adjustment = PrescriptionAdjustment("increase", "Fixture", listOf(early.id), baseline, percent = 5))
    private val safeInput = base.copy(pain = emptyList())

    @Test
    fun `baseline laterality_is_not_rir - bilaterale malgré RIR=3`() {
        val dose = SportDecisions.of(pack, safeInput, listOf(test), Plan("plan", "Fixture", "strength", listOf(adjusted)), now).doses.single()
        assertEquals(step.perSide, dose.baseline?.perSide)
        assertFalse("RIR=3 ne doit jamais devenir perSide=true", dose.baseline?.perSide == true && step.perSide == false)
    }

    @Test
    fun `evidence recorded_date - la preuve porte la date reelle de early`() {
        val dose = SportDecisions.of(pack, safeInput, listOf(test), Plan("plan", "Fixture", "strength", listOf(adjusted)), now).doses.single()
        assertEquals(early.at, dose.evidence.single().at)
    }

    @Test
    fun `baseline date_matches_cited_activity - baselineAt = date de l'activite citee`() {
        val dose = SportDecisions.of(pack, safeInput, listOf(test), Plan("plan", "Fixture", "strength", listOf(adjusted)), now).doses.single()
        assertEquals(early.at, dose.baselineAt)
    }

    @Test
    fun `control real_exposures - deux expositions reelles`() {
        assertEquals(2, ExerciseProgress.exposures(base.activities, "bench", now).size)
    }

    // ---------- cause / evidence douleur : invariants J ----------

    @Test
    fun `cause must_not_invent_protection - un refus d'etape inchangee n'est pas PAIN_PROTECTION`() {
        val redFlag = pain.copy(redFlag = true)
        val expired = pain.copy(id = "expired", at = now - 30 * day, until = now - day)
        val restrictedInput = base.copy(pain = listOf(redFlag, expired))
        val engine = Engine(pack, Clock.fixed(Instant.ofEpochMilli(now), ZoneOffset.UTC))
        val refused = engine.stepSafetyErrors(step, restrictedInput, false).isNotEmpty()
        assertTrue("controle Work : le moteur doit refuser l'effort inchangé sous red flag", refused)
        val unsafeDose = SportDecisions.of(pack, restrictedInput, emptyList(), Plan("unsafe", "Fixture", "strength", listOf(step)), now).doses.single()
        assertTrue(
            "un refus d'étape inchangée ne peut pas être décrit comme PAIN_PROTECTION",
            !refused || unsafeDose.cause != SportDecisions.DoseCause.PAIN_PROTECTION,
        )
    }

    @Test
    fun `evidence excludes_expired_pain - la douleur expiree n'est pas citee`() {
        val redFlag = pain.copy(redFlag = true)
        val expired = pain.copy(id = "expired", at = now - 30 * day, until = now - day)
        val restrictedInput = base.copy(pain = listOf(redFlag, expired))
        val unsafeDose = SportDecisions.of(pack, restrictedInput, emptyList(), Plan("unsafe", "Fixture", "strength", listOf(step)), now).doses.single()
        assertTrue(unsafeDose.evidence.none { it.id == expired.id })
    }

    // ---------- multisport : invariant J + test rouge O ----------

    @Test
    fun `multisport repeated_phase_identity - la troisieme dose reference la phase 3`() {
        val phases = listOf("run", "bike", "run").mapIndexed { index, discipline ->
            val phaseStep = step.copy(id = "phase-" + (index + 1),
                exercise = if (discipline == "run") "run" else "bike_easy",
                sets = 1, reps = null, seconds = 1200, rest = 0, rir = null)
            MultisportContract.Phase(phaseStep.id, discipline, index + 1, phaseStep,
                MultisportContract.PhaseMetrics(discipline, seconds = 1200))
        }
        val session = MultisportContract.MultisportSession("chain", "run/bike/run", phases, emptyList(), emptyList(), emptyList())
        val multi = SportDecisions.ofMultisport(pack, safeInput, emptyList(), session,
            Plan("chain", "Fixture", "hyrox", phases.map { it.step }), now)
        assertTrue(
            "la troisième dose doit référencer Phase 3, pas Phase 1 (identité par Step.id)",
            multi.doses[2].confidenceLimitedBy.any { it.contains("Phase 3") },
        )
    }

    // ---------- progression : invariants J ----------

    private fun run(id: String, days: Long, duration: Long?, distance: Double = 10000.0) =
        Activity(id, "run", now - days * day, "UTC", duration = duration, distanceM = distance, sources = emptyList())

    private fun state(acts: List<Activity>) = ProgressionStates.of(pack, goal, safeInput.copy(activities = acts), now)

    @Test
    fun `progress faster_fixed_distance - un 10 km de plus en plus rapide n'est JAMAIS stagnant`() {
        val faster = listOf(run("f1", 40, 4000), run("f2", 30, 3900), run("f3", 20, 3800), run("f4", 2, 3700))
        assertNull(state(faster).stagnation)
    }

    @Test
    fun `progress incomparable_distances - pas de stagnation entre distances non comparables`() {
        val variable = listOf(run("v1", 40, 3600, 12000.0), run("v2", 25, 1800, 6000.0), run("v3", 2, 1200, 4000.0))
        assertNull(state(variable).stagnation)
    }

    @Test
    fun `progress filtered_date_identity - la date identifie d2 (premier fait du plateau)`() {
        val missing = listOf(run("missing", 55, null), run("d1", 45, 2000), run("d2", 35, 3000), run("d3", 20, 2900), run("d4", 2, 2800))
        val sparse = state(missing).stagnation
        assertTrue(
            "si le moteur rapporte un plateau de durées, la date doit identifier d2",
            sparse == null || sparse.lastProgressAt == missing[2].at,
        )
    }

    // ---------- test rouge historique O (seance multisport) ----------

    @Test
    fun `O - seance multisport - chaque phase porte sa discipline, aucune cause fabriquee`() {
        val swim = Step("p-swim", "swim_freestyle", Block.MAIN, sets = 1, seconds = 1200, rest = 0,
            load = Load(LoadKind.BODYWEIGHT), instruction = "Crawl.", purpose = "Natation.")
        val bike = Step("p-bike", "bike_easy", Block.MAIN, sets = 1, seconds = 2400, rest = 0,
            load = Load(LoadKind.BODYWEIGHT), instruction = "Vélo.", purpose = "Vélo.")
        val runStep = Step("p-run", "run", Block.MAIN, sets = 1, seconds = 1200, rest = 0,
            load = Load(LoadKind.BODYWEIGHT), paceLow = 390, paceHigh = 410, instruction = "Course.", purpose = "Course.")
        val session = MultisportContract.MultisportSession(
            "s1", "Brick",
            listOf(
                MultisportContract.Phase("p-swim", "swim", 1, swim, MultisportContract.PhaseMetrics("swim", seconds = 1200)),
                MultisportContract.Phase("p-bike", "bike", 2, bike, MultisportContract.PhaseMetrics("bike", seconds = 2400)),
                MultisportContract.Phase("p-run", "run", 3, runStep, MultisportContract.PhaseMetrics("run", paceSecondsPerKm = 390, seconds = 1200)),
            ),
            listOf(
                MultisportContract.TransitionSpec("p-swim", "p-bike", null, null),
                MultisportContract.TransitionSpec("p-bike", "p-run", null, null),
            ),
            emptyList(), emptyList(),
        )
        val plan = Plan("brick", "Enchaînement", "hyrox", session.orderedPhases.map { it.step })
        val decision = SportDecisions.ofMultisport(pack, base, emptyList(), session, plan, now)
        assertEquals(3, decision.doses.size)
        assertTrue(decision.doses.any { it.confidenceLimitedBy.any { l -> l.contains("Phase 1") && l.contains("swim") } })
        assertTrue(decision.doses.any { it.confidenceLimitedBy.any { l -> l.contains("Phase 2") && l.contains("bike") } })
        assertTrue(decision.doses.any { it.confidenceLimitedBy.any { l -> l.contains("Phase 3") && l.contains("run") } })
        assertTrue("aucune cause fabriquée : sans mécanisme, UNKNOWN", decision.doses.all { it.cause == SportDecisions.DoseCause.UNKNOWN })
    }
}
