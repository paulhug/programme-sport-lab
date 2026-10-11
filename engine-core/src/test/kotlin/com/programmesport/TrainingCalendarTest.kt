package com.programmesport

import org.junit.Assert.*
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

/**
 * FAMILLE 10 — contre-tests du calendrier et de la planification.
 * Objectifs multiples, conflits, reports, jours indisponibles, surcharge, séances
 * manquées, re-planification répétée, préservation des jours de récupération.
 */
class TrainingCalendarTest {

    private val zone = ZoneId.of("Europe/Paris")
    private val now = Instant.parse("2026-10-05T08:00:00Z").toEpochMilli() // un lundi
    private val day = 86_400_000L

    private fun session(
        id: String,
        sport: String = "run",
        at: Long = now,
        minutes: Int = 60,
        hard: Boolean = true,
        source: String = "coach",
        goalId: String? = "g1",
    ) = TrainingCalendar.PlannedSession(id, goalId, sport, at, minutes,
        TrainingCalendar.loadClass(minutes, hard), hard, source, "Séance $id", emptyList())

    @Test
    fun `objectifs multiples - toutes les charges visibles, aucune supprimee`() {
        val r = TrainingCalendar.schedule(
            listOf(
                session("selection", "strength", at = now, minutes = 90, hard = true),
                session("hyrox", "hyrox", at = now + 3 * day, minutes = 75, hard = true),
                session("run5k", "run", at = now + day, minutes = 45, hard = true),
                session("pullup", "grip", at = now + 2 * day, minutes = 40, hard = false),
                session("swim", "swim", at = now + 4 * day, minutes = 60, hard = true, source = "club", goalId = "g5"),
                session("boxing", "boxing", at = now + 5 * day, minutes = 90, hard = true, source = "club", goalId = "g6"),
            ),
            TrainingCalendar.Availability(emptyMap()),
            zone, 28,
        )
        assertEquals(6, r.sessions.size)
        assertTrue("le club et la natation comptent comme vraies charges",
            r.sessions.count { it.source == "club" } == 2)
        assertTrue(r.changes.isEmpty())
    }

    @Test
    fun `conflit - la seance fixe gagne, la mobile est deplacee et expliquee`() {
        val clubAt = now + 2 * day
        val r = TrainingCalendar.schedule(
            listOf(
                session("clubSwim", "swim", at = clubAt, minutes = 60, source = "club"),
                session("coachRun", "run", at = clubAt, minutes = 60),
            ),
            TrainingCalendar.Availability(emptyMap()),
            zone, 14,
        )
        val run = r.sessions.first { it.id == "coachRun" }
        assertTrue("la séance mobile a bougé", run.at > clubAt)
        assertTrue("le déplacement est expliqué", r.changes.any { it.kind == "moved_conflict" && it.explanation.contains("FIXE") })
        assertTrue(r.conflicts.isNotEmpty())
    }

    @Test
    fun `jour de repos declare - aucune seance placee dessus`() {
        // Jeudi (4) déclaré sans séance.
        val thursday = now + 3 * day
        val r = TrainingCalendar.schedule(
            listOf(session("s1", "run", at = thursday, minutes = 60)),
            TrainingCalendar.Availability(emptyMap(), restDays = setOf(4)),
            zone, 14,
        )
        val placed = r.sessions.first { it.id == "s1" }
        val dow = Instant.ofEpochMilli(placed.at).atZone(zone).dayOfWeek.value
        assertTrue("repos préservé", dow != 4)
        assertTrue(r.changes.any { it.kind == "moved_rest_day" })
    }

    @Test
    fun `periode indisponible declaree - seance decalee, jamais supprimee`() {
        val r = TrainingCalendar.schedule(
            listOf(session("s1", "run", at = now, minutes = 60)),
            TrainingCalendar.Availability(emptyMap(), unavailable = listOf(now to now + day)),
            zone, 14,
        )
        val placed = r.sessions.first { it.id == "s1" }
        assertTrue(placed.at >= now + day)
        assertTrue(r.changes.any { it.kind == "moved_unavailable" })
    }

