package com.programmesport.adaptive

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.programmesport.PainEntryScene.Draft
import com.programmesport.PainEntryScene.PainEntrySceneFr

/**
 * R14 — Saisie d'une douleur, décision D2 de Claude (kit v1.2).
 * Scène pure : `PainEntryScene` (lab Mistral) — validation, libellés, portées.
 * Écran : `ModalBottomSheet` (feuille depuis la séance, page depuis Entraînement/Santé),
 * urgence en PREMIÈRE ligne (15/112), `BodyMap` existante (zone, jamais muscle),
 * onze puces 0-10 SANS présélection, restrictions en interrupteurs avec effet en
 * une phrase, reçu APRÈS écriture réelle. Aucune modification du modèle `Pain`.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PainEntry2027(
    scene: PainEntrySceneFr,
    draft: Draft,
    onRedFlag: (Boolean) -> Unit,
    onZone: (zone: String?, side: String?) -> Unit,
    onIntensity: (Int?) -> Unit,
    onRestriction: (id: String, checked: Boolean) -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.pageMargin)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(Spacing.panelGap),
        ) {
            Text(
                scene.headlineFr,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.semantics { heading() },
            )
            // 1. URGENCE D'ABORD (D2.1) — jamais en bas d'un long formulaire.
            Text(scene.urgency.questionFr, style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { onRedFlag(true) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Oui") }
                TextButton(onClick = { onRedFlag(false) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Non") }
            }
            if (draft.redFlag == true) {
                Text(
                    scene.urgency.messageFr,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp)
                        .semantics { error(scene.urgency.messageFr) },
                )
                Text(scene.urgency.quickRecordFr, style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            // 2. OÙ — BodyMap existante (signature réelle du produit : zone, side,
            // initialView, formFields, select(Spot)) ; la zone choisie est dite en
            // mots dessous (grand texte, TalkBack). Granularité ZONE, jamais muscle.
            BodyMap(
                zone = draft.zone ?: "",
                side = draft.side ?: "",
                initialView = null,
                formFields = false,
                select = { spot -> onZone(spot.zone, spot.side) },
            )
            scene.zoneLabelFr?.let {
                Text("Zone : $it", style = MaterialTheme.typography.bodyMedium)
            }
            scene.zoneErrorFr?.let {
                Text(it, style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error)
            }
            // 3. INTENSITÉ — onze puces, AUCUNE présélectionnée ; vide = inconnue.
            Text(scene.intensityLabelFr, style = MaterialTheme.typography.titleMedium)
            Row(Modifier.horizontalScroll(rememberScrollState())) {
                (0..10).forEach { value ->
                    FilterChip(
                        selected = draft.intensity == value,
                        onClick = { onIntensity(value) },
                        label = { Text("$value") },
                    )
                }
            }
            Text(scene.intensityStateFr, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            // 4. CE QUE L'APP ÉVITE — interrupteurs avec effet en une phrase.
            SectionHeader(title = "Ce que l'app évite")
            scene.restrictionsFr.forEach { r ->
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).semantics(mergeDescendants = true) {},
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(Modifier.weight(1f, fill = false)) {
                        Text(r.labelFr, style = MaterialTheme.typography.bodyMedium)
                        Text(r.effectFr, style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = r.checked, onCheckedChange = { onRestriction(r.id, it) })
                }
            }
            scene.blockingFr.forEach {
                Text(it, style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error)
            }
            Button(
                onClick = onSave,
                enabled = scene.canSave,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) { Text(scene.saveLabelFr) }
        }
    }
}
