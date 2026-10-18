package com.programmesport

/** Adaptateur « avant » : base #29 (3c0bea3f) — API historique, budgets IGNORÉS (la base n'a aucun paramètre). */
internal object WeeklyBudgetPlannerAdapter {
    fun plan(pack: Pack, input: Input, engagements: List<SportEngagement>, now: Long, horizon: Int,
             @Suppress("UNUSED_PARAMETER") budgets: StructuredAvailability.WeeklyAvailability?): SportPlanner.Plan =
        SportPlanner.plan(pack, input, engagements, now, horizon)

    fun declaredBudget(@Suppress("UNUSED_PARAMETER") p: SportPlanner.ProposedSession): Int? = null
}
