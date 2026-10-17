package com.programmesport.outing

/**
 * Lecture du plan déjà mesuré. Ne recalcule pas la géométrie.
 * Un dénivelé partiel reste un nombre, mais il n'est pas le total du parcours.
 */
object PlanFigures {
    enum class Kind { MEASURED, JUSTIFIED_ESTIMATE, UNCERTAIN, NOT_CALCULABLE }

    data class Figure(val kind: Kind, val value: Double?, val textFr: String)

    fun distance(plan: CoursePlan): Figure = when {
        plan.pathAbsent || plan.distanceM == null ->
            Figure(Kind.NOT_CALCULABLE, null, "Distance non calculée : une étape n'a pas de chemin.")
        else ->
            Figure(Kind.MEASURED, plan.distanceM,
                "Somme des chemins reçus, répétitions explicites. Aucune liaison n'est ajoutée entre les étapes.")
    }

    fun ascent(plan: CoursePlan): Figure = when {
        plan.ascentM == null ->
            Figure(Kind.NOT_CALCULABLE, null, "Dénivelé non calculé : aucune altitude reçue.")
        plan.elevationPartial ->
            Figure(Kind.UNCERTAIN, plan.ascentM,
                "Somme des seuls écarts reçus. Des altitudes manquent : ce n'est pas le dénivelé du parcours.")
        else ->
            Figure(Kind.JUSTIFIED_ESTIMATE, plan.ascentM,
                "Somme des écarts d'altitude reçus, sans hystérésis. Ce n'est pas une pente de terrain.")
    }
}