    @Test
    fun `semaine surchargee - verdict dit, jour de repos preserve par le verdict`() {
        val r = TrainingCalendar.schedule(
            listOf(
                session("h1", "strength", at = now, minutes = 90),
                session("h2", "strength", at = now + day, minutes = 90),
                session("h3", "run", at = now + 2 * day, minutes = 60),
                session("h4", "hyrox", at = now + 3 * day, minutes = 90),
                session("h5", "run", at = now + 4 * day, minutes = 60),
            ),
            TrainingCalendar.Availability(emptyMap(), restDays = setOf(6)),
            zone, 14,
        )
        val week = r.weeks.first()
        assertTrue(week.hardCount >= 4)
        assertTrue(week.loadVerdict.contains("surcharge"))
    }

    @Test
    fun `report d'identite - meme id, meme objectif, date avancee, historique conserve`() {
        val s = session("s1", "run", at = now)
        val (moved, change) = TrainingCalendar.postpone(s, now + 3 * day, zone)
        assertEquals(s.id, moved.id)
        assertEquals(s.goalId, moved.goalId)
        assertEquals(s.title, moved.title)
        assertTrue(change.explanation.contains("aucune dette"))
        try {
            TrainingCalendar.postpone(s, now - day, zone)
            fail("un report vers le passé doit être refusé")
        } catch (expected: IllegalArgumentException) {
            assertTrue(expected.message!!.contains("vers l'avant"))
        }
    }

    @Test
    fun `seance manquee - reproposee au premier creneau libre, sans doublon`() {
        val planned = listOf(
            session("missed", "run", at = now - 3 * day),
            session("other", "run", at = now + day),
        )
        val changes = TrainingCalendar.replanMissed(planned, emptySet(), now,
            TrainingCalendar.Availability(emptyMap(), restDays = setOf(7)), zone)
        val change = changes.first { it.sessionId == "missed" }
        assertEquals("missed_reproposed", change.kind)
        assertTrue(change.toAt > change.fromAt)
        assertTrue(change.explanation.contains("aucun doublon"))
        // Re-planification répétée : la séance déjà re-proposée ne crée pas de seconde proposition.
        val replanned = planned.map { if (it.id == "missed") it.copy(at = change.toAt) else it }
        val again = TrainingCalendar.replanMissed(replanned, emptySet(), now,
            TrainingCalendar.Availability(emptyMap(), restDays = setOf(7)), zone)
        assertTrue("rien de nouveau à proposer", again.filter { it.sessionId == "missed" && it.kind == "missed_reproposed" }.isEmpty())
    }

    @Test
    fun `seance manquee sans creneau - constat, jamais de rattrapage force`() {
        val planned = listOf(session("missed", "run", at = now - day))
        val changes = TrainingCalendar.replanMissed(planned, emptySet(), now,
            TrainingCalendar.Availability(emptyMap(), restDays = (1..7).toSet()), zone)
        assertEquals("missed_kept", changes.first().kind)
        assertTrue(changes.first().explanation.contains("aucun rattrapage forcé"))
    }

    @Test
    fun `seance realisee en avance - comptee comme faite, pas reproposede`() {
        val planned = listOf(session("done", "run", at = now - day))
        val changes = TrainingCalendar.replanMissed(planned, setOf("done"), now,
            TrainingCalendar.Availability(emptyMap()), zone)
        assertTrue(changes.isEmpty())
    }

    @Test
    fun `identifiants dupliques refuses, inconnu n'interdit rien`() {
        try {
            TrainingCalendar.schedule(
                listOf(session("dup", at = now), session("dup", at = now + day)),
                TrainingCalendar.Availability(emptyMap()), zone, 7,
            )
            fail("doublon d'id doit être refusé")
        } catch (expected: IllegalArgumentException) {
            assertTrue(expected.message!!.contains("dupliqués"))
        }
        val r = TrainingCalendar.schedule(
            listOf(session("s1", at = now)),
            TrainingCalendar.Availability(emptyMap()), zone, 7,
        )
        assertTrue(r.unknowns.any { it.contains("inconnu") })
        assertTrue("aucune séance rejetée sans déclaration", r.sessions.size == 1)
    }

    @Test
    fun `budget nul interdit - une absence se declare via restDays`() {
        try {
            TrainingCalendar.Availability(mapOf(3 to 0))
            fail("un budget 0 est une absence inventée : refusé")
        } catch (expected: IllegalArgumentException) {
            assertTrue(expected.message!!.contains("restDays"))
        }
    }
}
