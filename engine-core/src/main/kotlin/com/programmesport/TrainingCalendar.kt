package com.programmesport

import java.time.Instant
import java.time.ZoneId

/**
 * FAMILLE 10 — Calendrier et planification.
 *
 * Règles héritées : le moteur ne construit PAS un calendrier imposé — il ordonne des
 * propositions issues du Coach, détecte les conflits et explique chaque déplacement.
 * Une séance de club ou de natation est une VRAIE charge (trainingLoad), pas une
 * activité gratuite. Toute décision automatique est :
 *   - explicables : chaque entrée porte ses raisons ;
 *   - réversibles : rien n'est écrit dans le journal par ce moteur ;
 *   - prudentes : une indisponibilité déclarée bloque, un inconnu n'interdit rien.
 */
object TrainingCalendar {

    private const val DAY = 86_400_000L
    const val MAX_PLANNED_DAYS = 366

    enum class LoadClass { RECOVERY, LIGHT, MODERATE, HARD }

    data class Availability(
        /** 1 = lundi … 7 = dimanche ; absent = inconnu (jamais « indisponible »). */
        val minutesByDay: Map<Int, Int>,
        /** Jours explicitement déclarés sans séance ; inconnu ≠ repos. */
        val restDays: Set<Int> = emptySet(),
        /** Périodes indisponibles (début inclus, fin exclue) en millisecondes. */
        val unavailable: List<Pair<Long, Long>> = emptyList(),
    ) {
        init {
            minutesByDay.forEach { (d, m) ->
                require(d in 1..7) { "Jour de semaine invalide : $d" }
                require(m > 0) { "Budget nul interdit : une absence déclarée passe par restDays, pas par un budget 0." }
            }
        }
    }

    data class PlannedSession(
        val id: String,
        val goalId: String?,
        val sport: String,
        val at: Long,
        val minutes: Int,
        val load: LoadClass,
        val hardWork: Boolean,
        val source: String,
        val title: String,
        val reasons: List<String>,
    )

    data class CalendarChange(
        val kind: String,
        val sessionId: String,
        val fromAt: Long,
        val toAt: Long,
        val explanation: String,
    )

    data class CalendarWeek(
        val start: Long,
        val sessions: List<PlannedSession>,
        val restDays: List<Int>,
        val minutes: Int,
        val hardCount: Int,
        val loadVerdict: String,
    )

    data class CalendarReport(
        val sessions: List<PlannedSession>,
        val weeks: List<CalendarWeek>,
        val changes: List<CalendarChange>,
        val conflicts: List<String>,
        val explanations: List<String>,
        val unknowns: List<String>,
    )

    fun loadClass(minutes: Int, hardWork: Boolean): LoadClass = when {
        hardWork && minutes >= 45 -> LoadClass.HARD
        hardWork -> LoadClass.MODERATE
        minutes >= 60 -> LoadClass.MODERATE
        else -> LoadClass.LIGHT
    }


    fun weekStart(at: Long, zone: ZoneId): Long {
        val zoned = Instant.ofEpochMilli(at).atZone(zone)
        val monday = zoned.toLocalDate().minusDays((zoned.dayOfWeek.value - 1).toLong())
        return monday.atStartOfDay(zone).toInstant().toEpochMilli()
    }

    private fun overlaps(a: PlannedSession, b: PlannedSession): Boolean {
        val aEnd = a.at + a.minutes * 60_000L
        val bEnd = b.at + b.minutes * 60_000L
        return a.at < bEnd && b.at < aEnd
    }

