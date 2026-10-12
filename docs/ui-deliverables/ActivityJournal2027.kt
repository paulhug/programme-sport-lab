package com.programmesport.adaptive

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.programmesport.JournalScenes.JournalSceneFr
import com.programmesport.JournalScenes.JournalRowFr
import com.programmesport.JournalScenes.RecordRowFr

/**
 * R23 — Journal / historique des activités 2027.
 *
 * Scène pure : `JournalScenes.journal(...)` (lab Mistral, `engine-core`).
 * Écran : jetons et composants du kit UNIQUEMENT (§2 à §5 de DESIGN-UX-HANDOFF-2027, v1.9) —
 * `Page`, `SectionHeader`, `ListRow`, `EmptyState`, `SportIcons`. Conforme aux constats
 * M3–M6 de Claude (L-CL-13, kit v1.9) :
 * - M3 : signatures réelles du kit — `ListRow(glyph, title, subtitle, icon, onClick)`,
 *   `EmptyState(icon, title, body, actionLabel, onAction)`, `SportIcons.Archive` ;
 * - M4 : aucun `LazyColumn` dans `Page` (déjà défilante) — `forEach` dans la colonne ;
 * - M5 : les badges R25 de la scène (provenance, « confirmé », « corrigée ») sont TOUJOURS
 *   visibles sous la ligne — une correction n'est jamais invisible ;
 * - M6 : l'état vide porte une action réelle (« Enregistrer une activité », D6 §7).
 * L'écran ne décide rien : il présente la scène calculée par le moteur.
 * Raccord d'hôte (Cursor, quelques lignes) :
 *   ActivityJournal2027(
 *     scene = JournalScenes.journal(AppModel.input(), now, zone),
 *     onOpen = { id -> /* ouvre l'activité réelle */ },
 *     onRecordActivity = { /* ouvre le flux d'enregistrement existant */ },
 *   )
 */
@Composable
internal fun ActivityJournal2027(
    scene: JournalSceneFr,
    onOpen: (String) -> Unit,
    onRecordActivity: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Page(title = "Journal", subtitle = null) {
        if (scene.rows.isEmpty() && scene.recordsFr.isEmpty()) {
            EmptyState(
                icon = SportIcons.Archive,
                title = scene.emptyFr ?: "Aucune activité enregistrée pour l'instant.",
                body = "Enregistrez une séance pour la retrouver ici.",
                actionLabel = "Enregistrer une activité",
                onAction = onRecordActivity,
            )
        } else {
            scene.headlineFr.forEach { line ->
                Text(
                    line,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = Spacing.pageMargin),
                )
            }
            SectionHeader(title = "Activités")
            Column(
                modifier = modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(Spacing.rowGap),
            ) {
                scene.rows.forEach { row ->
                    JournalListRow(row, onOpen)
                }
            }
            if (scene.recordsFr.isNotEmpty()) {
                SectionHeader(title = "Records")
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.rowGap)) {
                    scene.recordsFr.forEach { r -> RecordRow(r) }
                }
            }
        }
    }
}

@Composable
private fun JournalListRow(row: JournalRowFr, onOpen: (String) -> Unit) {
    Column(modifier = Modifier.fillMaxWidth()) {
        ListRow(
            glyph = "",
            title = row.titleFr,
            subtitle = listOfNotNull(
                row.dateFr,
                row.summaryFr,
            ).joinToString(" · "),
            onClick = { onOpen(row.activityId) },
            modifier = Modifier.heightIn(min = 48.dp),
        )
        // M5 : les badges de la scène (état, provenance, « confirmé », « corrigée »)
        // sont toujours dits — jamais un fait de traçabilité invisible.
        Text(
            listOf(row.stateFr, row.provenanceFr).plus(row.badges).distinct()
                .joinToString(" · "),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .padding(horizontal = Spacing.pageMargin)
                .semantics(mergeDescendants = true) {},
        )
    }
}


@Composable
private fun RecordRow(record: RecordRowFr) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.pageMargin)
            .semantics(mergeDescendants = true) {},
    ) {
        Text(
            record.exerciseFr,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.semantics { heading() },
        )
        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Text(record.metricFr, style = MaterialTheme.typography.bodyMedium)
            Text("${record.valueFr} · ${record.dateFr}", style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(
            "Provenance : ${record.provenanceFr} — un record est un fait daté, jamais une extrapolation.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
