package com.programmesport

import kotlin.math.roundToInt

/**
 * FAMILLE 2 — scènes pures R4 (tests course 2027 : protocole → chrono → résultat)
 * et R5 (zones FC en séance), délégations §14.1 du kit design de Claude.
 *
 * R4 : modèle « Séance vivante » réduit. Le protocole vient du pack (instruction,
 * échauffement, audio requis) ; les conditions du test sont DITES ; le résultat est
 * un FAIT enregistré, jamais une projection. Sans test comparable : aucune zone
 * n'est affichée comme fiable (R5).
 * R5 : zone = plage chiffrée + mot (jamais seule couleur) ; teinte Cardio côté
 * écran ; le moteur ne devine jamais une FC max.
 */
object RunTestScenes {

    /** R4 — fiche protocole, présentée AVANT le chrono (aucun démarrage implicite). */
    data class TestProtocolSceneFr(
        val titleFr: String,
        val nameFr: String,
        val instructionFr: String,
        val warmupFr: String,
        val measuresFr: String,
        val audioRequiredFr: String,
        val startLabelFr: String,
        /** Conditions dites : la comparaison future ne vaut qu'à protocole identique. */
        val comparabilityFr: String,
    )

    /** R4 — résultat : un fait daté, avec son statut de comparabilité. */
    data class TestResultSceneFr(
        val headlineFr: String,
        val valueFr: String,
        val dateFr: String,
        /** Repère établi / à renouveler : dit, jamais dramatisé. */
        val statusFr: String,
        val nextStepFr: String,
    )

    fun protocol(pack: Pack, testId: String): TestProtocolSceneFr? {
        val t = pack.tests.firstOrNull { it.id == testId } ?: return null
        return TestProtocolSceneFr(
            titleFr = "Test ${t.name}",
            nameFr = t.name,
            instructionFr = t.instruction,
            warmupFr = t.warmup,
            measuresFr = when (t.id) {
                "run_5k", "run_10k", "run_15k", "run_21k" -> "Distance chronométrée : le temps visé se court, il ne se déduit pas d'une autre distance."
                "cooper_720" -> "Distance maximale en 12 minutes : la distance parcourue fixe le repère."
                "leger_20m" -> "Paliers sonores : l'audio guide la cadence, l'arrêt fixe le palier atteint."
                else -> "Protocole : ${t.instruction}"
            },
            audioRequiredFr = if (t.audioRequired)
                "Ce test exige l'audio : vérifiez le volume avant de commencer."
            else "Aucun audio requis pour ce test.",
            startLabelFr = "Commencer le test",
            comparabilityFr = "Un test n'est comparable qu'à un test identique : ce protocole " +
                "(version ${t.version}) fixera votre repère ; les allures en seront dérivées, jamais d'un souhait.",
        )
    }

    fun result(pack: Pack, test: TestResult, zone: java.time.ZoneId): TestResultSceneFr? {
        val protocol = pack.tests.firstOrNull { it.id == test.protocol } ?: return null
        // Smart cast impossible sur une propriété publique d'un autre module : capture locale.
        val distanceM = test.distanceM
        val seconds = test.seconds
        val value = when {
            distanceM != null -> "${number(distanceM / 1000.0)} km"
            seconds != null -> HumanDuration.seconds(seconds.toLong(), HumanDuration.Precision.EXACT)
            else -> "${number(test.value)} ${protocol.unit}"
        }
        // Comparabilité : échauffement fait, protocole respecté, contexte standardisé
        // (règle des moteurs : un test non comparable ne fonde AUCUNE prescription).
        val comparable = test.warmupDone && test.respected && test.context == "standardized"
        return TestResultSceneFr(
            headlineFr = "${protocol.name} — résultat enregistré",
            valueFr = value,
            dateFr = java.time.Instant.ofEpochMilli(test.at).atZone(zone).toLocalDate().toString(),
            statusFr = if (comparable)
                "Repère établi : les prochaines comparaisons se feront à protocole identique."
            else "Résultat enregistré, mais non comparable (échauffement ${if (test.warmupDone) "fait" else "non fait"}, " +
                "protocole ${if (test.respected) "respecté" else "non respecté"}, contexte ${test.context ?: "non standardisé"}) : " +
                "il ne fonde aucune prescription.",
            nextStepFr = "Vos prochaines séances peuvent dériver leurs allures de ce repère — " +
                "aucune projection n'est faite au-delà.",
        )
    }

    /** R5 — une zone cardiaque : plage chiffrée + mot ; jamais seule couleur. */
    data class HrZoneFr(
        val nameFr: String,
        val rangeFr: String,
        val hintFr: String,
    )

    data class HrZonesSceneFr(
        val zones: List<HrZoneFr>,
        /** Sans FC max mesurée ou zones fondées : RIEN n'est affiché comme fiable. */
        val unavailableFr: String?,
    )

    /**
     * Zones depuis une FC max MESURÉE uniquement. Les pourcentages théoriques
     * (220-âge) sont refusés comme fondement de prescription — l'absence est dite.
     */
    fun hrZones(maxHrMeasured: Double?): HrZonesSceneFr {
        if (maxHrMeasured == null || maxHrMeasured <= 0) {
            return HrZonesSceneFr(
                emptyList(),
                "Zones cardiaques non disponibles : aucune fréquence cardiaque maximale mesurée. " +
                    "Les formules d'âge sont des approximations — elles ne fondent aucune prescription ici.",
            )
        }
        fun range(low: Int, high: Int) = "$low à $high bpm"
        return HrZonesSceneFr(
            // Arrondi (roundToInt) — même règle que RunTrainingZones ; la troncature
            // (toInt) élargirait chaque zone d'un bpm par erreur (défaut métier relevé
            // par l'audit : troncature au lieu de l'arrondi attendu).
            listOf(
                HrZoneFr("Endurance fondamentale", range((maxHrMeasured * .60).roundToInt(), (maxHrMeasured * .72).roundToInt()),
                    "Vous pouvez parler en phrases complètes — la base du volume."),
                HrZoneFr("Tempo", range((maxHrMeasured * .72).roundToInt(), (maxHrMeasured * .82).roundToInt()),
                    "Fond actif : effort soutenu mais régulier."),
                HrZoneFr("Seuil", range((maxHrMeasured * .82).roundToInt(), (maxHrMeasured * .92).roundToInt()),
                    "Difficile mais stable : la limite d'un effort prolongé."),
                HrZoneFr("VMA", range((maxHrMeasured * .92).roundToInt(), maxHrMeasured.roundToInt()),
                    "Court et très rapide : fractions, jamais en continu."),
            ),
            null,
        )
    }
}
