package com.programmesport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * P2 — JOURS PRIVILÉGIÉS PAR L'HISTORIQUE RÉALISÉ (SportPlanner.preferredDays).
 *
 * Dix scénarios-contre-épreuves exécutés contre [SportPlanner.plan] avec la SEULE API
 * antérieure (jour du créneau proposé, request.at, texte de raison) : exécutés tels quels
 * contre la base (#28) pour établir le comportement actuel, puis contre l'amélioration.
 *
 * TOUTES LES DONNÉES SONT SYNTHÉTIQUES (ids « synthetic-* », source « synthetic-fixture ») ;
 * modèles canoniques du journal ([Activity], [Entry] + [Journal.visible]).
 */
class SportPlannerPreferredDaysTest {
    private val pack = ContentPack.load()
    private val paris = ZoneId.of("Europe/Paris")
    private val day = 86_400_000L

    // Dimanche 15/11/2026 08:00 Paris : horizon de 7 jours dimanche → samedi.
    private val now = at("2026-11-15", "08:00")

    private fun at(date: String, time: String, zone: ZoneId = paris): Long =
        ZonedDateTime.of(LocalDate.parse(date), LocalTime.parse(time), zone).toInstant().toEpochMilli()

    private fun runGoal(n: Long = now) = Goal("run", "run", "run", "run_5k_seconds", null, "s", 1.0, n + 60 * day, GoalStatus.ACTIVE, n, n)
    private fun strengthGoal(n: Long = now) = Goal("str", "str", "strength", "strength_volume", null, "kg", 0.5, n + 60 * day, GoalStatus.ACTIVE, n, n)

    private fun input(activities: List<Activity>, goals: List<Goal> = listOf(runGoal()), windows: List<String> = listOf("15:00", "23:00")) = Input(
        activities, goals, emptyList(), pack.equipment.map { it.copy(confirmed = true) },
        Settings(easyPace = 390, coachMaxMinutes = 45, windows = windows, timeZoneId = "Europe/Paris"),
        emptyList(), false, false, emptyList(),
    )

    /** Course SYNTHÉTIQUE réalisée, mesurée, 5 km en 30 min. */
    private fun run(id: String, atMs: Long, zone: String = "Europe/Paris", state: ActivityState = ActivityState.COMPLETED,
                    origin: Origin = Origin.MEASURED, duration: Long? = 1800, review: ReviewState = ReviewState.VERIFIED,
                    conflicts: Map<String, List<Double>> = emptyMap(), sport: String = "run") = Activity(
        id = "synthetic-$id", sport = sport, at = atMs, zone = zone, duration = duration, distanceM = 5000.0,
        sources = listOf(Source(origin, "synthetic-fixture", "synthetic-$id", atMs)),
        state = state, reviewState = review, conflicts = conflicts,
    )

    /** Six semaines (05/10 → 14/11/2026) : dates civiles du jour de semaine donné, à l'heure donnée. */
    private fun weekly(dow: DayOfWeek, time: String, weeks: Int = 6, zone: ZoneId = paris, lastOnOrBefore: String = "2026-11-14"): List<Long> {
        var d = LocalDate.parse(lastOnOrBefore)
        while (d.dayOfWeek != dow) d = d.minusDays(1)
        return (0 until weeks).map { ZonedDateTime.of(d.minusWeeks(it.toLong()), LocalTime.parse(time), zone).toInstant().toEpochMilli() }.reversed()
    }

    private fun plan(i: Input, n: Long = now, engagements: List<SportEngagement> = emptyList(), horizon: Int = 7) =
        SportPlanner.plan(pack, i, engagements, n, horizon)

    private fun date(ms: Long) = Instant.ofEpochMilli(ms).atZone(paris).toLocalDate()
    private fun local(ms: Long) = Instant.ofEpochMilli(ms).atZone(paris).let { "%s %02d:%02d".format(it.toLocalDate(), it.hour, it.minute) }
    private fun runProposal(p: SportPlanner.Plan) = p.proposals.single { it.reason.contains("objectif run") }

    // S1 — Historique régulier, récent, reproductible (mardi + jeudi, 6 semaines) → mardi privilégié.
    @Test
    fun `S1 regular recent history places the session on the habitual weekday`() {
        val acts = (weekly(DayOfWeek.TUESDAY, "18:00") + weekly(DayOfWeek.THURSDAY, "18:00")).mapIndexed { k, t -> run("s1-$k", t) }
        val p = runProposal(plan(input(acts)))
        assertEquals("2026-11-17 15:00", local(p.proposal.request.at))
        assertTrue(p.reason, p.reason.contains("historique"))
    }

    // S2 — Une seule séance un mardi : jamais une préférence → premier créneau compatible inchangé.
    @Test
    fun `S2 a single session never creates a preference`() {
        val p = runProposal(plan(input(listOf(run("s2", at("2026-11-10", "18:00"))))))
        assertEquals("2026-11-15 15:00", local(p.proposal.request.at))
        assertFalse(p.reason, p.reason.contains("historique"))
    }

    // S3 — Activités non admissibles (prévue, annulée, estimée, à revoir, conflit non arbitré,
    // GPX sans durée prouvée) : ne comptent pas, même nombreuses et régulières.
    @Test
    fun `S3 planned cancelled estimated unreviewed conflicting or unproven activities never count`() {
        val ts = weekly(DayOfWeek.TUESDAY, "18:00")
        val acts = ts.mapIndexed { k, t -> run("s3p-$k", t, state = ActivityState.PLANNED) } +
            ts.mapIndexed { k, t -> run("s3c-$k", t + 60_000, state = ActivityState.CANCELLED) } +
            ts.mapIndexed { k, t -> run("s3e-$k", t + 120_000, origin = Origin.ESTIMATED) } +
            ts.mapIndexed { k, t -> run("s3r-$k", t + 180_000, review = ReviewState.TO_REVIEW) } +
            ts.mapIndexed { k, t -> run("s3x-$k", t + 240_000, conflicts = mapOf("duration" to listOf(1800.0, 2400.0))) } +
            ts.mapIndexed { k, t -> run("s3g-$k", t + 300_000, duration = null) }
        val p = runProposal(plan(input(acts)))
        assertEquals("2026-11-15 15:00", local(p.proposal.request.at))
        assertFalse(p.reason.contains("historique"))
    }

    // S4 — Journal canonique : corrections (supersedes) → valeurs ACTUELLES ; suppressions ignorées.
    @Test
    fun `S4 corrected journal entries use current values and deleted ones are ignored`() {
        fun entry(id: String, a: Activity, recorded: Long, supersedes: String? = null, deleted: Boolean = false) =
            Entry(id, a.id, "activity", a.at, recorded, a.zone, Codec.json.encodeToString(Activity.serializer(), a), supersedes, deleted, "synthetic-fixture")
        val entries = mutableListOf<Entry>()
        // Saisies d'origine le lundi, CORRIGÉES ensuite au mardi (même entité, valeur actuelle = mardi).
        weekly(DayOfWeek.TUESDAY, "18:00").forEachIndexed { k, tue ->
            val original = run("s4-$k", tue - day)
            entries += entry("e-o-$k", original, original.at)
            entries += entry("e-c-$k", original.copy(at = tue), original.at + 1000, supersedes = "e-o-$k")
        }
        // Séances du lundi supprimées : invisibles.
        weekly(DayOfWeek.MONDAY, "07:00").forEachIndexed { k, mon ->
            val a = run("s4d-$k", mon)
            entries += entry("e-d0-$k", a, a.at)
            entries += entry("e-d1-$k", a, a.at + 1000, supersedes = "e-d0-$k", deleted = true)
        }
        val current = Journal.visible(entries).filter { it.kind == "activity" }
            .map { Codec.json.decodeFromString(Activity.serializer(), it.payload) }
        assertEquals(6, current.size)
        val p = runProposal(plan(input(current)))
        assertEquals("2026-11-17 15:00", local(p.proposal.request.at))
    }

    // S5 — Activités sans lien avec l'objectif (natation pour un objectif course 5 km) : aucun lien fictif.
    @Test
    fun `S5 activities unrelated to the goal never count`() {
        val acts = weekly(DayOfWeek.TUESDAY, "18:00").mapIndexed { k, t -> run("s5-$k", t, sport = "swim") }
        val p = runProposal(plan(input(acts)))
        assertEquals("2026-11-15 15:00", local(p.proposal.request.at))
        assertFalse(p.reason.contains("historique"))
    }

    // S6 — Longue interruption : historique ancien (dernière séance il y a > 21 jours) → aucune
    // préférence, aucune dette, aucune séance de rattrapage (une proposition au plus par objectif).
    @Test
    fun `S6 a long break gives no preference and no catch-up sessions`() {
        val acts = weekly(DayOfWeek.TUESDAY, "18:00", lastOnOrBefore = "2026-10-13").mapIndexed { k, t -> run("s6-$k", t) }
        val pl = plan(input(acts))
        assertEquals(1, pl.proposals.size)
        assertEquals("2026-11-15 15:00", local(runProposal(pl).proposal.request.at))
        assertFalse(runProposal(pl).reason.contains("historique"))
    }

    // S7 — Jours privilégiés entièrement pris par des cours du club : la préférence ne
    // chevauche jamais un engagement → premier créneau compatible, sans mention d'historique.
    @Test
    fun `S7 preferred days fully booked by club classes fall back without claiming history`() {
        val acts = (weekly(DayOfWeek.TUESDAY, "18:00") + weekly(DayOfWeek.THURSDAY, "18:00")).mapIndexed { k, t -> run("s7-$k", t) }
        val club = listOf(2, 4).map { iso ->
            SportEngagement("club$iso", "Club $iso", "strength", SportEngagement.Recurrence.RECURRENT, dayIso = iso,
                startMinute = 15 * 60, minutes = 8 * 60, zoneId = "Europe/Paris")
        }
        val pl = plan(input(acts), engagements = club)
        val p = runProposal(pl)
        assertEquals("2026-11-15 15:00", local(p.proposal.request.at))
        assertFalse(p.reason.contains("historique"))
        pl.occurrences.forEach { o ->
            assertFalse(p.slot.startAt < o.startAt + o.minutes * 60_000L && o.startAt < p.slot.startAt + 45 * 60_000L)
        }
    }

    // S8 — Une séance par jour au plus, aucune séance supplémentaire : deux objectifs, le jour
    // privilégié du premier n'accueille pas aussi le second.
    @Test
    fun `S8 preference never adds sessions nor stacks two sessions on the preferred day`() {
        val acts = weekly(DayOfWeek.TUESDAY, "18:00").mapIndexed { k, t -> run("s8-$k", t) }
        val pl = plan(input(acts, goals = listOf(runGoal(), strengthGoal())))
        assertTrue(pl.proposals.size <= 2)
        assertEquals(pl.proposals.size, pl.proposals.map { date(it.slot.dayAt) }.distinct().size)
        assertEquals("2026-11-17 15:00", local(runProposal(pl).proposal.request.at))
    }

    // S9 — Fuseau : courses le lundi 21:00 à New York (= mardi 03:00 à Paris). Le jour de
    // semaine est celui du lieu de la séance (Activity.zone) : lundi.
    @Test
    fun `S9 weekday is computed in the activity's own time zone`() {
        val ny = ZoneId.of("America/New_York")
        val acts = weekly(DayOfWeek.MONDAY, "21:00", zone = ny, lastOnOrBefore = "2026-11-09").mapIndexed { k, t -> run("s9-$k", t, zone = "America/New_York") }
        val p = runProposal(plan(input(acts)))
        assertEquals("2026-11-16 15:00", local(p.proposal.request.at))
    }

    // S10 — Changement d'heure : dimanches réguliers ; le dimanche 25/10/2026 (25 h) reçoit la
    // séance à 15:00 heure locale EXACTE (CivilInstant), jamais à une heure ambiguë.
    @Test
    fun `S10 preferred Sunday on the autumn transition day keeps exact local time`() {
        val n = at("2026-10-24", "08:00")
        val acts = weekly(DayOfWeek.SUNDAY, "10:00", lastOnOrBefore = "2026-10-18").mapIndexed { k, t -> run("s10-$k", t) }
        val p = runProposal(plan(input(acts, goals = listOf(runGoal(n))), n = n))
        assertEquals("2026-10-25 15:00", local(p.proposal.request.at))
        assertEquals(at("2026-10-25", "15:00"), p.slot.startAt)
    }

    // S11 (limite) — Créneaux passés : mardi 22:50, préférence mardi/jeudi → jamais un créneau
    // passé du mardi ; le prochain jour privilégié (jeudi) est retenu.
    @Test
    fun `S11 past slots of a preferred day are never proposed`() {
        val n = at("2026-11-17", "22:50")
        val acts = (weekly(DayOfWeek.TUESDAY, "18:00", lastOnOrBefore = "2026-11-16") + weekly(DayOfWeek.THURSDAY, "18:00", lastOnOrBefore = "2026-11-16"))
            .mapIndexed { k, t -> run("s11-$k", t) }
        val p = runProposal(plan(input(acts, goals = listOf(runGoal(n))), n = n))
        assertTrue(p.slot.startAt >= n)
        assertEquals("2026-11-19 15:00", local(p.proposal.request.at))
    }
}
