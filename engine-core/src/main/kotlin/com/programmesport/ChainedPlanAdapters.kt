package com.programmesport

import java.util.Locale

/**
 * FAMILLES 4/5 (R8/R9) — adaptateurs vers le contrat `ChainedPlan` de Claude
 * (ARBITRAGES-UX-2027, décision D1, kit v1.2, révision d'audit 936ed4d).
 *
 * Claude définit dans `experience-2027/experience/training/ChainedSession.kt` :
 *   data class ChainedPhase(id, order, sportKey, titleFr, stepIds, metricFr, chainedNoteFr)
 *   data class ChainedTransition(fromId, toId, plannedSeconds, basisFr)
 *   data class ChainedPlan(phases, transitions)
 * Le lab ne copie PAS ces classes (pas de duplication de contrat) : il fournit les
 * adaptateurs PURS depuis ses moteurs — `MultisportContract.MultisportSession` (famille 5)
 * et `HyroxPrograms.Report` (famille 4) — sous forme de DONNÉES équivalentes, avec
 * libellés français écrits côté lab (suffixe Fr). Cursor/Claude branchent ces valeurs
 * sur leurs data classes ; la correspondance champ à champ est documentée ici.
 *
 * Règles D1 : chaque phase garde SA métrique (aucune conversion) ; une transition de
 * durée inconnue est portée `plannedSeconds = null` avec sa base absente — JAMAIS une
 * durée inventée ; la mention d'enchaînement est neutre (aucune prédiction physiologique).
 */
object ChainedPlanAdapters {

    /** Sortie du lab : structure équivalente ChainedPlan (noms alignés sur le contrat de Claude). */
    data class ChainedPhase(
        val id: String,
        val order: Int,
        val sportKey: String,
        val titleFr: String,
        val stepIds: List<String>,
        val metricFr: String?,
        val chainedNoteFr: String?,
    )

    data class ChainedTransition(
        val fromId: String,
        val toId: String,
        /** null = inconnue : jamais dessinée comme une durée connue (D1). */
        val plannedSeconds: Int?,
        val basisFr: String?,
    )

    data class ChainedPlan(
        val phases: List<ChainedPhase>,
        val transitions: List<ChainedTransition>,
    )

    /**
     * Famille 5 : `MultisportSession` → `ChainedPlan`.
     * Métrique par discipline via `Phase.label()` du contrat multisport — aucune conversion.
     * Transitions : `TransitionSpec.plannedSeconds` fondé ou null, avec sa base en mots.
     */
    fun fromMultisport(session: MultisportContract.MultisportSession): ChainedPlan {
        val phases = session.orderedPhases.map { p ->
            ChainedPhase(
                id = p.phaseId,
                order = p.order,
                sportKey = p.discipline,
                titleFr = p.discipline.replaceFirstChar { it.uppercase(Locale.FRANCE) },
                stepIds = listOf(p.step.id),
                metricFr = p.metrics.label().removePrefix(p.discipline).trim().ifBlank { null },
                chainedNoteFr = null,
            )
        }
        val transitions = session.transitions.map { t ->
            ChainedTransition(
                fromId = t.fromPhaseId,
                toId = t.toPhaseId,
                plannedSeconds = t.plannedSeconds,
                basisFr = t.basis,
            )
        }
        return ChainedPlan(phases, transitions)
    }

    /**
     * Famille 4 : une séance HYROX est une chaîne course → stations dans l'ordre du plan.
     * Chaque étape MAIN devient une phase portant SA métrique prescrite (`Step.label()`,
     * charge/allure jamais converties). Transitions : le plan HYROX ne prescrit PAS de
     * durée de transition — `plannedSeconds = null`, base absente, durée inconnue DITE.
     */
    fun fromHyrox(report: HyroxPrograms.Report, pack: Pack): ChainedPlan? {
        val plan = report.plan ?: return null
        val mains = plan.steps.filter { it.block == Block.MAIN }
        require(mains.isNotEmpty()) { "Une séance HYROX sans étape de travail n'a pas de chaîne." }
        val phases = mains.mapIndexed { index, step ->
            ChainedPhase(
                id = step.id,
                order = index + 1,
                sportKey = step.exercise,
                titleFr = pack.exercises.firstOrNull { it.id == step.exercise }?.fr ?: step.exercise,
                stepIds = listOf(step.id),
                metricFr = step.label(),
                chainedNoteFr = null,
            )
        }
        val transitions = phases.zipWithNext().map { (a, b) ->
            ChainedTransition(
                fromId = a.id,
                toId = b.id,
                plannedSeconds = null,
                basisFr = "durée inconnue : le plan HYROX ne prescrit pas de durée de transition, aucune n'est inventée",
            )
        }
        return ChainedPlan(phases, transitions)
    }

    /** Bilan (écran `ChainedSummary2027` de Claude) : prévu/réalisé par phase, écarts dits. */
    data class ChainedPhaseSummaryFr(
        val phaseId: String,
        val titleFr: String,
        val order: Int,
        val plannedFr: String,
        val doneFr: String,
        /** null si aucune donnée réalisée : absence DITE, jamais « 0 fait ». */
        val deviationFr: String?,
    )

    fun summaryFr(plan: ChainedPlan, session: Session): List<ChainedPhaseSummaryFr> {
        val byStep = session.actual.groupBy { it.step }
        return plan.phases.map { phase ->
            val step = session.plan.steps.firstOrNull { it.id == phase.stepIds.first() }
            val done = byStep[phase.stepIds.first()].orEmpty()
            ChainedPhaseSummaryFr(
                phaseId = phase.id,
                titleFr = phase.titleFr,
                order = phase.order,
                plannedFr = phase.metricFr ?: step?.label() ?: "prescription non transportée",
                doneFr = if (done.isEmpty()) "aucune série enregistrée pour cette phase"
                else "${done.size} série(s) enregistrée(s)",
                deviationFr = when {
                    done.isEmpty() -> "Aucune donnée réalisée pour cette phase : absence dite, pas un zéro."
                    step != null && done.size < step.sets -> "${step.sets - done.size} série(s) non réalisée(s) — constat, aucune interprétation."
                    else -> null
                },
            )
        }
    }

    /** Transition pour le bilan : durée inconnue toujours dite comme telle (D1). */
    fun transitionFr(t: ChainedTransition): String =
        if (t.plannedSeconds == null)
            "Transition ${t.fromId} → ${t.toId} : durée inconnue, aucune valeur inventée."
        else
            "Transition ${t.fromId} → ${t.toId} : ${HumanDuration.seconds(t.plannedSeconds.toLong(), HumanDuration.Precision.EXACT)} (${t.basisFr ?: "base non transportée"})."
}
