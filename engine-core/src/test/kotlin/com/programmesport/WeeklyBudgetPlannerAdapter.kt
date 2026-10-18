package com.programmesport

/**
 * Adaptateur de test des contre-épreuves « budgets hebdomadaires » (P2).
 *
 * Version AMÉLIORÉE : transmet les budgets à [SportPlanner.plan]. Pour l'exécution « avant »
 * sur la base #29 (qui n'a pas ce paramètre), la version de base de cet adaptateur — conservée
 * dans docs/evidence/grokbot2-sportplanner-weekly-budgets/avant/WeeklyBudgetPlannerAdapter.base.kt —
 * appelle l'API historique et IGNORE les budgets (c'est exactement ce que fait la base) ; les
 * assertions des contre-épreuves sont identiques dans les deux exécutions.
 */
internal object WeeklyBudgetPlannerAdapter {
    fun plan(pack: Pack, input: Input, engagements: List<SportEngagement>, now: Long, horizon: Int,
             budgets: StructuredAvailability.WeeklyAvailability?): SportPlanner.Plan =
        SportPlanner.plan(pack, input, engagements, now, horizon, budgets)

    fun declaredBudget(p: SportPlanner.ProposedSession): Int? = p.declaredDayBudgetMinutes
}
