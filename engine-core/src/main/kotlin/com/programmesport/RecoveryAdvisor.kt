package com.programmesport

import java.time.ZoneId
import kotlin.math.abs

/**
 * FAMILLE 7 — Santé, fatigue et récupération.
 *
 * Ce moteur est une AIDE À LA RÉCUPÉRATION et à l'adaptation de charge, pas un
 * dispositif de diagnostic. Règles absolues :
 * - il fonctionne avec AUCUNE donnée physiologique connectée (fatigue déclarative seule) ;
 * - les données absentes restent absentes (jamais « normales »), les anciennes sont dites ;
 * - une estimation de fatigue reste une ESTIMATION : jamais transformée en certitude ;
 * - aucune détection de blessure, aucun diagnostic : en cas de douleur préoccupante
 *   (redFlag) → recommandation de suspendre l'exercice concerné et de solliciter un avis
 *   médical adapté ;
 * - recommandations explicables (chaque avis cite ses faits) et réversibles (aucune
 *   écriture, aucun entraînement forcé) ;
 * - communique par contrat avec le Coach/calendrier (family 10) et le journal (famille 13)
 *   sans les implémenter à nouveau.
 */
object RecoveryAdvisor {

    private const val DAY = 86_400_000L

    enum class DataState { AVAILABLE, ABSENT, STALE, ESTIMATED, DECLARED }

    data class PhysioSignals(
        val sleepHours: Double?,
        val sleepAt: Long?,
        val restingHr: Double?,
        val restingHrAt: Long?,
        val hrvMs: Double?,
        val hrvAt: Long?,
        val weightKg: Double?,
        val weightAt: Long?,
    )

    data class PerceivedState(
        val fatigue1to10: Int?,
        val soreness1to10: Int? = null,
        val sorenessZones: Set<String> = emptySet(),
        val painIds: Set<String> = emptySet(),
        val at: Long,
    )

    data class SignalReading(
        val metric: String,
        val state: DataState,
        val value: Double?,
        val ageHours: Long?,
        val statement: String,
        /** Provenance transportée, jamais inférée d'un nom de fournisseur. */
        val origin: Origin? = null,
        /** Valeurs distinctes relevées pour la même métrique — contradiction DITE, jamais moyennée. */
        val conflictingValues: List<Double> = emptyList(),
    )

    enum class RecommendationKind { KEEP, REDUCE_VOLUME, REDUCE_INTENSITY, REST_DAY, SUBSTITUTE_EXERCISE, SUSPEND_AND_MEDICAL }

    data class Recommendation(
        val kind: RecommendationKind,
        val headline: String,
        val facts: List<String>,
        val suggestion: String,
        val confidence: String,
    )

    data class RecoveryReport(
        val signals: List<SignalReading>,
        val recentLoad: TrainingLoadSnapshot,
        val perceived: SignalReading?,
        val warnings: List<String>,
        val recommendations: List<Recommendation>,
        val explanation: String,
        val dataHonesty: List<String>,
    )

    data class TrainingLoadSnapshot(
        val sessions7d: Int,
        val minutes7d: Long,
        val hard7d: Int,
        val minutes28d: Long,
        val sessions28d: Int,
        /** Rapport charge 7 j / charge 28 j (0-2+) ; null = historique insuffisant. */
        val acuteChronicRatio: Double?,
        val minutes7dBefore: Long,
    )

