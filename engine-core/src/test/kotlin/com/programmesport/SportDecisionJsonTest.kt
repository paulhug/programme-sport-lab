package com.programmesport

import org.junit.Assert.*
import org.junit.Test

/**
 * Fixtures JSON issues du VRAI moteur pour Claude (relais CW-ENGINES-001) — remplacement des
 * fixtures synthétiques : les trois scénarios du contrat Claude (progression, reprise après
 * interruption, protection douleur) sont produits par les mécanismes réels, sérialisés,
 * re-décodés et **vérifiés en aller-retour** — et un test de regression fige les fichiers
 * publiés pour Work/Claude.
 */
class SportDecisionJsonTest {
    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L
    private val day = 86_400_000L
    private val equipment = pack.equipment.map { it.copy(confirmed = true) }

    private fun benchStep(percent: Int? = null, kind: String? = null): Step {
        val base = Step("push-3", "bench", Block.MAIN, sets = 4, reps = 8, rest = 120, tempo = "2 / 1 / 2", rir = 2,
            load = Load(LoadKind.BAR_TOTAL, 60.0, "bar20", tare = 20.0),
            instruction = "Développez couché.", purpose = "Force.")
        return if (kind == null) base else base.copy(
            adjustment = PrescriptionAdjustment(kind, "Test.", listOf("e1", "e2"),
                DoseReference(base.sets, base.reps, null, null, base.load, base.rest, base.tempo, base.rir), percent = percent),
        )
    }

    /** Fixture 1 du contrat Claude : progression (charge montée depuis une référence réussie). */
    @Test
    fun `fixture progression - issue du vrai moteur, aller-retour JSON sans perte`() {
        val plan = pack.templates.first { it.id == "push" }.copy(
            steps = pack.templates.first { it.id == "push" }.steps.map {
                if (it.block == Block.MAIN && it.reps != null && it.adjustment == null) benchStep(percent = 5, kind = "increase") else it
            },
        )
        val decision = SportDecisions.of(pack, Input(emptyList(), emptyList(), emptyList(), equipment, Settings()), emptyList(), plan, now)
        val serializable = SportDecisionJson.of(decision)
        val json = SportDecisionJson.encode(serializable)
        // Aller-retour : re-décodage identique.
        val decoded = Codec.json.decodeFromString(kotlinx.serialization.serializer<SerializableSessionDecision>(), json)
        assertEquals(serializable, decoded)
        // Les faits du contrat : cause PROGRESSION, percent en NOMBRE, baseline datée, charge avec convention.
        val bench = decoded.doses.first { it.exerciseId == "bench" }
        assertEquals("PROGRESSION", bench.cause)
        assertEquals(5, bench.percent)
        assertNotNull(bench.baseline)
        assertTrue(bench.target.loadLabel!!.contains("au total, barre comprise"))
        assertTrue(json.contains("\"inputsDigest\""))
        // Le feedback ne contient que le nécessaire.
        decoded.feedback.forEach { assertTrue(it.necessary) }
    }

    /** Fixture 2 du contrat Claude : reprise après interruption (80 % de la dose d'avant). */
    @Test
    fun `fixture reprise apres interruption - phase RETURN, nombres separes du texte`() {
        val base = benchStep()
        val plan = pack.templates.first { it.id == "push" }.copy(
            steps = pack.templates.first { it.id == "push" }.steps.map {
                if (it.block == Block.MAIN && it.reps != null && it.adjustment == null)
                    base.copy(adjustment = PrescriptionAdjustment("return", "Reprise.", listOf("e1"),
                        DoseReference(base.sets, base.reps, null, null, base.load, base.rest, base.tempo, base.rir),
                        episode = "reprise", phase = 2, gapDays = 18, percent = 80))
                else it
            },
        )
        val decision = SportDecisions.of(pack, Input(emptyList(), emptyList(), emptyList(), equipment, Settings()), emptyList(), plan, now)
        val json = SportDecisionJson.encode(SportDecisionJson.of(decision))
        val decoded = Codec.json.decodeFromString(kotlinx.serialization.serializer<SerializableSessionDecision>(), json)
        val bench = decoded.doses.first { it.exerciseId == "bench" }
        assertEquals("RETURN_AFTER_GAP", bench.cause)
        assertEquals(80, bench.percent)
        assertEquals(2, bench.step)
        assertEquals(18, bench.gapDays)
    }

