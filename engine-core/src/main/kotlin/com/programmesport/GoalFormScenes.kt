package com.programmesport

import java.time.Instant
import java.time.ZoneId

/**
 * FAMILLE 1 — scène pure R2 : formulaires d'objectif 2027 (course, exercice).
 * Délégation §14.1 du kit design de Claude : `FormDialog` + `Field`/`Choose`,
 * brouillon conservé, reçu APRÈS enregistrement.
 *
 * Règles métier reprises des moteurs (aucune inventée ici) :
 * - un objectif course a une cible chiffrée en secondes (min/km affiché à partir
 *   de la cible, jamais l'inverse) et une unité du pack (`RunningGoals.protocol`) ;
 * - un objectif exercice vise un exercice précis avec une cible en répétitions,
 *   secondes ou charge — validée par les règles existantes du `Goal` ;
 * - l'échance est facultative ; une échance passée est refusée avec sa raison ;
 * - la priorité est déclarée, jamais interprétée comme une intensité.
 * La scène VALIDE (moteur) et dit les erreurs en français ; le composable affiche.
 */
object GoalFormScenes {

    /** Un champ du formulaire : valeur, libellé, erreur éventuelle — jamais corrigée en silence. */
    data class FieldFr(
        val id: String,
        val labelFr: String,
        val supportingFr: String?,
        val value: String,
        /** null = valide ; sinon la raison exacte, jamais une correction automatique. */
        val errorFr: String?,
        val kind: Kind,
    ) {
        enum class Kind { TEXT, NUMBER, SECONDS_PER_KM, CHOICE, DATE }
    }

    data class ChoiceFr(val id: String, val labelFr: String)

    data class GoalFormSceneFr(
        val titleFr: String,
        val fields: List<FieldFr>,
        val choices: Map<String, List<ChoiceFr>>,
        /** Le bouton principal n'est actionnable que si TOUT est valide — dit sinon. */
        val canSubmit: Boolean,
        val submitLabelFr: String,
        val blockingFr: List<String>,
    )

    data class GoalDraft(
        val name: String = "",
        val metric: String? = null,
        val targetText: String = "",
        val priorityText: String = "1",
        val deadlineText: String = "",
    )

    /** Formulaires course : les protocoles du pack sont les seuls choix possibles. */
    fun runProtocols(pack: Pack): List<ChoiceFr> =
        pack.tests.filter { it.metric.startsWith("run_") }.map { ChoiceFr(it.id, it.name) }

    /** Formulaires exercice : exercices du pack avec dose guidée. */
    fun exercises(pack: Pack): List<ChoiceFr> =
        pack.exercises.filter { it.type == "strength" || it.type == "hold" }
            .map { ChoiceFr(it.id, it.fr) }

    fun runForm(pack: Pack, draft: GoalDraft, now: Long, zone: ZoneId): GoalFormSceneFr {
        val protocols = runProtocols(pack)
        val errors = mutableListOf<String>()
        val protocol = protocols.firstOrNull { it.id == draft.metric }

        val nameError = when {
            draft.name.isBlank() -> "Donnez un nom à votre objectif."
            draft.name.length > 60 -> "Nom trop long (60 caractères au plus)."
            else -> null
        }
        val metricError = if (protocol == null) "Choisissez le test qui mesurera votre progression." else null
        val target = draft.targetText.trim().toDoubleOrNull()
        val targetError = when {
            draft.targetText.isBlank() -> "Indiquez votre cible (le temps visé)."
            target == null || target <= 0 -> "La cible doit être un nombre positif — jamais corrigée automatiquement."
            protocol != null && target > 100_000 -> "Cible irréaliste pour ce protocole : vérifiez l'unité."
            else -> null
        }
        val priority = draft.priorityText.trim().toDoubleOrNull()
        val priorityError = when {
            priority == null || priority < 0 || priority > 5 -> "La priorité est un nombre entre 0 et 5 — c'est un ordre de programmation, jamais une intensité."
            else -> null
        }
        val deadlineError = deadlineError(draft.deadlineText, now, zone)

        if (nameError != null) errors += nameError
        if (metricError != null) errors += metricError
        if (targetError != null) errors += targetError
        if (priorityError != null) errors += priorityError
        if (deadlineError != null) errors += deadlineError

        return GoalFormSceneFr(
            titleFr = "Nouvel objectif de course",
            fields = listOf(
                FieldFr("name", "Nom", null, draft.name, nameError, FieldFr.Kind.TEXT),
                FieldFr("metric", "Test de mesure", "Le test qui fournira le repère comparable.", draft.metric ?: "", metricError, FieldFr.Kind.CHOICE),
                FieldFr("target", "Cible", pack.tests.firstOrNull { it.id == draft.metric }?.let { "En ${it.unit} — votre visée, jamais une performance actuelle." } ?: "L'unité dépend du test choisi.", draft.targetText, targetError, FieldFr.Kind.NUMBER),
                FieldFr("priority", "Priorité", "Ordre de programmation (0 à 5) — ce n'est pas l'intensité de l'effort.", draft.priorityText, priorityError, FieldFr.Kind.NUMBER),
                FieldFr("deadline", "Échéance (facultative)", "Format AAAA-MM-JJ.", draft.deadlineText, deadlineError, FieldFr.Kind.DATE),
            ),
            choices = mapOf("metric" to protocols),
            canSubmit = errors.isEmpty(),
            submitLabelFr = "Enregistrer l'objectif",
            blockingFr = errors,
        )
    }

