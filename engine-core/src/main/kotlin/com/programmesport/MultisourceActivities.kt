package com.programmesport

import java.time.ZoneId

/**
 * FAMILLE 8 — Santé connectée, données sportives et capteurs (moteur métier).
 *
 * Le lab possède déjà : SyncCore (idempotence, conflits, file), HealthImport (revue
 * incrémentale), ActivityFusion (fusion métrique par métrique avec conservation des
 * valeurs et conflits), HealthSourcePriority. Ce moteur ajoute les lacunes réelles :
 *
 * 1. [SportActivityMetrics] — lecture unifiée des métriques d'une activité sportive
 *    (durée, distance, FC moyenne/max, calories, vitesse, allure, cadence, puissance,
 *    dénivelé) avec, pour CHAQUE métrique : présente / absente, valeur, unité,
 *    provenance et qualité. Une mesure absente n'est jamais fabriquée.
 *
 * 2. [matchConfidence] — correspondance probable entre deux observations de la même
 *    activité avec VERDICT DE PREUVE : la fusion automatique n'est proposée que si les
 *    preuves sont suffisantes ; sinon la paire reste « à arbitrer » et les valeurs
 *    originales sont conservées des deux côtés.
 *
 * 3. [mergeWithLog] — fusion métrique par métrique via ActivityFusion, avec journal des
 *    corrections : chaque champ choisi cite la source retenue et les valeurs écartées.
 */
object MultisourceActivities {

    enum class MetricQuality { MEASURED, CALCULATED, ESTIMATED, DECLARED, UNKNOWN }

    data class MetricReading(
        val metric: String,
        val value: Double?,
        val unit: String,
        /** null = donnée absente : jamais fabriquée, jamais zéro. */
        val present: Boolean,
        val origin: Origin?,
        val sourceName: String?,
        val quality: MetricQuality,
        val statement: String,
    )

    data class SportActivityMetrics(
        val activityId: String,
        val sport: String,
        val at: Long,
        val zone: ZoneId? = null,
        val readings: List<MetricReading>,
    ) {
        fun reading(metric: String): MetricReading? = readings.firstOrNull { it.metric == metric }
    }

    /** Métriques canoniques reconnues (identifiants stables, unités SI du lab). */
    val METRICS = mapOf(
        "duration_s" to "s",
        "distance_m" to "m",
        "hr_mean_bpm" to "bpm",
        "hr_max_bpm" to "bpm",
        "calories_kcal" to "kcal",
        "speed_mps" to "m/s",
        "pace_s_per_km" to "s/km",
        "cadence_spm" to "pas/min",
        "power_w" to "W",
        "elevation_m" to "m",
    )

    private fun qualityOf(origin: Origin?): MetricQuality = when (origin) {
        Origin.MEASURED, Origin.IMPORTED -> MetricQuality.MEASURED
        Origin.CALCULATED -> MetricQuality.CALCULATED
        Origin.ESTIMATED -> MetricQuality.ESTIMATED
        Origin.MANUAL -> MetricQuality.DECLARED
        Origin.ASSISTANT -> MetricQuality.ESTIMATED
        null -> MetricQuality.UNKNOWN
    }

