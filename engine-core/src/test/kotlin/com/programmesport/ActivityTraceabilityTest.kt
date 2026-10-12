package com.programmesport

import org.junit.Assert.*
import org.junit.Test

/**
 * L-ML-09 — TRAÇABILITÉ des activités : prévu, proposé, commencé, réalisé,
 * partiellement réalisé, abandonné, corrigé.
 *
 * Défaut démontré avant correction : SessionReducer.activity() produisait toujours
 * state=COMPLETED, y compris pour une séance ABANDONED — elle comptait alors comme
 * « réalisée » dans tous les compteurs (statistiques, séances, profil), seule une
 * note la distinguait.
 *
 * Correction : ABORTED avec séries réelles -> PARTIAL (les séries restent des faits
 * qui alimentent les volumes, la séance ne compte pas comme réussie) ; ABORTED sans
 * série -> ABANDONED (rien n'est compté) ; corrections -> Activity.corrected=true.
 */
class ActivityTraceabilityTest {

    private val pack = ContentPack.load()
    private val plan = pack.templates.first { it.id == "foundation" }

    private fun action(
        s: Session, kind: ActionKind, result: SetResult? = null,
        id: String = "a${s.actions.size}", target: String? = null,
    ) = Action(id, s.id, kind, 100_000 + s.actions.size * 1000L,
        10_000 + s.actions.size * 1000L, "boot1", result, target)

    private fun actual(s: Session, at: Long = 100_000): SetResult {
        val step = s.plan.steps.first { it.id == s.current }
        return SetResult("r${s.actual.size}", step.id, step.exercise, step.block,
            s.actual.count { it.step == step.id } + 1, at, step.load, step.reps,
            step.seconds, step.distanceM, perSide = step.perSide)
    }

    private fun finished(s: Session, stage: Stage): Session = s.copy(stage = stage, finished = 200_000)

    // ------------------------------------------------------------------
    // 1. Séance terminée normalement -> COMPLETED.
    // ------------------------------------------------------------------
    @Test
    fun `seance terminee - activity COMPLETED, pas de marque corrigee`() {
        val s = finished(SessionReducer.start("s", plan, 100_000), Stage.COMPLETE)
        val a = SessionReducer.activity(s, "UTC")
        assertEquals(ActivityState.COMPLETED, a.state)
        assertFalse(a.corrected)
        assertTrue(ActivityFacts.isCompleted(a))
    }

    // ------------------------------------------------------------------
    // 2. Abandon AVEC séries réelles -> PARTIAL : les séries comptent dans
    //    les volumes, la séance ne compte PAS comme réussie.
    // ------------------------------------------------------------------
    @Test
    fun `abandon avec series - PARTIAL, series comptees, seance pas reussie`() {
        var s = SessionReducer.start("s", plan, 100_000)
        s = SessionReducer.apply(s, action(s, ActionKind.VALIDATE, actual(s)))
        s = finished(s, Stage.ABORTED)
        val a = SessionReducer.activity(s, "UTC")
        assertEquals(ActivityState.PARTIAL, a.state)
        assertFalse(ActivityFacts.isCompleted(a))
        assertTrue(ActivityFacts.setsAreFacts(a))
        assertTrue(ActivityFacts.isObserved(a))
        assertEquals(1, a.sets.size)
        assertTrue(a.notes!!.startsWith("Arrêtée"))
    }

    // ------------------------------------------------------------------
    // 3. Abandon SANS aucune série -> ABANDONED : aucun volume, aucune
    //    réalisation, aucune dette.
    // ------------------------------------------------------------------
    @Test
    fun `abandon sans serie - ABANDONED, rien compte`() {
        val s = finished(SessionReducer.start("s", plan, 100_000), Stage.ABORTED)
        val a = SessionReducer.activity(s, "UTC")
        assertEquals(ActivityState.ABANDONED, a.state)
        assertFalse(ActivityFacts.isCompleted(a))
        assertFalse(ActivityFacts.setsAreFacts(a))
        assertFalse(ActivityFacts.isObserved(a))
        assertTrue(a.sets.isEmpty())
    }

    // ------------------------------------------------------------------
    // 4. Correction d'une série après enregistrement -> corrected=true,
    //    l'état ne change pas, le réalisé corrigé remplace l'ancien.
    // ------------------------------------------------------------------
    @Test
    fun `correction de serie - corrected vrai, etat inchange`() {
        var s = SessionReducer.start("s", plan, 100_000)
        s = SessionReducer.apply(s, action(s, ActionKind.VALIDATE, actual(s)))
        val old = s.actual.first()
        val revised = old.copy(reps = ((old.reps ?: 10) - 2).coerceAtLeast(1), id = old.id)
        s = SessionReducer.apply(s, action(s, ActionKind.EDIT_RESULT, revised, target = old.id))
        val a = SessionReducer.activity(finished(s, Stage.COMPLETE), "UTC")
        assertEquals(ActivityState.COMPLETED, a.state)
        assertTrue(a.corrected)
        assertEquals(1, a.sets.size)
    }

