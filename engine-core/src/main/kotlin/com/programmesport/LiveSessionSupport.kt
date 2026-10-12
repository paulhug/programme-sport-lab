package com.programmesport

/**
 * FAMILLE 9 (extension) — Résumé de réalisation et reprise de séance.
 *
 * Le moteur d'exécution (SessionReducer) est déjà livré et éprouvé : start, validate,
 * pause/resume, skip, abort, finish, corrections, plan edits. Le présent module ajoute
 * les DEUX lacunes restantes SANS toucher au réducteur :
 *
 * 1. [resume] — reconstruction d'un état de séance à partir d'actions rejouées, avec
 *    idempotence native : rejouer deux fois la même action ne change rien (le réducteur
 *    ignore déjà un id d'action déjà vu) et un état sérialisé + actions restantes suffit
 *    à reprendre après un redémarrage simulé.
 *
 * 2. [summary] — résumé de réalisation prévu/réalisé à la fin (ou l'arrêt) d'une séance :
 *    séries prévues vs réalisées, écarts par étape, tonnage, interruptions, corrections,
 *    provenance conservée. Aucune donnée de prescription n'est perdue (initialPlan).
 */
object LiveSessionResume {

    data class ResumeOutcome(
        val session: Session,
        val replayed: Int,
        val ignoredDuplicates: Int,
        val rejected: List<String>,
    )

    /**
     * Reprise : un état sérialisé (éventuellement vide = séance à reconstruire depuis le
     * début) + les actions dans l'ordre d'émission. Idempotent par construction.
     */
    fun resume(seed: Session?, actions: List<Action>, plan: Plan): ResumeOutcome {
        // L'identité de la séance vient de l'état sérialisé, sinon de la première action —
        // JAMAIS du plan : une action référence toujours la séance où elle a été émise, et
        // un id dérivé du plan rejetterait toutes les actions comme « mauvaise séance ».
        val id = seed?.id ?: actions.firstOrNull()?.session ?: planIdOrGenerated(plan)
        var s = seed ?: SessionReducer.start(id, plan, actions.firstOrNull()?.at ?: 0L)
        var replayed = 0
        var ignored = 0
        val rejected = mutableListOf<String>()
        actions.sortedWith(compareBy<Action> { it.at }.thenBy { it.id }).forEach { a ->
            if (a.session != s.id) {
                rejected += "Action ${a.id} : mauvaise séance (${a.session} != ${s.id}) — ignorée, jamais réinterprétée."
                return@forEach
            }
            val before = s.actions
            // Robustesse de reprise (défaut démontré par l'exécution) : une action
            // rejetée par le réducteur (étape inactive, séance terminée, horloge
            // invalide…) est ÉCARTÉE AVEC SA RAISON — jamais un crash de la reprise,
            // jamais une perte silencieuse : l'action reste listée comme rejetée.
            val next = try {
                SessionReducer.apply(s, a)
            } catch (e: IllegalArgumentException) {
                rejected += "Action ${a.id} (${a.kind}) : ${e.message} — écartée, l'état n'est pas modifié."
                return@forEach
            }
            if (next.actions == before) {
                ignored++
            } else {
                replayed++
            }
            s = next
        }
        return ResumeOutcome(s, replayed, ignored, rejected)
    }

    private fun planIdOrGenerated(plan: Plan) = plan.id.ifBlank { "session-${plan.name}" }

    /**
     * Équivalence d'état après restauration : une séance restaurée depuis son état
     * sérialisé doit répondre exactement comme la séance vivante (invariant de reprise).
     */
    fun restoredMatchesLive(live: Session, restored: Session): List<String> {
        val diffs = mutableListOf<String>()
        if (live.id != restored.id) diffs += "Identifiant de séance divergent"
        if (live.actual.size != restored.actual.size) diffs += "Nombre de séries divergent"
        if (live.actual.map { it.id } != restored.actual.map { it.id }) diffs += "Identifiants de séries divergents"
        if (live.done != restored.done) diffs += "Étapes terminées divergentes"
        if (live.skipped != restored.skipped) diffs += "Étapes sautées divergentes"
        if (live.stage != restored.stage) diffs += "État de progression divergent"
        if (live.finished != restored.finished) diffs += "Fin de séance divergente"
        return diffs
    }