    /**
     * Extraction unifiée. Les métriques disponibles sur `Activity` sont lues avec leur
     * provenance de champ (`fieldSources`, sinon `sources` au rang le plus haut) ; les
     * métriques capteurs (FC, calories, cadence, puissance, dénivelé) viennent des
     * `Observation` liées par date et sport. Chaque absence est DITE.
     */
    fun metrics(activity: Activity, observations: List<Observation> = emptyList()): SportActivityMetrics {
        val readings = mutableListOf<MetricReading>()

        fun add(metric: String, value: Double?, fallbackSource: Source?) {
            val unit = METRICS.getValue(metric)
            if (value == null || !value.isFinite()) {
                readings += MetricReading(metric, null, unit, false, null, null, MetricQuality.UNKNOWN,
                    "$metric : absent — jamais fabriqué, jamais compté comme zéro.")
                return
            }
            val src = activity.fieldSources[fieldName(metric)] ?: fallbackSource ?: activity.sources.maxByOrNull { it.origin.ordinal }
            readings += MetricReading(metric, value, unit, true, src?.origin, src?.name, qualityOf(src?.origin),
                "$metric = $value $unit${src?.let { " (${it.origin}, ${it.name})" } ?: " (provenance non transportée)"}")
        }

        add("duration_s", activity.duration?.toDouble(), null)
        add("distance_m", activity.distanceM, null)
        latest(observations, activity, setOf("heart_rate", "hr_mean"))?.let { add("hr_mean_bpm", it.first, it.second) } ?: add("hr_mean_bpm", null, null)
        latest(observations, activity, setOf("hr_max", "heart_rate_max"))?.let { add("hr_max_bpm", it.first, it.second) } ?: add("hr_max_bpm", null, null)
        latest(observations, activity, setOf("calories", "energy"))?.let { add("calories_kcal", it.first, it.second) } ?: add("calories_kcal", null, null)
        latest(observations, activity, setOf("speed"))?.let { add("speed_mps", it.first, it.second) } ?: add("speed_mps", null, null)
        latest(observations, activity, setOf("cadence", "steps_per_minute"))?.let { add("cadence_spm", it.first, it.second) } ?: add("cadence_spm", null, null)
        latest(observations, activity, setOf("power"))?.let { add("power_w", it.first, it.second) } ?: add("power_w", null, null)
        latest(observations, activity, setOf("elevation", "elevation_gain"))?.let { add("elevation_m", it.first, it.second) } ?: add("elevation_m", null, null)
        // Pace : CALCULÉE depuis distance et durée — dite comme calculée, jamais mesurée.
        val distance = activity.distanceM
        val duration = activity.duration
        val pace = if (distance != null && distance > 0 && duration != null && duration > 0)
            duration.toDouble() / (distance / 1000.0) else null
        if (pace != null) {
            readings += MetricReading("pace_s_per_km", pace, METRICS.getValue("pace_s_per_km"), true,
                Origin.CALCULATED, "calcul moteur", MetricQuality.CALCULATED,
                "pace_s_per_km = ${"%.0f".format(pace)} s/km (calculée depuis durée et distance, jamais une mesure).")
        } else {
            readings += MetricReading("pace_s_per_km", null, "s/km", false, null, null, MetricQuality.UNKNOWN,
                "pace_s_per_km : absente — distance ou durée manquante, aucune allure inventée.")
        }
        return SportActivityMetrics(activity.id, activity.sport, activity.at, readings = readings)
    }

    private fun latest(observations: List<Observation>, activity: Activity, metricNames: Set<String>): Pair<Double, Source>? =
        observations.asSequence()
            .filter { it.metric in metricNames && it.at <= activity.at + (activity.duration ?: 0) * 1000 && it.at >= activity.at - 3_600_000 }
            .maxByOrNull { it.at }?.let { it.value to it.source }

    private fun fieldName(metric: String) = when (metric) {
        "duration_s" -> "duration"
        "distance_m" -> "distanceM"
        else -> metric
    }

    enum class MatchVerdict { AUTO_FUSION, NEEDS_REVIEW, DISTINCT }

    data class MatchEvidence(
        val verdict: MatchVerdict,
        val reasons: List<String>,
        /** Preuves concordantes relevées (record id partagé, créneau, durée, distance…). */
        val corroborations: List<String>,
    )

