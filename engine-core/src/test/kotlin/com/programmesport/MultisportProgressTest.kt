package com.programmesport

import org.junit.Assert.*
import org.junit.Test

/**
 * MultisportProgress — progression PAR DISCIPLINE d'un objectif multisport (lacune du
 * HANDOFF : un objectif triathlon ne recevait AUCUNE progression). Éprouvée sur la chaîne
 * complète : réalisation de phases → séries par discipline → correction d'UNE phase ne
 * touche QUE sa discipline → pluriannuel avec interruptions → déterminisme.
 */
class MultisportProgressTest {
    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L
    private val day = 86_400_000L

    private fun triGoal() = Goal(
        "g-tri", "Triathlon", "hybrid", "general_hybrid", null, "qualité", 1.2, null, GoalStatus.ACTIVE, now, now,
    )

    private val swimPhase = Step("brick-0-swim", "swim_freestyle", Block.MAIN, sets = 1, seconds = 1200, rest = 0,
        load = Load(LoadKind.BODYWEIGHT), instruction = "Crawl.", purpose = "Natation.")
    private val bikePhase = Step("brick-1-bike", "bike_easy", Block.MAIN, sets = 1, seconds = 2400, rest = 0,
        load = Load(LoadKind.BODYWEIGHT), instruction = "Vélo.", purpose = "Vélo.")
    private val runPhase = Step("brick-2-run", "run", Block.MAIN, sets = 1, seconds = 1200, rest = 0,
        load = Load(LoadKind.BODYWEIGHT), paceLow = 390, paceHigh = 410, instruction = "Course.", purpose = "Course.")

    private fun triathlonAt(at: Long, id: String, bikeSeconds: Int = 2400, swimSeconds: Int = 1200, runSeconds: Int = 1200) = Activity(
        id, "hyrox", at, "UTC", sources = emptyList(),
        targets = listOf(swimPhase, bikePhase, runPhase),
        sets = listOf(
            SetResult("$id-s", "brick-0-swim", "swim_freestyle", Block.MAIN, 1, at, Load(LoadKind.BODYWEIGHT), seconds = swimSeconds, techniqueOk = true),
            SetResult("$id-b", "brick-1-bike", "bike_easy", Block.MAIN, 1, at, Load(LoadKind.BODYWEIGHT), seconds = bikeSeconds, techniqueOk = true),
            SetResult("$id-r", "brick-2-run", "run", Block.MAIN, 1, at, Load(LoadKind.BODYWEIGHT), seconds = runSeconds, techniqueOk = true),
        ),
    )

    @Test
    fun `objectif triathlon avec realisations - une serie par discipline, jamais convertie`() {
        val acts = listOf(triathlonAt(now - 14L * day, "t1"), triathlonAt(now - 7L * day, "t2"), triathlonAt(now - 1L * day, "t3"))
        val series = MultisportProgress.byDiscipline(pack, triGoal(), acts, now)
        assertEquals(setOf("bike", "run", "swim"), series.map { it.discipline }.toSet())
        val swim = series.first { it.discipline == "swim" }
        assertEquals(3, swim.facts.size)
        assertEquals(listOf("t1", "t2", "t3"), swim.facts.map { it.activityId })
        // Aucune conversion : chaque fait porte SA discipline.
        series.forEach { s -> s.facts.forEach { f -> assertEquals(s.discipline, f.discipline) } }
        // Les explications le disent.
        series.forEach { assertTrue(it.explanation.contains("aucune conversion")) }
    }

    @Test
    fun `discipline absente du realise - absente des series, jamais zero ni inventee`() {
        // Seule la phase natation est réalisée : vélo et course restent ABSENTS.
        val partial = triathlonAt(now - 3L * day, "p1").copy(sets = listOf(
            SetResult("p1-s", "brick-0-swim", "swim_freestyle", Block.MAIN, 1, now - 3L * day, Load(LoadKind.BODYWEIGHT), seconds = 1200, techniqueOk = true),
        ))
        val series = MultisportProgress.byDiscipline(pack, triGoal(), listOf(partial), now)
        assertEquals(listOf("swim"), series.map { it.discipline })
        assertTrue("une discipline sans fait n'est pas créée", series.none { it.facts.isEmpty() })
    }

    @Test
    fun `aucun realise - series vides, raison exacte, rien fabriqué depuis l'objectif`() {
        val series = MultisportProgress.byDiscipline(pack, triGoal(), emptyList(), now)
        assertTrue(series.isEmpty())
    }

    @Test
    fun `activites mono-discipline participent pour leur discipline, jamais convertie`() {
        val run = Activity("solo-run", "run", now - 2L * day, "UTC", duration = 2700, distanceM = 6000.0, rpe = 4.0, sources = emptyList())
        val bike = Activity("solo-bike", "bike", now - 1L * day, "UTC", duration = 5400, rpe = 5.0, sources = emptyList())
        val series = MultisportProgress.byDiscipline(pack, triGoal(), listOf(run, bike), now)
        assertEquals(setOf("bike", "run"), series.map { it.discipline }.toSet())
        assertEquals(2700L, series.first { it.discipline == "run" }.facts.single().seconds)
        // Pas de série swim fabriquée depuis la course.
        assertTrue(series.none { it.discipline == "swim" })
    }