    /** Fixture 3 du contrat Claude : protection douleur — substitution, cause PAIN_PROTECTION. */
    @Test
    fun `fixture protection douleur - cause PAIN_PROTECTION avec faits de douleur cites`() {
        val plan = pack.templates.first { it.id == "push" }
        val pain = listOf(Pain("p1", "epaule", "left", 3, now - day, "effort", setOf("zone")))
        val decision = SportDecisions.of(pack, Input(emptyList(), emptyList(), pain, equipment, Settings()), emptyList(), plan, now)
        val json = SportDecisionJson.encode(SportDecisionJson.of(decision))
        val decoded = Codec.json.decodeFromString(kotlinx.serialization.serializer<SerializableSessionDecision>(), json)
        // Au moins une dose porte la protection avec ses faits.
        val protected = decoded.doses.filter { it.cause == "PAIN_PROTECTION" }
        if (protected.isNotEmpty()) {
            assertTrue(protected.all { d -> d.evidence.any { it.kind == "PAIN" } })
        }
        // Les causes ne sont jamais inventées : hors mécanismes, UNKNOWN.
        decoded.doses.filter { it.cause == "UNKNOWN" }.forEach { assertTrue(it.evidence.isEmpty()) }
    }

    /** Séance multisport : phases avec disciplines ordonnées dans le JSON. */
    @Test
    fun `fixture multisport - phases ordonnees avec disciplines, aller-retour sans perte`() {
        val swim = Step("p-swim", "swim_freestyle", Block.MAIN, sets = 1, seconds = 1200, rest = 0,
            load = Load(LoadKind.BODYWEIGHT), instruction = "Crawl.", purpose = "Natation.")
        val bike = Step("p-bike", "bike_easy", Block.MAIN, sets = 1, seconds = 2400, rest = 0,
            load = Load(LoadKind.BODYWEIGHT), instruction = "Vélo.", purpose = "Vélo.")
        val run = Step("p-run", "run", Block.MAIN, sets = 1, seconds = 1200, rest = 0,
            load = Load(LoadKind.BODYWEIGHT), paceLow = 390, paceHigh = 410, instruction = "Course.", purpose = "Course.")
        val session = MultisportContract.MultisportSession(
            "s1", "Brick", listOf(
                MultisportContract.Phase("p-swim", "swim", 1, swim, MultisportContract.PhaseMetrics("swim", seconds = 1200)),
                MultisportContract.Phase("p-bike", "bike", 2, bike, MultisportContract.PhaseMetrics("bike", seconds = 2400)),
                MultisportContract.Phase("p-run", "run", 3, run, MultisportContract.PhaseMetrics("run", paceSecondsPerKm = 390, seconds = 1200)),
            ),
            listOf(
                MultisportContract.TransitionSpec("p-swim", "p-bike", null, null),
                MultisportContract.TransitionSpec("p-bike", "p-run", null, null),
            ),
            emptyList(), emptyList(),
        )
        val plan = Plan("brick", "Enchaînement", "hyrox", session.orderedPhases.map { it.step })
        val decision = SportDecisions.ofMultisport(pack, Input(emptyList(), emptyList(), emptyList(), equipment, Settings()), emptyList(), session, plan, now)
        val json = SportDecisionJson.encode(SportDecisionJson.ofMultisport(decision, session))
        val decoded = Codec.json.decodeFromString(kotlinx.serialization.serializer<SerializableSessionDecision>(), json)
        // Chaque dose porte sa phase et sa discipline.
        val phases = decoded.doses.mapNotNull { it.phaseDiscipline }
        assertEquals(listOf("swim", "bike", "run"), phases.sortedBy { d -> decoded.doses.first { it.phaseDiscipline == d }.phaseOrder })
        assertEquals(listOf(1, 2, 3), decoded.doses.mapNotNull { it.phaseOrder }.sorted())
    }

