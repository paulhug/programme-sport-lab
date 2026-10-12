package com.programmesport

/**
 * Tractions lestées (famille 3, P3) — progression vers la charge ajoutée, uniquement
 * fondée sur des faits : le passage au lest n'est proposé qu'après des tractions AU POIDS
 * DU CORPS démontrées avec la marge prévue, et le palier de lest n'est dérivé que du
 * matériel réellement déclaré (valeurs confirmées), jamais inventé.
 *
 * Lois du domaine :
 * - sans exposition comparable au poids du corps réussie : aucune proposition de lest
 *   (la capacité doit être démontrée avant d'être surchargée) ;
 * - le palier de lest vient du MATÉRIEL DÉCLARÉ (valeurs confirmées) : aucune valeur
 *   par défaut, aucun « +2,5 kg standard » si l'utilisateur n'a pas déclaré ce lest ;
 * - la convention est explicite : « poids du corps + N kg » (BODYWEIGHT_PLUS) ;
 * - la progression reste prudente : UN SEUL palier proposé, après deux expositions
 *   comparables réussies ; jamais de cumul de paliers sans nouvelle réussite.
 */
object WeightedPullups {

    data class Advice(
        /** Charge proposée (BODYWEIGHT_PLUS, kg = lest ajouté) — jamais le poids du corps deviné. */
        val addedKg: Double,
        /** Identifiants des activités témoins (expositions au poids du corps réussies). */
        val evidence: List<String>,
        val reason: String,
    )

    private const val DAY = 86_400_000L

    /**
     * Règles explicites :
     * - l'exercice doit être une traction (pullup) au poids du corps dans l'historique ;
     * - deux expositions comparables réussies (répétitions cibles atteintes, RIR ≥ 2,
     *   technique confirmée, contexte normal, à moins de 7 jours d'écart) ;
     * - le lest proposé = le PLUS PETIT palier > 0 du matériel confirmé ;
     * - aucune exposition récente (> 7 jours) : consolider avant de lester ;
     * - matériel non confirmé : aucun lest, la raison le dit.
     */
    fun advise(
        pack: Pack,
        history: List<Activity>,
        addedWeightValues: List<Double>,
        addedWeightConfirmed: Boolean,
        targetReps: Int,
        now: Long,
    ): Advice? {
        if (!addedWeightConfirmed || addedWeightValues.none { it > 0 })
            return null
        val all = ExerciseProgress.exposures(history, "pullup", now)
        val bodyweight = all.filter { e ->
            e.key.load.kind == LoadKind.BODYWEIGHT && e.usual && e.techniqueKnown
        }
        if (bodyweight.size < 2) return null
        val last2 = bodyweight.takeLast(2)
        if (last2.map { it.activity }.distinct().size < 2) return null
        if (last2.last().at - last2.first().at >= 7L * DAY) return null
        if (now - last2.last().at >= 7L * DAY) return null
        val succeeded = last2.all { e ->
            e.sets.all { it.reps != null && it.reps!! >= targetReps && it.rir != null && it.rir!! >= 2 }
        }
        if (!succeeded) return null
        val step = addedWeightValues.filter { it > 0 }.minOrNull() ?: return null
        return Advice(
            addedKg = step,
            evidence = last2.map { it.activity },
            reason = "Deux séances de tractions au poids du corps réussies avec la marge prévue : " +
                "un premier palier de lest (${number(step)} kg ajoutés, poids du corps + ${number(step)} kg) peut être " +
                "envisagé pour une prochaine séance, après vérification des contraintes du jour. " +
                "Aucune performance extrapolée du poids du corps au lest.",
        )
    }
}
