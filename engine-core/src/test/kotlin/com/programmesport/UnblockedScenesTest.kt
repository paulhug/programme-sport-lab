package com.programmesport

import org.junit.Assert.*
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

/**
 * Contre-tests des scènes débloquées par les arbitrages Claude v1.2 :
 * D1 (ChainedPlan), D2 (PainEntryScene), D5 (CalendarScenes).
 * Règles éprouvées : durée inconnue jamais inventée, métrique par phase jamais
 * convertie, urgence en premier, intensité sans présélection, aucune séance
 * « manquée », heure uniquement si déclarée, replacement = proposition.
 */
class UnblockedScenesTest {

    private val zone = ZoneId.of("Europe/Paris")
    private val now = Instant.parse("2026-10-05T08:00:00Z").toEpochMilli()
    private val day = 86_400_000L

    // ---------------- D1 — ChainedPlan ----------------

    private fun multisportSession(): MultisportContract.MultisportSession {
        fun step(id: String, ex: String, distance: Double?) =
            Step(id, ex, Block.MAIN, 1, distanceM = distance, rest = 60, instruction = "Test", purpose = "Test")
        val swim = step("swim-1", "swim_freestyle", 1500.0)
        val bike = step("bike-1", "bike_easy", 40000.0)
        val run = step("run-1", "run", 10000.0)
        return MultisportContract.MultisportSession(
            sessionId = "tri-1", name = "Triathlon découverte",
            phases = listOf(
                MultisportContract.Phase("p1", "swim", 1, swim, MultisportContract.PhaseMetrics("swim", distanceM = 1500.0)),
                MultisportContract.Phase("p2", "bike", 2, bike, MultisportContract.PhaseMetrics("bike", speedKmh = 25.0, distanceM = 40000.0)),
                MultisportContract.Phase("p3", "run", 3, run, MultisportContract.PhaseMetrics("run", paceSecondsPerKm = 300, distanceM = 10000.0)),
            ),
            transitions = listOf(
                MultisportContract.TransitionSpec("p1", "p2", null, null),
                MultisportContract.TransitionSpec("p2", "p3", 60, "référence déclarée"),
            ),
            warmup = emptyList(), cooldown = emptyList(),
        )
    }

    @Test
    fun `D1 multisport - phases ordonnees - metriques par discipline jamais converties`() {
        val chain = ChainedPlanAdapters.fromMultisport(multisportSession())
        assertEquals(3, chain.phases.size)
        assertEquals(listOf("p1", "p2", "p3"), chain.phases.map { it.id })
        assertEquals("swim", chain.phases[0].sportKey)
        assertEquals("bike", chain.phases[1].sportKey)
        // Métrique propre à chaque discipline : la natation ne reçoit pas de min/km de course.
        assertTrue(chain.phases[0].metricFr != chain.phases[2].metricFr)
    }

    @Test
    fun `D1 multisport - transition inconnue portee null avec duree inconnue dite - jamais inventee`() {
        val chain = ChainedPlanAdapters.fromMultisport(multisportSession())
        val t1 = chain.transitions[0]
        assertNull("durée de transition non fondée = null", t1.plannedSeconds)
        assertTrue(ChainedPlanAdapters.transitionFr(t1).contains("durée inconnue"))
        val t2 = chain.transitions[1]
        assertEquals(60, t2.plannedSeconds)
        assertTrue(ChainedPlanAdapters.transitionFr(t2).contains("référence déclarée"))
    }

    @Test
    fun `D1 hyrox - chaque etape MAIN devient une phase - transitions toutes inconnues`() {
        val pack = ContentPack.load()
        val goal = Goal("ghx", "HYROX", "hybrid", "general_hybrid", null, "qualité", 1.2, null,
            GoalStatus.ACTIVE, now, now)
        val input = Input(emptyList(), listOf(goal), emptyList(), pack.equipment.map { it.copy(confirmed = true) }, Settings(easyPace = 390))
        val report = HyroxPrograms.build(pack, input, now, goal.id)
        val chain = ChainedPlanAdapters.fromHyrox(report, pack)
        assertNotNull("le rapport HYROX doit produire une chaîne", chain)
        val chainNn = chain!!
        assertTrue("au moins une phase de travail", chainNn.phases.isNotEmpty())
        assertTrue("aucune durée de transition HYROX inventée",
            chainNn.transitions.all { it.plannedSeconds == null })
        assertTrue(chainNn.transitions.all { it.basisFr!!.contains("aucune n'est inventée") })
        // Sans plan : null, jamais une chaîne vide fabriquée.
        val empty = HyroxPrograms.Report(null, null, emptyList(), emptyList())
        assertNull(ChainedPlanAdapters.fromHyrox(empty, pack))
    }

