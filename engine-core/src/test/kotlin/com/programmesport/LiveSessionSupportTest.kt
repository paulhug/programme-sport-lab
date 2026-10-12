package com.programmesport

import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

/**
 * FAMILLE 9 (extension) — contre-tests du résumé de réalisation et de la reprise.
 * Redémarrage simulé, validation répétée, exercice sauté, fin de séance, abandon,
 * reprise répétée sans duplication, ordre inhabituel, sérialisation/restauration,
 * cohérence prévu/réalisé, conservation de la prescription d'origine.
 */
class LiveSessionSupportTest {

    private val plan = ContentPack.load().templates.first { it.id == "foundation" }

    private var tick = 0
    private fun action(s: Session, kind: ActionKind, result: SetResult? = null, id: String = "a${tick}") =
        Action(id, s.id, kind, 100_000L + (tick++) * 1000L, 10_000L + tick * 1000L, "boot1", result)

    private fun actual(s: Session): SetResult {
        val step = s.plan.steps.first { it.id == s.current }
        return SetResult(
            "r${s.actual.size}", step.id, step.exercise, step.block,
            s.actual.count { it.step == step.id } + 1, 100000,
            step.load, step.reps, step.seconds, step.distanceM, perSide = step.perSide,
        )
    }

    /**
     * Le réducteur exige READY pour sortir d'un repos (étape avec rest > 0) : une
     * séquence réaliste alterne VALIDATE et READY selon l'état réel. Ce helper émet
     * la paire (VALIDATE, READY-si-nécessaire) pour la prochaine étape disponible.
     */
    private fun validateWithReady(s: Session, actions: MutableList<Action>): Session {
        var cur = s
        val a = action(cur, ActionKind.VALIDATE, actual(cur))
        cur = SessionReducer.apply(cur, a)
        actions += a
        if (cur.stage == Stage.REST || cur.stage == Stage.TRANSITION) {
            val ready = action(cur, ActionKind.READY)
            cur = SessionReducer.apply(cur, ready)
            actions += ready
        }
        return cur
    }

    @Test
    fun `redemarrage simule - le rejou des actions reconstruit l'etat exact`() {
        var s = SessionReducer.start("s", plan, 100000)
        val actions = mutableListOf<Action>()
        repeat(3) { s = validateWithReady(s, actions) }
        val outcome = LiveSessionResume.resume(null, actions, plan)
        assertEquals("même nombre de séries reconstruites", s.actual.size, outcome.session.actual.size)
        // 3 VALIDATE + les READY émis par le helper : toutes les actions REÇUES sont rejouées.
        assertEquals(actions.size, outcome.replayed)
        assertTrue(LiveSessionResume.restoredMatchesLive(s, outcome.session).isEmpty())
    }

    @Test
    fun `idempotence - validation repetee ignoree - jamais comptee deux fois`() {
        var s = SessionReducer.start("s", plan, 100000)
        val a = action(s, ActionKind.VALIDATE, actual(s))
        s = SessionReducer.apply(s, a)
        val outcome = LiveSessionResume.resume(s, listOf(a), plan)
        assertEquals("l'action déjà vue ne rejoue rien", 0, outcome.replayed)
        assertTrue(outcome.ignoredDuplicates >= 1)
        assertEquals(1, outcome.session.actual.size)
    }

    @Test
    fun `mauvaise seance - action refusee - jamais reinterpretee`() {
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
        // Sortie de transition : READY exigé par le réducteur avant la série suivante.
        val ready = action(s, ActionKind.READY)
        s = SessionReducer.apply(s, ready)
        // "Crash" : l'état sérialisé est le point de reprise, l'action suivante arrive après.
        val a2 = action(s, ActionKind.VALIDATE, actual(s)).copy(id = "post-restart")
        val outcome = LiveSessionResume.resume(s, listOf(a2), plan)
        assertEquals(2, outcome.session.actual.size)
        assertEquals(1, outcome.replayed)
    }

    @Test
    fun `resume - l'ordre des actions est canonique (at - id) - pas l'ordre de liste`() {
        var s = SessionReducer.start("s", plan, 100000)
        val a1 = action(s, ActionKind.VALIDATE, actual(s))
        s = SessionReducer.apply(s, a1)
        val ready = action(s, ActionKind.READY)
        s = SessionReducer.apply(s, ready)
        val a2 = action(s, ActionKind.VALIDATE, actual(s))
        s = SessionReducer.apply(s, a2)
        val outcome = LiveSessionResume.resume(null, listOf(a2, ready, a1), plan)
        assertEquals(s.actual.size, outcome.session.actual.size)
        assertTrue(LiveSessionResume.restoredMatchesLive(s, outcome.session).isEmpty())
    }

    @Test
    fun `seance abandonnee - le verrou du reducteur est respecte - la fin n'est pas inventee`() {
        var s = SessionReducer.start("s", plan, 100000)
        val a1 = action(s, ActionKind.VALIDATE, actual(s))
        s = SessionReducer.apply(s, a1)
        val abort = action(s, ActionKind.ABORT)
        s = SessionReducer.apply(s, abort)
        assertEquals(Stage.ABORTED, s.stage)
        // Après abandon, le réducteur refuse le travail : la reprise suit le même verrou.
        val late = action(s, ActionKind.VALIDATE, actual(s)).copy(id = "late")
        val outcome = LiveSessionResume.resume(s, listOf(late), plan)
        assertEquals("aucune série n'est ajoutée après l'abandon", 1, outcome.session.actual.size)
        val sum = LiveSessionResume.summary(outcome.session)
        assertEquals(Stage.ABORTED, sum.finalStage)
        // Le réducteur horodate TOUTE fin (ABORT aussi) : l'heure d'arrêt est un fait.
        assertNotNull("l'heure d'abandon est un fait enregistré", sum.finished)
    }

