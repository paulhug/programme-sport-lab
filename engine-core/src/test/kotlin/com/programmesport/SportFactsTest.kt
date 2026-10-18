package com.programmesport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * CW-ENGINES-002 — les motifs typés ne se lisent pas dans la phrase française.
 * Les phrases historiques restent ; les codes, les nombres et les remèdes sont posés
 * au moment de la décision. Aucune charge, allure ou politique HYROX n'est inventée.
 */
class SportFactsTest {
    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L
    private val day = 86_400_000L

    private fun goal(id: String = "run", quality: String = "run") =
        Goal(id, id, quality, if (quality == "hybrid") "general_hybrid" else "run_5k_seconds", null, "s", 1.0, now + 60 * day, GoalStatus.ACTIVE, now, now)

    private fun input(
        activities: List<Activity> = emptyList(),
        goals: List<Goal> = listOf(goal()),
        pain: List<Pain> = emptyList(),
        equipment: List<Equipment> = pack.equipment.map { it.copy(confirmed = true) },
        easyPace: Int? = 390,
        declined: Boolean = false,
        live: Boolean = false,
    ) = Input(
        activities, goals, pain, equipment,
        Settings(easyPace = easyPace), emptyList(), declined, live, emptyList(),
    )

    private fun request(
        kind: SessionKind,
        minutes: Int,
        runKind: RunSessionsOnDemand.Kind? = null,
        multisportKind: MultisportOnDemand.MultisportSessionKind? = null,
        sessionEquipment: Set<String> = emptySet(),
    ) = SessionOnDemandRequest(
        kind, minutes, false, false, null, runKind, multisportKind, sessionEquipment, emptySet(), now,
    )

    private fun activity(sport: String, minutes: Long, at: Long = now - 2 * day) = Activity(
        "a-$sport-$minutes-$at", sport, at, "normal", duration = minutes * 60,
        sources = listOf(Source(Origin.MANUAL, "journal", at = at)),
    )

    private fun leger(at: Long): TestResult {
        val p = pack.tests.first { it.id == "leger_20m" }
        val s = ShuttleBenchmark.result(6, 9)
        return TestResult(
            "ll-$at", p.id, s.total.toDouble(), at, true, true, attempt = "ll-$at", context = "standardized",
            version = p.version, seconds = (s.total * 20.0 / ShuttleBenchmark.speed(6)),
            distanceM = s.total * 20.0, lowerIsBetter = false,
            shuttle = s, audio = ShuttleBenchmark.VERSION,
            conditions = BenchmarkConditions("Gymnase", warmupDose = 2, sound = true, audioVersion = ShuttleBenchmark.VERSION),
        )
    }

    @Test
    fun `same french sentence does not decide the code — live and declined`() {
        val live = SessionOnDemand.propose(pack, input(live = true), now, request(SessionKind.STRENGTH, 45))
        val declined = SessionOnDemand.propose(pack, input(declined = true), now, request(SessionKind.STRENGTH, 45))
        assertEquals(live.blockers, declined.blockers)
        assertEquals(1, live.blockers.size)
        assertEquals(SportFacts.RefusalCode.SESSION_LIVE, live.facts.refusals.single().code)
        assertEquals(SportFacts.RefusalCode.SESSION_DECLINED_TODAY, declined.facts.refusals.single().code)
        assertEquals(SportFacts.Remedy.FINISH_OR_INTERRUPT_LIVE, SportFacts.action(live.facts.refusals.single()))
        assertEquals(SportFacts.Remedy.NONE, SportFacts.action(declined.facts.refusals.single()))
        val rewritten = live.facts.refusals.single().copy(legacyText = "formulation entièrement différente")
        assertEquals(live.facts.refusals.single().code, rewritten.code)
        assertEquals(SportFacts.action(live.facts.refusals.single()), SportFacts.action(rewritten))
    }