    data class StepOutcome(
        val stepId: String,
        val exercise: String,
        val block: Block,
        val plannedSets: Int,
        val doneSets: Int,
        val plannedReps: Int?,
        val doneReps: Int?,
        val plannedLoadLabel: String,
        val skipped: Boolean,
        val deviation: String?,
    )

    data class RunSummary(
        val sessionId: String,
        val planId: String,
        val started: Long,
        val finished: Long?,
        val finalStage: Stage,
        val steps: List<StepOutcome>,
        val completedSteps: Int,
        val skippedSteps: Int,
        val tonnageKg: Double?,
        val corrections: Int,
        val interruptions: Int,
        val plannedSets: Int,
        val doneSets: Int,
        val completionPercent: Int?,
        val explanations: List<String>,
        val provenance: List<String>,
    )

    /**
     * Résumé prévu/réalisé. `completionPercent` est null si la séance n'a pas de séries
     * prévues — jamais 0 inventé. La provenance de chaque valeur est conservée.
     */
    fun summary(s: Session): RunSummary {
        val explanations = mutableListOf<String>()
        val steps = s.plan.steps.map { step ->
            val rows = s.actual.filter { it.step == step.id }
            val doneReps = rows.mapNotNull { it.reps }.takeIf { rows.any { it.reps != null } }?.sum()
            val plannedReps = step.reps?.let { it * step.sets }
            val skipped = step.id in s.skipped
            val deviation = when {
                skipped -> "Étape sautée : constat, aucune interprétation d'effort."
                rows.isEmpty() && step.id !in s.done -> "Aucune série enregistrée pour cette étape."
                rows.size < step.sets -> "${rows.size} série(s) sur ${step.sets} prévues."
                else -> null
            }
            StepOutcome(
                stepId = step.id,
                exercise = step.exercise,
                block = step.block,
                plannedSets = step.sets,
                doneSets = rows.size,
                plannedReps = plannedReps,
                doneReps = doneReps,
                plannedLoadLabel = step.load.label(),
                skipped = skipped,
                deviation = deviation,
            )
        }
        val tonnage = s.actual
            .filter { it.block == Block.MAIN && it.load.valid() && it.load.kg != null && it.reps != null }
            .sumOf { it.load.kg!! * it.reps!! }
            .takeIf { s.actual.any { it.block == Block.MAIN && it.load.kg != null && it.reps != null } }
        val plannedSets = s.plan.steps.sumOf { it.sets }
        val doneSets = s.actual.size
        val completion = if (plannedSets > 0) (doneSets * 100 / plannedSets) else null
        if (s.finished == null && s.stage != Stage.ABORTED) {
            explanations += "Séance non terminée : le résumé décrit l'état au moment de la lecture, la fin n'est pas inventée."
        }
        if (s.plan.steps.any { it.load.kind == LoadKind.BODYWEIGHT }) {
            explanations += "Les étapes au poids du corps sont libellées « poids du corps » : aucune charge externe n'est suggérée."
        }
        s.plan.steps.filter { it.paceLow != null }.forEach {
            explanations += "Allure cible préservée pour ${it.exercise} : ${pace(it.paceLow!!)} à ${pace(it.paceHigh ?: it.paceLow!!)} (donnée de prescription d'origine)."
        }
        val provenance = mutableListOf<String>(
            "Prescription d'origine : plan ${s.initialPlan?.id ?: s.plan.id} ${s.initialPlan?.let { "(version initiale conservée)" } ?: "(version courante)"}",
        )
        if (s.corrections.isNotEmpty()) {
            provenance += "${s.corrections.size} correction(s) en séance : les valeurs initiales restent lisibles dans les actions."
        }
        if (s.interruptions.isNotEmpty()) {
            provenance += "${s.interruptions.size} interruption(s) déclarée(s) : contexte, jamais un effacement."
        }
        return RunSummary(
            sessionId = s.id,
            planId = s.plan.id,
            started = s.started,
            finished = s.finished,
            finalStage = s.stage,
            steps = steps,
            completedSteps = s.done.size,
            skippedSteps = s.skipped.size,
            tonnageKg = tonnage,
            corrections = s.corrections.size,
            interruptions = s.interruptions.size,
            plannedSets = plannedSets,
            doneSets = doneSets,
            completionPercent = completion,
            explanations = explanations,
            provenance = provenance,
        )
    }
}