    // ------------------------------------------------------------------
    // 5. Non-régression des volumes : une PARTIAL alimente les expositions
    //    (ses séries sont des faits) mais pas les compteurs de séances
    //    réussies ; une ABANDONED n'alimente rien.
    // ------------------------------------------------------------------
    @Test
    fun `volumes - PARTIAL alimente les expositions pas les compteurs, ABANDONED rien`() {
        val now = 1_800_000_000_000L
        val exercise = plan.steps.first { it.block == Block.MAIN }.exercise
        val mk: (String, ActivityState, Int) -> Activity = { id, st, sets ->
            Activity(id, plan.sport, now - 86_400_000L, "UTC",
                sets = (1..sets).map { n ->
                    val step = plan.steps.first { it.block == Block.MAIN }
                    SetResult("$id-r$n", step.id, step.exercise, step.block, n, now,
                        step.load, step.reps, step.seconds, step.distanceM, perSide = step.perSide)
                },
                sources = listOf(Source(Origin.MANUAL, "test", at = now)), state = st)
        }
        val full = mk("full", ActivityState.COMPLETED, 3)
        val partial = mk("part", ActivityState.PARTIAL, 2)
        val abandoned = mk("aband", ActivityState.ABANDONED, 0)
        val acts = listOf(full, partial, abandoned)

        val exposures = ExerciseProgress.exposures(acts, exercise, now)
        assertEquals(
            "les séries de la PARTIAL sont des faits d'exposition",
            5, exposures.sumOf { it.sets.size },
        )
        val counted = SportHistory.realizedActivities(
            Input(acts, emptyList(), emptyList(), pack.equipment, Settings(easyPace = 420)), now)
        assertTrue(
            "PARTIAL reste une observation (volumes), ABANDONED n'en est pas une",
            counted.map { it.id }.containsAll(listOf("full", "part")) && !counted.any { it.id == "aband" },
        )
        val successful = acts.filter { ActivityFacts.isCompleted(it) }
        assertEquals("une seule séance réussie", listOf("full"), successful.map { it.id })
    }

    // ------------------------------------------------------------------
    // 6. Journal et prévu/réalisé : les 7 états ont un libellé distinct.
    // ------------------------------------------------------------------
    @Test
    fun `journal - les 7 etats ont un libelle distinct et PARTIAL est tracee`() {
        val labels = ActivityState.entries.associateWith { JournalScenes.stateFr(it) }
        assertEquals(7, labels.values.toSet().size)
        assertEquals("partiellement réalisée", labels[ActivityState.PARTIAL])
        assertEquals("abandonnée", labels[ActivityState.ABANDONED])
        assertEquals("proposée", labels[ActivityState.PROPOSED])
        assertEquals("commencée", labels[ActivityState.STARTED])
        val report = SportHistory.plannedVsActual(
            listOf(Activity("p1", "run", 100L, "UTC",
                sources = listOf(Source(Origin.MANUAL, "t", at = 100L)),
                state = ActivityState.PARTIAL)), 200L)
        assertEquals("Partiellement réalisée", report.first().status)
        assertTrue(report.first().explanation.contains("pas comme réussie"))
    }

    // ------------------------------------------------------------------
    // 7. Compatibilité sérialisation : les nouveaux états et le champ
    //    corrected survivent au JSON (contrat Cursor inchangé par ailleurs).
    // ------------------------------------------------------------------
    @Test
    fun `serialisation - nouveaux etats et corrected survivent au JSON`() {
        val base = Activity("a1", "run", 100L, "UTC",
            sources = listOf(Source(Origin.MANUAL, "t", at = 100L)))
        for (st in listOf(ActivityState.PROPOSED, ActivityState.STARTED,
                ActivityState.PARTIAL, ActivityState.ABANDONED)) {
            val json = Codec.json.encodeToString(Activity.serializer(), base.copy(state = st, corrected = true))
            val back = Codec.json.decodeFromString(Activity.serializer(), json)
            assertEquals(st, back.state)
            assertTrue(back.corrected)
        }
        val legacy = """{"id":"a1","sport":"run","at":100,"zone":"UTC","sources":[{"origin":"MANUAL","name":"t","at":100}]}"""
        val back = Codec.json.decodeFromString(Activity.serializer(), legacy)
        assertEquals(ActivityState.COMPLETED, back.state)
        assertFalse(back.corrected)
    }
}
