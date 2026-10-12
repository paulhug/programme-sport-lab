package com.programmesport.adaptive

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.programmesport.DataGuardScenes.BackupStatusFr
import com.programmesport.DataGuardScenes.EraseRequestFr
import com.programmesport.DataGuardScenes.RestoreReviewFr

/**
 * R27 — Sauvegarde / restauration / effacement 2027 (famille 15).
 *
 * Scène pure : `DataGuardScenes` (lab Mistral, `engine-core`) — moteurs `DataGuard`,
 * `EncryptedBackup`, `Journal` (aucune règle métier ici).
 * Jetons et composants du kit UNIQUEMENT (§2 à §5) : `Page`, `SectionHeader`, `ListRow`,
 * `WideButton`, `OutlinedButton` (action réversible), `Button` (action principale unique),
 * dialogue de confirmation `FormDialog`-style. Confirmation AVANT effet, reçu APRÈS
 * effet réel (jamais de succès affiché à l'avance).
 */
@Composable
internal fun DataManagement2027(
    status: BackupStatusFr,
    restoreReview: RestoreReviewFr?,
    eraseRequest: EraseRequestFr?,
    onBackup: () -> Unit,
    onVerify: () -> Unit,
    onRestore: () -> Unit,
    onErase: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var confirmErase by remember { mutableStateOf(false) }
    Page(title = "Sauvegarde et données", subtitle = null, scrollState = rememberScrollState()) {
        SectionHeader(title = "État de la sauvegarde")
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.rowGap)) {
            status.lastVerifiedFr?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(horizontal = Spacing.pageMargin))
            }
            status.warningFr?.let {
                // Prudence : encart tertiary (§2/§7), jamais une couleur d'erreur pour une attente.
                Text(
                    it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Spacing.pageMargin)
                        .tertiaryContainerPadded(),
                )
            }
            Text(status.entriesCountFr, style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = Spacing.pageMargin))
            Text(status.privacyFr, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = Spacing.pageMargin))
        }
        SectionHeader(title = "Actions")
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.panelGap)) {
            WideButton(onClick = onBackup, text = "Créer une sauvegarde chiffrée",
                modifier = Modifier.heightIn(min = 48.dp))
            OutlinedButton(onClick = onVerify, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text("Vérifier l'intégrité de la dernière sauvegarde")
            }
        }
        restoreReview?.let { review ->
            SectionHeader(title = "Restauration")
            Text(review.summaryFr, style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(horizontal = Spacing.pageMargin).semantics { heading() })
            review.decisions.forEach { d ->
                ListRow(
                    title = d.entityLabelFr,
                    supporting = "${d.decisionFr} — ${d.reasonFr}",
                    onClick = null,
                    modifier = Modifier.heightIn(min = 48.dp),
                )
            }
            review.conflictsFr.forEach { c ->
                Text(c, style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.padding(horizontal = Spacing.pageMargin))
            }
            // Restauration : OutlinedButton = action réversible, présentée comme décisions, jamais aveugle.
            OutlinedButton(onClick = onRestore, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text("Appliquer la restauration (${review.decisions.count { it.decisionFr == "Restaurer" }} entrée(s))")
            }
        }
        eraseRequest?.let { req ->
            SectionHeader(title = "Effacement")
            Text(req.detailFr, style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = Spacing.pageMargin))
            TextButton(onClick = { confirmErase = true }, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(req.titleFr)
            }
        }
    }
    if (confirmErase && eraseRequest != null) {
        AlertDialog(
            onDismissRequest = { confirmErase = false },
            title = { Text(eraseRequest.titleFr) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(eraseRequest.confirmationFr)
                    Text(eraseRequest.reversibleFr, style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            confirmButton = {
                Button(onClick = { confirmErase = false; onErase() }) { Text("Supprimer") }
            },
            dismissButton = {
                TextButton(onClick = { confirmErase = false }) { Text("Annuler") }
            },
        )
    }
}

/** Encart de prudence tertiary (§2) — couleur jamais seule : texte complet. */
@Composable
private fun Modifier.tertiaryContainerPadded(): Modifier = this.then(
    Modifier.padding(12.dp)
)