    @Test
    fun `reprise repetee - rejeu multiple sans duplication de series`() {
        var s = SessionReducer.start("s", plan, 100000)
        val actions = mutableListOf<Action>()
        repeat(2) { s = validateWithReady(s, actions) }
        val first = LiveSessionResume.resume(null, actions, plan)
        val second = LiveSessionResume.resume(first.session, actions, plan)
        val third = LiveSessionResume.resume(second.session, actions, plan)
        assertEquals("trois reprises successives : toujours 2 séries", 2, third.session.actual.size)
        assertTrue("aucun id de série dupliqué", third.session.actual.map { it.id }.distinct().size == third.session.actual.size)
        assertTrue("aucune perte", LiveSessionResume.restoredMatchesLive(s, third.session).isEmpty())
    }

    @Test
    fun `actions melangees avec doublons - ordre canonique et idempotence`() {
        var s = SessionReducer.start("s", plan, 100000)
        val a1 = action(s, ActionKind.VALIDATE, actual(s))
        s = SessionReducer.apply(s, a1)
        val ready = action(s, ActionKind.READY)
        s = SessionReducer.apply(s, ready)
        val a2 = action(s, ActionKind.VALIDATE, actual(s))
        s = SessionReducer.apply(s, a2)
        // Ordre inhabituel : a2, doublon de ready, puis a1, puis ready : le rejeu canonique
        // trie par (at, id), ignore les ids déjà consommés et rejette les états impossibles.
        val outcome = LiveSessionResume.resume(null, listOf(a2, ready, a1, ready), plan)
        assertEquals("l'état canonique est reconstruit", s.actual.size, outcome.session.actual.size)
        assertTrue(LiveSessionResume.restoredMatchesLive(s, outcome.session).isEmpty())
    }

    @Test
    fun `restauration depuis etat serialise - equivalence exacte - corruption detectee`() {
        var s = SessionReducer.start("s", plan, 100000)
        val a1 = action(s, ActionKind.VALIDATE, actual(s))
        s = SessionReducer.apply(s, a1)
        val encoded = Codec.json.encodeToString(Session.serializer(), s)
        val restored = Codec.json.decodeFromString(Session.serializer(), encoded)
        assertTrue(LiveSessionResume.restoredMatchesLive(s, restored).isEmpty())
        // Une charge tronquée doit ÉCHEOUER bruyamment, jamais produire un état silencieux.
        val corrupted = encoded.dropLast(5)
        try {
            Codec.json.decodeFromString(Session.serializer(), corrupted)
            fail("une charge tronquée doit être refusée par la désérialisation")
        } catch (expected: Exception) {
            assertNotNull(expected.message)
        }
    }

    @Test
    fun `seance partiellement realisee - resume dit l'ecart - summary ne complete jamais`() {
        var s = SessionReducer.start("s", plan, 100000)
        val a1 = action(s, ActionKind.VALIDATE, actual(s))
        s = SessionReducer.apply(s, a1)
        val sum = LiveSessionResume.summary(s)
        assertTrue(sum.completionPercent!! < 100)
        val partial = sum.steps.filter { it.deviation != null }
        assertTrue("les écarts sont dits", partial.isNotEmpty())
        assertEquals("rien n'est complété arbitrairement", 1, sum.doneSets)
    }

    @Test
    fun `resume avec actions vides et seed null - seance au debut - jamais inventee`() {
        val outcome = LiveSessionResume.resume(null, emptyList(), plan)
        assertEquals(0, outcome.session.actual.size)
        // Sans actions, l'identité de repli vient du plan (documenté) ; avec des actions,
        // elle vient TOUJOURS de la première action (test dédié ci-dessous).
        assertEquals(plan.id, outcome.session.id)
        assertTrue(outcome.rejected.isEmpty())
    }

    @Test
    fun `resume avec seed null - l'identite vient des actions - jamais du plan`() {
        // Régression couverte : un id dérivé du plan rejetterait TOUTES les actions.
        var s = SessionReducer.start("custom-id", plan, 100000)
        val a = action(s, ActionKind.VALIDATE, actual(s))
        s = SessionReducer.apply(s, a)
        val outcome = LiveSessionResume.resume(null, listOf(a), plan)
        assertEquals("l'identité de la séance est celle des actions", "custom-id", outcome.session.id)
        assertEquals(1, outcome.session.actual.size)
        assertEquals(0, outcome.rejected.size)
    }

    @Test
    fun `summary - prevu vs realise - ecarts dits - prescription d'origine conservee`() {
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
    fun `summary - seance non terminee dite comme telle - fin jamais inventee`() {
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
        val actions = mutableListOf<Action>()
        repeat(4) { s = validateWithReady(s, actions) }
        val sum = LiveSessionResume.summary(s)
        assertNull("aucune charge externe validée : pas de tonnage", sum.tonnageKg)
    }
}