    @Test
    fun `absent and unusable vma share the french and not the code`() {
        val kind = RunSessionsOnDemand.Kind.TEMPO
        val absent = RunSessionsOnDemand.build(pack, input(), emptyList(), now, kind, 45)
        val stale = RunSessionsOnDemand.build(pack, input(), listOf(leger(now - 40 * day)), now, kind, 45)
        assertNull(absent.plan)
        assertNull(stale.plan)
        assertEquals(absent.blockers, stale.blockers)
        assertTrue(absent.blockers.any { it.contains("Luc Léger") })
        assertEquals(SportFacts.RefusalCode.VMA_ABSENT, absent.facts.refusals.single().code)
        assertEquals(SportFacts.RefusalCode.VMA_UNUSABLE, stale.facts.refusals.single().code)
        assertEquals("ll-${now - 40 * day}", stale.facts.refusals.single().referenceId)
        assertEquals(now - 40 * day, stale.facts.refusals.single().referenceAt)
        assertNull(absent.facts.refusals.single().referenceId)
        assertEquals(SportFacts.Remedy.TAKE_LUC_LEGER_OR_COOPER, absent.facts.refusals.single().remedy)
        val usable = RunSessionsOnDemand.build(pack, input(), listOf(leger(now - 3 * day)), now, kind, 45)
        assertNotNull(usable.plan)
        assertTrue(usable.facts.refusals.none { it.code == SportFacts.RefusalCode.VMA_ABSENT || it.code == SportFacts.RefusalCode.VMA_UNUSABLE })
    }

    @Test
    fun `pain blocks before a missing vma is even considered`() {
        val pain = listOf(Pain("p", "genou", "central", 3, now, "course", setOf("no_run")))
        val report = RunSessionsOnDemand.build(
            pack, input(pain = pain), emptyList(), now, RunSessionsOnDemand.Kind.SHORT_INTERVALS, 40,
        )
        assertNull(report.plan)
        assertEquals(listOf(SportFacts.RefusalCode.PAIN_OR_RESTRICTION), report.facts.refusals.map { it.code }.distinct())
        assertTrue(report.blockers.any { it.contains("restriction active") })
    }

    @Test
    fun `forty five minute walk is admitted at thirty without reading the notice`() {
        val proposal = SessionOnDemand.propose(pack, input(), now, request(SessionKind.WALK, 45))
        assertTrue(proposal.blockers.joinToString(" | "), proposal.blockers.isEmpty())
        val duration = proposal.facts.duration!!
        assertEquals(45, duration.requestedMinutes)
        assertEquals(30 * 60, duration.mainWorkSeconds)
        assertEquals(SportFacts.DurationCause.PRUDENT_WITHOUT_HISTORY, duration.cause)
        assertEquals(SportFacts.Limitation.PRUDENT_START, duration.limitation)
        assertNull(duration.referenceId)
        assertNull(duration.referenceAt)
        assertNull(duration.referenceOrigin)
        assertNull(duration.factor)
        assertFalse(duration.needsOneTimeConfirmation)
        assertEquals(Coach.estimateMinutes(proposal.plan!!.plan), duration.engineMinutes)
        assertEquals(30 * 60, proposal.plan!!.plan.steps.first { it.block == Block.MAIN }.seconds)
    }

    @Test
    fun `demonstrated walk keeps the reference and its origin`() {
        val done = activity("walk", 20)
        val proposal = SessionOnDemand.propose(pack, input(activities = listOf(done)), now, request(SessionKind.WALK, 90))
        assertTrue(proposal.blockers.isEmpty())
        val duration = proposal.facts.duration!!
        assertEquals(90, duration.requestedMinutes)
        assertEquals(25 * 60, duration.mainWorkSeconds)
        assertEquals(SportFacts.DurationCause.DEMONSTRATED_FACTOR, duration.cause)
        assertEquals(1.25, duration.factor)
        assertEquals(done.id, duration.referenceId)
        assertEquals(done.at, duration.referenceAt)
        assertEquals(Origin.MANUAL, duration.referenceOrigin)
        assertEquals(SportFacts.Limitation.DEMONSTRATED_LEVEL, duration.limitation)
        assertFalse(duration.needsOneTimeConfirmation)
    }

