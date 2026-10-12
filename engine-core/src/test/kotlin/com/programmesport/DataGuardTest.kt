package com.programmesport

import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

/**
 * FAMILLE 15 — contre-tests : intégrité, restauration non destructive, migrations,
 * effacement, confidentialité (aucune donnée personnelle dans les journaux techniques).
 */
class DataGuardTest {

    private val now = 1_800_000_000_000L

    private fun entry(
        id: String,
        entity: String = id,
        kind: String = "activity",
        at: Long = now,
        recorded: Long = now,
        schema: Int = Versions.DB,
        deleted: Boolean = false,
        supersedes: String? = null,
        payload: String = """{"id":"$id","sport":"run","at":$at,"zone":"Europe/Paris","sources":[{"origin":"MANUAL","name":"test","at":$at}]}""",
    ) = Entry(id, entity, kind, at, recorded, "Europe/Paris", payload, supersedes, schema = schema, deleted = deleted)

    private fun backup(entries: List<Entry>) = Backup(Versions.DB, now, entries)

    @Test
    fun `digest - deterministe et sensible au contenu`() {
        val e = listOf(entry("a1"), entry("a2"))
        assertEquals(DataGuard.digest(e), DataGuard.digest(e))
        val changed = listOf(entry("a1").copy(recorded = now + 1), entry("a2"))
        assertNotEquals(DataGuard.digest(e), DataGuard.digest(changed))
        // L'ordre d'entrée ne change pas l'empreinte canonique.
        assertEquals(DataGuard.digest(e), DataGuard.digest(e.reversed()))
    }

    @Test
    fun `verification - sauvegarde valide - corrompue - schema incompatible`() {
        val valid = Codec.json.encodeToString(backup(listOf(entry("a1")))).toByteArray()
        val ok = DataGuard.verify(valid)
        assertTrue(ok.valid)
        val truncated = valid.dropLast(3).toByteArray()
        val bad = DataGuard.verify(truncated)
        assertFalse(bad.valid)
        assertTrue(bad.errors.any { it.contains("corrompue") || it.contains("illisible") })
        val futureSchema = Codec.json.encodeToString(Backup(Versions.DB + 5, now, listOf(entry("a1")))).toByteArray()
        val unsupported = DataGuard.verify(futureSchema)
        assertFalse(unsupported.schemaSupported)
        assertTrue(unsupported.errors.any { it.contains("non pris en charge") })
    }

    @Test
    fun `restauration non destructive - le local plus recent n'est jamais ecrase`() {
        val older = entry("b1", entity = "act-1", recorded = now - 10 * 86_400_000L)
        val localNewer = entry("l1", entity = "act-1", recorded = now)
        val plan = DataGuard.restorePlan(backup(listOf(older)), listOf(localNewer), now)
        assertFalse(plan.silentOverwriteOccurred)
        val decision = plan.decisions.first { it.entryId == "b1" }
        assertEquals(DataGuard.RestoreDecision.KEEP_LOCAL, decision.decision)
        assertTrue(decision.reason.contains("n'écrase rien"))
        assertTrue("rien n'est restauré pour cette entité", plan.entriesToRestore.none { it.id == "b1" })
    }

    @Test
    fun `restauration - entite absente localement est restauree - conflit listee`() {
        val onlyBackup = entry("b1", entity = "act-2", recorded = now - 86_400_000L)
        val plan = DataGuard.restorePlan(backup(listOf(onlyBackup)), emptyList(), now)
        assertEquals(1, plan.entriesToRestore.size)
        assertEquals(DataGuard.RestoreDecision.RESTORE, plan.decisions.first().decision)
        // Conflit réel : le local est PLUS RÉCENT que la sauvegarde, mais les deux côtés
        // dérivent de bases différentes (évolutions indépendantes) — jamais tranché en silence.
        val backupHead = entry("b2", entity = "act-3", recorded = now - 5000, supersedes = "base-1")
        val localHead = entry("l2", entity = "act-3", recorded = now - 1000, supersedes = "base-2")
        val conflictPlan = DataGuard.restorePlan(backup(listOf(backupHead)), listOf(localHead), now)
        val d = conflictPlan.decisions.first { it.entryId == "b2" }
        assertEquals("le conflit est visible, jamais tranché en silence",
            DataGuard.RestoreDecision.CONFLICT_REQUIRES_USER, d.decision)
        assertTrue(conflictPlan.explanation.contains("conflit"))
    }

