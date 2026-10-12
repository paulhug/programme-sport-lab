package com.programmesport

/**
 * R7 (famille 3) — scène pure : matériel et charges disponibles 2027.
 * Délégation §14.1 du kit : « Page de lecture » + `ListRow` + états §7.
 *
 * Règles métier des moteurs (aucune inventée) : le matériel CONFIRMÉ seul permet une
 * charge ; un inventaire non confirmé est dit non confirmé ; les paliers viennent des
 * valeurs déclarées de l'équipement — JAMAIS un incrément par défaut ; le poids du
 * corps n'est pas un « matériel » et n'a pas de palier.
 */
object EquipmentScenes {

    data class EquipmentRowFr(
        val id: String,
        val nameFr: String,
        /** Convention dite en mots : « au total, barre comprise », « par main »… */
        val conventionFr: String,
        val valuesFr: String?,
        /** null = non confirmé : absence dite, jamais « 0 kg ». */
        val confirmedFr: String,
        val inUseFr: String?,
    )

    data class EquipmentSceneFr(
        val rows: List<EquipmentRowFr>,
        val headlineFr: String,
        val emptyFr: String?,
    )

    private fun convention(kind: LoadKind, tare: Double?): String = when (kind) {
        LoadKind.BAR_TOTAL -> "Charge au total, barre comprise${tare?.let { " (barre $it kg)" } ?: " — tare de barre non déclarée, valeur totale exigée"}"
        LoadKind.PAIR -> "Paire : charge par main"
        LoadKind.OBJECT -> "Objet unique"
        LoadKind.MACHINE -> "Valeur affichée sur la machine"
        LoadKind.ADDED_UNKNOWN_TARE -> "Poids ajoutés, tare inconnue"
        LoadKind.BODYWEIGHT_PLUS -> "Poids du corps + lest"
        LoadKind.BAND -> "Élastique (résistance nominale)"
        LoadKind.BODYWEIGHT -> "Poids du corps — aucun matériel requis"
    }

    fun equipment(pack: Pack, input: Input, equipmentInUse: Set<String> = emptySet()): EquipmentSceneFr {
        val rows = input.equipment.map { e ->
            EquipmentRowFr(
                id = e.id,
                nameFr = e.name,
                conventionFr = convention(e.kind, e.tare),
                valuesFr = e.values.takeIf { it.isNotEmpty() }
                    ?.joinToString(", ") { "${number(it)} kg" }
                    ?: e.bands.takeIf { it.isNotEmpty() }?.joinToString(),
                confirmedFr = if (e.confirmed) "Confirmé" else "Déclaré, non confirmé — aucune progression ne s'appuie dessus",
                inUseFr = "utilisé dans les prescriptions actuelles".takeIf { e.id in equipmentInUse },
            )
        }
        return EquipmentSceneFr(
            rows = rows,
            headlineFr = "Les paliers de charge viennent uniquement des valeurs déclarées de votre " +
                "matériel confirmé — jamais d'un incrément par défaut.",
            emptyFr = "Aucun matériel déclaré pour l'instant : les séances au poids du corps restent " +
                "pleinement disponibles.".takeIf { rows.isEmpty() },
        )
    }
}

/**
 * R15 (famille 8) — scène pure : sources / consentements / montres (réglages 2027).
 * Règles : consentement explicite et révocable ; provenance et fuseau toujours dits ;
 * les connecteurs non disponibles disent POURQUOI (ConnectorRegistry), jamais « non configuré ».
 */
object SourcesScenes {

    data class SourceRowFr(
        val connectorId: String,
        val nameFr: String,
        val readinessFr: String,
        val detailFr: String,
        /** Consentement : jamais demandé ≠ refusé. */
        val consentStateFr: String,
    )

    data class SourcesSceneFr(
        val rows: List<SourceRowFr>,
        val timezoneFr: String,
        val privacyFr: String,
    )

    fun sources(
        connectors: List<ConnectorDescriptor>,
        consented: Set<String>,
        zone: java.time.ZoneId,
    ): SourcesSceneFr {
        val rows = connectors.map { c ->
            SourceRowFr(
                connectorId = c.id,
                nameFr = c.title,
                readinessFr = when (c.readiness) {
                    ConnectorReadiness.AVAILABLE -> "Disponible"
                    ConnectorReadiness.NEEDS_USER_ACTION -> "Action de votre part requise"
                    ConnectorReadiness.NEEDS_CREDENTIALS -> "Identifiants ou service tiers requis"
                    ConnectorReadiness.NEEDS_THIRD_PARTY -> "Accord d'un tiers requis"
                    ConnectorReadiness.PLANNED -> "Prévu, pas encore implémenté"
                    else -> c.readiness.label
                },
                detailFr = c.blocker.ifBlank { "Ce que cette source fait : ${c.capability}." },
                consentStateFr = when {
                    c.id in consented -> "Accordé — révocable à tout moment"
                    else -> "Jamais demandé — aucun import n'a lieu sans votre accord explicite"
                },
            )
        }
        return SourcesSceneFr(
            rows = rows,
            timezoneFr = "Fuseau de vos données : ${zone.id} — les heures affichées sont locales, " +
                "les enregistrements conservent leur fuseau d'origine.",
            privacyFr = "Aucune donnée ne quitte cet appareil : les connecteurs lisent, " +
                "ils n'émettent rien vers l'extérieur.",
        )
    }
}