    @Test
    fun `budget caps a long demonstrated walk`() {
        val proposal = SessionOnDemand.propose(
            pack, input(activities = listOf(activity("walk", 80))), now, request(SessionKind.WALK, 45),
        )
        val duration = proposal.facts.duration!!
        assertEquals(45, duration.requestedMinutes)
        assertEquals(33 * 60, duration.mainWorkSeconds)
        assertEquals(SportFacts.DurationCause.BUDGET_CAP, duration.cause)
        assertEquals(SportFacts.Limitation.BUDGET, duration.limitation)
    }

    @Test
    fun `unknown carried weight asks a one time confirmation and invents no kilograms`() {
        val proposal = SessionOnDemand.propose(pack, input(), now, request(SessionKind.RUCK, 45))
        assertTrue(proposal.blockers.isEmpty())
        val duration = proposal.facts.duration!!
        assertTrue(duration.needsOneTimeConfirmation)
        assertEquals(SportFacts.Limitation.UNKNOWN_CARRIED_WEIGHT, duration.limitation)
        assertNull(duration.carriedKg)
        val main = proposal.facts.steps.first { it.role == SportFacts.StepRole.WORK }
        assertNull(main.loadKg)
        assertEquals(LoadKind.BODYWEIGHT, main.loadKind)
    }

    @Test
    fun `too short a strength budget is a typed refusal with both durations`() {
        val proposal = SessionOnDemand.propose(pack, input(), now, request(SessionKind.STRENGTH, 10))
        assertNull(proposal.plan)
        val refusal = proposal.facts.refusals.single { it.code == SportFacts.RefusalCode.DURATION_TOO_SHORT }
        assertEquals(SportFacts.Remedy.ASK_LONGER_BUDGET, refusal.remedy)
        assertEquals(10, refusal.requestedMinutes)
        assertTrue(refusal.admissibleMinutes!! > 10)
        val duration = proposal.facts.duration!!
        assertEquals(10, duration.requestedMinutes)
        assertNull(duration.mainWorkSeconds)
        assertEquals(SportFacts.DurationCause.INSUFFICIENT_FOR_COMPLETE_SESSION, duration.cause)
        assertNotNull(duration.engineMinutes)
        assertTrue(proposal.blockers.any { it.contains("${refusal.admissibleMinutes}") })
    }

    @Test
    fun `steps keep their real role and do not gain a pace or a load`() {
        val proposal = SessionOnDemand.propose(pack, input(), now, request(SessionKind.WALK, 45))
        val steps = proposal.facts.steps
        assertTrue(steps.any { it.role == SportFacts.StepRole.WARMUP })
        assertTrue(steps.any { it.role == SportFacts.StepRole.WORK })
        assertTrue(steps.any { it.role == SportFacts.StepRole.COOLDOWN })
        val work = steps.single { it.role == SportFacts.StepRole.WORK }
        assertEquals(30 * 60, work.seconds)
        assertNull(work.paceLow)
        assertNull(work.paceHigh)
        assertNull(work.loadKg)
        assertNull(work.equipmentId)
        steps.forEach { step ->
            assertEquals(proposal.plan!!.plan.steps.first { it.id == step.stepId }.load.kg, step.loadKg)
            assertEquals(proposal.plan!!.plan.steps.first { it.id == step.stepId }.paceLow, step.paceLow)
        }
    }

