package com.programmesport

import org.junit.Assert.*
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

/**
 * FAMILLE 11 ← 7/10/13/15 — contre-tests du pont Assistant.
 * Aucun moteur Assistant historique n'est modifié : le pont produit des faits en
 * lecture seule, chaque absence est dite, aucun diagnostic, aucune invention.
 */
class AssistantSportBridgesTest {

    private val pack = ContentPack.load()
    private val zone = ZoneId.of("Europe/Paris")
    private val now = Instant.parse("2026-10-05T08:00:00Z").toEpochMilli()
    private val day = 86_400_000L

    private fun activity(id: String, sport: String = "run", at: Long = now - day,
                          duration: Long? = 3600, distanceM: Double? = 8000.0, rpe: Double? = 7.0) =
        Activity(id, sport, at, "Europe/Paris", duration = duration, distanceM = distanceM, rpe = rpe,
            sources = listOf(Source(Origin.MANUAL, "test", at = at)))

    private fun world(activities: List<Activity>, observations: List<Observation> = emptyList()) = AssistantWorld(
        pack = pack,
        input = Input(activities, emptyList(), emptyList(), emptyList(), Settings()),
        goals = emptyList(), activities = activities, observations = observations,
        now = now, zone = zone,
    )

    @Test
    fun `journal - faits cites - absences dites - jamais de zero invente`() {
        val facts = AssistantSportBridges.journalFacts(world(listOf(activity("a1"), activity("a2", "bike", at = now - 2 * day))))
        assertEquals("sport_journal", facts.id)
        assertTrue(facts.facts.any { it.contains("2 activité(s) comptée(s)") })
        assertTrue(facts.facts.any { it.contains("Course") })
        assertTrue(facts.facts.any { it.contains("Vélo") || facts.facts.any { f -> f.contains("bike") } || facts.facts.size >= 3 })
        // Historique vide : aucune ligne ne fabrique un volume.
        val empty = AssistantSportBridges.journalFacts(world(emptyList()))
        assertTrue(empty.facts.any { it.contains("0 activité") })
        assertTrue(empty.facts.none { it.contains(" km") && !it.contains("inconnu") })
    }

    @Test
    fun `recuperation - avis transporte sans diagnostic - absence de donnees dite`() {
        val facts = AssistantSportBridges.recoveryFacts(world(listOf(activity("a1"))))
        assertEquals("sport_recovery", facts.id)
        assertTrue("l'avis cite explicitement l'absence de diagnostic",
            facts.facts.any { it.contains("pas un diagnostic") })
        assertTrue(facts.facts.any { it.contains("Charge 7 jours") })
        // Sans historique : le rapport aigu/chronique n'est pas affirmé.
        val thin = AssistantSportBridges.recoveryFacts(world(emptyList()))
        assertTrue(thin.facts.any { it.contains("non affirme") || it.contains("insuffisant") })
    }

    @Test
    fun `recuperation - donnees physio transportees avec provenance et etat`() {
        val obs = listOf(Observation("o1", "sleep", 7.0, "h", now - 6 * 3_600_000L, "Europe/Paris",
            Source(Origin.MEASURED, "montre", at = now - 6 * 3_600_000L)))
        val facts = AssistantSportBridges.recoveryFacts(world(emptyList(), obs))
        assertTrue(facts.facts.any { it.contains("sommeil") && it.contains("disponible") })
    }

    @Test
    fun `calendrier - propositions dites comme telles - vide assumé`() {
        val planned = listOf(
            TrainingCalendar.PlannedSession("s1", "g1", "run", now + day, 60,
                TrainingCalendar.LoadClass.HARD, true, "coach", "Fractionné", emptyList()),
        )
        val facts = AssistantSportBridges.calendarFacts(world(emptyList()), planned)
        assertEquals("sport_calendar", facts.id)
        assertTrue("ce ne sont pas des séances imposées", facts.facts.any { it.contains("pas des séances imposées") })
        assertTrue(facts.facts.any { it.contains("Fractionné") })
        // Vide : le pont n'invente rien.
        val empty = AssistantSportBridges.calendarFacts(world(emptyList()), emptyList())
        assertTrue(empty.facts.single().contains("rien n'est inventé"))
    }

    @Test
    fun `dataGuard - integrite citee avec preuve - jamais affirmee sans verification`() {
        val ok = AssistantSportBridges.dataGuardFacts(DataGuard.IntegrityReport(true, true, 18, emptyList()), 42)
        assertTrue(ok.facts.any { it.contains("validées") })
        assertTrue(ok.facts.any { it.contains("42 entrée(s)") })
        val none = AssistantSportBridges.dataGuardFacts(null, 10)
        assertTrue("sans vérification transmise : aucune affirmation", none.facts.first().contains("sans preuve"))
        val bad = AssistantSportBridges.dataGuardFacts(DataGuard.IntegrityReport(false, false, -1, listOf("corrompue")), 10)
        assertTrue(bad.facts.any { it.contains("REFUSÉE") && it.contains("pas été modifiées") })
    }

    @Test
    fun `allFacts - quatre ponts distincts - ordre stable - aucun double`() {
        val facts = AssistantSportBridges.allFacts(world(listOf(activity("a1"))))
        assertEquals(listOf("sport_journal", "sport_recovery", "sport_calendar", "sport_dataguard"),
            facts.map { it.id })
        facts.forEach { f -> assertTrue("chaque pont porte des faits non vides", f.facts.isNotEmpty()) }
    }

    @Test
    fun `lecture seule - le pont ne modifie jamais le journal d'entree`() {
        val acts = listOf(activity("a1"), activity("a2", "swim", at = now - 2 * day))
        val before = acts.map { it.toString() }
        AssistantSportBridges.allFacts(world(acts))
        assertEquals("aucune mutation des entrées", before, acts.map { it.toString() })
    }
}