    @Test
    fun `D1 bilan - prevu vs realise par phase - absence dite pas un zero`() {
        val pack = ContentPack.load()
        val goal = Goal("ghx", "HYROX", "hybrid", "general_hybrid", null, "qualité", 1.2, null,
            GoalStatus.ACTIVE, now, now)
        val input = Input(emptyList(), listOf(goal), emptyList(), pack.equipment.map { it.copy(confirmed = true) }, Settings(easyPace = 390))
        val report = HyroxPrograms.build(pack, input, now, goal.id)
        val chain = ChainedPlanAdapters.fromHyrox(report, pack)!!
        // Séance vide : chaque phase dit l'absence, aucun « 0 fait ».
        val session = SessionReducer.start("s", report.plan!!, now)
        val summary = ChainedPlanAdapters.summaryFr(chain, session)
        assertTrue(summary.isNotEmpty())
        assertTrue(summary.all { it.doneFr.contains("aucune série") })
        assertTrue(summary.all { it.deviationFr!!.contains("absence dite") })
    }

    // ---------------- D2 — PainEntryScene ----------------

    @Test
    fun `D2 urgence en premier - non repondue bloque - repondu vrai rend le reste facultatif`() {
        val pack = ContentPack.load()
        val untouched = PainEntryScene.validate(PainEntryScene.Draft(), pack)
        assertFalse("l'urgence non répondue bloque l'enregistrement", untouched.canSave)
        assertTrue(untouched.blockingFr.any { it.contains("question d'urgence") })
        // redFlag = true : la zone devient facultative, l'enregistrement est possible immédiatement.
        val urgent = PainEntryScene.validate(PainEntryScene.Draft(redFlag = true), pack)
        assertTrue(urgent.canSave)
        assertEquals("Interrompez l'effort. En urgence : 15 ou 112.", urgent.urgency.messageFr)
    }

    @Test
    fun `D2 zone obligatoire - inconnue du modele refusee - libellee avec le cote`() {
        val pack = ContentPack.load()
        val noZone = PainEntryScene.validate(PainEntryScene.Draft(redFlag = false), pack)
        assertFalse(noZone.canSave)
        assertTrue(noZone.blockingFr.any { it.contains("Choisissez la zone") })
        val ok = PainEntryScene.validate(PainEntryScene.Draft(redFlag = false, zone = "epaule", side = "gauche"), pack)
        assertTrue(ok.canSave)
        assertEquals("Épaule · gauche", ok.zoneLabelFr)
        val unknown = PainEntryScene.validate(PainEntryScene.Draft(redFlag = false, zone = "zone-inexistante"), pack)
        assertTrue(unknown.blockingFr.any { it.contains("Zone inconnue") })
    }

    @Test
    fun `D2 intensite - aucune preselection - null = inconnue - hors bornes refuse`() {
        val pack = ContentPack.load()
        val unknown = PainEntryScene.validate(PainEntryScene.Draft(redFlag = false, zone = "genou"), pack)
        assertTrue(unknown.intensityStateFr.contains("inconnue"))
        val chosen = PainEntryScene.validate(PainEntryScene.Draft(redFlag = false, zone = "genou", intensity = 7), pack)
        assertTrue(chosen.intensityStateFr.contains("7/10"))
        val bad = PainEntryScene.validate(PainEntryScene.Draft(redFlag = false, zone = "genou", intensity = 11), pack)
        assertFalse(bad.canSave)
        assertTrue(bad.blockingFr.any { it.contains("0 à 10") })
    }

