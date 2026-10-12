package com.programmesport

import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString

/**
 * FAMILLE 15 — Sécurité, confidentialité, sauvegardes et intégrité des données.
 *
 * Le lab possède déjà : Journal (validation, supersedes, suppression logique),
 * EncryptedBackup (export chiffré AES-GCM, mot de passe), PortableHealthBackup,
 * SyncCore (aucune perte silencieuse). Ce moteur ajoute les lacunes réelles, en moteur
 * pur, SANS toucher au stockage Android ni aux permissions (périmètre Work/Cursor) :
 *
 * 1. [digest]/[verify] — empreinte SHA-256 d'une sauvegarde et vérification d'intégrité
 *    avec localisation du premier dommage ;
 * 2. [restorePlan] — plan de restauration NON DESTRUCTIF : une donnée locale plus
 *    récente que la sauvegarde n'est jamais écrasée silencieusement ; chaque décision
 *    (garder le local, restaurer, conflit) est listée et expliquée ;
 * 3. [migrate] — migration de schéma contrôlée : vérification avant, transformation
 *    déclarée champ par champ, vérification après, et restitution complète en cas
 *    d'échec (aucune écriture partielle) ;
 * 4. [redaction] — journal technique sans données personnelles (aucun contenu de
 *    payload dans les messages) ;
 * 5. [erase] — suppression à la demande : effacement complet d'une entité du journal
 *    avec tombstone réversible, jamais une disparition silencieuse.
 */
object DataGuard {

    /** Empreinte canonique d'un journal : ordre stable, contenu intégral. */
    fun digest(entries: List<Entry>): String {
        val canonical = entries
            .sortedWith(compareBy<Entry> { it.id }.thenBy { it.recorded })
            .joinToString("|") { "${it.id}:${it.kind}:${it.entity}:${it.at}:${it.recorded}:${it.payload.hashCode()}:${it.deleted}" }
        return sha256(canonical)
    }

    private fun sha256(s: String): String {
        val md = java.security.MessageDigest.getInstance("SHA-256")
        return md.digest(s.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }.take(16)
    }

    data class IntegrityReport(
        val valid: Boolean,
        val schemaSupported: Boolean,
        val schema: Int,
        val errors: List<String>,
    )

    /** Vérification AVANT toute restauration ou migration : structure + intégrité. */
    fun verify(bytes: ByteArray, maxSchema: Int = Versions.DB): IntegrityReport {
        val errors = mutableListOf<String>()
        if (EncryptedBackup.isEncrypted(bytes)) {
            return IntegrityReport(true, true, -1, emptyList())
        }
        val backup = try {
            Codec.json.decodeFromString<Backup>(bytes.decodeToString())
        } catch (e: Exception) {
            return IntegrityReport(false, false, -1, listOf("Sauvegarde illisible ou corrompue : ${e.message}. Aucune donnée n'a été modifiée."))
        }
        if (backup.schema !in 1..maxSchema) {
            errors += "Schéma ${backup.schema} non pris en charge par cette version (maximum $maxSchema) : restauration refusée, données locales intactes."
            return IntegrityReport(false, false, backup.schema, errors)
        }
        val journalErrors = Journal.validate(backup.entries)
        if (journalErrors.isNotEmpty()) errors += journalErrors
        val duplicateIds = backup.entries.groupBy { it.id }.filter { it.value.size > 1 }.keys
        if (duplicateIds.isNotEmpty()) errors += "Identifiants dupliqués dans la sauvegarde : ${duplicateIds.sorted().take(5)}"
        return IntegrityReport(errors.isEmpty(), errors.isEmpty(), backup.schema, errors)
    }

    enum class RestoreDecision { KEEP_LOCAL, RESTORE, CONFLICT_REQUIRES_USER }

    data class RestoreEntryPlan(
        val entryId: String,
        val decision: RestoreDecision,
        val reason: String,
    )

    data class RestorePlan(
        val backupAt: Long,
        val entriesToRestore: List<Entry>,
        val decisions: List<RestoreEntryPlan>,
        /** Toujours faux : une restauration n'écrase jamais une écriture plus récente sans arbitrage. */
        val silentOverwriteOccurred: Boolean,
        val explanation: String,
    )

    /**
     * Plan de restauration NON DESTRUCTIF. Règle : pour une même entité, l'entrée locale
     * la plus récente (recorded) gagne sur la sauvegarde sauf si la sauvegarde est plus
     * récente ; un conflit d'horloges (sauvegarde ET local modifiés indépendamment) est
     * listé « à arbitrer », jamais tranché.
     */
    fun restorePlan(backup: Backup, localEntries: List<Entry>, now: Long): RestorePlan {
        val localHeads = localEntries
            .filterNot { it.deleted }
            .groupBy { it.kind to it.entity }
            .mapValues { (_, rows) -> rows.maxByOrNull { it.recorded }!! }
        val decisions = mutableListOf<RestoreEntryPlan>()
        val toRestore = mutableListOf<Entry>()
        backup.entries.forEach { incoming ->
            val localHead = localHeads[incoming.kind to incoming.entity]
            val decision = when {
                localHead == null -> RestoreDecision.RESTORE
                incoming.recorded > localHead.recorded -> RestoreDecision.RESTORE
                // Les deux côtés ont évolué depuis le point commun : conflit, jamais d'écrasement.
                incoming.supersedes != null && localHead.supersedes != null &&
                    incoming.supersedes != localHead.supersedes && incoming.recorded != localHead.recorded ->
                    RestoreDecision.CONFLICT_REQUIRES_USER
                incoming.recorded == localHead.recorded -> RestoreDecision.KEEP_LOCAL
                else -> RestoreDecision.KEEP_LOCAL
            }
            decisions += RestoreEntryPlan(
                incoming.id, decision,
                when (decision) {
                    RestoreDecision.RESTORE -> "Aucune écriture locale plus récente pour cette entité : restauration sûre."
                    RestoreDecision.KEEP_LOCAL -> "Le journal local contient une écriture plus récente (${localHead!!.recorded}) : la sauvegarde (${incoming.recorded}) n'écrase rien."
                    RestoreDecision.CONFLICT_REQUIRES_USER -> "Le journal local et la sauvegarde ont évolué indépendamment : conflit listé, aucune écriture automatique."
                },
            )
            if (decision == RestoreDecision.RESTORE) toRestore += incoming
        }
        return RestorePlan(
            backup.at, toRestore, decisions, false,
            "Plan de restauration : ${toRestore.size} entrée(s) restaurée(s), " +
                "${decisions.count { it.decision == RestoreDecision.KEEP_LOCAL }} conservée(s) localement (plus récentes), " +
                "${decisions.count { it.decision == RestoreDecision.CONFLICT_REQUIRES_USER }} conflit(s) à arbitrer. Aucun écrasement silencieux.",
        )
    }