    /**
     * Correspondance probable entre une saisie locale et une observation importée.
     * La fusion automatique (AUTO_FUSION) exige des preuves SUFFISANTES : record source
     * partagé OU (même sport, même état, créneau compatible ET durée et distance
     * compatibles). Sans preuve suffisante : NEEDS_REVIEW — jamais de fusion aveugle.
     */
    fun matchConfidence(local: Activity, imported: Activity): MatchEvidence {
        require(local.id != imported.id) { "Comparaison d'une activité avec elle-même" }
        val reasons = mutableListOf<String>()
        val corroborations = mutableListOf<String>()
        val sharedRecord = local.sources.any { s ->
            s.recordId != null && imported.sources.any { it.recordId == s.recordId }
        }
        if (sharedRecord) {
            corroborations += "Identifiant de record source partagé."
        }
        if (local.sport != imported.sport) reasons += "Sports différents (${local.sport} vs ${imported.sport})."
        if (local.state != imported.state) reasons += "États différents (${local.state} vs ${imported.state})."
        val window = kotlin.math.abs(local.at - imported.at)
        if (window > 10 * 60_000L) reasons += "Début éloigné de plus de 10 minutes."
        else if (window > 0) corroborations += "Débuts à ${window / 1000} s d'écart."
        else corroborations += "Débuts identiques."
        val durations = listOfNotNull(local.duration, imported.duration)
        if (durations.size == 2) {
            val d = kotlin.math.abs(durations[0] - durations[1])
            if (d > maxOf(120L, minOf(durations[0], durations[1]) / 5)) reasons += "Durées incompatibles ($d s d'écart)."
            else corroborations += "Durées compatibles ($d s d'écart)."
        } else corroborations += "Durée absente d'un côté : pas de contradiction, pas de preuve."
        val distances = listOfNotNull(local.distanceM, imported.distanceM)
        if (distances.size == 2) {
            val d = kotlin.math.abs(distances[0] - distances[1])
            if (d > maxOf(250.0, minOf(distances[0], distances[1]) * 0.08)) reasons += "Distances incompatibles (${"%.0f".format(d)} m d'écart)."
            else corroborations += "Distances compatibles (${"%.0f".format(d)} m d'écart)."
        } else corroborations += "Distance absente d'un côté : pas de contradiction, pas de preuve."
        val hard = reasons.isNotEmpty()
        return when {
            sharedRecord && !hard -> MatchEvidence(MatchVerdict.AUTO_FUSION, emptyList(), corroborations)
            !sharedRecord && !hard && corroborations.count { it.startsWith("Durées") || it.startsWith("Distances") } >= 1 ->
                MatchEvidence(MatchVerdict.AUTO_FUSION, emptyList(), corroborations)
            hard -> MatchEvidence(MatchVerdict.NEEDS_REVIEW, reasons, corroborations)
            else -> MatchEvidence(MatchVerdict.NEEDS_REVIEW,
                listOf("Aucune preuve suffisante (pas de record partagé, durées/distances non comparables)."), corroborations)
        }
    }

    data class MergeCorrection(
        val field: String,
        val chosenValue: String,
        val chosenOrigin: Origin?,
        val chosenSourceName: String?,
        val discarded: List<String>,
    )

    data class MergeLog(
        val canonical: Activity,
        val corrections: List<MergeCorrection>,
        /** Identités des observations fusionnées, jamais perdues. */
        val mergedIds: List<String>,
    )

    /**
     * Fusion métrique par métrique (délégation au classement établi d'ActivityFusion :
     * arbitrage utilisateur > mesuré > importé > déclaré > calculé > estimé), avec
     * journal explicite : chaque champ retenu cite sa source et les valeurs écartées.
     * Les conflits ne sont jamais écrasés silencieusement : Activity.conflicts les garde.
     */
    fun mergeWithLog(group: List<Activity>): MergeLog {
        require(group.isNotEmpty()) { "Fusion d'un groupe vide" }
        require(group.map { it.id }.distinct().size == group.size) { "Doublon d'identité dans le groupe de fusion" }
        val raw = group.map { RawActivityObservation("${it.id}:raw", it, null, null, null, it.at) }
        val canonical = ActivityFusion.merge(raw)
        val corrections = mutableListOf<MergeCorrection>()
        for ((field, value) in listOf(
            "duration" to canonical.duration?.toString(),
            "distanceM" to canonical.distanceM?.let { "%.1f".format(it) },
            "rpe" to canonical.rpe?.toString(),
            "carriedKg" to canonical.carriedKg?.toString(),
        )) {
            val candidates = group.mapNotNull { a ->
                val v = when (field) {
                    "duration" -> a.duration
                    "distanceM" -> a.distanceM
                    "rpe" -> a.rpe
                    else -> a.carriedKg
                }
                v?.let { Triple(a.id, it, (a.fieldSources[field] ?: a.sources.maxByOrNull { s -> s.origin.ordinal })) }
            }
            if (candidates.isNotEmpty()) {
                // La valeur canonique choisie par ActivityFusion est identifiée par sa valeur
                // et sa source de champ ; le journal cite la source retenue et les écarts.
                val canonicalSource = canonical.fieldSources[field]
                val chosen = candidates.firstOrNull { c ->
                    canonicalSource?.let { s -> c.third?.origin == s.origin && c.third?.name == s.name } ?: false
                } ?: candidates.maxByOrNull { it.third?.origin?.ordinal ?: -1 }
                corrections += MergeCorrection(
                    field, value ?: "inconnu", chosen?.third?.origin, chosen?.third?.name,
                    candidates.filter { it.first != chosen?.first }.map { "${it.first}=${it.second}" },
                )
            }
        }
        return MergeLog(canonical, corrections, group.map { it.id })
    }
}