    @Test
    fun `activite multisport sans prescription d'origine - ignoree honnetement, jamais devinee`() {
        val noTargets = triathlonAt(now - 2L * day, "free").copy(targets = emptyList())
        val series = MultisportProgress.byDiscipline(pack, triGoal(), listOf(noTargets), now)
        assertTrue(series.isEmpty())
    }

    @Test
    fun `correction d'une phase - seule la discipline corrigee change, les autres intactes`() {
        val before = listOf(triathlonAt(now - 14L * day, "t1"), triathlonAt(now - 2L * day, "t2"))
        val seriesBefore = MultisportProgress.byDiscipline(pack, triGoal(), before, now)
        val bikeBefore = seriesBefore.first { it.discipline == "bike" }.facts.map { it.seconds }
        // Correction : la phase VELO de t2 dure en réalité 3000 s.
        val corrected = MultisportJournal.correct(before.last(), "brick-1-bike") { rows -> rows.map { it.copy(seconds = 3000) } }
        val seriesAfter = MultisportProgress.byDiscipline(pack, triGoal(), listOf(before.first(), corrected), now)
        val bikeAfter = seriesAfter.first { it.discipline == "bike" }.facts.map { it.seconds }
        assertEquals(listOf(2400L, 3000L), bikeAfter)
        assertNotEquals(bikeBefore, bikeAfter)
        // Natation et course strictement identiques.
        assertEquals(seriesBefore.first { it.discipline == "swim" }.facts, seriesAfter.first { it.discipline == "swim" }.facts)
        assertEquals(seriesBefore.first { it.discipline == "run" }.facts, seriesAfter.first { it.discipline == "run" }.facts)
    }

    @Test
    fun `pluriannuel - 30 mois d'entrainements avec interruption, tendances par discipline`() {
        val acts = mutableListOf<Activity>()
        var at = now - 900L * day
        var week = 0
        while (at < now - 30L * day) {
            val interrupted = week in 40..52 // ~3 mois d'arrêt
            if (!interrupted) {
                acts += triathlonAt(at, "w$week", bikeSeconds = 2400 + (week % 10) * 60)
            }
            at += 5L * day
            week++
        }
        val series = MultisportProgress.byDiscipline(pack, triGoal(), acts, now)
        assertEquals(3, series.size)
        series.forEach { s ->
            assertTrue("chaque discipline a des faits", s.facts.size >= 10)
            assertTrue(s.trend.isNotEmpty())
        }
        // Déterminisme.
        val again = MultisportProgress.byDiscipline(pack, triGoal(), acts, now)
        assertEquals(series, again)
    }

    @Test
    fun `tendance - seulement sur des faits comparables, jamais décorative`() {
        // Un seul fait : tendance non établie, dite.
        val single = MultisportProgress.byDiscipline(pack, triGoal(), listOf(triathlonAt(now - 1L * day, "only")), now)
        single.forEach { assertEquals("Tendance non établie : au moins deux expositions sont nécessaires.", it.trend) }
        // Deux faits trop proches (< 7 jours) : historique trop court.
        val close = listOf(triathlonAt(now - 2L * day, "c1"), triathlonAt(now - 1L * day, "c2"))
        val short = MultisportProgress.byDiscipline(pack, triGoal(), close, now)
        short.forEach { assertEquals("Tendance non établie : historique trop court.", it.trend) }
    }

    /** Cycle 25 : les séries par discipline entrent dans le flux standard GoalProgress.series d'un objectif hybride. */
    @Test
    fun `goal progress standard - les series par discipline d'un objectif hybride sont dans le flux habituel`() {
        val equipment = pack.equipment.map { it.copy(confirmed = true) }
        val acts = listOf(triathlonAt(now - 14L * day, "t1"), triathlonAt(now - 7L * day, "t2"), triathlonAt(now - 1L * day, "t3"))
        val input = Input(acts, listOf(triGoal()), emptyList(), equipment, Settings(easyPace = 390))
        val series = GoalProgress.series(pack, triGoal(), input, emptyList(), emptyList(), now)
        val disciplines = series.map { it.id }.filter { it.startsWith("discipline:") }
        assertEquals(setOf("discipline:bike", "discipline:run", "discipline:swim"), disciplines.toSet())
        // Chaque série porte des faits datés de SA discipline, avec provenance activité:phase.
        val swim = series.first { it.id == "discipline:swim" }
        assertEquals(3, swim.review.facts.size)
        assertTrue(swim.review.facts.all { f -> f.evidence.contains(":") })
        assertTrue(swim.review.projection.contains("aucune conversion"))
        // La tendance honnête est transportée.
        assertTrue(swim.review.trend.isNotEmpty())
    }

    @Test
    fun `objectif course - pas de series discipline (le flux course reste inchangé)`() {
        val equipment = pack.equipment.map { it.copy(confirmed = true) }
        val runGoal = Goal("g-run", "Course · 10 km", "run", "run_10k_seconds", 2400.0, "s", 1.2, null, GoalStatus.ACTIVE, now, now, lowerIsBetter = true)
        val input = Input(listOf(Activity("r", "run", now - day, "UTC", duration = 2700, distanceM = 6000.0, rpe = 4.0, sources = emptyList())), listOf(runGoal), emptyList(), equipment, Settings(easyPace = 390))
        val series = GoalProgress.series(pack, runGoal, input, emptyList(), emptyList(), now)
        assertTrue(series.none { it.id.startsWith("discipline:") })
    }
}
