package com.programmesport

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * FAMILLE 15 — scènes pures R27 (sauvegarde / restauration / effacement 2027) et
 * R28 (consentements centralisés), délégations §14.1 du kit design de Claude
 * (v1.1, SHA `637c6d5`). Règles du kit : absence ≠ zéro, confirmation explicite,
 * reçu affiché APRÈS effet réel, aucune perte silencieuse, effacement dit ce qu'il
 * efface, consentement explicite et révocable.
 */
object DataGuardScenes {

    private val dateFmt = DateTimeFormatter.ofPattern("d MMMM yyyy 'à' HH:mm", Locale.FRANCE)
    private fun dateFr(at: Long, zone: ZoneId) = Instant.ofEpochMilli(at).atZone(zone).format(dateFmt)

    /** R27 — état de sauvegarde présenté honnêtement. */
    data class BackupStatusFr(
        /** Dernière sauvegarde vérifiée : dite avec sa date ; jamais inventée. */
        val lastVerifiedFr: String?,
        /** Problème éventuel du dernier contrôle, avec l'action possible. */
        val warningFr: String?,
        val entriesCountFr: String,
        /** Toujours dit : les données restent locales. */
        val privacyFr: String,
    )

    /** R27 — plan de restauration présenté comme décisions, pas comme restauration aveugle. */
    data class RestoreReviewFr(
        val summaryFr: String,
        val decisions: List<RestoreDecisionFr>,
        /** Conflits : à arbitrer, jamais tranchés silencieusement. */
        val conflictsFr: List<String>,
    )

    data class RestoreDecisionFr(
        val entityLabelFr: String,
        val decisionFr: String,
        val reasonFr: String,
    )

    /** R27 — demande d'effacement : ce qui sera effacé, dit avant l'action. */
    data class EraseRequestFr(
        val titleFr: String,
        val detailFr: String,
        /** Confirmation explicite exigée : le texte dit ce qui disparaît et ce qui reste. */
        val confirmationFr: String,
        /** Réversibilité honnête : tombstone jusqu'à purge explicite. */
        val reversibleFr: String,
    )

    /** R28 — un consentement : état actuel, portée, révocation, jamais un réglage caché. */
    data class ConsentFr(
        val id: String,
        val titleFr: String,
        val descriptionFr: String,
        val granted: Boolean?,
        /** null = jamais demandé : absence dite, jamais « refusé ». */
        val stateFr: String,
        val revokeFr: String?,
    )

    fun backupStatus(
        lastVerify: DataGuard.IntegrityReport?,
        lastBackupAt: Long?,
        entriesCount: Int,
        now: Long,
        zone: ZoneId,
    ): BackupStatusFr {
        val last = lastBackupAt?.let { dateFr(it, zone) }
        val verified = lastVerify?.valid
        return BackupStatusFr(
            lastVerifiedFr = when {
                verified == null && last == null ->
                    "Aucune sauvegarde pour l'instant. Vos données restent sur cet appareil."
                verified == null && last != null ->
                    "Dernière sauvegarde : $last. Intégrité non vérifiée depuis : lancez une vérification avant toute restauration."
                verified == true && last != null ->
                    "Dernière sauvegarde : $last — structure et intégrité vérifiées."
                verified == true ->
                    "Sauvegarde vérifiée (structure et intégrité). Aucune date de création transportée."
                else -> null
            },
            warningFr = lastVerify?.takeUnless { it.valid }?.errors?.firstOrNull()?.let { "Dernier contrôle : $it" },
            entriesCountFr = "$entriesCount entrées dans le journal.",
            privacyFr = "Vos données sportives et de santé restent sur cet appareil : aucune sauvegarde ni vérification n'envoie quoi que ce soit.",
        )
    }

    fun restoreReview(plan: DataGuard.RestorePlan, now: Long, zone: ZoneId): RestoreReviewFr {
        val restore = plan.entriesToRestore.size
        val kept = plan.decisions.count { it.decision == DataGuard.RestoreDecision.KEEP_LOCAL }
        val conflicts = plan.decisions.filter { it.decision == DataGuard.RestoreDecision.CONFLICT_REQUIRES_USER }
        return RestoreReviewFr(
            summaryFr = "Archive du ${dateFr(plan.backupAt, zone)} : $restore entrée(s) à restaurer, " +
                "$kept plus récente(s) conservée(s) localement" +
                (if (conflicts.isEmpty()) "." else ", ${conflicts.size} conflit(s) à arbitrer."),
            decisions = plan.decisions.map { d ->
                RestoreDecisionFr(
                    entityLabelFr = "« ${d.entryId} »",
                    decisionFr = when (d.decision) {
                        DataGuard.RestoreDecision.RESTORE -> "Restaurer"
                        DataGuard.RestoreDecision.KEEP_LOCAL -> "Conserver la version locale"
                        DataGuard.RestoreDecision.CONFLICT_REQUIRES_USER -> "À arbitrer"
                    },
                    reasonFr = d.reason,
                )
            },
            conflictsFr = conflicts.map { c ->
                "« ${c.entryId} » : le journal local et l'archive ont évolué séparément — aucune écriture automatique, choisissez."
            },
        )
    }

    fun eraseRequest(plan: DataGuard.ErasePlan): EraseRequestFr = EraseRequestFr(
        titleFr = "Supprimer « ${plan.entity} » ?",
        detailFr = "${plan.erasedEntryIds.size} entrée(s) seront marquées supprimées : " +
            plan.erasedEntryIds.take(5).joinToString() + (if (plan.erasedEntryIds.size > 5) "…" else "") + ".",
        confirmationFr = "Cette action est immédiate. Le contenu effacé n'est pas recopié ailleurs ; " +
            "les statistiques ne compteront plus ces données.",
        reversibleFr = "Une marque réversible (tombstone) est posée : la suppression peut être annulée " +
            "jusqu'à la purge explicite du journal.",
    )

    /**
     * R28 — consentements. Les données arrivent du journal (l'hôte fournit l'état) ;
     * jamais demandé ≠ refusé ; chaque consentement est révocable et sa portée dite.
     */
    fun consents(states: List<ConsentFr>): List<ConsentFr> {
        require(states.map { it.id }.distinct().size == states.size) { "Identifiants de consentement dupliqués" }
        return states.map { c ->
            c.copy(
                stateFr = when (c.granted) {
                    true -> "Accordé"
                    false -> "Refusé"
                    null -> "Jamais demandé"
                },
                revokeFr = if (c.granted == true) "Révocable à tout moment : la révocation est immédiate et sans conséquence sur vos données locales." else null,
            )
        }
    }
}