    /**
     * Charge récente et cumulée à partir des seules activités RÉALISÉES (correction
     * pré-audit : une séance PLANNED ne compte pas dans la charge physique ; annulées,
     * planifiées et futures exclues).
     */
    fun loadSnapshot(input: Input, now: Long): TrainingLoadSnapshot {
        val done = SportHistory.realizedActivities(input, now)
        val last7 = done.filter { it.at > now - 7L * DAY }
        val prev7 = done.filter { it.at > now - 14L * DAY && it.at <= now - 7L * DAY }
        val last28 = done.filter { it.at > now - 28L * DAY }
        val min7 = last7.sumOf { it.duration ?: 0L } / 60
        val min28 = last28.sumOf { it.duration ?: 0L } / 60
        val hard7 = last7.count { (it.rpe ?: 0.0) >= 7.0 || it.sets.any { s -> s.rir != null && s.rir!! <= 1 } }
        val acr = if (min28 >= 60) min7.toDouble() / (min28.toDouble() / 4.0) else null
        return TrainingLoadSnapshot(
            sessions7d = last7.size,
            minutes7d = min7,
            hard7d = hard7,
            minutes28d = min28,
            sessions28d = last28.size,
            acuteChronicRatio = acr,
            minutes7dBefore = prev7.sumOf { it.duration ?: 0L } / 60,
        )
    }

    private fun reading(metric: String, value: Double?, at: Long?, now: Long, unit: String, labels: Pair<String, String>, origin: Origin? = null, conflicts: List<Double> = emptyList()): SignalReading? {
        if (value == null || at == null) return null
        val age = (now - at).coerceAtLeast(0)
        val hours = age / 3_600_000
        val conflictNote = if (conflicts.size > 1) " ${conflicts.size} valeurs distinctes relevées (${conflicts.joinToString()} $unit) : contradiction conservée, jamais moyennée." else ""
        return when {
            hours <= 36 -> SignalReading(metric, DataState.AVAILABLE, value, hours, "Mesure ${labels.first} de $value $unit il y a ${hours} h : disponible.$conflictNote", origin, conflicts)
            hours <= 7 * 24 -> SignalReading(metric, DataState.STALE, value, hours, "Mesure ${labels.first} de $value $unit vieille de ${hours / 24} jours : transportée mais signalée ancienne.$conflictNote", origin, conflicts)
            else -> SignalReading(metric, DataState.STALE, value, hours, "Mesure ${labels.first} de ${hours / 24} jours : trop ancienne pour influencer la récupération, elle est ignorée du calcul.", origin, conflicts)
        }
    }

    /** Signaux physiologiques depuis des observations canoniques (metrics: sleep/rhr/hrv/weight). */
    fun signals(observations: List<Observation>, now: Long): List<SignalReading> {
        val out = mutableListOf<SignalReading>()
        fun latest(metric: String, unit: String? = null) =
            observations.filter { it.metric == metric && (unit == null || it.unit == unit) && it.at <= now }
                .sortedWith(compareBy<Observation> { it.at }.thenBy { it.id })
        fun emit(metric: String, label: Pair<String, String>, unit: String, rows: List<Observation>) {
            val latestRow = rows.lastOrNull() ?: return
            // Contradiction : valeurs distinctes le même jour — conservées et dites, jamais moyennées.
            val conflicts = rows.filter { absDays(it.at, latestRow.at) == 0L }.map { it.value }.distinct().sorted()
            reading(metric, latestRow.value, latestRow.at, now, unit, label, latestRow.source.origin, conflicts)?.let { out += it }
        }
        emit("sleep", "du sommeil" to "sommeil", "h", latest("sleep", "h"))
        emit("resting_heart_rate", "de FC au repos" to "FC repos", "bpm", latest("resting_heart_rate") + latest("rhr"))
        emit("hrv", "de VFC" to "VFC", "ms", latest("hrv"))
        emit("weight", "du poids" to "poids", "kg", latest("weight", "kg"))
        return out
    }

    private fun absDays(a: Long, b: Long): Long = abs(a - b) / DAY