    /**
     * Ordonnanceur déterministe : les séances candidates (propositions Coach, séances de club
     * fixes) sont placées sur leurs créneaux ; un conflit détecté est résolu par priorité
     * d'objectif puis par charge (la séance fixe de club gagne sur une proposition mobile),
     * et CHAQUE déplacement est expliqué. Aucune séance n'est supprimée silencieusement.
     */
    fun schedule(
        candidates: List<PlannedSession>,
        availability: Availability,
        zone: ZoneId,
        horizonDays: Int,
    ): CalendarReport {
        require(horizonDays in 1..MAX_PLANNED_DAYS)
        require(candidates.map { it.id }.distinct().size == candidates.size) { "Identifiants de séances planifiées dupliqués" }
        val explanations = mutableListOf<String>()
        val unknowns = mutableListOf<String>()
        val changes = mutableListOf<CalendarChange>()
        val conflicts = mutableListOf<String>()

        val fixed = candidates.filter { it.source == "club" || it.source == "course" }
        val mobile = candidates.filter { it.source !in setOf("club", "course") }
        val placed = mutableListOf<PlannedSession>()
        placed += fixed

        val unavailableAt = { at: Long -> availability.unavailable.any { at >= it.first && at < it.second } }

        if (availability.restDays.size >= 7) {
            // Tous les jours déclarés sans séance : aucune invention d'exception, la demande
            // est refusée avec sa raison — jamais un crash, jamais une séance supprimée.
            throw IllegalArgumentException("Tous les jours de la semaine sont déclarés sans séance : aucune planification n'est possible sans contradiction avec les repos déclarés.")
        }
        mobile.sortedWith(
            compareByDescending<PlannedSession> { it.hardWork }
                .thenBy { it.at }
                .thenBy { it.id },
        ).forEach { c ->
            var slot = c.at
            val initial = c.at
            var attempts = 0
            var placedOk = false
            while (attempts < horizonDays * 2 && !placedOk) {
                val dow = Instant.ofEpochMilli(slot).atZone(zone).dayOfWeek.value
                val inRest = dow in availability.restDays
                val blockedWindow = unavailableAt(slot)
                val collision = placed.firstOrNull { it.id != c.id && overlaps(it, c.copy(at = slot)) }
                when {
                    inRest -> {
                        conflicts += "« ${c.title} » ne peut pas rester le jour $dow (déclaré sans séance) : elle est décalée au premier jour non déclaré de repos."
                        slot += DAY
                        attempts++
                    }
                    blockedWindow -> {
                        conflicts += "« ${c.title} » tombait sur une période indisponible déclarée : elle est décalée d'un jour, la séance reste visible."
                        slot += DAY
                        attempts++
                    }
                    collision != null -> {
                        val keep = collision
                        conflicts += "« ${keep.title} » (${keep.source}, charge ${keep.load}) et « ${c.title} » se chevauchaient le ${Instant.ofEpochMilli(slot).atZone(zone).toLocalDate()} : la séance FIXE est conservée, « ${c.title} » est décalée d'un jour."
                        slot += DAY
                        attempts++
                    }
                    else -> placedOk = true
                }
            }
            if (placedOk) {
                if (slot != initial) {
                    changes += CalendarChange(
                        "rescheduled", c.id, initial, slot,
                        "« ${c.title} » déplacée du ${Instant.ofEpochMilli(initial).atZone(zone).toLocalDate()} au ${Instant.ofEpochMilli(slot).atZone(zone).toLocalDate()} (${conflicts.takeLast(1).firstOrNull() ?: "raison consignée")}). L'identité, l'objectif et la charge de la séance sont conservés ; la date initiale reste dans l'historique des propositions.",
                    )
                }
                placed += c.copy(at = slot)
            } else {
                changes += CalendarChange(
                    "unplaced", c.id, initial, initial,
                    "« ${c.title} » n'a pas pu être placée sur l'horizon de $horizonDays jours : laissée à sa date, jamais supprimée.",
                )
                placed += c
            }
        }

        val sorted = placed.sortedWith(compareBy<PlannedSession> { it.at }.thenBy { it.id })
        val weeks = buildWeeks(sorted, availability, zone, horizonDays, unknowns)
        if (availability.minutesByDay.isEmpty() && availability.restDays.isEmpty()) {
            unknowns += "Aucune disponibilité déclarée : l'ordonnanceur ne rejette aucune séance pour cause de budget, et n'affirme aucun jour libre."
        }
        (1..7).filter { it !in availability.minutesByDay && it !in availability.restDays }.forEach {
            unknowns += "Jour $it sans déclaration : inconnu — ni refusé ni confirmé libre."
        }
        return CalendarReport(sorted, weeks, changes, conflicts, explanations, unknowns)
    }

