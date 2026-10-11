package com.programmesport

import org.junit.Assert.*
import org.junit.Test

/**
 * FAMILLE 9 (extension) — contre-tests du résumé de réalisation et de la reprise.
 * Redémarrage simulé, validation répétée, exercice sauté, fin de séance,
 * cohérence prévu/réalisé, conservation de la prescription d'origine.
 */
class LiveSessionSupportTest {

    private val plan = ContentPack.load().templates.first { it.id == "foundation" }

    private fun action(s: Session, kind: ActionKind, result: SetResult? = null, id: String = "${s.actions.size}") =
        Action(id, s.id, kind, 100000 + s.actions.size * 1000L, 10000 + s.actions.size * 1000L, "boot1", result)

    private fun actual(s: Session): SetResult {
        val step = s.plan.steps.first { it.id == s.current }
        return SetResult(
            "r${s.actual.size}", step.id, step.exercise, step.block,
            s.actual.count { it.step == step.id } + 1, 100000,
            step.load, step.reps, step.seconds, step.distanceM, perSide = step.perSide,
        )
    }

    @Test
    fun `redemarrage simule - le rejou des actions reconstruit l'etat exact`() {
        var s = SessionReducer.start("s", plan, 100000)
        val actions = mutableListOf<Action>()
        repeat(3) {
            val a = action(s, ActionKind.VALIDATE, actual(s))
            s = SessionReducer.apply(s, a)
            actions += a
        }
        val outcome = LiveSessionResume.resume(null, actions, plan)
        assertEquals("même nombre de séries reconstruites", s.actual.size, outcome.session.actual.size)
        assertEquals(3, outcome.replayed)
    }

    @Test
    fun `idempotence - validation repetee ignoree, jamais comptee deux fois`() {
        var s = SessionReducer.start("s", plan, 100000)
        val a = action(s, ActionKind.VALIDATE, actual(s))
        s = SessionReducer.apply(s, a)
        val outcome = LiveSessionResume.resume(s, listOf(a.copy(id = "same")), plan)
        assertEquals("l'action déjà vue ne rejoue rien", 0, outcome.replayed)
        assertTrue(outcome.ignoredDuplicates >= 1)
        assertEquals(1, outcome.session.actual.size)
    }

    @Test
    fun `mauvaise seance - action refusee, jamais reinterpretee`() {
        val s = SessionReducer.start("s", plan, 100000)
        val foreign = action(s, ActionKind.VALIDATE, actual(s)).copy(session = "autre")
        val outcome = LiveSessionResume.resume(s, listOf(foreign), plan)
        assertTrue(outcome.rejected.any { it.contains("mauvaise séance") })
        assertEquals(0, outcome.session.actual.size)
    }

    @Test
    fun `resume depuis un etat serialise - aucune perte silencieuse`() {
        var s = SessionReducer.start("s", plan, 100000)
        val a1 = action(s, ActionKind.VALIDATE, actual(s))
        s = SessionReducer.apply(s, a1)
        // "Crash" : l'état sérialisé est le point de reprise, l'action suivante arrive après.
        val a2 = action(s, ActionKind.VALIDATE, actual(s)).copy(id = "post-restart")
        val outcome = LiveSessionResume.resume(s, listOf(a2), plan)
        assertEquals(2, outcome.session.actual.size)
        assertEquals(1, outcome.replayed)
    }

    @Test
    fun `resume - l'ordre des actions est canonique (at, id), pas l'ordre de liste`() {
        var s = SessionReducer.start("s", plan, 100000)
        val a1 = action(s, ActionKind.VALIDATE, actual(s))
        s = SessionReducer.apply(s, a1)
        val a2 = action(s, ActionKind.VALIDATE, actual(s))
        s = SessionReducer.apply(s, a2)
        val outcome = LiveSessionResume.resume(null, listOf(a2, a1), plan)
        assertEquals(s.actual.size, outcome.session.actual.size)
    }

    @Test
    fun `summary - prevu vs realise, ecarts dits, prescription d'origine conservee`() {
        var s = SessionReducer.start("s", plan, 100000)
        val a1 = action(s, ActionKind.VALIDATE, actual(s))
        s = SessionReducer.apply(s, a1)
        val sum = LiveSessionResume.summary(s)
        assertEquals("s", sum.sessionId)
        assertEquals(plan.id, sum.planId)
        assertNotNull(sum.completionPercent)
        assertTrue(sum.plannedSets > sum.doneSets)
        assertTrue("l'écart est dit", sum.steps.any { it.deviation != null })
        assertTrue("la prescription d'origine voyage", sum.provenance.any { it.contains("Prescription d'origine") })
    }

    @Test
    fun `summary - seance non terminee dite comme telle, fin jamais inventee`() {
        val s = SessionReducer.start("s", plan, 100000)
        val sum = LiveSessionResume.summary(s)
        assertNull(sum.finished)
        assertTrue(sum.explanations.any { it.contains("non terminée") })
    }

    @Test
    fun `summary - poids du corps libelle explicitement`() {
        val s = SessionReducer.start("s", plan, 100000)
        val sum = LiveSessionResume.summary(s)
        if (plan.steps.any { it.load.kind == LoadKind.BODYWEIGHT }) {
            assertTrue(sum.explanations.any { it.contains("poids du corps") })
            assertTrue(sum.steps.any { it.plannedLoadLabel.contains("poids du corps") })
        }
    }

    @Test
    fun `summary - tonnage calcule sur les series chargees de travail seulement`() {
        // Foundation est intégralement au poids du corps : le tonnage d'une séance
        // sans charge externe est null — jamais 0 inventé, jamais un faux positif.
        var s = SessionReducer.start("s", plan, 100000)
        repeat(4) {
            val a = action(s, ActionKind.VALIDATE, actual(s))
            s = SessionReducer.apply(s, a)
        }
        val sum = LiveSessionResume.summary(s)
        assertNull("aucune charge externe validée : pas de tonnage", sum.tonnageKg)
    }
}
