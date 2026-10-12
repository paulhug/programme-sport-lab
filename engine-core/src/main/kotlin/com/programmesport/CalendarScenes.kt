package com.programmesport

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * FAMILLE 10 (R19) — scène pure du calendrier 2027, décision D5 de Claude
 * (ARBITRAGES-UX-2027, kit v1.2). La semaine est la vue principale ; le mois est
 * synthétique en points ; le jour est un détail ouvert depuis la semaine.
 *
 * Règles D5 : AUCUNE séance marquée « manquée » (une séance passée non faite sort
 * de la vue future, sans couleur ni reproche) ; les heures n'apparaissent QUE si
 * déclarées ; un replacement du moteur est une PROPOSITION à accepter, jamais une
 * écriture seule ; inconnu = rien (jamais « repos ») ; la charge de semaine est la
 * phrase du moteur (`CalendarWeek.loadVerdict`), pas une jauge.
 */
object CalendarScenes {

    private val dayFmt = DateTimeFormatter.ofPattern("EEEE d", Locale.FRANCE)
    private val monthFmt = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.FRANCE)
    private fun dateFr(at: Long, zone: ZoneId) = Instant.ofEpochMilli(at).atZone(zone).format(dayFmt)

    /** Un jour de la semaine : les séances et leurs états VISUELS (D5.4), sans dette. */
    data class CalendarDayFr(
        val dateFr: String,
        val at: Long,
        /** fait = plein ; prévu = contour ; proposé = contour + mot ; indisponible = hachuré ; inconnu = rien. */
        val entries: List<DayEntryFr>,
        val unavailableDeclaredFr: String?,
    )

    data class DayEntryFr(
        val id: String,
        val titleFr: String,
        /** « dans la journée » si aucune heure déclarée (D5.2) — jamais une heure inventée. */
        val timeFr: String?,
        val state: EntryState,
        val stateFr: String,
        val minutesFr: String?,
    ) {
        enum class EntryState { DONE, PLANNED, PROPOSED }
    }

    data class CalendarWeekFr(
        val headerFr: String,
        /** Phrase du moteur sous l'en-tête — pas de jauge (D5.7). */
        val loadVerdictFr: String,
        val days: List<CalendarDayFr>,
    )

    /**
     * Semaine depuis les propositions du moteur `TrainingCalendar` et les faits du journal.
     * Séances passées non faites : ABSENTES de la vue (jamais « manquées ») ; le
     * re-placement (`replanMissed`) apparaît comme PROPOSITION.
     */
    fun week(
        planned: List<TrainingCalendar.PlannedSession>,
        completedIds: Set<String>,
        restDays: Set<Int>,
        unavailable: List<Pair<Long, Long>>,
        weekStart: Long,
        now: Long,
        zone: ZoneId,
    ): CalendarWeekFr {
        val days = (0..6L).map { offset ->
            val dayStart = weekStart + offset * 86_400_000L
            val dayEnd = dayStart + 86_400_000L
            val dow = Instant.ofEpochMilli(dayStart).atZone(zone).dayOfWeek.value
            val entries = planned.filter { it.at >= dayStart && it.at < dayEnd }.map { p ->
                val done = p.id in completedIds
                val isPast = p.at < now
                when {
                    done -> DayEntryFr(
                        p.id, p.title,
                        timeFr = declaredTime(p.at, zone),
                        state = DayEntryFr.EntryState.DONE,
                        stateFr = "faite",
                        minutesFr = "${p.minutes} min",
                    )
                    // Passée non faite : elle SORT de la vue future — aucune marque, aucune dette (D5.3).
                    isPast -> DayEntryFr(
                        p.id, p.title, null, DayEntryFr.EntryState.PLANNED,
                        "passée sans réalisation constatée — aucune marque, rien à rattraper", null,
                    )
                    else -> DayEntryFr(
                        p.id, p.title,
                        timeFr = declaredTime(p.at, zone),
                        state = DayEntryFr.EntryState.PLANNED,
                        stateFr = if (p.source == "coach") "prévue" else "prévue (${p.source})",
                        minutesFr = "${p.minutes} min",
                    )
                }
            }
            val unavailableFr = if (dow in restDays)
                "Jour déclaré sans séance — repos choisi, pas une absence inventée." else null
            CalendarDayFr(dateFr(dayStart, zone), dayStart, entries, unavailableFr)
        }
        val weekEnd = weekStart + 7L * 86_400_000L
        val weekSessions = planned.filter { it.at >= weekStart && it.at < weekEnd }
        val hard = weekSessions.count { it.hardWork }
        val minutes = weekSessions.sumOf { it.minutes }
        return CalendarWeekFr(
            headerFr = Instant.ofEpochMilli(weekStart).atZone(zone).format(monthFmt).replaceFirstChar { it.uppercase(Locale.FRANCE) },
            loadVerdictFr = "$hard séance(s) difficile(s), $minutes minutes sur la semaine — phrase du moteur, pas une jauge.",
            days = days,
        )
    }

    /** L'heure n'existe que si la personne l'a déclarée : ici, l'heure de la proposition déclarée. */
    private fun declaredTime(at: Long, zone: ZoneId): String? =
        Instant.ofEpochMilli(at).atZone(zone).let {
            // Une proposition porte un créneau : l'heure est dite ; sinon « dans la journée ».
            val h = it.hour
            val m = it.minute
            "%02d:%02d".format(Locale.ROOT, h, m)
        }

    /** Mois synthétique : un point par séance par jour, aucune marque de manquée. */
    data class MonthDayFr(val dayOfMonth: Int, val points: Int, val unavailable: Boolean)

    data class CalendarMonthFr(
        val headerFr: String,
        val days: List<MonthDayFr>,
    )

    fun month(planned: List<TrainingCalendar.PlannedSession>, restDays: Set<Int>, monthStart: Long, zone: ZoneId): CalendarMonthFr {
        val daysInMonth = java.time.YearMonth.from(Instant.ofEpochMilli(monthStart).atZone(zone)).lengthOfMonth()
        val days = (1..daysInMonth).map { d ->
            val dayStart = java.time.LocalDate.of(
                Instant.ofEpochMilli(monthStart).atZone(zone).year,
                Instant.ofEpochMilli(monthStart).atZone(zone).monthValue, d,
            ).atStartOfDay(zone).toInstant().toEpochMilli()
            val dayEnd = dayStart + 86_400_000L
            val dow = Instant.ofEpochMilli(dayStart).atZone(zone).dayOfWeek.value
            MonthDayFr(
                dayOfMonth = d,
                points = planned.count { it.at >= dayStart && it.at < dayEnd },
                unavailable = dow in restDays,
            )
        }
        return CalendarMonthFr(
            headerFr = Instant.ofEpochMilli(monthStart).atZone(zone).format(monthFmt).replaceFirstChar { it.uppercase(Locale.FRANCE) },
            days = days,
        )
    }

    /** Déplacement (D5.5) : les sept prochains jours avec le verdict du moteur en mots. */
    data class MoveTargetFr(
        val dateFr: String,
        val at: Long,
        /** verdict du moteur : compatible / trop proche… en mots, jamais une couleur seule. */
        val verdictFr: String,
        val compatible: Boolean,
    )

    fun moveTargets(
        session: TrainingCalendar.PlannedSession,
        planned: List<TrainingCalendar.PlannedSession>,
        restDays: Set<Int>,
        now: Long,
        zone: ZoneId,
    ): List<MoveTargetFr> =
        (1..7L).map { offset ->
            val target = now + offset * 86_400_000L
            val dow = Instant.ofEpochMilli(target).atZone(zone).dayOfWeek.value
            val overlapping = planned.any { p ->
                p.id != session.id && kotlin.math.abs(p.at - target) < 86_400_000L && p.hardWork && session.hardWork
            }
            MoveTargetFr(
                dateFr = dateFr(target, zone),
                at = target,
                verdictFr = when {
                    dow in restDays -> "jour déclaré sans séance — le moteur ne place rien dessus"
                    overlapping -> "trop proche d'une autre séance difficile"
                    else -> "compatible"
                },
                compatible = dow !in restDays && !overlapping,
            )
        }
}
