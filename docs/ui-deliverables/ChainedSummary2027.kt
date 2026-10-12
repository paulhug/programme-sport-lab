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
import com.programmesport.ChainedPlanAdapters.ChainedPhaseSummaryFr
import com.programmesport.ChainedPlanAdapters.ChainedTransition

/**
 * R8/R9 — Bilan d'une séance enchaînée (HYROX / multisport), décision D1 de Claude.
 * Scène pure : `ChainedPlanAdapters` (lab Mistral). Une ligne par phase
 * (`LabelAndTrailing` : titre → valeur), transitions entre phases ; une durée de
 * transition inconnue est dite « durée inconnue », jamais dessinée comme connue.
 */
@Composable
internal fun ChainedSummary2027(
    phases: List<ChainedPhaseSummaryFr>,
    transitions: List<ChainedTransition>,
    transitionLinesFr: List<String>,
) {
    Page(title = "Séance enchaînée", subtitle = null) {
        SectionHeader(title = "Phases")
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.panelGap)) {
            phases.forEach { phase ->
                Column(Modifier.fillMaxWidth().padding(horizontal = Spacing.pageMargin)) {
                    Text(
                        "Phase ${phase.order} — ${phase.titleFr}",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.semantics { heading() },
                    )
                    LabelAndTrailing(
                        label = "Prévu",
                        trailing = phase.plannedFr,
                    )
                    LabelAndTrailing(
                        label = "Réalisé",
                        trailing = phase.doneFr,
                    )
                    phase.deviationFr?.let {
                        Text(
                            it,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        if (transitionLinesFr.isNotEmpty()) {
            SectionHeader(title = "Transitions")
            transitionLinesFr.forEach { line ->
                Text(
                    line,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = Spacing.pageMargin),
                )
            }
        }
    }
}
