package com.programmesport.adaptive

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.programmesport.SourcesScenes.SourcesSceneFr

/**
 * R15 — Sources / montres / consentements 2027 (famille 8, réglages).
 * Scène pure : `SourcesScenes` (lab Mistral). Page de lecture + `ListRow` ; un
 * connecteur bloqué dit POURQUOI (§7) ; jamais demandé ≠ refusé ; fuseau et
 * confidentialité toujours dits.
 */
@Composable
internal fun HealthSources2027(
    scene: SourcesSceneFr,
    onOpenConsent: (connectorId: String) -> Unit,
) {
    Page(title = "Sources de données", subtitle = null) {
        Text(scene.privacyFr, style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = Spacing.pageMargin))
        SectionHeader(title = "Connecteurs")
        scene.rows.forEach { row ->
            ListRow(
                title = row.nameFr,
                supporting = listOf(row.readinessFr, row.detailFr, row.consentStateFr)
                    .joinToString(" · "),
                onClick = { onOpenConsent(row.connectorId) },
            )
        }
        SectionHeader(title = "Fuseau et provenance")
        Text(scene.timezoneFr, style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = Spacing.pageMargin))
    }
}
