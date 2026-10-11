package com.programmesport

import org.junit.Assert.*
import org.junit.Test

/**
 * Contrat multisport + BrickPrograms — réception du méga-mandat SPORT INTELLIGENCE 2027
 * (chantiers A/B) : phases ordonnées par discipline, transitions jamais inventées,
 * métriques propres à chaque discipline, aucune moyenne multisport, natation refusée
 * sans fiche (aucune extrapolation), pré-fatigue déclarée, aucun double comptage.
 */
class MultisportContractTest {
    private inline fun <reified T : Throwable> failsWith(block: () -> Unit) {
        try {
            block()
            fail("attendait ${T::class.simpleName}")
        } catch (e: T) {
            // attendu
        }
    }

    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L
    private val equipment = pack.equipment.map { it.copy(confirmed = true) }

    private fun goal() = Goal(
        "g", "Course · 10 km", "run", "run_10k_seconds", 2400.0, "s", 1.2, null, GoalStatus.ACTIVE, now, now, lowerIsBetter = true,
    )

    private fun input(goals: List<Goal> = listOf(goal()), settings: Settings = Settings(easyPace = 390)) =
        Input(emptyList(), goals, emptyList(), equipment, settings)

    // ——— Contrat : structures ———

    @Test
    fun `metriques par discipline - jamais converties, jamais melangees`() {
        val runMetrics = MultisportContract.PhaseMetrics("run", paceSecondsPerKm = 390, seconds = 1200)
        assertTrue("label: ${runMetrics.label()}", runMetrics.label().contains("6:30/km") && runMetrics.label().contains("20"))
        assertTrue(runMetrics.label().contains("6:30/km"))
        val swimMetrics = MultisportContract.PhaseMetrics("swim", paceSecondsPer100m = 150)
        assertTrue(swimMetrics.label().contains("2:30/100 m"))
        // Interdictions vérifiées par le constructeur :
        failsWith<IllegalArgumentException> { MultisportContract.PhaseMetrics("swim", paceSecondsPerKm = 390) }
        failsWith<IllegalArgumentException> { MultisportContract.PhaseMetrics("run", paceSecondsPer100m = 150) }
        failsWith<IllegalArgumentException> { MultisportContract.PhaseMetrics("run", speedKmh = 25.0) }
        failsWith<IllegalArgumentException> { MultisportContract.PhaseMetrics("run", watts = 200) }
        failsWith<IllegalArgumentException> { MultisportContract.PhaseMetrics("force_inconnue") }
    }

    @Test
    fun `transition - duree seulement si fondee, jamais inventee`() {
        val withBasis = MultisportContract.TransitionSpec("p1", "p2", plannedSeconds = 90, basis = "estimation déclarée par la personne")
        assertTrue(withBasis.label().contains("90s"))
        val unknown = MultisportContract.TransitionSpec("p1", "p2")
        assertTrue(unknown.label().contains("inconnue"))
        // Une durée sans base est refusée :
        failsWith<IllegalArgumentException> { MultisportContract.TransitionSpec("p1", "p2", plannedSeconds = 60) }
    }

    private fun phase(id: String, discipline: String, order: Int, seconds: Int = 1200) =
        MultisportContract.Phase(
            id, discipline, order,
            Step(id, if (discipline == "bike") "bike_easy" else "run", Block.MAIN, 1, seconds = seconds, rest = 0,
                load = Load(LoadKind.BODYWEIGHT), instruction = "Test.", purpose = "Phase."),
            MultisportContract.PhaseMetrics(discipline, seconds = seconds),
        )

    @Test
    fun `session - ordres stricts, au moins deux disciplines, phases non dupliquees`() {
        val session = MultisportContract.MultisportSession(
            "s1", "Brick", listOf(phase("p1", "bike", 1), phase("p2", "run", 2)), emptyList(), emptyList(), emptyList(),
        )
        assertEquals(listOf("p1", "p2"), session.orderedPhases.map { it.phaseId })
        assertEquals(2400, session.cumulativeWorkSeconds)
        // Ordres avec trou ou doublon : refusés.
        failsWith<IllegalArgumentException> {
            MultisportContract.MultisportSession("s2", "X", listOf(phase("p1", "bike", 1), phase("p2", "run", 3)), emptyList(), emptyList(), emptyList())
        }
        failsWith<IllegalArgumentException> {
            MultisportContract.MultisportSession("s3", "X", listOf(phase("p1", "bike", 1), phase("p1", "run", 2)), emptyList(), emptyList(), emptyList())
        }
        // Une seule discipline : ce n'est pas une séance multisport.
        failsWith<IllegalArgumentException> {
            MultisportContract.MultisportSession("s4", "X", listOf(phase("p1", "run", 1), phase("p2", "run", 2)), emptyList(), emptyList(), emptyList())
        }
    }