    @Test
    fun `pool bike and swim intensity are typed without a second policy`() {
        val noPool = input(equipment = pack.equipment.map { if (it.id == "pool") it.copy(confirmed = false) else it.copy(confirmed = true) })
        val swim = SessionOnDemand.propose(pack, noPool, now, request(SessionKind.SWIM, 40))
        assertEquals(SportFacts.RefusalCode.POOL_UNCONFIRMED, swim.facts.refusals.first().code)
        assertEquals(SportFacts.Remedy.CONFIRM_SUPERVISED_POOL, swim.facts.refusals.first().remedy)
        assertTrue(swim.blockers.any { it.contains("bassin SURVEILLÉ") })

        val noBike = input(equipment = pack.equipment.map { if (it.id == "bike") it.copy(confirmed = false) else it.copy(confirmed = true) })
        val bike = SessionOnDemand.propose(pack, noBike, now, request(SessionKind.BIKE, 45))
        assertEquals(SportFacts.RefusalCode.EQUIPMENT_ABSENT, bike.facts.refusals.first().code)
        assertEquals(SportFacts.Remedy.CONFIRM_EQUIPMENT, bike.facts.refusals.first().remedy)

        val intervals = SessionOnDemand.propose(
            pack, input(), now,
            request(SessionKind.SWIM, 40, multisportKind = MultisportOnDemand.MultisportSessionKind.INTERVALS),
        )
        assertNull(intervals.plan)
        assertEquals(SportFacts.RefusalCode.INTENSITY_NOT_JUSTIFIED, intervals.facts.refusals.first().code)
        assertEquals(SportFacts.Remedy.CHOOSE_OTHER_DISCIPLINE, intervals.facts.refusals.first().remedy)
        assertTrue(intervals.facts.refusals.any { it.code == SportFacts.RefusalCode.CATALOGUE_GAP })
    }

    @Test
    fun `unknown equipment id is listed and does not refuse the session by itself`() {
        val proposal = SessionOnDemand.propose(
            pack, input(), now, request(SessionKind.MOBILITY, 20, sessionEquipment = setOf("not-a-real-bar")),
        )
        assertEquals(listOf("not-a-real-bar"), proposal.facts.unknownEquipmentIds)
        assertTrue(proposal.facts.oneTimeEquipmentConfirmation)
        assertTrue(proposal.facts.refusals.none { it.code == SportFacts.RefusalCode.EQUIPMENT_UNKNOWN })
        assertTrue(proposal.facts.refusals.none { it.code == SportFacts.RefusalCode.EQUIPMENT_ABSENT })
        assertTrue(proposal.notices.any { it.contains("not-a-real-bar") })
        assertTrue(proposal.blockers.joinToString(" | "), proposal.blockers.isEmpty())
    }

    @Test
    fun `hyrox without a hybrid goal stays refused and is not rewritten`() {
        assertEquals(SportFacts.HyroxOnDemandPolicy.REQUIRES_ACTIVE_HYBRID_GOAL, SportFacts.HYROX_ON_DEMAND)
        val report = HyroxPrograms.build(pack, input(goals = emptyList()), now)
        assertNull(report.plan)
        assertNull(report.facts.chain)
        assertEquals(true, report.facts.hyroxWithoutGoal)
        assertEquals(
            listOf("Définissez un objectif actif de qualité hybride (course + force alternées)."),
            report.blockers,
        )
        assertEquals(SportFacts.RefusalCode.GOAL_REQUIRED, report.facts.refusals.single().code)
        assertEquals(SportFacts.Remedy.CREATE_HYBRID_GOAL, report.facts.refusals.single().remedy)

        val onDemand = SessionOnDemand.propose(pack, input(goals = listOf(goal())), now, request(SessionKind.HYROX, 45))
        assertNull(onDemand.plan)
        assertEquals(true, onDemand.facts.hyroxWithoutGoal)
        assertTrue(onDemand.facts.refusals.any { it.code == SportFacts.RefusalCode.GOAL_REQUIRED })
        assertNull(onDemand.facts.chain)
    }

