package com.programmesport.adaptive

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilterChip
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
 * Écran : jetons et composants du kit UNIQUEMENT (§2 à §5 de DESIGN-UX-HANDOFF-2027) —
 * `Page`, `SectionHeader`, `ListRow`, `FilterChip` (badges R25), `EmptyState`.
 * L'écran ne décide rien : il présente la scène calculée par le moteur.
 * Raccord d'hôte (Cursor, quelques lignes) :
 *   Journal2027(
 *     scene = JournalScenes.journal(AppModel.input(), now, zone),
 *     onOpen = { id -> /* ouvre l'activité réelle */ },
 *   )
 */
@Composable
internal fun Journal2027(
    scene: JournalSceneFr,
    onOpen: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Page(title = "Journal", subtitle = null) {
        if (scene.rows.isEmpty() && scene.recordsFr.isEmpty()) {
            EmptyState(
                icon = SportIcons.history,
                title = scene.emptyFr ?: "Aucune activité enregistrée pour l'instant.",
                phrase = "Enregistrez une séance pour la retrouver ici.",
            )
        } else {
            SectionHeader(title = "Volumes")
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.rowGap)) {
                scene.headlineFr.forEach { line ->
                    Text(
                        line,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = Spacing.pageMargin),
                    )
                }
            }
            if (scene.recordsFr.isNotEmpty()) {
                SectionHeader(title = "Records")
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.rowGap)) {
                    scene.recordsFr.forEach { r -> RecordRow(r) }
                }
            }
            SectionHeader(title = "Activités")
            LazyColumn(
                modifier = modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(Spacing.rowGap),
            ) {
                items(scene.rows, key = { it.activityId }) { row ->
                    JournalListRow(row, onOpen)
                }
            }
        }
    }
}

@Composable
private fun JournalListRow(row: JournalRowFr, onOpen: (String) -> Unit) {
    ListRow(
        title = row.titleFr,
        supporting = listOfNotNull(
            row.dateFr,
            row.summaryFr,
            "${row.stateFr} · ${row.provenanceFr}",
        ).joinToString(" · "),
        badge = row.stateFr,
        onClick = { onOpen(row.activityId) },
        modifier = Modifier.heightIn(min = 48.dp),
    )
    if (row.badges.isNotEmpty()) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            // R25 : badges non interactifs — un badge EST un fait, pas un filtre.
            row.badges.take(3).forEach { badge ->
                FilterChip(
                    selected = false,
                    onClick = {},
                    enabled = false,
                    label = { Text(badge) },
                )
            }
        }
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