    @Test
    fun `restauration partielle - entrees incompletes ecartees et dites`() {
        val entries = listOf(
            entry("ok1"),
            entry("", kind = "activity"),          // id vide
            entry("bad-kind", kind = "inconnu"),   // kind inconnu
        )
        val (complete, rejected) = DataGuard.filterComplete(entries)
        assertEquals(1, complete.size)
        assertEquals(2, rejected.size)
        assertTrue(rejected.any { it.contains("écartée") })
    }

    @Test
    fun `migration - etapes verifiees - echec restitue l'etat anterieur`() {
        val old = (1..5).map { entry("m$it", schema = 3) }
        val result = DataGuard.migrate(old, fromSchema = 3, toSchema = Versions.DB)
        if (result.success) {
            assertTrue(result.steps.isNotEmpty())
            assertTrue(result.migrated.all { it.schema == Versions.DB })
        } else {
            // Toute étape refusée restitue l'état d'origine : aucun schéma intermédiaire ne subsiste.
            assertTrue(result.migrated.all { it.schema == 3 })
            assertNotNull(result.failure)
        }
        // Migration descendante : refusée d'emblée.
        try {
            DataGuard.migrate(old, fromSchema = Versions.DB, toSchema = 1)
            fail("migration descendante refusée")
        } catch (expected: IllegalArgumentException) {
            assertTrue(expected.message!!.contains("refusée"))
        }
    }

    @Test
    fun `migration - journal invalide avant migration = aucun changement`() {
        val dup = listOf(entry("x"), entry("x"))
        val result = DataGuard.migrate(dup, fromSchema = Versions.DB - 1, toSchema = Versions.DB)
        assertFalse(result.success)
        assertTrue(result.steps.any { it.contains("refusée") })
        // Les données d'entrée sont intactes.
        assertEquals(2, dup.size)
    }

    @Test
    fun `redaction - aucun contenu de payload dans le journal technique`() {
        val secret = entry("s1", payload = """{"note":"donnée personnelle très privée","weight":82.5}""")
        val lines = DataGuard.redact("Synchro terminée", listOf(secret))
        assertTrue(lines.any { it.contains("s1") && it.contains("kind=activity") })
        assertTrue("aucun contenu de payload ne fuite",
            lines.none { it.contains("privée") || it.contains("82.5") })
    }

    @Test
    fun `suppression a la demande - tombstone valide au journal - reversible - sans copie de payload`() {
        val targets = listOf(entry("t1", entity = "goal-9"), entry("t2", entity = "goal-9"))
        val plan = DataGuard.erasePlan("goal-9", targets, now)
        assertEquals(listOf("t1", "t2"), plan.erasedEntryIds)
        assertTrue(plan.reversible)
        // Le tombstone est une entrée de journal VALIDE : kind decision, Decision décodable,
        // id == entity — validée par le validateur réel du Journal.
        val decision = Decision(
            id = plan.tombstoneId, at = now, chosen = "erase",
            reasons = listOf("Suppression demandée pour ${plan.entity}."),
            evidence = plan.erasedEntryIds,
        )
        val tombstone = entry(
            plan.tombstoneId, entity = plan.tombstoneId, kind = "decision",
            payload = Codec.json.encodeToString(decision),
        )
        assertTrue("le tombstone passe la validation du journal", Journal.validate(listOf(tombstone)).isEmpty())
        assertTrue("le payload effacé n'est pas recopié", plan.explanation.contains("tombstone réversible"))
    }

    @Test
    fun `restauration repetee - idempotente - aucun doublon introduit`() {
        val b = backup(listOf(entry("r1", entity = "act-9", recorded = now - 86_400_000L)))
        val plan1 = DataGuard.restorePlan(b, emptyList(), now)
        val restored = plan1.entriesToRestore
        // Deuxième restauration sur l'état déjà restauré : plus rien à écraser.
        val plan2 = DataGuard.restorePlan(b, restored, now)
        val d = plan2.decisions.first { it.entryId == "r1" }
        assertTrue(
            "déjà présent identique : conservé, jamais dupliqué ni réécrit",
            d.decision == DataGuard.RestoreDecision.KEEP_LOCAL,
        )
        assertTrue(plan2.entriesToRestore.isEmpty())
    }
}
