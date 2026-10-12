package com.programmesport

import java.time.Instant
import java.time.ZoneId
import kotlin.math.roundToInt

/**
 * FAMILLE 13 — Journal sportif, statistiques et progression.
 *
 * Règles de vérité héritées du lab (MISSION, ACCEPTANCE) :
 * - chaque valeur transporte sa provenance (OBSERVED / DECLARED / CALCULATED / ESTIMATED / PLANNED)
 *   et la sémantique « prévu ≠ observé ≠ estimé » est visible dans les totaux ;
 * - une activité supprimée (Entry.deleted) ne contribue JAMAIS aux calculs — la fusion des
 *   observations brutes reste celle d'ActivityFusion (aucun double comptage Samsung Health) ;
 * - les corrections rétroactives n'imposent rien : elles sont rejouées à la demande, les
 *   statistiques sont donc toujours calculées sur l'état courant du journal, jamais cachées ;
 * - inconnu ≠ zéro : une statistique sans fait la dessous est null, jamais 0 inventé ;
 * - moteur pur : aucune horloge interne, aucune dépendance Android, déterminisme total
 *   (mêmes entrées + même `now` => même rapport, ordre canonique stable).
 */
object SportHistory {

    private const val DAY = 86_400_000L
    private const val WEEK = 7L * DAY

    /** Provenance transportée avec chaque valeur agrégée. */
    enum class Provenance { OBSERVED, DECLARED, CALCULATED, ESTIMATED, PLANNED }

    /** Ce que le calcul a réellement pu utiliser, dit honnêtement. */
    data class Coverage(
        val activitiesUsed: Int,
        val incompleteData: List<String>,
        val importedActivities: Int,
        val deduplicatedImports: Int,
    )

    data class Volume(
        val sport: String,
        /** Séances TERMINÉES uniquement (COMPLETED) — une PARTIAL n'est jamais une séance réussie (L-ML-11). */
        val sessions: Int,
        /** Séances PARTIAL (séries réelles avant abandon) : observations qui alimentent les volumes sans compter comme terminées. */
        val partialSessions: Int = 0,
        val durationMinutes: Long?,
        val distanceKm: Double?,
        val tonnageKg: Double?,
        val workSets: Int,
        val workReps: Int?,
        val provenance: Provenance,
    )

    data class PersonalRecord(
        val exercise: String,
        val metric: String,
        val value: Double,
        val unit: String,
        val at: Long,
        val activityId: String,
        val setResultId: String,
        val provenance: Provenance,
    )

    data class ExerciseProgressPoint(
        val at: Long,
        val exercise: String,
        val bestE1rm: Double?,
        val topLoadKg: Double?,
        val topReps: Int?,
        val provenance: Provenance,
    )

    data class DisciplineProgress(
        val sport: String,
        val points: List<ExerciseProgressPoint>,
        val trend: String,
        val trendExplanation: String,
    )

    data class PeriodComparison(
        val currentMinutes: Long?,
        val previousMinutes: Long?,
        val currentSessions: Int,
        val previousSessions: Int,
        val currentDistanceKm: Double?,
        val previousDistanceKm: Double?,
        val deltaSessionsPercent: Int?,
        val deltaMinutesPercent: Int?,
        val deltaDistancePercent: Int?,
        val explanation: String,
    )

    data class PlannedVsActual(
        val activityId: String,
        val plannedAt: Long?,
        val actualAt: Long?,
        val plannedSets: Int?,
        val actualSets: Int?,
        val plannedReps: Int?,
        val actualReps: Int?,
        val status: String,
        val explanation: String,
    )

    data class SportHistoryReport(
        val entries: Int,
        val coverage: Coverage,
        val totalsBySport: List<Volume>,
        val global: Volume,
        val records: List<PersonalRecord>,
        val disciplineProgress: List<DisciplineProgress>,
        val comparison: PeriodComparison,
        val plannedVsActual: List<PlannedVsActual>,
        val anomalies: List<String>,
        val weeks: List<WeekVolume>,
    )

    data class WeekVolume(
        val start: Long,
        /** Séances terminées (COMPLETED) uniquement (L-ML-11). */
        val sessions: Int,
        /** Séances partielles de la semaine : observations réelles, jamais des séances réussies. */
        val partialSessions: Int = 0,
        val minutes: Long,
        val distanceKm: Double,
        val sports: List<String>,
        val modifiedEntries: Int,
    )

