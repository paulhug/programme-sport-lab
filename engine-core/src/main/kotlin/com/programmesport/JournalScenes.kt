package com.programmesport

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * FAMILLE 13 — couche SCÈNE PURE pour les interfaces 2027 (R23 journal, R6 records,
 * R25 badges), délégation §14.1 du kit design de Claude (`docs/design/DESIGN-UX-HANDOFF-2027.md`,
 * SHA `0e6b449`, dépôt produit).
 *
 * Conventions du kit (§12) : la scène est pure, sans Compose ni Android ; les chaînes
 * françaises sont écrites ici (`Fr`), les nombres et unités formatés, les manques
 * EXPLICITES. L'écran ne décide rien ; ces scènes sont les DONNÉES qu'il affiche.
 *
 * Règles de vérité reprises du DATAVIZ-TRUTH et de mes moteurs : absence ≠ zéro,
 * provenance toujours dite (prévu / observé / déclaré / calculé / estimé / confirmé),
 * lacune ≠ pente, aucune valeur inventée.
 */
object JournalScenes {

    /** Une ligne du journal : un fait daté, sourcé, avec son état. */
    data class JournalRowFr(
        val activityId: String,
        val titleFr: String,
        val dateFr: String,
        val summaryFr: String?,
        /** Provenance dite en mots, jamais une supposition. */
        val provenanceFr: String,
        val stateFr: String,
        /** Badges R25 : prévu / observé / déclaré / calculé / estimé / confirmé. */
        val badges: List<String>,
    )

    data class RecordRowFr(
        val exerciseFr: String,
        val metricFr: String,
        val valueFr: String,
        val dateFr: String,
        val provenanceFr: String,
    )

    data class JournalSceneFr(
        val rows: List<JournalRowFr>,
        val recordsFr: List<RecordRowFr>,
        /** En-tête chiffrée : volumes dits, absences dites. */
        val headlineFr: List<String>,
        /** Vide honnête : jamais un compteur à zéro présenté comme une donnée. */
        val emptyFr: String?,
    )

