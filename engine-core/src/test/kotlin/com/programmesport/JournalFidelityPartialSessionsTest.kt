package com.programmesport

import org.junit.Assert.*
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

/**
 * L-ML-11 — fidélité statistique du journal : contre-épreuve des agrégats de SportHistory
 * face aux séances PARTIAL et ABANDONED (défauts M1/M2 constatés en revue indépendante).
 *
 * Cas minimal : une COMPLETED, une PARTIAL avec séries réelles, une ABANDONED sans
 * réalisation, sur deux sports et deux semaines, plus une comparaison de périodes.
 *
 * Invariants :
 * - seules les COMPLETED comptent comme séances terminées ;
 * - les PARTIAL conservent leurs faits réels (séries, volumes, records) mais ne
 *   gonflent jamais les compteurs de séances terminées ;
 * - les ABANDONED sans réalisation ne contribuent ni aux séances ni aux volumes ;
 * - le journal distingue réalisées et partielles.
 */
class JournalFidelityPartialSessionsTest {

    private val zone = ZoneId.of("Europe/Paris")
    private val now = 1_800_000_000_000L
    private val day = 86_400_000L
    private val week = 7L * day

    private fun mainSet(
        id: String,
        exercise: String,
        at: Long,
        kg: Double? = 80.0,
        reps: Int? = 5,
    ) = SetResult(
        id = id, step = "s1", exercise = exercise, block = Block.MAIN, ordinal = 1, at = at,
        load = Load(LoadKind.BAR_TOTAL, kg = kg), reps = reps,
    )

    private fun activity(
        id: String,
        sport: String = "strength",
        at: Long,
        duration: Long? = null,
        state: ActivityState,
        sets: List<SetResult> = emptyList(),
    ) = Activity(
        id = id, sport = sport, at = at, zone = "Europe/Paris",
        duration = duration, distanceM = null, rpe = null,
        sources = listOf(Source(Origin.MANUAL, "test", at = at)),
        sets = sets, state = state,
    )

    private fun input(vararg activities: Activity) = Input(activities.toList(), emptyList(), emptyList(), emptyList(), Settings())

    /** COMPLETED (force, semaine courante), PARTIAL avec séries réelles (course, semaine courante), ABANDONED (course, il y a 2 semaines). */
    private fun baseInput() = input(
        activity("c1", "strength", at = now - day, duration = 3600, state = ActivityState.COMPLETED,
            sets = listOf(mainSet("c1s1", "squat", now - day))),
        activity("p1", "run", at = now - 2 * day, duration = 1800, state = ActivityState.PARTIAL,
            sets = listOf(mainSet("p1s1", "strides", now - 2 * day, kg = null, reps = null).copy(
                load = Load(LoadKind.BODYWEIGHT), seconds = 30))),
        activity("a1", "run", at = now - 2 * week, duration = 2400, state = ActivityState.ABANDONED),
    )

    @Test
    fun `M1 - global et par sport - PARTIAL ne compte pas comme seance terminee, ABANDONED ne contribue a rien`() {
        val r = SportHistory.report(baseInput(), now, zone)
        assertEquals(
            "seule la COMPLETED est une séance terminée ; la PARTIAL est une observation, la ABANDONED sans fait n'existe pas",
            1, r.global.sessions,
        )
        val strength = r.totalsBySport.first { it.sport == "strength" }
        assertEquals(1, strength.sessions)
        val run = r.totalsBySport.first { it.sport == "run" }
        assertEquals("la PARTIAL run n'est pas une séance terminée", 0, run.sessions)
    }

    @Test
    fun `M1 - les faits reels de la PARTIAL restent dans les volumes d'exposition`() {
        val r = SportHistory.report(baseInput(), now, zone)
        val run = r.totalsBySport.first { it.sport == "run" }
        assertEquals("la durée réellement effectuée de la PARTIAL reste un fait", 30L, run.durationMinutes)
        val strength = r.totalsBySport.first { it.sport == "strength" }
        assertEquals(1, strength.workSets)
    }

    @Test
    fun `M1 - weeklyVolumes - la PARTIAL ne gonfle pas les seances terminees de la semaine`() {
        val r = SportHistory.report(baseInput(), now, zone, weeks = 3)
        val currentWeekStart = r.weeks.last().start
        val current = r.weeks.first { it.start == currentWeekStart }
        assertEquals(
            "semaine courante : 1 COMPLETED + 1 PARTIAL => 1 seule séance terminée",
            1, current.sessions,
        )
        assertEquals("les minutes de la PARTIAL restent un fait", 90L, current.minutes)
        val twoWeeksAgo = r.weeks.first { it.start == currentWeekStart - 2 * week }
        assertEquals("ABANDONED sans réalisation : aucune séance, aucun volume", 0, twoWeeksAgo.sessions)
        assertEquals(0L, twoWeeksAgo.minutes)
    }

    @Test
    fun `M1 - comparaison de periodes - PARTIAL ne compte pas comme seance, ABANDONED ignoree`() {
        val r = SportHistory.report(baseInput(), now, zone, periodDays = 21)
        assertEquals(1, r.comparison.currentSessions)
        assertEquals(0, r.comparison.previousSessions)
    }

    @Test
    fun `M2 - JournalScenes - le titre distingue realisees et partielles`() {
        val scene = JournalScenes.journal(baseInput(), now, zone)
        val doneLine = scene.headlineFr.first()
        assertTrue(
            "le titre ne doit pas présenter la PARTIAL comme réalisée : $doneLine",
            doneLine.contains("1 activité réalisée"),
        )
        assertTrue(
            "le journal doit dire explicitement la séance partielle",
            scene.headlineFr.any { it.contains("partielle") || it.contains("partiellement") },
        )
    }

    @Test
    fun `records - les series reelles de la PARTIAL restent des faits, la ABANDONED n'en produit aucun`() {
        val r = SportHistory.report(baseInput(), now, zone)
        assertTrue("le squat de la COMPLETED produit un record", r.records.any { it.exercise == "squat" })
        assertTrue(
            "aucun fait de la ABANDONED ne devient un record",
            r.records.none { it.activityId == "a1" },
        )
    }

    @Test
    fun `compatibilite - une journee uniquement COMPLETED reste comptee comme avant`() {
        val only = input(
            activity("c1", "strength", at = now - day, duration = 3600, state = ActivityState.COMPLETED),
            activity("c2", "run", at = now - 2 * day, duration = 3600, state = ActivityState.COMPLETED),
        )
        val r = SportHistory.report(only, now, zone)
        assertEquals(2, r.global.sessions)
        assertEquals(2, r.totalsBySport.sumOf { it.sessions })
        val scene = JournalScenes.journal(only, now, zone)
        assertTrue(scene.headlineFr.first().contains("2 activités réalisées"))
        assertTrue(scene.headlineFr.none { it.contains("partielle") })
    }
}
