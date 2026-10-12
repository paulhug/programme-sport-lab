package com.programmesport.adaptive

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.programmesport.DataGuardScenes.ConsentFr

/**
 * R28 — Consentements centralisés 2027 (famille 15).
 *
 * Scène pure : `DataGuardScenes.consents` (lab Mistral). Règles du kit : consentement
 * explicite et révocable, jamais demandé ≠ refusé, aucun réglage caché, l' interrupteur
 * est une action volontaire (pas de bascule implicite au défilement). Le composable ne
 * décide RIEN : l'état vient de la scène, les changements remontent à l'hôte qui écrit
 * dans le journal (aucune écriture directe ici).
 */
@Composable
internal fun Consents2027(
    consents: List<ConsentFr>,
    onToggle: (id: String, granted: Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Page(title = "Consentements", subtitle = null, scrollState = rememberScrollState()) {
        Text(
            "Chaque accord est explicite, révocable à tout moment, et sa portée est écrite. Refuser ne supprime aucune donnée locale.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = Spacing.pageMargin).semantics { heading() },
        )
        SectionHeader(title = "Accords")
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.panelGap)) {
            consents.forEach { consent ->
                ConsentRow(consent, onToggle)
            }
        }
    }
}

@Composable
private fun ConsentRow(consent: ConsentFr, onToggle: (String, Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .padding(horizontal = Spacing.pageMargin, vertical = 8.dp)
            .semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f, fill = false)) {
            Text(consent.titleFr, style = MaterialTheme.typography.titleMedium)
            Text(consent.descriptionFr, style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                when (consent.granted) {
                    true -> "État : accordé."
                    false -> "État : refusé."
                    null -> "État : jamais demandé — aucun accord supposé."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            consent.revokeFr?.let {
                Text(it, style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        // Jamais demandé : l'interrupteur propose, il n'affirme pas un refus préexistant.
        Switch(
            checked = consent.granted == true,
            onCheckedChange = { granted -> onToggle(consent.id, granted) },
            modifier = Modifier.semantics {
                stateDescription = when (consent.granted) {
                    true -> "accordé"; false -> "refusé"; null -> "jamais demandé"
                }
            },
        )
    }
}
