package com.programmesport.adaptive

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.programmesport.EquipmentScenes.EquipmentSceneFr

/**
 * R7 — Matériel et charges disponibles 2027 (famille 3).
 * Scène pure : `EquipmentScenes` (lab Mistral). Page de lecture + `ListRow` (§9) ;
 * un inventaire non confirmé est DIT, jamais présenté comme utilisable en progression.
 */
@Composable
internal fun Equipment2027(
    scene: EquipmentSceneFr,
    onEdit: (id: String) -> Unit,
) {
    Page(title = "Matériel", subtitle = null) {
        Text(scene.headlineFr, style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = Spacing.pageMargin))
        if (scene.rows.isEmpty()) {
            EmptyState(icon = SportIcons.equipment, title = scene.emptyFr ?: "Aucun matériel déclaré.",
                phrase = "Déclarez votre matériel pour débloquer les charges guidées.")
        } else {
            SectionHeader(title = "Inventaire")
            scene.rows.forEach { row ->
                ListRow(
                    title = row.nameFr,
                    supporting = listOfNotNull(
                        row.conventionFr,
                        row.valuesFr,
                        row.confirmedFr,
                        row.inUseFr,
                    ).joinToString(" · "),
                    onClick = { onEdit(row.id) },
                )
            }
        }
    }
}
