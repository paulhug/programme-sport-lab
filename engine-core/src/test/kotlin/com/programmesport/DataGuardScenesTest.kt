package com.programmesport

import org.junit.Assert.*
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

/**
 * FAMILLE 15 — contre-tests des scènes R27 (sauvegarde) et R28 (consentements).
 * Règles du kit : absence ≠ zéro, confirmation avant effet, reçu après effet réel,
 * aucune perte silencieuse, jamais demandé ≠ refusé, révocation immédiate dite.
 */
class DataGuardScenesTest {

    private val zone = ZoneId.of("Europe/Paris")
    private val now = Instant.parse("2026-10-05T08:00:00Z").toEpochMilli()
    private val day = 86_400_000L

    private fun entry(id: String, entity: String = id, recorded: Long = now, deleted: Boolean = false) =
        Entry(id, entity, "activity", now, recorded, "Europe/Paris", """{"id":"$id"}""", deleted = deleted)

    @Test
    fun `sauvegarde - jamais faite - absence dite - donnees locales dites`() {
        val s = DataGuardScenes.backupStatus(null, null, 12, now, zone)
        assertTrue(s.lastVerifiedFr!!.contains("Aucune sauvegarde"))
        assertTrue(s.privacyFr.contains("aucune sauvegarde ni vérification n'envoie"))
        assertEquals("12 entrées dans le journal.", s.entriesCountFr)
        assertNull(s.warningFr)
    }

    @Test
    fun `sauvegarde - presente et verifiee - date et integrite dites`() {
        val s = DataGuardScenes.backupStatus(
            DataGuard.IntegrityReport(true, true, 18, emptyList()), now - 3 * day, 200, now, zone)
        assertTrue(s.lastVerifiedFr!!.contains("structure et intégrité vérifiées"))
        assertNull(s.warningFr)
    }

    @Test
    fun `sauvegarde - corrompue - le probleme est dit - l'action est proposee`() {
        val s = DataGuardScenes.backupStatus(
            DataGuard.IntegrityReport(false, false, -1, listOf("Sauvegarde illisible ou corrompue : le journal n'a pas été modifié.")),
            now - day, 50, now, zone)
        assertNull("aucun état de confiance affirmé", s.lastVerifiedFr)
        assertTrue(s.warningFr!!.contains("corrompue"))
        assertTrue(s.privacyFr.contains("reste sur cet appareil"))
    }

    @Test
    fun `sauvegarde - datee mais jamais verifiee - verification demandee avant restauration`() {
        val s = DataGuardScenes.backupStatus(null, now - 10 * day, 50, now, zone)
        assertTrue(s.lastVerifiedFr!!.contains("Intégrité non vérifiée"))
        assertTrue(s.lastVerifiedFr.contains("lancez une vérification avant toute restauration"))
    }

    @Test
    fun `restauration - decisions presentees - conflits jamais tranches en silence`() {
        val backup = Backup(Versions.DB, now - 7 * day, listOf(
            entry("b1", "act-1", recorded = now - 7 * day),
            entry("b2", "act-2", recorded = now - day),
        ))
        val local = listOf(entry("l1", "act-1", recorded = now - day))
        val plan = DataGuard.restorePlan(backup, local, now)
        val review = DataGuardScenes.restoreReview(plan, now, zone)
        assertTrue(review.summaryFr.contains("conserve"))
        assertTrue(review.decisions.any { it.decisionFr == "Conserver la version locale" && it.reasonFr.contains("n'écrase rien") })
        assertTrue(review.decisions.none { it.decisionFr == "À arbitrer" })
    }

    @Test
    fun `restauration - conflit reel - arbitrage exige - phrase sans ecriture automatique`() {
        val backup = Backup(Versions.DB, now - day, listOf(
            entry("b1", "act-9", recorded = now - 5000).copy(supersedes = "base-1"),
        ))
        val local = listOf(entry("l1", "act-9", recorded = now - 1000).copy(supersedes = "base-2"))
        val plan = DataGuard.restorePlan(backup, local, now)
        val review = DataGuardScenes.restoreReview(plan, now, zone)
        assertEquals(1, review.conflictsFr.size)
        assertTrue(review.conflictsFr.single().contains("aucune écriture automatique"))
        assertTrue(review.decisions.any { it.decisionFr == "À arbitrer" })
    }

    @Test
    fun `effacement - dit ce qui disparait - confirmation exigee - reversibilite honnete`() {
        val targets = listOf(entry("t1", "goal-9"), entry("t2", "goal-9"))
        val plan = DataGuard.erasePlan("goal-9", targets, now)
        val req = DataGuardScenes.eraseRequest(plan)
        assertTrue(req.titleFr.contains("goal-9"))
        assertTrue(req.detailFr.contains("2 entrée(s)"))
        assertTrue(req.confirmationFr.contains("immédiate"))
        assertTrue(req.confirmationFr.contains("n'est pas recopié"))
        assertTrue(req.reversibleFr.contains("tombstone"))
    }

    @Test
    fun `consentements - jamais demande n'est pas refuse - revocation proposee seulement si accordee`() {
        val cs = DataGuardScenes.consents(listOf(
            DataGuardScenes.ConsentFr("health", "Santé connectée", "Lecture des données de santé choisies.", true, "", null),
            DataGuardScenes.ConsentFr("location", "Position pour le sport", "GPS uniquement pendant une activité.", false, "", null),
            DataGuardScenes.ConsentFr("editorial", "Phrases du jour", "Citations affichées sur l'accueil.", null, "", null),
        ))
        assertEquals("Accordé", cs[0].stateFr)
        assertNotNull("révocation proposée seulement si accordé", cs[0].revokeFr)
        assertEquals("Refusé", cs[1].stateFr)
        assertNull(cs[1].revokeFr)
        assertEquals("Jamais demandé", cs[2].stateFr)
        assertNull(cs[2].revokeFr)
        assertTrue(cs[0].revokeFr!!.contains("immédiate"))
    }

    @Test
    fun `consentements - ids dupliques refuses`() {
        try {
            DataGuardScenes.consents(listOf(
                DataGuardScenes.ConsentFr("a", "A", "d", true, "", null),
                DataGuardScenes.ConsentFr("a", "A", "d", false, "", null),
            ))
            fail("doublon d'id de consentement refusé")
        } catch (expected: IllegalArgumentException) {
            assertTrue(expected.message!!.contains("dupliqués"))
        }
    }
}