    @Test
    fun `swimrun - repetitions permises, phaseId uniques`() {
        // S,R,S,R : deux disciplines, quatre phases, répétitions légitimes (contrat : pas de limite).
        val phases = listOf(phase("s1", "swim", 1), phase("r1", "run", 2), phase("s2", "swim", 3), phase("r2", "run", 4))
        val session = MultisportContract.MultisportSession("sr", "Swimrun", phases, emptyList(), emptyList(), emptyList())
        assertEquals(4, session.phases.size)
        assertEquals(setOf("swim", "run"), MultisportContract.disciplinesContributing(session).toSet())
    }

    @Test
    fun `pre-fatigue - phase apres 60 min cumulees marquee enchainee`() {
        val longBike = phase("p1", "bike", 1, seconds = 3900)
        val runAfter = phase("p2", "run", 2, seconds = 1200)
        val session = MultisportContract.MultisportSession("s", "Brick long", listOf(longBike, runAfter), emptyList(), emptyList(), emptyList())
        assertTrue("phase course après 65 min de vélo : enchaînée", session.isChained(runAfter))
        val shortBike = phase("q1", "bike", 1, seconds = 1800)
        val runAfterShort = phase("q2", "run", 2, seconds = 1200)
        val sessionShort = MultisportContract.MultisportSession("s2", "Brick court", listOf(shortBike, runAfterShort), emptyList(), emptyList(), emptyList())
        assertFalse("phase course après 30 min : pas de marquage", sessionShort.isChained(runAfterShort))
    }

    // ——— Générateur BrickPrograms ———

    @Test
    fun `brick velo-course - phases ordonnees, allure de course chiffree, veloS en duree sans vitesse inventee`() {
        val report = BrickPrograms.build(pack, input(), now)
        val plan = report.plan ?: return fail("attendu un brick, blockers=${report.blockers}")
        val session = report.session ?: return fail("attendu une session multisport")
        assertEquals(listOf("bike", "run"), session.orderedPhases.map { it.discipline })
        val runPhase = session.orderedPhases.last()
        assertEquals(390, runPhase.step.paceLow)
        assertEquals("min/km : course uniquement", 390, runPhase.metrics.paceSecondsPerKm)
        // La phase vélo ne prescrit NI vitesse NI watts (aucune référence vélo) :
        val bikePhase = session.orderedPhases.first()
        assertNull(bikePhase.metrics.speedKmh)
        assertNull(bikePhase.metrics.watts)
        assertNull("pas de pace/km sur le vélo", bikePhase.metrics.paceSecondsPerKm)
        assertTrue(Validator(pack).errors(plan, equipment).isEmpty())
        // Transitions inconnues et dites :
        assertTrue(session.transitions.all { it.plannedSeconds == null })
        assertTrue(plan.reasons.any { it.contains("aucune valeur inventée") })
    }

    @Test
    fun `natation - desormais prescriptible en duree, jamais en allure inventee`() {
        val report = BrickPrograms.build(pack, input(), now, kind = BrickPrograms.Kind.SWIM_RUN)
        val session = requireNotNull(report.session) { "aquathlon attendu, blockers=${report.blockers}" }
        assertEquals(listOf("swim", "run"), session.orderedPhases.map { it.discipline })
        val swim = session.orderedPhases.first()
        assertNull("aucune allure min/100 m sans test natation", swim.metrics.paceSecondsPer100m)
        assertNull("aucune conversion vers min/km de course", swim.metrics.paceSecondsPerKm)
        assertEquals("poids du corps", LoadKind.BODYWEIGHT, swim.step.load.kind)
    }

    @Test
    fun `sans allure declaree - refus, jamais d'allure inventee`() {
        val report = BrickPrograms.build(pack, input(settings = Settings()), now)
        assertNull(report.plan)
        assertTrue(report.blockers.any { it.contains("allure") })
    }

    @Test
    fun `restriction course ou red flag - blocage, aucune seance dangereuse`() {
        val noRun = listOf(Pain("p", "genou", "left", null, now, "seance", setOf("no_run")))
        val report = BrickPrograms.build(pack, input().copy(pain = noRun), now)
        assertNull(report.plan)
        assertTrue(report.blockers.any { it.contains("course") })
        val redFlag = listOf(Pain("p2", "genou", "left", null, now, "seance", setOf("zone"), redFlag = true))
        val report2 = BrickPrograms.build(pack, input().copy(pain = redFlag), now)
        assertNull(report2.plan)
        assertTrue(report2.blockers.any { it.contains("alerte") })
    }

