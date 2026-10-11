package com.programmesport

import kotlin.math.abs

/**
 * Simulation de scénarios (P1, famille 1) : le Coach répond à « que se passerait-il si… »
 * sans écrire quoi que ce soit — les trajectoires sont recalculées sur des entrées
 * modifiées et COMPAREES, jamais publiées.
 *
 * Chaque simulation rend :
 * - la trajectoire AVANT (réalité) et la trajectoire APRÈS (scénario hypothétique) ;
 * - un **diff honnête** : ce qui change dans les prochaines séances et les notices, en
 *   nombres (nombre de séances, minutes estimées, objectifs servis) ;
 * - une projection prudente vers l'échéance avec ses incertitudes (elle reprend
 *   `GoalProgress` : sans points comparables suffisants, « aucune projection », jamais
 *   une invention) ;
 * - ce qui ne peut pas être conclu (inconnus dits).
 *
 * Pur : aucune écriture, aucun réseau, aucune horloge (l'instant est reçu).
 */
object ScenarioSimulation {
    private const val DAY = 86_400_000L

    data class TrajectorySummary(
        val sessionCount: Int,
        val estimatedMinutes: Int,
        val goalsServed: Set<String>,
        val notices: List<String>,
    ) {
        companion object {
            fun of(t: CoachTrajectory): TrajectorySummary = TrajectorySummary(
                t.sessions.size,
                t.sessions.sumOf { it.estimatedMinutes },
                t.sessions.flatMap { s -> s.goals.map { it.id } }.toSet(),
                t.notices,
            )
        }
    }

    data class Diff(
        val sessionsBefore: Int,
        val sessionsAfter: Int,
        val minutesBefore: Int,
        val minutesAfter: Int,
        val goalsServedBefore: Set<String>,
        val goalsServedAfter: Set<String>,
        val noticesOnlyAfter: List<String>,
        val explanation: String,
    )

    data class Scenario(
        val kind: String,
        val diff: Diff,
        /** Projection prudente vers l'échéance APRÈS scénario, avec ses incertitudes ; null si indéterminable. */
        val projection: String?,
        val unknowns: List<String>,
    )

    /** Compare honnêtement deux trajectoires : nombres, objectifs servis, notices nouvelles. */
    fun diff(before: CoachTrajectory, after: CoachTrajectory): Diff {
        val b = TrajectorySummary.of(before)
        val a = TrajectorySummary.of(after)
        val noticesOnlyAfter = a.notices.filterNot { it in b.notices.toSet() }
        val explanation = buildString {
            if (a.sessionCount != b.sessionCount) {
                append("${b.sessionCount} → ${a.sessionCount} séance(s) proposée(s). ")
            } else {
                append("Nombre de séances inchangé (${b.sessionCount}). ")
            }
            if (a.estimatedMinutes != b.estimatedMinutes) {
                append("Temps estimé total : ${b.estimatedMinutes} → ${a.estimatedMinutes} min. ")
            }
            val gained = a.goalsServed - b.goalsServed
            val lost = b.goalsServed - a.goalsServed
            if (gained.isNotEmpty()) append("Objectifs désormais servis : ${gained.joinToString()}. ")
            if (lost.isNotEmpty()) append("Objectifs plus servis dans ce scénario : ${lost.joinToString()}. ")
            if (noticesOnlyAfter.isNotEmpty()) append("Nouveaux messages : ${noticesOnlyAfter.joinToString(" ; ")}. ")
            if (a.sessionCount == b.sessionCount && a.estimatedMinutes == b.estimatedMinutes && gained.isEmpty() && lost.isEmpty() && noticesOnlyAfter.isEmpty()) {
                append("Aucun changement observable sur la trajectoire.")
            }
        }
        return Diff(b.sessionCount, a.sessionCount, b.estimatedMinutes, a.estimatedMinutes, b.goalsServed, a.goalsServed, noticesOnlyAfter, explanation.trim())
    }

    /** Projection prudente : reprend l'analyse GoalProgress APRÈS scénario ; jamais une invention. */
    fun projection(pack: Pack, goal: Goal, input: Input, tests: List<TestResult>, observations: List<Observation>, now: Long): String? {
        val analysis = GoalProgress.analyze(pack, goal, input, tests, observations, now)
        return when {
            analysis.facts.isEmpty() -> "Aucune donnée comparable : aucune projection n'est possible sans inventer une tendance."
            else -> analysis.projection + " Confiance ${analysis.confidence.lowercase()} ; le contexte réel (météo, état du jour) n'est pas modélisé."
        }
    }

    /** Scénario : disponibilité réduite (moins de temps par séance). Aucune écriture. */
    fun reducedAvailability(pack: Pack, input: Input, tests: List<TestResult>, now: Long, maxMinutes: Int): Scenario {
        require(maxMinutes > 0) { "Budget temps invalide." }
        val before = Coach.build(pack, input, tests, now)
        val after = Coach.build(pack, input, tests, now, withoutEquipment = false).let { t ->
            // Recalcul avec le budget : le Coach écarte les séances trop longues et le dit.
            t.copy(sessions = t.sessions.filter { it.estimatedMinutes <= maxMinutes })
        }
        val unknowns = listOf(
            "Le budget ne dit rien de votre forme réelle du jour ; les séances écartées restent consultables.",
            "Aucune séance n'est supprimée du journal : ce scénario n'écrit rien.",
        )
        return Scenario(
            "DISPONIBILITÉ RÉDUITE",
            diff(before, after),
            null,
            unknowns,
        )
    }

    /** Scénario : changement de priorité d'un objectif (la trajectoire est recalculée, non publiée). */
    fun priorityChange(pack: Pack, input: Input, tests: List<TestResult>, now: Long, goalId: String, newPriority: Double): Scenario {
        require(newPriority.isFinite() && newPriority in 0.5..1.5) { "Priorité hors bornes." }
        val before = Coach.build(pack, input, tests, now)
        val changed = input.goals.map { if (it.id == goalId) it.copy(priority = newPriority) else it }
        val after = Coach.build(pack, input.copy(goals = changed), tests, now)
        return Scenario(
            "PRIORITÉ MODIFIÉE",
            diff(before, after),
            null,
            listOf("La priorité influe sur l'ordre des propositions, jamais sur l'intensité physique ; les deux restent distinctes."),
        )
    }

    /** Scénario : faisabilité indicative d'une échéance pour un objectif course. */
    fun deadlineFeasibility(pack: Pack, input: Input, tests: List<TestResult>, now: Long, goalId: String): Scenario {
        val goal = input.goals.firstOrNull { it.id == goalId } ?: throw IllegalArgumentException("Objectif introuvable.")
        val before = Coach.build(pack, input, tests, now)
        val after = before // la trajectoire ne change pas : la simulation porte sur la projection.
        val feasibility = if (goal.deadline == null) {
            "Sans échéance, aucune faisabilité n'est mesurable ; fixez une date pour un avis indicatif."
        } else {
            val days = GoalDates.days(goal.deadline!!, now)
            when {
                days < 0 -> "Échéance dépassée : aucune projection."
                else -> {
                    val projectionText = projection(pack, goal, input, tests, emptyList(), now)
                    "Échéance dans $days jour(s). $projectionText"
                }
            }
        }
        return Scenario(
            "FAISABILITÉ ÉCHÉANCE",
            diff(before, after),
            feasibility,
            listOf("Avis indicatif fondé sur les données comparables ; ni une promesse de réussite ni un conseil médical."),
        )
    }
}