    private val dateFmt = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.FRANCE)

    private fun dateFr(at: Long, zone: ZoneId): String =
        Instant.ofEpochMilli(at).atZone(zone).format(dateFmt)

    private fun provenanceFr(origin: Origin?): String = when (origin) {
        Origin.MEASURED -> "mesuré"
        Origin.IMPORTED -> "importé"
        Origin.MANUAL -> "déclaré"
        Origin.ASSISTANT -> "proposé par l'assistant"
        Origin.CALCULATED -> "calculé"
        Origin.ESTIMATED -> "estimé"
        null -> "provenance non transportée"
    }

    private val PROVENANCE_LABEL = mapOf(
        SportHistory.Provenance.OBSERVED to "observé",
        SportHistory.Provenance.DECLARED to "déclaré",
        SportHistory.Provenance.CALCULATED to "calculé",
        SportHistory.Provenance.ESTIMATED to "estimé",
        SportHistory.Provenance.PLANNED to "prévu",
    )

    fun stateFr(state: ActivityState): String = when (state) {
        ActivityState.COMPLETED -> "réalisée"
        ActivityState.PLANNED -> "planifiée"
        ActivityState.PROPOSED -> "proposée"
        ActivityState.STARTED -> "commencée"
        ActivityState.PARTIAL -> "partiellement réalisée"
        ActivityState.ABANDONED -> "abandonnée"
        ActivityState.CANCELLED -> "annulée"
    }

    /**
     * Scène du journal/historique (R23). Toutes les séances NON annulées sont listées
     * (une annulée reste consultable en historique complet mais n'est pas une ligne
     * d'activité réalisée) ; les volumes ne comptent que le réalisé.
     */
    fun journal(
        input: Input,
        now: Long,
        zone: ZoneId,
        sportLabel: (String) -> String = { ContextLabels.sport(it) },
    ): JournalSceneFr {
        val report = SportHistory.report(input, now, zone)
        val rows = SportHistory.countedActivities(input, now).asReversed().map { a ->
            val origin = a.sources.maxByOrNull { it.origin.ordinal }?.origin
            val badges = buildList {
                add(PROVENANCE_LABEL.getValue(SportHistory.Provenance.valueOf(
                    if (ActivityFacts.isIntent(a)) "PLANNED" else "OBSERVED")))
                origin?.let { add(provenanceFr(it)) }
                if (a.reviewState == ReviewState.VERIFIED && a.state == ActivityState.COMPLETED) add("confirmé")
                if (a.corrected) add("corrigée")
            }.distinct()
            JournalRowFr(
                activityId = a.id,
                titleFr = sportLabel(a.sport).replaceFirstChar { it.uppercase(Locale.FRANCE) },
                dateFr = dateFr(a.at, zone),
                summaryFr = listOfNotNull(
                    a.duration?.let { HumanDuration.seconds(it, HumanDuration.Precision.EXACT) },
                    a.distanceM?.let { "${number(it / 1000.0)} km" },
                ).joinToString(" · ").ifBlank { null },
                provenanceFr = provenanceFr(origin),
                stateFr = stateFr(a.state),
                badges = badges,
            )
        }
        val records = report.records.map { r ->
            RecordRowFr(
                exerciseFr = r.exercise,
                metricFr = if (r.metric == "load_kg") "meilleure charge" else "meilleures répétitions",
                valueFr = "${number(r.value)} ${r.unit}",
                dateFr = dateFr(r.at, zone),
                provenanceFr = PROVENANCE_LABEL.getValue(r.provenance),
            )
        }
        val headline = mutableListOf<String>().apply {
            // L-ML-11 : « réalisée » = terminée (COMPLETED). Une PARTIAL est un fait
            // réel mais jamais une séance réussie : elle est dite séparément.
            val done = report.totalsBySport.sumOf { it.sessions }
            val partial = report.totalsBySport.sumOf { it.partialSessions }
            add("$done activité${if (done > 1) "s" else ""} réalisée${if (done > 1) "s" else ""} sur la période.")
            if (partial > 0) {
                add("$partial séance${if (partial > 1) "s" else ""} partiellement réalisée${if (partial > 1) "s" else ""} : faits conservés (séries, volumes), non comptée${if (partial > 1) "s" else ""} comme terminée${if (partial > 1) "s" else ""}.")
            }
            report.global.durationMinutes?.let { add("${it} minutes d'entraînement au total.") }
                ?: add("Durée totale inconnue : certaines activités n'ont pas de durée renseignée.")
            report.global.distanceKm?.let { add("${number(it)} km cumulés.") }
        }
        val late = report.plannedVsActual.count { it.status == "En retard sur la planification" }
        if (late > 0) addIfMissing(headline, "$late séance(s) planifiée(s) non réalisée(s) à ce jour — constat, rien à rattraper.")
        return JournalSceneFr(
            rows = rows,
            recordsFr = records,
            headlineFr = headline,
            emptyFr = "Aucune activité enregistrée pour l'instant.".takeIf { rows.isEmpty() },
        )
    }

    private fun addIfMissing(list: MutableList<String>, line: String) { list += line }

    /**
     * Scène records (R6) : un record est un FAIT — charge externe uniquement, technique
     * invalidée = déclaré, jamais extrapolé. Poids du corps : pas de record en kg.
     */
    fun records(pack: Pack, input: Input, now: Long, zone: ZoneId): List<RecordRowFr> =
        SportHistory.report(input, now, zone).records.map { r ->
            val exercise = pack.exercises.firstOrNull { it.id == r.exercise }
            RecordRowFr(
                exerciseFr = exercise?.fr ?: r.exercise,
                metricFr = if (r.metric == "load_kg") "meilleure charge" else "meilleures répétitions",
                valueFr = "${number(r.value)} ${r.unit}",
                dateFr = dateFr(r.at, zone),
                provenanceFr = PROVENANCE_LABEL.getValue(r.provenance),
            )
        }
}