    fun exerciseForm(pack: Pack, draft: GoalDraft, now: Long, zone: ZoneId): GoalFormSceneFr {
        val exercises = exercises(pack)
        val errors = mutableListOf<String>()
        val exercise = exercises.firstOrNull { it.id == draft.metric }

        val nameError = when {
            draft.name.isBlank() -> "Donnez un nom à votre objectif."
            draft.name.length > 60 -> "Nom trop long (60 caractères au plus)."
            else -> null
        }
        val metricError = if (exercise == null) "Choisissez l'exercice visé." else null
        val target = draft.targetText.trim().toDoubleOrNull()
        val targetError = when {
            draft.targetText.isBlank() -> "Indiquez votre cible (répétitions, secondes ou kilos selon l'exercice)."
            target == null || target <= 0 -> "La cible doit être un nombre positif."
            else -> null
        }
        val priority = draft.priorityText.trim().toDoubleOrNull()
        val priorityError = when {
            priority == null || priority < 0 || priority > 5 -> "La priorité est un nombre entre 0 et 5 — un ordre de programmation, jamais une intensité."
            else -> null
        }
        val deadlineError = deadlineError(draft.deadlineText, now, zone)

        listOfNotNull(nameError, metricError, targetError, priorityError, deadlineError).forEach { errors += it }

        return GoalFormSceneFr(
            titleFr = "Nouvel objectif d'exercice",
            fields = listOf(
                FieldFr("name", "Nom", null, draft.name, nameError, FieldFr.Kind.TEXT),
                FieldFr("metric", "Exercice", null, draft.metric ?: "", metricError, FieldFr.Kind.CHOICE),
                FieldFr("target", "Cible", "Répétitions, secondes ou kilos selon l'exercice — le pack dit l'unité.", draft.targetText, targetError, FieldFr.Kind.NUMBER),
                FieldFr("priority", "Priorité", "Ordre de programmation (0 à 5).", draft.priorityText, priorityError, FieldFr.Kind.NUMBER),
                FieldFr("deadline", "Échéance (facultative)", "Format AAAA-MM-JJ.", draft.deadlineText, deadlineError, FieldFr.Kind.DATE),
            ),
            choices = mapOf("metric" to exercises),
            canSubmit = errors.isEmpty(),
            submitLabelFr = "Enregistrer l'objectif",
            blockingFr = errors,
        )
    }

    /** L'échéance : facultative, mais une date passée ou illisible est refusée avec sa raison. */
    private fun deadlineError(text: String, now: Long, zone: ZoneId): String? {
        if (text.isBlank()) return null
        val date = try {
            java.time.LocalDate.parse(text.trim())
        } catch (e: Exception) {
            return "Échéance illisible : utilisez le format AAAA-MM-JJ."
        }
        val at = date.atStartOfDay(zone).toInstant().toEpochMilli()
        return if (at <= now) "L'échéance est déjà passée : choisissez une date future, ou laissez vide."
        else null
    }

    /** Reçu APRÈS enregistrement : l'objectif tel qu'il vit désormais dans le journal. */
    data class GoalReceiptFr(
        val titleFr: String,
        val detailFr: String,
        val nextStepFr: String,
    )

    fun receipt(goal: Goal, zone: ZoneId, now: Long): GoalReceiptFr {
        val deadline = goal.deadline?.let {
            "échéance le " + java.time.Instant.ofEpochMilli(it).atZone(zone).toLocalDate()
        } ?: "sans échéance"
        return GoalReceiptFr(
            titleFr = "Objectif « ${goal.name} » enregistré",
            detailFr = "Cible déclarée : ${goal.target ?: "à construire"} ${goal.unit} · $deadline.",
            nextStepFr = "Aucune séance n'est encore planifiée pour cet objectif : votre première " +
                "séance mesurera votre point de départ réel — rien n'est supposé.",
        )
    }
}