    @Test
    fun `velo non confirme - blocage explicite`() {
        val unconfirmed = equipment.map { if (it.id == "bike") it.copy(confirmed = false) else it }
        val report = BrickPrograms.build(pack, input().copy(equipment = unconfirmed), now)
        assertNull(report.plan)
        assertTrue(report.blockers.any { it.contains("Vélo") && it.contains("confirmez") })
    }

    @Test
    fun `reprise apres interruption - volume plafonne et dit, aucun rattrapage`() {
        val old = listOf(Activity("old", "run", now - 20L * 86_400_000L, "UTC", duration = 1800, distanceM = 5000.0, rpe = 4.0, sources = emptyList()))
        val report = BrickPrograms.build(pack, input().copy(activities = old), now)
        val plan = report.plan ?: return
        val text = plan.reasons.joinToString(" ")
        assertTrue(text.contains("plafonné") || text.contains("sans réduction"))
        assertTrue(text.contains("rattraper"))
        // Le volume reprise est ≤ au volume standard.
        val fresh = BrickPrograms.build(pack, input(), now).plan!!
        val freshWork = fresh.steps.filter { it.block == Block.MAIN }.sumOf { (it.seconds ?: 0) * it.sets }
        val reducedWork = plan.steps.filter { it.block == Block.MAIN }.sumOf { (it.seconds ?: 0) * it.sets }
        assertTrue("reprise $reducedWork ≤ pleine $freshWork", reducedWork <= freshWork)
    }

    @Test
    fun `duathlon - trois phases, ordres 1 a 3, aucune moyenne multisport`() {
        val report = BrickPrograms.build(pack, input(), now, kind = BrickPrograms.Kind.RUN_BIKE_RUN)
        val session = report.session ?: return
        assertEquals(listOf("run", "bike", "run"), session.orderedPhases.map { it.discipline })
        assertEquals(listOf(1, 2, 3), session.orderedPhases.map { it.order })
        // Chaque phase garde ses métriques propres ; aucune moyenne n'existe dans le modèle.
        assertTrue(report.plan!!.reasons.none { it.contains("allure moyenne") || it.contains("vitesse moyenne multisport") })
        // Phase course d'ouverture : pas enchaînée (première) ; phases suivantes vérifiées par le contrat.
        assertFalse(session.isChained(session.orderedPhases.first()))
    }

    @Test
    fun `determinisme - meme entree, meme brick`() {
        val a = BrickPrograms.build(pack, input(), now)
        val b = BrickPrograms.build(pack, input(), now)
        assertEquals(a.plan, b.plan)
        assertEquals(a.session, b.session)
    }

    // ——— Cycle C : triathlon réel, swimrun répété, composition libre ———

    @Test
    fun `triathlon complet - piscine confirmee, trois phases swim-bike-run, aucune allure natation inventee`() {
        val report = BrickPrograms.build(pack, input(), now, kind = BrickPrograms.Kind.TRIATHLON)
        val session = requireNotNull(report.session) { "triathlon attendu, blockers=${report.blockers}" }
        assertEquals(listOf("swim", "bike", "run"), session.orderedPhases.map { it.discipline })
        val swim = session.orderedPhases.first()
        assertEquals("swim_freestyle", swim.step.exercise)
        assertNull("aucune allure min/100 m sans test natation", swim.metrics.paceSecondsPer100m)
        assertEquals(1200, swim.step.seconds)
        assertTrue("Validator propre", Validator(pack).errors(report.plan!!, equipment).isEmpty())
        assertTrue(session.orderedPhases.none { it.metrics.paceSecondsPerKm != null && it.discipline != "run" })
    }

    @Test
    fun `piscine non confirmee - triathlon refuse avec raison, brick velo-course reste disponible`() {
        val noPool = equipment.map { if (it.id == "pool") it.copy(confirmed = false) else it }
        val tri = BrickPrograms.build(pack, input().copy(equipment = noPool), now, kind = BrickPrograms.Kind.TRIATHLON)
        assertNull(tri.plan)
        assertTrue(tri.blockers.any { it.contains("bassin") })
        val brick = BrickPrograms.build(pack, input().copy(equipment = noPool), now)
        assertNotNull("le brick sans natation reste prescriptible", brick.plan)
    }