    @Test
    fun `hyrox plan is the existing session read as a chain, not a second engine`() {
        val report = HyroxPrograms.build(pack, input(goals = listOf(goal("hy", "hybrid"))), now)
        assertNotNull(report.blockers.joinToString(" | "), report.plan)
        val plan = report.plan!!
        val chain = report.facts.chain!!
        assertEquals(plan.id, chain.sessionId)
        val mains = plan.steps.filter { it.block == Block.MAIN }
        assertEquals(mains.map { it.id }, chain.phases.map { it.phaseId })
        assertTrue(chain.phases.map { it.discipline }.distinct().containsAll(listOf("run", "strength")))
        assertTrue(chain.transitions.all { it.plannedSeconds == null && it.basis == null })
        assertTrue(chain.warmup.all { it.block == Block.WARMUP })
        assertTrue(chain.cooldown.none { it.block == Block.MAIN })
        chain.phases.forEach { phase ->
            assertEquals(phase.step.paceLow?.takeIf { phase.discipline == "run" && it > 0 }, phase.metrics.paceSecondsPerKm)
            assertNull(phase.metrics.distanceM)
            assertNull(phase.metrics.watts)
            assertNull(phase.metrics.speedKmh)
        }
        val readings = report.facts.steps
        assertTrue(readings.any { it.role == SportFacts.StepRole.WARMUP })
        assertTrue(readings.any { it.role == SportFacts.StepRole.WORK })
        assertTrue(readings.any { it.role == SportFacts.StepRole.COOLDOWN })
        assertTrue(readings.any { it.role == SportFacts.StepRole.MOBILITY })
        assertTrue(readings.any { it.role == SportFacts.StepRole.CORE })
        readings.filter { it.exerciseId != "run" && it.role == SportFacts.StepRole.WORK }.forEach { station ->
            assertNull(station.paceLow)
            assertNull(station.paceHigh)
        }
        val run = readings.first { it.exerciseId == "run" && it.role == SportFacts.StepRole.WORK }
        assertNotNull(run.paceLow)
        assertNotNull(run.paceHigh)
        assertTrue(run.paceHigh!! >= run.paceLow!!)
    }

    @Test
    fun `a hike is not walk volume and a manual run can feed the long-run base`() {
        val hike = activity("hike", 50)
        val reading = SportFacts.hike(pack, hike, goal(), now)
        assertFalse(reading.countsAsWalkDemonstratedVolume)
        assertEquals(hike.id, reading.activityId)
        val walk = SportFacts.hike(pack, activity("walk", 50), null, now)
        assertTrue(walk.countsAsWalkDemonstratedVolume)

        val run = activity("run", 40)
        val feed = SportFacts.longRunFeed(run)
        assertEquals(40 * 60L, feed.admissibleSeconds)
        assertTrue(feed.feedsBaseIfLatest)
        assertFalse(feed.manualContinuousDeclaration)
        assertNull(SportFacts.longRunFeed(hike).admissibleSeconds)
    }

    @Test
    fun `rewriting the legacy text leaves the business decision unchanged`() {
        val first = SessionOnDemand.propose(pack, input(), now, request(SessionKind.WALK, 45))
        val second = SessionOnDemand.propose(pack, input(), now, request(SessionKind.WALK, 45))
        assertEquals(first.blockers, second.blockers)
        assertEquals(first.facts.duration, second.facts.duration)
        assertEquals(first.plan!!.plan.steps.map { it.seconds }, second.plan!!.plan.steps.map { it.seconds })
        val refusal = RunSessionsOnDemand.build(pack, input(), emptyList(), now, RunSessionsOnDemand.Kind.VMA, 40)
            .facts.refusals.single()
        assertEquals(refusal.code, refusal.copy(legacyText = refusal.legacyText.reversed()).code)
        assertEquals(refusal.remedy, refusal.copy(legacyText = "autre phrase").remedy)
    }
}
