package com.programmesport

import org.junit.Assert.*
import org.junit.Test

/**
 * MultisportJournal — la chaîne complète du scénario B de la MISSION :
 * prescription → réalisation phase par phase → correction d'UNE phase (les autres
 * strictement préservées) → journal réel (Engine.replay / ExerciseProgress) sans double
 * comptage ni perte de la prescription d'origine.
 *
 * Contre-épreuves : phase absente du réalisé (jamais zéro), série orpheline signalée,
 * correction tentée vers une autre phase refusée, correction sans Activity.targets refusée.
 */
class MultisportJournalTest {
    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L
    private val day = 86_400_000L
    private val equipment = pack.equipment.map { it.copy(confirmed = true) }

    /** Prescription d'un triathlon en trois phases (targets), comme BrickPrograms le produit. */
    private val swimPhase = Step("brick-0-swim", "swim_freestyle", Block.MAIN, sets = 1, seconds = 1200, rest = 0,
        load = Load(LoadKind.BODYWEIGHT), instruction = "Crawl en piscine.", purpose = "Phase natation.")
    private val bikePhase = Step("brick-1-bike", "bike_easy", Block.MAIN, sets = 1, seconds = 2400, rest = 0,
        load = Load(LoadKind.BODYWEIGHT), instruction = "Vélo stationnaire.", purpose = "Phase vélo.")
    private val runPhase = Step("brick-2-run", "run", Block.MAIN, sets = 1, seconds = 1200, rest = 0,
        load = Load(LoadKind.BODYWEIGHT), paceLow = 390, paceHigh = 410,
        instruction = "Course à l'allure déclarée.", purpose = "Phase course.")

    private fun realizedTriathlon(at: Long = now - 3L * day) = Activity(
        "tri-done", "hyrox", at, "UTC", sources = emptyList(),
        targets = listOf(swimPhase, bikePhase, runPhase),
        sets = listOf(
            SetResult("s-swim", "brick-0-swim", "swim_freestyle", Block.MAIN, 1, at, Load(LoadKind.BODYWEIGHT), seconds = 1200, rpe = 5.0, techniqueOk = true),
            SetResult("s-bike", "brick-1-bike", "bike_easy", Block.MAIN, 1, at, Load(LoadKind.BODYWEIGHT), seconds = 2400, rpe = 6.0, techniqueOk = true),
            SetResult("s-run", "brick-2-run", "run", Block.MAIN, 1, at, Load(LoadKind.BODYWEIGHT), seconds = 1200, rpe = 6.0, techniqueOk = true),
        ),
    )

    @Test
    fun `reconstruction - phases dans l'ordre, disciplines relues depuis la prescription, metriques par phase`() {
        val r = MultisportJournal.realized(pack, realizedTriathlon())
        assertEquals(listOf("swim", "bike", "run"), r.phases.map { it.discipline })
        assertEquals(1200, r.phases.first { it.discipline == "swim" }.metrics.seconds)
        assertTrue("aucune phase non r\u00e9alis\u00e9e", r.notRealized.isEmpty())
        assertTrue("aucune s\u00e9rie orpheline", r.orphanSets.isEmpty())
        // L'ordre des phases suit l'ordre de prescription (id : brick-0, brick-1, brick-2).
        assertEquals(listOf("brick-0-swim", "brick-1-bike", "brick-2-run"), r.phases.map { it.phaseId })
    }

    @Test
    fun `phase absente du realise - jamais zero, dite explicitement`() {
        // La phase course n'a pas \u00e9t\u00e9 r\u00e9alis\u00e9e : elle reste absente, pas \u00e0 z\u00e9ro.
        val partial = realizedTriathlon().copy(sets = realizedTriathlon().sets.take(2))
        val r = MultisportJournal.realized(pack, partial)
        assertEquals(listOf("brick-2-run"), r.notRealized)
        assertEquals(listOf("swim", "bike"), r.phases.map { it.discipline })
    }

    @Test
    fun `serie orpheline - signalee, jamais rattachee en silence`() {
        val withOrphan = realizedTriathlon().copy(
            sets = realizedTriathlon().sets + SetResult("s-ghost", "step-fantome", "run", Block.MAIN, 2, now - 3L * day, Load(LoadKind.BODYWEIGHT), seconds = 300, techniqueOk = true),
        )
        val r = MultisportJournal.realized(pack, withOrphan)
        assertEquals(1, r.orphanSets.size)
        assertEquals("step-fantome", r.orphanSets.first().step)
        // Les phases reconstruites ignorent l'orpheline : aucun comptage fant\u00f4me.
        assertEquals(3, r.phases.size)
    }