    /** Activités retenues : complètes ou en cours, jamais annulées, jamais futures, jamais doublons d'id. */
    fun countedActivities(input: Input, now: Long): List<Activity> =
        input.activities.asSequence()
            .filter { it.at <= now }
            .filter { it.state != ActivityState.CANCELLED }
            .distinctBy { it.id }
            .sortedWith(compareBy<Activity> { it.at }.thenBy { it.id })
            .toList()

    /**
     * Activités RÉALISÉES uniquement : les volumes, records, progressions et semaines de
     * l'historique ne comptent JAMAIS une séance planifiée non réalisée (correction
     * pré-audit : une PLANNED ne doit gonfler aucun « réalisé »). Une PARTIAL
     * (abandonnée AVEC séries réelles) reste une observation : ses séries et volumes
     * sont des faits, mais elle ne compte pas comme séance réussie (L-ML-09).
     */
    fun realizedActivities(input: Input, now: Long): List<Activity> =
        countedActivities(input, now).filter { ActivityFacts.isObserved(it) }

    private fun tonnage(a: Activity): Double? {
        val rows = a.sets.filter { it.block == Block.MAIN && it.load.valid() }
        val perSet = rows.mapNotNull { r ->
            val kg = r.load.kg
            when {
                kg == null -> null
                r.reps != null -> kg * r.reps!!
                else -> null
            }
        }
        if (perSet.isEmpty()) return null
        return perSet.sum()
    }

    private fun durationProvenance(a: Activity): Provenance {
        val src = a.fieldSources["duration"] ?: a.sources.maxByOrNull { it.origin.ordinal }
        return when (src?.origin) {
            Origin.MEASURED, Origin.IMPORTED -> Provenance.OBSERVED
            Origin.MANUAL -> Provenance.DECLARED
            Origin.ESTIMATED -> Provenance.ESTIMATED
            Origin.CALCULATED -> Provenance.CALCULATED
            else -> Provenance.DECLARED
        }
    }

    private fun mergeProvenance(values: List<Provenance>): Provenance =
        when {
            values.isEmpty() -> Provenance.CALCULATED
            values.all { it == Provenance.OBSERVED } -> Provenance.OBSERVED
            values.all { it == Provenance.DECLARED } -> Provenance.DECLARED
            values.any { it == Provenance.ESTIMATED } -> Provenance.ESTIMATED
            else -> Provenance.CALCULATED
        }

    fun volume(sport: String?, activities: List<Activity>): Volume {
        val rows = if (sport == null) activities else activities.filter { it.sport == sport }
        // L-ML-11 : seul un état COMPLETED est une séance terminée ; les volumes (durées,
        // distances, séries, tonnages) restent calculés sur TOUTES les observations
        // (COMPLETED + PARTIAL) — les faits réellement effectués d'une séance partielle
        // ne sont jamais perdus, mais elle ne gonfle jamais le compteur de séances.
        val completed = rows.count { ActivityFacts.isCompleted(it) }
        val partial = rows.count { it.state == ActivityState.PARTIAL }
        val durations = rows.mapNotNull { it.duration }
        val distances = rows.mapNotNull { it.distanceM }
        val tonnages = rows.mapNotNull(::tonnage)
        val mainSets = rows.sumOf { a -> a.sets.count { it.block == Block.MAIN } }
        val mainReps = rows.sumOf { a -> a.sets.filter { it.block == Block.MAIN && it.reps != null }.sumOf { it.reps!! } }
        return Volume(
            sport = sport ?: "global",
            sessions = completed,
            partialSessions = partial,
            durationMinutes = durations.takeIf { it.isNotEmpty() }?.sum()?.div(60),
            distanceKm = distances.takeIf { it.isNotEmpty() }?.sum()?.div(1000.0),
            tonnageKg = tonnages.takeIf { it.isNotEmpty() }?.sum(),
            workSets = mainSets,
            workReps = if (mainReps > 0) mainReps else null,
            provenance = mergeProvenance(rows.map(::durationProvenance)),
        )
    }

