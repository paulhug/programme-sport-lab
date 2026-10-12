package com.programmesport

/**
 * FAMILLE 7 (R14) — scène pure de saisie d'une douleur, décision D2 de Claude
 * (ARBITRAGES-UX-2027, kit v1.2). AUCUN nouveau modèle : le `Pain` du domain-model
 * reste la cible ; cette scène VALIDE et libelle, l'écran présente, l'hôte écrit.
 *
 * Règles D2 : urgence en premier (15/112) ; zone sur BodyMap (granularité ZONE,
 * jamais muscle — pas de suggestion de diagnostic) ; intensité 0-10 SANS
 * présélection, vide = inconnue ; restrictions avec leur portée en clair ;
 * phrase de tête « cette saisie adapte les propositions ; elle ne pose pas de
 * diagnostic » ; reçu APRÈS écriture réelle.
 */
object PainEntryScene {

    /** État de saisie — porté par l'hôte (brouillon conservé), validé par la scène. */
    data class Draft(
        val redFlag: Boolean? = null,
        val zone: String? = null,
        val side: String? = null,
        val intensity: Int? = null,
        val avoidZone: Boolean = true,
        val noRun: Boolean = false,
        val noImpact: Boolean = false,
        val noHeavy: Boolean = false,
        val noOverhead: Boolean = false,
        val context: String = "",
        val note: String = "",
    )

    data class UrgencyFr(
        val questionFr: String,
        /** Affiché immédiatement si redFlag = true : jamais retardé (D2.1). */
        val messageFr: String,
        val quickRecordFr: String,
    )

    data class PainEntrySceneFr(
        val headlineFr: String,
        val urgency: UrgencyFr,
        val zoneLabelFr: String?,
        val zoneErrorFr: String?,
        val intensityLabelFr: String,
        val intensityStateFr: String,
        val restrictionsFr: List<RestrictionFr>,
        val canSave: Boolean,
        val saveLabelFr: String,
        val blockingFr: List<String>,
    )

    data class RestrictionFr(
        val id: String,
        val labelFr: String,
        val effectFr: String,
        val checked: Boolean,
    )

    fun urgency(): UrgencyFr = UrgencyFr(
        questionFr = "Douleur thoracique, malaise, signe neurologique ou douleur brutale sévère ?",
        messageFr = "Interrompez l'effort. En urgence : 15 ou 112.",
        quickRecordFr = "Signaler comme alerte (rouge) et enregistrer en un toucher — le reste devient facultatif.",
    )

    /**
     * Validation : redFlag répondu AVANT tout (l'urgence ne se devine pas) ; zone
     * obligatoire en granularité zone ; intensité 0-10 ou inconnue (null = choix
     * explicite non fait) ; longueurs bornées ; side uniquement si la zone est latérale.
     */
    fun validate(draft: Draft, pack: Pack): PainEntrySceneFr {
        val errors = mutableListOf<String>()
        if (draft.redFlag == null)
            errors += "Répondez d'abord à la question d'urgence — elle ne se devine pas."
        val zoneError = when {
            draft.redFlag == true -> null // urgence : le reste est facultatif (D2.1)
            draft.zone == null -> "Choisissez la zone douloureuse sur la carte — sans cela, l'app ne sait pas quoi éviter."
            draft.zone !in BodyLocation.zones.keys -> "Zone inconnue du modèle : choisissez parmi les zones de la carte."
            else -> null
        }
        if (zoneError != null) errors += zoneError
        if (draft.intensity != null && draft.intensity !in 0..10)
            errors += "L'intensité est un entier de 0 à 10 — ou laissez vide : « inconnue »."
        if (draft.context.length > 200) errors += "Contexte trop long (200 caractères au plus)."
        if (draft.note.length > 500) errors += "Note trop longue (500 caractères au plus)."
        val sideError = if (draft.side != null && draft.side !in listOf("gauche", "droit", "les deux"))
            "Côté inconnu." else null
        if (sideError != null) errors += sideError!!

        val zoneLabel = draft.zone?.let {
            val name = BodyLocation.zones[it] ?: it
            draft.side?.let { s -> "$name · $s" } ?: name
        }
        val restrictions = listOf(
            RestrictionFr("zone", "Éviter cette zone", "Aucune proposition ne sollicitera « $zoneLabel ».", draft.avoidZone),
            RestrictionFr("no_run", "Sans course", "Aucune course ne sera proposée tant que la restriction est active.", draft.noRun),
            RestrictionFr("no_impact", "Sans impact", "Aucun exercice avec impact (saut, course) ne sera proposé.", draft.noImpact),
            RestrictionFr("no_heavy", "Sans charge lourde", "Aucune charge lourde ne sera proposée sur les zones concernées.", draft.noHeavy),
            RestrictionFr("no_overhead", "Sans travail au-dessus de la tête", "Aucun exercice bras au-dessus des épaules ne sera proposé.", draft.noOverhead),
        )
        val canSave = errors.isEmpty()
        return PainEntrySceneFr(
            headlineFr = "Cette saisie adapte les propositions ; elle ne pose pas de diagnostic.",
            urgency = urgency(),
            zoneLabelFr = zoneLabel,
            zoneErrorFr = zoneError,
            intensityLabelFr = "Intensité (0 à 10)",
            intensityStateFr = when {
                draft.intensity == null -> "Intensité inconnue : aucune valeur présélectionnée, aucune inventée."
                else -> "Intensité déclarée : ${draft.intensity}/10."
            },
            restrictionsFr = restrictions,
            canSave = canSave,
            saveLabelFr = "Enregistrer",
            blockingFr = errors,
        )
    }

    /** Reçu APRÈS écriture réelle (jamais avant) : ce que l'app évite désormais, en mots. */
    fun receiptFr(draft: Draft): String {
        val avoided = mutableListOf<String>()
        if (draft.avoidZone) draft.zone?.let { avoided.add(BodyLocation.zones[it] ?: it) }
        if (draft.noRun) avoided.add("course")
        if (draft.noHeavy) avoided.add("charges lourdes")
        if (draft.noOverhead) avoided.add("travail au-dessus de la tête")
        if (draft.noImpact) avoided.add("impacts")
        return if (avoided.isEmpty())
            "Enregistré. La douleur est suivie ; aucune restriction n'a été demandée."
        else
            "Enregistré. Les prochaines propositions évitent : ${avoided.joinToString()}."
    }
}