    /**
     * Avis de récupération. Fonctionne avec zéro donnée connectée : la fatigue déclarée
     * et la charge calculée depuis le journal suffisent ; chaque absence est dite.
     */
    fun review(
        input: Input,
        perceived: PerceivedState?,
        observations: List<Observation>,
        now: Long,
        zone: ZoneId,
    ): RecoveryReport {
        val honesty = mutableListOf<String>()
        val warnings = mutableListOf<String>()
        val recs = mutableListOf<Recommendation>()
        val physio = signals(observations, now)
        val load = loadSnapshot(input, now)
        val facts = mutableListOf<String>()
        facts += "Charge 7 jours : ${load.sessions7d} séance(s), ${load.minutes7d} min dont ${load.hard7d} difficile(s) (durées déclarées ou importées, annulées exclues)."

        if (input.activities.isEmpty() && perceived == null) {
            honesty += "Aucune activité ni déclaration : le moteur ne peut rien conclure sur la fatigue — inconnu, jamais « reposé »."
        }
        if (load.minutes28d < 60) {
            honesty += "Historique insuffisant (${load.minutes28d} min sur 28 jours) : le rapport aigu/chronique n'est pas affirmé."
        }
        listOf("sleep" to "sommeil", "resting_heart_rate" to "FC de repos", "hrv" to "VFC").forEach { (m, label) ->
            if (physio.none { it.metric == m && it.state != DataState.STALE }) {
                honesty += "$label : aucune donnée récente — absence traitée comme absence, jamais comme « normale »."
            }
        }

        var perceivedReading: SignalReading? = null
        if (perceived != null) {
            require(perceived.fatigue1to10 == null || perceived.fatigue1to10 in 0..10) { "Fatigue déclarée hors bornes" }
            require(perceived.soreness1to10 == null || perceived.soreness1to10 in 0..10) { "Courbatures déclarées hors bornes" }
            require(perceived.at <= now) { "Déclaration datée dans le futur : refusée, jamais réinterprétée." }
            perceivedReading = SignalReading(
                "perceived_fatigue", DataState.DECLARED, perceived.fatigue1to10?.toDouble(),
                (now - perceived.at).coerceAtLeast(0) / 3_600_000,
                "Fatigue déclarée ${perceived.fatigue1to10}/10, courbatures ${perceived.soreness1to10 ?: "non déclarées"}/10${if (perceived.sorenessZones.isEmpty()) "" else " (${perceived.sorenessZones.joinToString()})"} : déclaration subjective, jamais une mesure.",
                Origin.MANUAL,
            )
            facts += perceivedReading.statement
        } else {
            honesty += "Aucune déclaration subjective récente : l'avis repose uniquement sur la charge calculée."
        }

        val activePain = input.pain.filter { it.status != "resolved" && it.at <= now && (it.until == null || it.until!! > now) }
        val concerning = activePain.filter { it.redFlag }
        if (concerning.isNotEmpty()) {
            concerning.forEach { p ->
                warnings += "Douleur signalée avec marque préoccupante (zone ${p.zone}) : pas un diagnostic — suspendre l'exercice concerné et solliciter un avis médical adapté est la recommandation."
                recs += Recommendation(
                    RecommendationKind.SUSPEND_AND_MEDICAL,
                    "Suspendre et consulter",
                    listOf("Douleur active marquée préoccupante en zone ${p.zone}."),
                    "Suspendre les exercices sollicitant ${p.zone} et solliciter un avis médical adapté. Ce n'est pas un diagnostic : aucune reprise tant que l'avis n'est pas rendu.",
                    "Fondée sur la déclaration de douleur (marque préoccupante) — décision prudente par construction.",
                )
            }
        }

        val recentHardB2b = input.activities.count { a -> a.at > now - 2L * DAY && a.at <= now && ((a.rpe ?: 0.0) >= 7.0 || a.sets.any { it.rir != null && it.rir!! <= 1 }) }
        if (recentHardB2b >= 2) {
            facts += "$recentHardB2b séances difficiles sur les 2 derniers jours."
        }

        val fatigue = perceived?.fatigue1to10
        val soreness = perceived?.soreness1to10
        val acr = load.acuteChronicRatio
        if (acr != null && acr > 1.5) {
            warnings += "Rapport de charge aigu/chronique élevé (${"%.2f".format(acr)} vs 28 jours) : augmentation rapide de la charge — indicateur calculé, pas un état physiologique mesuré."
            facts += "Charge 7 j (${load.minutes7d} min) nettement au-dessus de la moyenne 28 j (${"%.0f".format(load.minutes28d / 4.0)} min/semaine)."
        }
        if (perceived?.sorenessZones?.isNotEmpty() == true && soreness != null && soreness >= 7) {
            recs += Recommendation(
                RecommendationKind.REDUCE_VOLUME,
                "Réduire le volume sur ${perceived.sorenessZones.joinToString()}",
                facts.toList(),
                "Courbatures déclarées fortes ($soreness/10) sur ${perceived.sorenessZones.joinToString()} : proposer de réduire le volume sur ces groupes musculaires aujourd'hui, sans annuler la séance.",
                "Déclaration subjective forte — suggestion, jamais une obligation.",
            )
        }
        if (acr == null && fatigue != null && fatigue >= 8) {
            recs += Recommendation(
                RecommendationKind.REDUCE_INTENSITY,
                "Séance facile recommandée",
                facts.toList(),
                "Fatigue déclarée $fatigue/10 avec un historique insuffisant pour un rapport de charge : proposer une séance facile (intensité réduite), volume conservé.",
                "Déclaration seule — estimation prudente, pas une certitude.",
            )
        }
        if (acr != null && acr > 1.5 && fatigue != null && fatigue >= 7) {
            recs += Recommendation(
                RecommendationKind.REDUCE_VOLUME,
                "Réduire le volume cette semaine",
                facts.toList(),
                "Charge en forte hausse ET fatigue déclarée $fatigue/10 : proposer de réduire le volume de la prochaine séance et de conserver au moins un jour de repos avant la prochaine séance difficile.",
                "Deux signaux concordants (charge calculée + déclaration) — recommandation plus ferme, jamais imposée.",
            )
        }
        if (recentHardB2b >= 2 && (fatigue == null || fatigue >= 5)) {
            recs += Recommendation(
                RecommendationKind.REST_DAY,
                "Journée de récupération",
                facts.toList(),
                "Plusieurs séances difficiles rapprochées : proposer un jour de récupération (marche, mobilité, ou repos complet) avant la prochaine séance difficile.",
                "Charge calculée depuis le journal — estimation d'effort (RPE/RIR déclarés), pas une mesure physiologique.",
            )
        }
        if (recs.none { it.kind != RecommendationKind.SUSPEND_AND_MEDICAL } && perceived == null && load.sessions7d in 1..6 && (acr == null || acr <= 1.3)) {
            recs += Recommendation(
                RecommendationKind.KEEP,
                "Poursuivre la planification",
                facts.toList(),
                "Aucun signal de surcharge : charge ${load.sessions7d} séance(s) sur 7 jours, sans déclaration de fatigue élevée. Poursuivre la planification en conservant les jours de repos déclarés.",
                "Absence de signaux — reste une absence, pas une preuve de fraîcheur.",
            )
        }
        if (recs.isEmpty()) {
            recs += Recommendation(
                RecommendationKind.KEEP,
                "Aucune adaptation nécessaire identifiée",
                facts.toList(),
                "Les données disponibles ne montrent pas de surcharge ; poursuivre tel quel reste la proposition par défaut.",
                "Avis fondé sur les données disponibles listées ; les absences restent des absences.",
            )
        }

        val explanation = buildString {
            append("Avis de récupération calculé sur le journal (activités annulées exclues, doublons fusionnés en amont). ")
            append(if (physio.isEmpty() && perceived == null) "Aucune donnée physiologique ni subjective : avis fondé uniquement sur la charge calculée. " else "")
            append("Ce moteur n'est pas un dispositif de diagnostic : aucune blessure n'est détectée, aucune valeur n'est présentée comme certaine.")
        }
        return RecoveryReport(
            signals = physio,
            recentLoad = load,
            perceived = perceivedReading,
            warnings = warnings,
            recommendations = recs,
            explanation = explanation,
            dataHonesty = honesty,
        )
    }
}