    @Test
    fun `correction d'une phase - les autres phases strictement preservees, prescription d'origine intacte`() {
        val original = realizedTriathlon()
        // Correction de la phase VELO uniquement : 2400 s -> 3000 s (r\u00e9el mesur\u00e9 plus long).
        val corrected = MultisportJournal.correct(original, "brick-1-bike") { rows ->
            rows.map { it.copy(seconds = 3000) }
        }
        // Prescription d'origine inchang\u00e9e (la comparabilit\u00e9 future en d\u00e9pend).
        assertEquals(original.targets, corrected.targets)
        // Date de r\u00e9alisation et identit\u00e9 inchang\u00e9es.
        assertEquals(original.at, corrected.at)
        assertEquals(original.id, corrected.id)
        // La phase v\u00e9lo est corrig\u00e9e...
        val bikeRows = corrected.sets.filter { it.step == "brick-1-bike" }
        assertEquals(3000, bikeRows.single().seconds)
        // ...et UNIQUEMENT elle : natation et course strictement identiques.
        assertEquals(original.sets.filter { it.step != "brick-1-bike" }, corrected.sets.filter { it.step != "brick-1-bike" })
    }

    @Test
    fun `correction vers une autre phase - refusee, aucune fuite de serie`() {
        val original = realizedTriathlon()
        val moved = try {
            MultisportJournal.correct(original, "brick-1-bike") { rows ->
                rows.map { it.copy(step = "brick-2-run") }
            }
            false
        } catch (e: IllegalArgumentException) {
            true
        }
        assertTrue("une correction ne peut pas d\u00e9placer une s\u00e9rie vers une autre phase", moved)
    }

    @Test
    fun `correction de phase inconnue - refusee proprement`() {
        val original = realizedTriathlon()
        val failed = try {
            MultisportJournal.correct(original, "phase-fantome") { rows -> rows }
            false
        } catch (e: IllegalArgumentException) {
            true
        }
        assertTrue(failed)
    }

    @Test
    fun `reconstruction sans prescription d'origine - refusee, aucune devinette de discipline`() {
        val free = realizedTriathlon().copy(targets = emptyList())
        val failed = try {
            MultisportJournal.realized(pack, free)
            false
        } catch (e: IllegalArgumentException) {
            true
        }
        assertTrue("sans Activity.targets, aucune phase multisport ne peut \u00eatre reconstruite honn\u00eatement", failed)
    }

    @Test
    fun `journal reel - replay et expositions sur l activite corrigee sans double comptage`() {
        val original = realizedTriathlon()
        val corrected = MultisportJournal.correct(original, "brick-1-bike") { rows ->
            rows.map { it.copy(seconds = 3000) }
        }
        // Expositions par exercice : chaque s\u00e9rie existe une fois, rattach\u00e9e \u00e0 une phase.
        val swimExposures = ExerciseProgress.exposures(listOf(corrected), "swim_freestyle", now)
        val bikeExposures = ExerciseProgress.exposures(listOf(corrected), "bike_easy", now)
        val runExposures = ExerciseProgress.exposures(listOf(corrected), "run", now)
        assertEquals(1, swimExposures.size)
        assertEquals(1, bikeExposures.size)
        assertEquals(1, runExposures.size)
        // La correction de la phase v\u00e9lo est visible dans les expositions v\u00e9lo...
        assertEquals(3000, bikeExposures.first().sets.first().seconds)
        // ...et nulle part ailleurs : la phase natation garde son 1200.
        assertEquals(1200, swimExposures.first().sets.first().seconds)
        // Engine.replay lit l'activit\u00e9 ordinaire (sport hyrox du plan) : \u00e9tat des qualit\u00e9s non vide.
        val engine = Engine(pack, java.time.Clock.fixed(java.time.Instant.ofEpochMilli(now), java.time.ZoneOffset.UTC))
        val state = engine.replay(Input(listOf(corrected), emptyList(), emptyList(), equipment, Settings()))
        assertTrue(state.isNotEmpty())
    }

    @Test
    fun `boucle complete - prescription brick, realisation, correction, progression suivie`() {
        // Objectif course actif ; la r\u00e9alisation du brick + correction participe \u00e0 la reprise.
        val goal = Goal("g", "Course \u00b7 10 km", "run", "run_10k_seconds", 2400.0, "s", 1.2, null, GoalStatus.ACTIVE, now, now, lowerIsBetter = true)
        val original = realizedTriathlon()
        val corrected = MultisportJournal.correct(original, "brick-2-run") { rows ->
            rows.map { it.copy(seconds = 1320) } // la course a dur\u00e9 22 min, pas 20
        }
        // La reprise course lit l'activit\u00e9 corrig\u00e9e comme n'importe quelle exposition course.
        val recovery = CoachRecovery.review(pack, Input(listOf(corrected), listOf(goal), emptyList(), equipment, Settings(easyPace = 390)), goal, now)
        assertNotNull("l'exposition course de la phase course alimente la reprise", recovery.lastRelevantAt)
        assertEquals("Continuit\u00e9 r\u00e9cente", recovery.stage)
        // Une deuxi\u00e8me prescription peut \u00eatre produite sur le journal corrig\u00e9, d\u00e9terministe.
        val a = Coach.build(pack, Input(listOf(corrected), listOf(goal), emptyList(), equipment, Settings(easyPace = 390)), emptyList(), now)
        val b = Coach.build(pack, Input(listOf(corrected), listOf(goal), emptyList(), equipment, Settings(easyPace = 390)), emptyList(), now)
        assertEquals(a, b)
        assertTrue(a.sessions.isNotEmpty())
    }
}