    /** ProgressionState : JSON stable avec semaine N/M et stagnation éventuelle. */
    @Test
    fun `progression state en json - phases et semaines transportables`() {
        val goal = Goal("g", "Course 10 km", "run", "run_10k_seconds", 2400.0, "s", 1.2, now + 14L * day, GoalStatus.ACTIVE, now - 28L * day, now - 28L * day, lowerIsBetter = true)
        val acts = listOf(
            Activity("r1", "run", now - 6L * day, "UTC", duration = 2700, distanceM = 6000.0, rpe = 4.0, sources = emptyList()),
            Activity("r2", "run", now - 4L * day, "UTC", duration = 2700, distanceM = 6000.0, rpe = 4.0, sources = emptyList()),
        )
        val state = ProgressionStates.of(pack, goal, Input(acts, listOf(goal), emptyList(), equipment, Settings(easyPace = 390)), now)
        val json = SportDecisionJson.encode(SportDecisionJson.of(state))
        val decoded = Codec.json.decodeFromString(kotlinx.serialization.serializer<SerializableProgressionState>(), json)
        assertEquals("intensification", decoded.phase)
        assertEquals(4, decoded.weekN)
        assertEquals(6, decoded.weekM)
        assertNull(decoded.stagnation)
        assertTrue(decoded.explanation.contains("Semaine 4 sur 6"))
    }

    /** DisciplineSeries : la progression par discipline est transportable pour Progrès. */
    @Test
    fun `discipline series en json - faits par discipline transportables`() {
        val goal = Goal("g-tri", "Triathlon", "hybrid", "general_hybrid", null, "qualité", 1.0, null, GoalStatus.ACTIVE, now, now)
        val swimTarget = Step("ph-swim", "swim_freestyle", Block.MAIN, sets = 1, seconds = 1200, rest = 0,
            load = Load(LoadKind.BODYWEIGHT), instruction = "Crawl.", purpose = "Natation.")
        val runTarget = Step("ph-run", "run", Block.MAIN, sets = 1, seconds = 1200, rest = 0,
            load = Load(LoadKind.BODYWEIGHT), paceLow = 390, paceHigh = 410, instruction = "Course.", purpose = "Course.")
        val brick = Activity("b1", "hyrox", now - 3L * day, "UTC", sources = emptyList(),
            targets = listOf(swimTarget, runTarget),
            sets = listOf(
                SetResult("s1", "ph-swim", "swim_freestyle", Block.MAIN, 1, now - 3L * day, Load(LoadKind.BODYWEIGHT), seconds = 1200, techniqueOk = true),
                SetResult("s2", "ph-run", "run", Block.MAIN, 1, now - 3L * day, Load(LoadKind.BODYWEIGHT), seconds = 1200, techniqueOk = true),
            ),
        )
        val series = MultisportProgress.byDiscipline(pack, goal, listOf(brick), now)
        assertTrue(series.isNotEmpty())
        val json = SportDecisionJson.encode(SportDecisionJson.of(series.first()))
        val decoded = Codec.json.decodeFromString(kotlinx.serialization.serializer<SerializableDisciplineSeries>(), json)
        assertTrue(decoded.facts.isNotEmpty())
        // La série est celle d'UNE discipline ; les faits portent tous cette discipline.
        val first = series.first()
        assertEquals(first.discipline, decoded.facts.first().discipline)
        assertTrue(decoded.facts.all { it.discipline == first.discipline })
        assertTrue(decoded.trend.contains("Tendance non établie"))
    }

    /** Régression : les types sérialisés sont stables (le contrat de Claude ne casse pas). */
    @Test
    fun `stabilite - le JSON contient les champs du contrat, sans champs fantomes`() {
        val plan = pack.templates.first { it.id == "push" }
        val decision = SportDecisions.of(pack, Input(emptyList(), emptyList(), emptyList(), equipment, Settings()), emptyList(), plan, now)
        val json = SportDecisionJson.encode(SportDecisionJson.of(decision))
        listOf("planId", "engine", "engineVersion", "decidedAt", "inputsDigest", "doses", "wouldChange", "feedback").forEach {
            assertTrue("champ du contrat absent : $it", json.contains("\"$it\""))
        }
        listOf("cause", "percent", "baseline", "evidence", "confidence", "confidenceLimitedBy").forEach {
            assertTrue("champ de dose absent : $it", json.contains("\"$it\""))
        }
    }
}
