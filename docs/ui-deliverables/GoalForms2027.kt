package com.programmesport.adaptive

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.programmesport.GoalFormScenes.GoalFormSceneFr

/**
 * R2 — Formulaires d'objectif 2027 (famille 1).
 *
 * Scène pure : `GoalFormScenes` (lab Mistral) — validation, choix et messages du moteur.
 * Composants du kit avec leurs signatures exactes (Forms.kt : `Field(label, value,
 * onChange, hint, keyboardType, help, invalid)`, `Choose(label, value, options,
 * onChange)`, `FormDialog(title, onDismiss, actions) { content }`). Le composable
 * n'affiche QUE la scène ; le brouillon est conservé par l'hôte ; le reçu s'affiche
 * APRÈS l'enregistrement réel. Submit désactivé tant que le moteur refuse — jamais
 * de correction silencieuse.
 */
@Composable
internal fun GoalForms2027(
    scene: GoalFormSceneFr,
    draftValues: Map<String, String>,
    onField: (id: String, value: String) -> Unit,
    onSubmit: () -> Unit,
    onDismiss: () -> Unit,
) {
    FormDialog(
        title = scene.titleFr,
        onDismiss = onDismiss,
        actions = {
            Button(
                onClick = { if (scene.canSubmit) onSubmit() },
                enabled = scene.canSubmit,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) { Text(scene.submitLabelFr) }
        },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.panelGap)) {
            scene.fields.forEach { field ->
                when (field.id) {
                    "metric" -> {
                        val options = scene.choices[field.id].orEmpty()
                            .associate { it.id to it.labelFr }
                        Choose(
                            label = field.labelFr,
                            value = field.value,
                            options = options,
                            onChange = { onField(field.id, it) },
                        )
                        field.supportingFr?.let {
                            Text(it, style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    else -> {
                        // Claviers adaptés (règle check_field_keyboards) : nombres purs pour
                        // cible et priorité ; Text pour la date AAAA-MM-JJ (tirets requis).
                        val keyboard = when (field.id) {
                            "target", "priority" -> KeyboardType.Number
                            else -> KeyboardType.Text
                        }
                        Field(
                            label = field.labelFr,
                            value = draftValues[field.id] ?: field.value,
                            onChange = { onField(field.id, it) },
                            hint = when (field.id) {
                                "deadline" -> "AAAA-MM-JJ (facultative)"
                                else -> null
                            },
                            keyboardType = keyboard,
                            help = field.supportingFr,
                            invalid = field.errorFr != null,
                        )
                        // La raison exacte du refus est dite, jamais corrigée en silence.
                        field.errorFr?.let { err ->
                            Text(
                                err,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
            }
        }
    }
}