    private fun buildWeeks(
        sessions: List<PlannedSession>,
        availability: Availability,
        zone: ZoneId,
        horizonDays: Int,
        unknowns: MutableList<String>,
    ): List<CalendarWeek> {
        if (sessions.isEmpty()) return emptyList()
        val first = weekStart(sessions.minOf { it.at }, zone)
        val last = weekStart(sessions.maxOf { it.at }, zone)
        val out = mutableListOf<CalendarWeek>()
        var start = first
        while (start <= last) {
            val rows = sessions.filter { it.at >= start && it.at < start + 7L * DAY }
            val hard = rows.count { it.hardWork }
            val minutes = rows.sumOf { it.minutes }
            val verdict = when {
                rows.isEmpty() -> "Semaine sans séance planifiée sur le calendrier."
                hard >= 4 -> "$hard séances difficiles cette semaine : surcharge potentielle, une allégation (décharger une séance) est la première recommandation."
                hard >= 3 && minutes > 600 -> "$hard séances difficiles et $minutes minutes : semaine exigeante, les jours de repos déclarés doivent être préservés."
                else -> "$hard séance(s) difficile(s), $minutes minutes : charge lisible."
            }
            if (hard >= 4) unknowns += verdict
            out += CalendarWeek(start, rows, availability.restDays.sorted(), minutes, hard, verdict)
            start += 7L * DAY
        }
        return out
    }

    /** Report d'une séance : l'identité (id, titre, source, objectif) est préservée, la date bouge. */
    fun postpone(session: PlannedSession, toAt: Long, zone: ZoneId): Pair<PlannedSession, CalendarChange> {
        require(toAt > session.at) { "Un report va vers l'avant : $toAt <= ${session.at}" }
        val moved = session.copy(at = toAt)
        val change = CalendarChange(
            "postponed", session.id, session.at, toAt,
            "« ${session.title} » reportée du ${Instant.ofEpochMilli(session.at).atZone(zone).toLocalDate()} au ${Instant.ofEpochMilli(toAt).atZone(zone).toLocalDate()} : même séance, même objectif, aucune dette créée — la date initiale reste dans l'historique.",
        )
        return moved to change
    }

    /**
     * Réévaluation après imprévu : une séance manquée (date passée, non réalisée) est
     * proposée à J+1..J+7 selon les disponibilités, jamais « rattrapée » en double.
     * L'historique réel (activités) n'est jamais modifié.
     */
    fun replanMissed(
        planned: List<PlannedSession>,
        completedActivityIds: Set<String>,
        now: Long,
        availability: Availability,
        zone: ZoneId,
    ): List<CalendarChange> {
        val changes = mutableListOf<CalendarChange>()
        planned.filter { it.at < now && it.id !in completedActivityIds }.forEach { missed ->
            val dow = Instant.ofEpochMilli(missed.at).atZone(zone).dayOfWeek.value
            // Les candidats partent de « maintenant » : une séance manquée n'est jamais
            // re-proposée à une date passée (elle resterait manquée en boucle).
            val target = (0..6L).map { now + it * DAY }
                .filter { it > missed.at }
                .firstOrNull { at ->
                    val d = Instant.ofEpochMilli(at).atZone(zone).dayOfWeek.value
                    d !in availability.restDays &&
                        availability.unavailable.none { at >= it.first && at < it.second } &&
                        planned.none { p -> p.id != missed.id && p.at >= now && overlaps(p, missed.copy(at = at)) }
                }
            changes += if (target == null) {
                CalendarChange(
                    "missed_kept", missed.id, missed.at, missed.at,
                    "« ${missed.title} » (jour $dow) manquée sans créneau libre trouvé sur 7 jours : elle reste visible à sa date passée — constat, aucun rattrapage forcé.",
                )
            } else {
                CalendarChange(
                    "missed_reproposed", missed.id, missed.at, target,
                    "« ${missed.title} » manquée : nouvelle proposition le ${Instant.ofEpochMilli(target).atZone(zone).toLocalDate()} (premier créneau hors repos et hors conflit). L'identité de la séance est conservée ; aucun doublon n'est créé.",
                )
            }
        }
        return changes
    }
}