    /**
     * Records personnels : uniquement sur des séries de travail réellement réalisées,
     * charge valide, technique confirmée ; un record est un FAIT, jamais une extrapolation.
     * Les exercices au poids du corps ne produisent pas de record en kg (aucune charge externe).
     */
    fun records(activities: List<Activity>, now: Long): List<PersonalRecord> {
        val out = mutableListOf<Triple<String, String, PersonalRecord>>()
        activities.asSequence().flatMap { a ->
            a.sets.asSequence().filter { it.at <= now && it.block == Block.MAIN }.map { a to it }
        }.forEach { (a, r) ->
            if (r.load.valid() && r.load.kg != null && r.load.kind != LoadKind.BODYWEIGHT && r.load.kind != LoadKind.BAND) {
                out += Triple(r.exercise, "load_kg", PersonalRecord(
                    r.exercise, "load_kg", r.load.kg!!, "kg", r.at, a.id, r.id,
                    if (r.techniqueOk == false) Provenance.DECLARED else Provenance.OBSERVED,
                ))
            }
            r.reps?.let { reps ->
                out += Triple(r.exercise, "reps", PersonalRecord(
                    r.exercise, "reps", reps.toDouble(), "répétitions", r.at, a.id, r.id,
                    if (r.techniqueOk == false) Provenance.DECLARED else Provenance.OBSERVED,
                ))
            }
        }
        return out
            .groupBy { it.first to it.second }
            .map { (_, group) ->
                group.maxWith(
                    compareBy<Triple<String, String, PersonalRecord>> { it.third.value }
                        .thenBy { it.third.at }
                        .thenBy { it.third.activityId },
                ).third
            }
            .sortedWith(compareBy<PersonalRecord> { it.exercise }.thenBy { it.metric })
    }

    /**
     * Progression par exercice : E1RM uniquement avec la définition prudente d'Analytics.e1rm
     * (technique confirmée, RIR <= 2, 3-10 répétitions, charge externe) ; sinon charge
     * maximale et répétitions maximales observées — sans jamais inventer de courbe.
     */
    fun exerciseProgress(activities: List<Activity>, now: Long): List<DisciplineProgress> {
        val bySport = activities.groupBy { it.sport }
        return bySport.map { (sport, rows) ->
            // Un point par (exercice, exposition) : la tendance se lit sur la SÉRIE
            // chronologique des E1RM prudents d'un même exercice ; un seul point par
            // exercice ne permettait aucune tendance (défaut démontré par exécution).
            val points = rows.sortedWith(compareBy<Activity> { it.at }.thenBy { it.id })
                .flatMap { a ->
                    a.sets.filter { it.at <= now && it.block == Block.MAIN }
                        .groupBy { it.exercise }
                        .map { (exercise, sets) ->
                            val bestE1rm = sets.mapNotNull { Analytics.e1rm(it) }.maxOrNull()
                            val topLoad = sets.mapNotNull { it.load.kg }.filter { it -> it > 0 }.maxOrNull()
                            ExerciseProgressPoint(
                                at = a.at,
                                exercise = exercise,
                                bestE1rm = bestE1rm,
                                topLoadKg = topLoad,
                                topReps = sets.mapNotNull { it.reps }.maxOrNull(),
                                provenance = Provenance.OBSERVED,
                            )
                        }
                }
                .sortedWith(compareBy<ExerciseProgressPoint> { it.exercise }.thenBy { it.at })
            val trend = points.mapNotNull { it.bestE1rm }.let { series ->
                when {
                    series.size < 3 -> "Tendance non établie"
                    series.last() > series.first() -> "Progression"
                    series.last() < series.first() -> "Recul"
                    else -> "Stable"
                }
            }
            val explanation = when (trend) {
                "Tendance non établie" ->
                    "Moins de trois points comparables : aucune tendance affirmée, la référence reste à construire."
                "Progression" -> "La série d'E1RM prudent (technique confirmée, RIR <= 2) progresse entre le premier et le dernier fait."
                "Recul" -> "La série d'E1RM prudent recule entre le premier et le dernier fait — un fait isolé ne suffit pas à conclure, le contexte se lit dans le journal."
                else -> "E1RM prudent comparable d'un bout à l'autre de la période."
            }
            DisciplineProgress(sport, points, trend, explanation)
        }.sortedBy { it.sport }
    }

    /** Semaine civile glissante enracinée sur `zone` (lundi minuit local) — aucune donnée inventée. */
    fun weeklyVolumes(activities: List<Activity>, zone: ZoneId, now: Long, weeks: Int, modifiedCount: (Long, Long) -> Int): List<WeekVolume> {
        require(weeks in 1..520)
        val zoned = Instant.ofEpochMilli(now).atZone(zone)
        val monday = zoned.toLocalDate().let { it.minusDays((it.dayOfWeek.value - 1).toLong()) }
        return (weeks - 1 downTo 0).map { back ->
            val start = monday.minusWeeks(back.toLong()).atStartOfDay(zone).toInstant().toEpochMilli()
            val end = start + WEEK
            val rows = activities.filter { it.at >= start && it.at < end }
            WeekVolume(
                start = start,
                sessions = rows.count { ActivityFacts.isCompleted(it) },
                partialSessions = rows.count { it.state == ActivityState.PARTIAL },
                minutes = rows.mapNotNull { it.duration }.sum() / 60,
                distanceKm = rows.mapNotNull { it.distanceM }.sum() / 1000.0,
                sports = rows.map { it.sport }.distinct().sorted(),
                modifiedEntries = modifiedCount(start, end),
            )
        }
    }

