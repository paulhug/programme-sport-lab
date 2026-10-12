package com.programmesport

import org.junit.Assert.*
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

/**
 * FAMILLE 1 — contre-tests de la scène R2 (formulaires d'objectif 2027).
 * Validation explicite (jamais de correction silencieuse), échéance passée refusée,
 * priorité = programmation jamais intensité, reçu APRÈS enregistrement seulement.
 */
class GoalFormScenesTest {

    private val pack = ContentPack.load()
    private val zone = ZoneId.of("Europe/Paris")
    private val now = Instant.parse("2026-10-05T08:00:00Z").toEpochMilli()

    @Test
    fun `formulaire course - protocoles du pack comme seuls choix`() {
        val scene = GoalFormScenes.runForm(pack, GoalFormScenes.GoalDraft(), now, zone)
        val protocols = scene.choices.getValue("metric")
        assertTrue(protocols.any { it.id == "run_5k" })
        assertTrue(protocols.any { it.id == "run_10k" })
        // Formulaire vide : aucune soumission possible, chaque raison est dite.
        assertFalse(scene.canSubmit)
        assertTrue(scene.blockingFr.any { it.contains("nom") || it.contains("Nom") })
        assertTrue(scene.blockingFr.any { it.contains("test qui mesurera") })
    }

    @Test
    fun `formulaire course - complet et valide - soumission possible`() {
        val scene = GoalFormScenes.runForm(
            pack,
            GoalFormScenes.GoalDraft(
                name = "10 km d'automne",
                metric = "run_10k",
                targetText = "2400",
                priorityText = "1.5",
                deadlineText = "2026-12-15",
            ),
            now, zone,
        )
        assertTrue(scene.blockingFr.joinToString(), scene.canSubmit)
        assertEquals("Enregistrer l'objectif", scene.submitLabelFr)
        val target = scene.fields.first { it.id == "target" }
        assertTrue(target.supportingFr!!.contains("s"))
    }

    @Test
    fun `formulaire course - cible invalide jamais corrigee automatiquement`() {
        val scene = GoalFormScenes.runForm(
            pack, GoalFormScenes.GoalDraft(name = "X", metric = "run_5k", targetText = "cinq minutes"), now, zone)
        assertFalse(scene.canSubmit)
        assertTrue(scene.blockingFr.any { it.contains("jamais corrigée automatiquement") })
        val scene2 = GoalFormScenes.runForm(
            pack, GoalFormScenes.GoalDraft(name = "X", metric = "run_5k", targetText = "-3"), now, zone)
        assertTrue(scene2.blockingFr.any { it.contains("nombre positif") })
    }

    @Test
    fun `formulaire - echeance passee ou illisible refusee avec la raison`() {
        val past = GoalFormScenes.runForm(
            pack, GoalFormScenes.GoalDraft(name = "X", metric = "run_5k", targetText = "900", deadlineText = "2020-01-01"), now, zone)
        assertTrue(past.blockingFr.any { it.contains("déjà passée") })
        val bad = GoalFormScenes.runForm(
            pack, GoalFormScenes.GoalDraft(name = "X", metric = "run_5k", targetText = "900", deadlineText = "demain"), now, zone)
        assertTrue(bad.blockingFr.any { it.contains("AAAA-MM-JJ") })
        // Facultative : vide = aucune erreur d'échéance.
        val none = GoalFormScenes.runForm(
            pack, GoalFormScenes.GoalDraft(name = "X", metric = "run_5k", targetText = "900", deadlineText = ""), now, zone)
        assertTrue(none.blockingFr.none { it.contains("échéance") })
    }

    @Test
    fun `priorite - programmation jamais intensite - hors bornes refuse`() {
        val scene = GoalFormScenes.runForm(
            pack, GoalFormScenes.GoalDraft(name = "X", metric = "run_5k", targetText = "900", priorityText = "9"), now, zone)
        assertTrue(scene.blockingFr.any { it.contains("jamais une intensité") })
        val field = scene.fields.first { it.id == "priority" }
        assertTrue(field.supportingFr!!.contains("pas l'intensité"))
    }

    @Test
    fun `formulaire exercice - exercices du pack - cible positive exigee`() {
        val scene = GoalFormScenes.exerciseForm(pack, GoalFormScenes.GoalDraft(), now, zone)
        val choices = scene.choices.getValue("metric")
        assertTrue(choices.any { it.id == "squat" })
        assertTrue(choices.none { it.id == "run" })
        val invalid = GoalFormScenes.exerciseForm(
            pack, GoalFormScenes.GoalDraft(name = "Tractions", metric = "pullup", targetText = ""), now, zone)
        assertTrue(invalid.blockingFr.any { it.contains("Indiquez votre cible") })
        val valid = GoalFormScenes.exerciseForm(
            pack, GoalFormScenes.GoalDraft(name = "Tractions", metric = "pullup", targetText = "12", priorityText = "2"), now, zone)
        assertTrue(valid.canSubmit)
    }

    @Test
    fun `recu - apres enregistrement seulement - prochaine etape honnete`() {
        val goal = Goal(
            "g1", "10 km d'automne", "run", "run_10k_seconds", 2400.0, "s", 1.5,
            now + 71L * 86_400_000L, GoalStatus.ACTIVE, now, now, lowerIsBetter = true,
        )
        val receipt = GoalFormScenes.receipt(goal, zone, now)
        assertTrue(receipt.titleFr.contains("enregistré"))
        assertTrue(receipt.detailFr.contains("2400.0 s"))
        assertTrue(receipt.detailFr.contains("échéance le"))
        assertTrue("aucune séance supposée d'avance",
            receipt.nextStepFr.contains("Aucune séance n'est encore planifiée"))
    }
}