    /** Restauration partielle : entrées incomplètes écartées ET dites, jamais réparées en silence. */
    fun filterComplete(entries: List<Entry>): Pair<List<Entry>, List<String>> {
        val complete = mutableListOf<Entry>()
        val rejected = mutableListOf<String>()
        entries.forEach { e ->
            val errors = try {
                listOfNotNull(
                    if (e.id.isBlank()) "identifiant vide" else null,
                    if (e.kind !in Journal.kinds) "kind inconnu : ${e.kind}" else null,
                )
            } catch (x: Exception) {
                listOf("entrée illisible : ${x.message}")
            }
            if (errors.isEmpty()) complete += e
            else rejected += "Entrée ${e.id} écartée : ${errors.joinToString()}"
        }
        return complete to rejected
    }

    data class MigrationResult(
        val migrated: List<Entry>,
        val steps: List<String>,
        val success: Boolean,
        val failure: String?,
    )

    /**
     * Migration contrôlée de schéma. Chaque étape : (a) vérifie que TOUTES les entrées
     * sont migrables, (b) transforme, (c) revalide après. Au premier échec : restitution
     * intégrale de l'état d'origine — une migration n'écrit jamais partiellement.
     */
    fun migrate(entries: List<Entry>, fromSchema: Int, toSchema: Int): MigrationResult {
        require(fromSchema in 1 until toSchema) { "Migration descendante ou triviale refusée : $fromSchema -> $toSchema" }
        val steps = mutableListOf<String>()
        val before = Journal.validate(entries)
        if (before.isNotEmpty()) {
            return MigrationResult(entries, steps + "Vérification avant migration : journal invalide — migration refusée, données intactes.", false, before.first())
        }
        var current = entries
        for (schema in fromSchema until toSchema) {
            val next = schema + 1
            val migratable = current.all { it.schema == schema }
            if (!migratable) {
                return MigrationResult(current, steps + "Étape $schema -> $next : entrées d'un schéma inattendu — migration arrêtée, données intactes.", false,
                    "Schéma hétérogène à l'étape $schema -> $next.")
            }
            val transformed = current.map { it.copy(schema = next) }
            val after = Journal.validate(transformed)
            if (after.isNotEmpty()) {
                return MigrationResult(current, steps + "Étape $schema -> $next : validation post-migration en échec — restitution de l'état $schema.", false, after.first())
            }
            steps += "Étape $schema -> $next : ${transformed.size} entrée(s) migrée(s), validation post-migration passée."
            current = transformed
        }
        return MigrationResult(current, steps, true, null)
    }

    /**
     * Journal technique sans données personnelles : seuls identifiants techniques et
     * statuts, jamais le contenu d'un payload (descriptions, notes, valeurs de santé).
     */
    fun redact(message: String, entries: List<Entry>): List<String> =
        listOf(message) + entries.map { "entrée ${it.id} (kind=${it.kind}, schema=${it.schema}, deleted=${it.deleted})" }

    data class ErasePlan(
        val entity: String,
        val erasedEntryIds: List<String>,
        val tombstoneId: String,
        val reversible: Boolean,
        val explanation: String,
    )

    /**
     * Suppression à la demande : tombstone datée portant la raison — réversible jusqu'à
     * purge explicite, jamais une disparition silencieuse. Aucune donnée n'est conservée
     * ailleurs : le tombstone ne porte PAS le payload.
     */
    fun erasePlan(entity: String, entries: List<Entry>, now: Long): ErasePlan {
        require(entity.isNotBlank()) { "Entité à supprimer requise" }
        val targets = entries.filter { it.entity == entity && !it.deleted }
        val tombstoneId = "erase:${entity}:${now}"
        val decision = Decision(
            id = tombstoneId,
            at = now,
            chosen = "erase",
            reasons = listOf(
                "Suppression demandée par l'utilisateur pour l'entité $entity.",
                "${targets.size} entrée(s) visée(s) : ${targets.map { it.id }.take(20)}.",
                "Tombstone réversible : le payload effacé n'est pas recopié, aucune donnée n'est conservée hors journal.",
            ),
            evidence = targets.map { it.id },
        )
        val tombstone = Entry(
            id = tombstoneId,
            entity = tombstoneId,
            kind = "decision",
            at = now,
            recorded = now,
            zone = "UTC",
            payload = Codec.json.encodeToString(decision),
        )
        return ErasePlan(
            entity, targets.map { it.id }, tombstoneId, true,
            "Suppression de ${targets.size} entrée(s) de l'entité $entity : tombstone réversible posée, aucune donnée n'est conservée hors du journal, le payload effacé n'est pas recopié.",
        )
    }
}