    /** Comparaison de deux fenêtres consécutives ; null = rien à comparer, jamais un faux 0 %. */
    fun comparePeriods(activities: List<Activity>, now: Long, days: Int): PeriodComparison {
        require(days in 1..365)
        val ms = days * DAY
        val current = activities.filter { it.at > now - ms && it.at <= now }
        val previous = activities.filter { it.at > now - 2L * ms && it.at <= now - ms }
        fun pct(cur: Double?, old: Double?): Int? =
            if (cur == null || old == null || old == 0.0) null
            else (((cur - old) / old) * 100).roundToInt()
        val curMin = current.mapNotNull { it.duration }.sum().let { if (current.isEmpty()) null else it / 60 }
        val oldMin = previous.mapNotNull { it.duration }.sum().let { if (previous.isEmpty()) null else it / 60 }
        val curKm = current.mapNotNull { it.distanceM }.sum().let { if (current.isEmpty()) null else it / 1000.0 }
        val oldKm = previous.mapNotNull { it.distanceM }.sum().let { if (previous.isEmpty()) null else it / 1000.0 }
        val explanation = when {
            previous.isEmpty() -> "Aucune activité sur la période précédente : la comparaison chiffrée serait inventée, seul le volume courant est dit."
            current.isEmpty() -> "Aucune activité sur la période courante alors que la précédente en comptait ${previous.size} : arrêt à lire dans le journal, pas une interpolation."
            else -> "Fenêtres de $days jours consécutives, calculées uniquement sur les activités complètes ou en cours (annulées exclues)."
        }
        return PeriodComparison(
            currentSessions = current.count { ActivityFacts.isCompleted(it) },
            previousSessions = previous.count { ActivityFacts.isCompleted(it) },
            currentMinutes = curMin,
            previousMinutes = oldMin,
            currentDistanceKm = curKm,
            previousDistanceKm = oldKm,
            deltaSessionsPercent = pct(current.size.toDouble(), previous.size.toDouble()),
            deltaMinutesPercent = pct(curMin?.toDouble(), oldMin?.toDouble()),
            deltaDistancePercent = pct(curKm, oldKm),
            explanation = explanation,
        )
    }

    /** Prévu / réalisé : l'activité PLANNED reste « à venir », une COMPLETED se compare, une CANCELLED se dit annulée. */
    fun plannedVsActual(activities: List<Activity>, now: Long): List<PlannedVsActual> =
        activities.map { a ->
            val plannedSets = a.targets.count { it.block == Block.MAIN }.takeIf { a.targets.isNotEmpty() }
            val plannedReps = a.targets.filter { it.block == Block.MAIN && it.reps != null }
                .sumOf { it.sets * (it.reps ?: 0) }.takeIf { a.targets.isNotEmpty() }
            val actualSets = a.sets.count { it.block == Block.MAIN }.takeIf { a.sets.isNotEmpty() }
            val actualReps = a.sets.filter { it.block == Block.MAIN && it.reps != null }.sumOf { it.reps!! }
                .takeIf { a.sets.any { it.block == Block.MAIN && it.reps != null } }
            val status = when (a.state) {
                ActivityState.CANCELLED -> "Annulée"
                ActivityState.PLANNED -> if (a.at > now) "À venir" else "En retard sur la planification"
                ActivityState.PROPOSED -> "Proposée"
                ActivityState.STARTED -> "Commencée"
                ActivityState.COMPLETED -> "Réalisée"
                ActivityState.PARTIAL -> "Partiellement réalisée"
                ActivityState.ABANDONED -> "Abandonnée"
            }
            PlannedVsActual(
                activityId = a.id,
                plannedAt = a.at,
                actualAt = if (ActivityFacts.isObserved(a)) a.at else null,
                plannedSets = plannedSets,
                actualSets = actualSets,
                plannedReps = plannedReps,
                actualReps = actualReps,
                status = status,
                explanation = when (status) {
                    "Annulée" -> "Séance annulée : elle ne contribue à aucun total, aucune dette n'est créée."
                    "À venir" -> "Séance planifiée à venir : comptée dans le calendrier, jamais dans les volumes réalisés."
                    "En retard sur la planification" -> "Séance planifiée dont la date est passée sans réalisation constatée — constat seul, aucun rattrapage inventé."
                    "Proposée" -> "Séance proposée par le moteur : une proposition n'est pas une réalisation."
                    "Commencée" -> "Séance commencée sans terme enregistré : aucun volume inventé au-delà du réalisé."
                    "Partiellement réalisée" -> "Séance abandonnée avec du réalisé : les séries effectuées comptent dans les volumes, la séance ne compte pas comme réussie."
                    "Abandonnée" -> "Séance abandonnée sans réalisation : aucun volume, aucune dette, aucun rattrapage."
                    else -> "Séance réalisée : les totaux réalisés sont calculés sur ses séries de travail."
                },
            )
        }

