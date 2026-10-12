package com.programmesport

import org.junit.Assert.*
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

/**
 * FAMILLE 13 — contre-tests des scènes pures R23 (journal) / R6 (records) / R25 (badges).
 * Convention §12 du kit design de Claude : la scène est pure, chaînes françaises écrites,
 * manques explicites, absence ≠ zéro, provenance toujours dite.
 */
class JournalScenesTest {

    private val zone = ZoneId.of("Europe/Paris")
    private val now = Instant.parse("2026-10-05T08:00:00Z").toEpochMilli()
    private val day = 86_400_000L

    private fun activity(
        id: String, sport: String = "run", at: Long = now - day,
        duration: Long? = 3600, distanceM: Double? = 8000.0,
        origin: Origin = Origin.MANUAL, state: ActivityState = ActivityState.COMPLETED,
        sets: List<SetResult> = emptyList(),
    ) = Activity(id, sport, at, "Europe/Paris", duration = duration, distanceM = distanceM,
        sources = listOf(Source(origin, if (origin == Origin.IMPORTED) "Samsung Health" else "test", at = at)),
        state = state, sets = sets)

    private fun input(vararg activities: Activity) =
        Input(activities.toList(), emptyList(), emptyList(), emptyList(), Settings())

    @Test
    fun `journal vide - absence dite - jamais un compteur a zero presente comme donnee`() {
        val scene = JournalScenes.journal(input(), now, zone)
        assertTrue(scene.rows.isEmpty())
        assertEquals("Aucune activité enregistrée pour l'instant.", scene.emptyFr)
        assertTrue(scene.headlineFr.any { it.contains("0 activité") })
    }

    @Test
    fun `journal - lignes datees - resume chiffre - provenance et etat dits`() {
        val scene = JournalScenes.journal(
            input(
                activity("a1", "run", at = now - day, duration = 3600, distanceM = 8000.0),
                activity("a2", "swim", at = now - 2 * day, origin = Origin.IMPORTED),
            ),
            now, zone,
        )
        assertEquals(2, scene.rows.size)
        // Ordre antichronologique : l'activité la plus RÉCENTE (a1) est en tête.
        assertEquals("a1", scene.rows[0].activityId)
        assertEquals("a2", scene.rows[1].activityId)
        val swim = scene.rows.first { it.activityId == "a2" }
        assertEquals("Natation", swim.titleFr)
        assertEquals("importé", swim.provenanceFr)
        assertTrue(swim.badges.contains("observé"))
        val run = scene.rows.first { it.activityId == "a1" }
        assertTrue(run.summaryFr!!.contains("km"))
        assertEquals("réalisée", run.stateFr)
        assertTrue("la provenance manuelle est dite", run.provenanceFr == "déclaré")
    }

    @Test
    fun `journal - planifiee dite planifiee - jamais presentee comme realisee`() {
        val scene = JournalScenes.journal(
            input(
                activity("p1", at = now - day, state = ActivityState.PLANNED),
                activity("d1", at = now - 2 * day),
            ),
            now, zone,
        )
        val planned = scene.rows.first { it.activityId == "p1" }
        assertEquals("planifiée", planned.stateFr)
        assertTrue("badge prévu, pas observé", planned.badges.contains("prévu"))
        assertTrue(planned.badges.none { it == "confirmé" })
        // Le headline ne compte que le réalisé.
        assertTrue(scene.headlineFr.first().contains("1 activité"))
    }

    @Test
    fun `journal - duree absente dite absente - jamais zero`() {
        val scene = JournalScenes.journal(
            input(activity("a1", duration = null, distanceM = null)), now, zone,
        )
        assertTrue(scene.headlineFr.any { it.contains("Durée totale inconnue") })
        assertNull("pas de resume chiffre invente", scene.rows[0].summaryFr)
    }

    @Test
    fun `journal - seance en retard dite en constat - sans dette`() {
        val scene = JournalScenes.journal(
            input(activity("late", at = now - day, state = ActivityState.PLANNED)),
            now, zone,
        )
        assertTrue(scene.headlineFr.any { it.contains("constat, rien à rattraper") })
    }

    @Test
    fun `records - fait date et source - poids du corps sans record de charge`() {
        val rows = listOf(
            SetResult("r1", "s1", "squat", Block.MAIN, 1, now - day,
                Load(LoadKind.BAR_TOTAL, 90.0, "bar", 20.0), reps = 5, techniqueOk = true),
            SetResult("r2", "s2", "pullup", Block.MAIN, 1, now - day, Load(LoadKind.BODYWEIGHT), reps = 10),
        )
        val acts = listOf(
            activity("a1", "strength", at = now - day, sets = rows.take(1)),
            activity("a2", "strength", at = now - day, sets = rows.drop(1)),
        )
        val scene = JournalScenes.journal(input(*acts.toTypedArray()), now, zone)
        val loadRecord = scene.recordsFr.first { it.metricFr == "meilleure charge" }
        assertEquals("90 kg", loadRecord.valueFr)
        assertEquals("observé", loadRecord.provenanceFr)
        assertTrue("pas de record de charge pour un exercice au poids du corps",
            scene.recordsFr.none { it.metricFr == "meilleure charge" && it.exerciseFr == "pullup" })
        val repsRecord = scene.recordsFr.first { it.metricFr == "meilleures répétitions" && it.exerciseFr == "pullup" }
        assertEquals("10 répétitions", repsRecord.valueFr)
    }

    @Test
    fun `journal - determinisme - meme entree meme scene`() {
        val input = input(activity("a1"), activity("a2", "bike", at = now - 2 * day))
        val s1 = JournalScenes.journal(input, now, zone)
        val s2 = JournalScenes.journal(input, now, zone)
        assertEquals(s1.rows, s2.rows)
        assertEquals(s1.headlineFr, s2.headlineFr)
        assertEquals(s1.recordsFr, s2.recordsFr)
    }
}