    @Test
    fun `D2 phrase de tete - jamais de diagnostic - restrictions avec portee - recu apres ecriture`() {
        val pack = ContentPack.load()
        val scene = PainEntryScene.validate(PainEntryScene.Draft(redFlag = false, zone = "epaule"), pack)
        assertTrue(scene.headlineFr.contains("ne pose pas de diagnostic"))
        assertTrue(scene.restrictionsFr.all { it.effectFr.isNotBlank() })
        val receipt = PainEntryScene.receiptFr(PainEntryScene.Draft(zone = "epaule", avoidZone = true, noHeavy = true))
        assertTrue(receipt.contains("évitent : Épaule, charges lourdes"))
    }

    // ---------------- D5 — CalendarScenes ----------------

    private fun session(id: String, at: Long, title: String = "Séance", minutes: Int = 60, hard: Boolean = true) =
        TrainingCalendar.PlannedSession(id, null, "run", at, minutes,
            if (hard) TrainingCalendar.LoadClass.HARD else TrainingCalendar.LoadClass.LIGHT, hard, "coach", title, emptyList())

    @Test
    fun `D5 semaine - passee non faite sans marque ni reproche - future prevue - faite pleine`() {
        val weekStart = now // lundi de la semaine affichée
        val nowMidWeek = now + 2 * day // mardi : la semaine est en cours
        val planned = listOf(
            session("done", now + day),
            session("past-unrealized", now + day - 3_600_000), // lundi : passée sans réalisation
            session("future", now + 3 * day),
        )
        val week = CalendarScenes.week(planned, setOf("done"), emptySet(), emptyList(), weekStart, nowMidWeek, zone)
        assertEquals(7, week.days.size)
        val future = week.days.first { d -> d.entries.any { it.id == "future" } }
        val futureEntry = future.entries.single()
        assertEquals(CalendarScenes.DayEntryFr.EntryState.PLANNED, futureEntry.state)
        assertNotNull("heure déclarée portée", futureEntry.timeFr)
        val done = week.days.first { d -> d.entries.any { it.id == "done" } }.entries.single()
        assertEquals(CalendarScenes.DayEntryFr.EntryState.DONE, done.state)
        // Passée non faite : AUCUNE marque « manquée », un constat neutre.
        val past = week.days.first { d -> d.entries.any { it.id == "past-unrealized" } }.entries.single()
        assertTrue(past.stateFr.contains("aucune marque"))
        assertTrue(past.stateFr.contains("rien à rattraper"))
    }

    @Test
    fun `D5 semaine - repos declare dit comme repos choisi - verdict moteur en phrase pas jauge`() {
        val weekStart = now
        val week = CalendarScenes.week(
            listOf(session("s1", now + day)), emptySet(), setOf(3), emptyList(), weekStart, now, zone,
        )
        val wednesday = week.days[2]
        assertTrue(wednesday.unavailableDeclaredFr!!.contains("repos choisi"))
        assertTrue(week.loadVerdictFr.contains("phrase du moteur"))
    }

    @Test
    fun `D5 mois - points par jour - aucune marque de manquee`() {
        val monthStart = java.time.LocalDate.of(2026, 10, 1)
            .atStartOfDay(zone).toInstant().toEpochMilli()
        val planned = listOf(session("a", monthStart + 5 * day), session("b", monthStart + 5 * day))
        val month = CalendarScenes.month(planned, setOf(7), monthStart, zone)
        assertEquals(31, month.days.size)
        val day6 = month.days[5]
        assertEquals(2, day6.points)
        assertTrue(month.days.none { it.unavailable && it.points > 0 || false })
    }

    @Test
    fun `D5 deplacement - verdict du moteur en mots - repos incompatible - jamais une couleur seule`() {
        val s = session("move-me", now + day)
        val targets = CalendarScenes.moveTargets(s, listOf(session("conflict", now + day, minutes = 90)), setOf(7), now, zone)
        assertEquals(7, targets.size)
        assertTrue(targets.all { it.verdictFr.isNotBlank() })
        val conflict = targets.first { t -> t.at == now + day }
        assertTrue(conflict.verdictFr.contains("trop proche"))
        assertFalse(conflict.compatible)
    }
}