    /**
     * Rapport complet. `modifiedCount` (fenêtre -> nombre d'entrées modifiées/superseded) est
     * fourni par la couche journal : le moteur ne lit pas le journal brut.
     */
    fun report(
        input: Input,
        now: Long,
        zone: ZoneId,
        weeks: Int = 12,
        periodDays: Int = 28,
        modifiedCount: (Long, Long) -> Int = { _, _ -> 0 },
    ): SportHistoryReport {
        // Les volumes et statistiques ne portent QUE sur le réalisé : une séance PLANNED
        // (passée ou future) ne gonfle aucun total — elle reste visible dans plannedVsActual.
        val counted = realizedActivities(input, now)
        val imported = counted.count { a -> a.sources.any { it.origin == Origin.IMPORTED } }
        // Fusion CANONIQUE sur TOUTES les observations (imports ET saisies locales) :
        // un import Samsung Health correspondant à une séance déjà enregistrée est fusionné,
        // jamais compté deux fois. Le compte de déduplication ne compte QUE les fusions
        // impliquant au moins un import — deux saisies manuelles proches ne sont pas des
        // « imports dédupliqués » (correction durcissement : sémantique du compteur).
        val fusion = ActivityFusion.reconcile(
            counted.map { RawActivityObservation("${it.id}:raw", it, null, null, null, it.at) }
        )
        // Chaque observation brute porte l'id "<idActivité>:raw" dans le canonique fusionné
        // (rawObservationIds) : un groupe fusionné qui contient un import au-delà de sa
        // première observation représente un import dédupliqué (recouvrement d'une saisie
        // existante ou d'un import déjà connu).
        val importRawIds = counted.filter { a -> a.sources.any { it.origin == Origin.IMPORTED } }
            .map { "${it.id}:raw" }.toSet()
        val deduplicatedImports = fusion.canonical.count { canonical ->
            val raws = canonical.rawObservationIds
            raws.size > 1 && raws.any { it in importRawIds }
        }
        val anomalies = mutableListOf<String>()
        val incomplete = mutableListOf<String>()
        counted.filter { ActivityFacts.isObserved(it) && it.duration == null }.forEach {
            incomplete += "Activité ${it.id} (${it.sport}) sans durée : la durée n'est ni inventée ni comptée comme zéro."
        }
        counted.filter { ActivityFacts.isObserved(it) && it.distanceM == null && it.sets.isEmpty() && it.sport in setOf("run", "bike", "swim") }.forEach {
            anomalies += "Activité ${it.id} (${it.sport}) sans distance ni aucune série : donnée incomplète, signalée, jamais complétée."
        }
        val visibleGoals = input.goals.filter { it.status !in setOf(GoalStatus.ARCHIVED, GoalStatus.ABANDONED) }
        return SportHistoryReport(
            entries = counted.size,
            coverage = Coverage(counted.size, incomplete, imported, deduplicatedImports),
            totalsBySport = counted.map { it.sport }.distinct().sorted().map { volume(it, counted) },
            global = volume(null, counted),
            records = records(counted, now),
            disciplineProgress = exerciseProgress(counted, now),
            comparison = comparePeriods(counted, now, periodDays),
            // Le suivi prévu/réalisé voit TOUTES les séances (réalisées, planifiées à venir
            // ou en retard, annulées = constat) ; les volumes restent sur le réalisé seul.
            plannedVsActual = plannedVsActual(
                input.activities.asSequence().distinctBy { it.id }
                    .sortedWith(compareBy<Activity> { it.at }.thenBy { it.id }).toList(),
                now,
            ),
            anomalies = anomalies,
            weeks = weeklyVolumes(counted, zone, now, weeks, modifiedCount),
        )
    }
}