    @Test
    fun `swimrun - quatre phases reparties natation-course, ordres 1 a 4`() {
        val report = BrickPrograms.build(pack, input(), now, kind = BrickPrograms.Kind.SWIMRUN)
        val session = requireNotNull(report.session) { "swimrun attendu, blockers=${report.blockers}" }
        assertEquals(listOf("swim", "run", "swim", "run"), session.orderedPhases.map { it.discipline })
        assertEquals(listOf(1, 2, 3, 4), session.orderedPhases.map { it.order })
        assertTrue(report.plan!!.reasons.any { it.contains("Swimrun : les phases natation-course se r\u00e9p\u00e8tent") })
    }

    @Test
    fun `composition libre - repetition et ordre quelconques`() {
        val report = BrickPrograms.build(pack, input(), now, kind = BrickPrograms.Kind.CUSTOM, customPhases = listOf("run", "swim", "run"))
        val session = requireNotNull(report.session) { "custom attendu, blockers=${report.blockers}" }
        assertEquals(listOf("run", "swim", "run"), session.orderedPhases.map { it.discipline })
    }

    @Test
    fun `composition invalide - une seule discipline ou discipline inconnue, refus propre`() {
        val one = BrickPrograms.build(pack, input(), now, kind = BrickPrograms.Kind.CUSTOM, customPhases = listOf("run", "run"))
        assertNull(one.plan)
        assertTrue(one.blockers.any { it.contains("au moins deux disciplines distinctes") })
        val unknown = BrickPrograms.build(pack, input(), now, kind = BrickPrograms.Kind.CUSTOM, customPhases = listOf("run", "parachute"))
        assertNull(unknown.plan)
        assertTrue(unknown.blockers.any { it.contains("Disciplines inconnues") })
    }

    @Test
    fun `restriction epaule - phase natation bloquee, raison ciblee`() {
        val shoulder = listOf(Pain("ps", "epaule", "left", null, now, "seance", setOf("zone")))
        val report = BrickPrograms.build(pack, input().copy(pain = shoulder), now, kind = BrickPrograms.Kind.TRIATHLON)
        assertNull(report.plan)
        assertTrue(report.blockers.any { it.contains("\u00e9paule") && it.contains("natation") })
    }

    @Test
    fun `realisation d'une phase - contribution au journal sans double comptage, correction sans progression`() {
        val swimTarget = Step("brick-0-swim", "swim_freestyle", Block.MAIN, sets = 1, seconds = 1200, rest = 0,
            load = Load(LoadKind.BODYWEIGHT), instruction = "Prescription.", purpose = "Phase natation.")
        val realized = Activity(
            "swim-act", "swim", now - 3L * 86_400_000L, "UTC", sources = emptyList(), targets = listOf(swimTarget),
            sets = listOf(SetResult("sr1", "brick-0-swim", "swim_freestyle", Block.MAIN, 1, now - 3L * 86_400_000L, Load(LoadKind.BODYWEIGHT), seconds = 1200, rpe = 5.0, techniqueOk = true)),
        )
        val exposures = ExerciseProgress.exposures(listOf(realized), "swim_freestyle", now)
        assertEquals("une seule exposition, pas de double comptage", 1, exposures.size)
        assertEquals("brick-0-swim", exposures.first().sets.first().step)
        assertTrue("avec prescription d'origine : rep\u00e8re complet", WorkReference.issues(exposures.first()).isEmpty())
        val corrected = realized.copy(sets = listOf(realized.sets.first().copy(seconds = 1800)))
        val exposuresCorrected = ExerciseProgress.exposures(listOf(corrected), "swim_freestyle", now)
        assertEquals(1800.0, exposuresCorrected.first().sets.first().seconds!!.toDouble(), 0.0)
    }

    @Test
    fun `activite multisport importee tardivement - date de realisation conservee, pas de transfert invente vers la course`() {
        val at = now - 60L * 86_400_000L
        val late = Activity("late", "swim", at, "UTC", duration = 1200, sources = emptyList())
        assertEquals(at, late.at)
        // Pour un objectif COURSE, une activité natation n'est pas une exposition pertinente :
        // aucun transfert natation→course n'est fabriqué ; la reprise reste à construire.
        val recovery = CoachRecovery.review(pack, input().copy(activities = listOf(late)), goal(), now)
        assertNull("aucune exposition course fabriquée depuis la natation", recovery.lastRelevantAt)
        assertEquals("Référence à construire", recovery.stage)
        val exposures = ExerciseProgress.exposures(listOf(late), "swim_freestyle", now)
        assertTrue("sans séries saisies, aucune exposition : absence n'est pas zéro", exposures.isEmpty())
    }
}
