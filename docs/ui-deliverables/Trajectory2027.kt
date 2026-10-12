package com.programmesport.adaptive

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.programmesport.experience.engines.PendingGoal
import com.programmesport.experience.engines.SessionCard
import com.programmesport.experience.engines.TrajectoryScene

/**
 * R1 — Trajectoire 2027 (famille 1) : les séances à venir, les objectifs liés,
 * les attentes — « piste, pas un rendez-vous ».
 *
 * Scène pure EXISTANTE de Claude : `TrajectoryScene` / `SessionCard` / `PendingGoal`
 * (`experience-2027/.../engines/TrajectoryExplainer.kt`, alimenté par l'adaptateur
 * `CoachDecisions` depuis le moteur `Coach.build` du lab Mistral). Cet écran ne
 * recrée RIEN : il présente la scène, une ligne par SessionCard (header.priorityFr /
 * intensityFr / stabilityFr + decision), les attentes comme PendingGoal (une action
 * au plus, que l'hôte ouvre), recoveryFr et engineNotesFr attribuées au moteur.
 */
@Composable
internal fun Trajectory2027(
    scene: TrajectoryScene,
    onOpenPlan: (planId: String) -> Unit,
    onPendingAction: (PendingGoal) -> Unit,
    onOpenSession: () -> Unit,
) {
    Page(title = "Trajectoire", subtitle = null, scrollState = rememberScrollState()) {
        scene.staleFr?.let {
            // Prudence (§7) : propositions antérieures aux dernières données — encart tertiary.
            Text(it, style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.pageMargin))
        }
        if (scene.sessions.isEmpty() && scene.pending.isEmpty()) {
            scene.emptyFr?.let {
                EmptyState(icon = SportIcons.training, title = it,
                    phrase = "Vos objectifs restent enregistrés ; aucune séance n'est inventée.")
            }
        } else {
            if (scene.sessions.isNotEmpty()) {
                SectionHeader(title = "Séances proposées")
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.panelGap)) {
                    scene.sessions.forEach { card -> SessionCardRow(card, onOpenPlan) }
                }
            }
            if (scene.pending.isNotEmpty()) {
                SectionHeader(title = "En attente")
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.panelGap)) {
                    scene.pending.forEach { p -> PendingRow(p, onPendingAction, onOpenSession) }
                }
            }
            if (scene.recoveryFr.isNotEmpty()) {
                SectionHeader(title = "Reprise")
                scene.recoveryFr.forEach {
                    Text(it, style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(horizontal = Spacing.pageMargin))
                }
            }
            if (scene.engineNotesFr.isNotEmpty()) {
                SectionHeader(title = "Le moteur indique")
                scene.engineNotesFr.forEach {
                    Text(it, style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = Spacing.pageMargin))
                }
            }
        }
    }
}

@Composable
private fun SessionCardRow(card: SessionCard, onOpenPlan: (String) -> Unit) {
    val h = card.header
    Column(
        Modifier.fillMaxWidth().padding(horizontal = Spacing.pageMargin),
    ) {
        // Le moment présent d'une proposition : priorité de programmation ≠ intensité.
        Text(
            listOfNotNull(h.priorityFr, h.intensityFr, h.stabilityFr).joinToString(" · ")
                .ifBlank { "Proposition" },
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(card.decision.headlineFr, style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.semantics { heading() })
        card.decision.lines.forEach { line ->
            Text("« " + line.exerciseFr + " » " + line.doseFr, style = MaterialTheme.typography.bodyMedium)
        }
        h.goalsFr.forEach { g ->
            Text(g, style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        h.calibrationFr?.let {
            // Séance de repères : prudence, jamais une réussite annoncée.
            Text(it, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onTertiaryContainer)
        }
        h.minutesFr?.let {
            Text(it, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        TextButton(onClick = { onOpenPlan(card.planId) }, modifier = Modifier.heightIn(min = 48.dp)) {
            Text("Voir la séance")
        }
    }
}

@Composable
private fun PendingRow(
    pending: PendingGoal,
    onPendingAction: (PendingGoal) -> Unit,
    onOpenSession: () -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(horizontal = Spacing.pageMargin)) {
        Text(pending.titleFr, style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.semantics { heading() })
        pending.stepsFr.forEach {
            Text(it, style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        // Une action au plus, que l'hôte ouvre ; un signal d'alerte n'a JAMAIS d'action d'effort.
        when {
            pending.action != null -> TextButton(
                onClick = { onPendingAction(pending) },
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(pending.actionFr ?: "Ouvrir") }
            pending.titleFr.contains("séance est en cours") -> TextButton(
                onClick = onOpenSession, modifier = Modifier.heightIn(min = 48.dp),
            ) { Text("Revenir à la séance") }
        }
    }
}
