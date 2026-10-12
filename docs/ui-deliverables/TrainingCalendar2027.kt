package com.programmesport.adaptive

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.programmesport.CalendarScenes.CalendarDayFr
import com.programmesport.CalendarScenes.CalendarWeekFr
import com.programmesport.CalendarScenes.DayEntryFr
import com.programmesport.CalendarScenes.MonthDayFr

/**
 * R19 — Calendrier 2027, décision D5 de Claude (kit v1.2).
 * Scène pure : `CalendarScenes` (lab Mistral). La semaine est la vue principale ;
 * le mois est synthétique en points ; le jour est un détail. AUCUNE séance marquée
 * « manquée » ; les heures uniquement si déclarées ; un replacement est une
 * proposition ; inconnu = rien (jamais « repos ») ; la charge de semaine est la
 * phrase du moteur, pas une jauge.
 */
@Composable
internal fun TrainingCalendar2027(
    week: CalendarWeekFr,
    month: List<MonthDayFr>?,
    onPreviousWeek: () -> Unit,
    onNextWeek: () -> Unit,
    onCurrentWeek: () -> Unit,
    onOpenDay: (CalendarDayFr) -> Unit,
    onMoveEntry: (entryId: String) -> Unit,
) {
    Page(title = "Calendrier", subtitle = null) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = Spacing.pageMargin),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onPreviousWeek, modifier = Modifier.heightIn(min = 48.dp)) { Text("‹") }
            Text(week.headerFr, style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() })
            TextButton(onClick = onNextWeek, modifier = Modifier.heightIn(min = 48.dp)) { Text("›") }
        }
        TextButton(onClick = onCurrentWeek, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cette semaine") }
        // Charge de semaine : phrase du moteur sous l'en-tête (D5.7), pas de jauge.
        Text(
            week.loadVerdictFr,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = Spacing.pageMargin),
        )
        SectionHeader(title = "Semaine")
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.rowGap)) {
            week.days.forEach { day ->
                DayRow(day, onOpenDay, onMoveEntry)
            }
        }
        if (month != null) {
            SectionHeader(title = "Mois")
            Row(
                Modifier.fillMaxWidth().padding(horizontal = Spacing.pageMargin),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                month.forEach { d ->
                    // Mois synthétique : points, aucune marque de manquée (D5.4).
                    Column(
                        Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text("${d.dayOfMonth}", style = MaterialTheme.typography.bodySmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            repeat(minOf(d.points, 3)) {
                                androidx.compose.foundation.layout.Box(
                                    Modifier
                                        .size(6.dp)
                                        .background(
                                            MaterialTheme.colorScheme.primary,
                                            CircleShape,
                                        ),
                                )
                            }
                            if (d.unavailable) {
                                androidx.compose.foundation.layout.Box(
                                    Modifier
                                        .size(6.dp)
                                        .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DayRow(
    day: CalendarDayFr,
    onOpenDay: (CalendarDayFr) -> Unit,
    onMoveEntry: (String) -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.pageMargin)
            .clickable { onOpenDay(day) },
    ) {
        Text(day.dateFr, style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.semantics { heading() })
        day.unavailableDeclaredFr?.let {
            Text(it, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        day.entries.forEach { entry ->
            EntryLine(entry, onMoveEntry)
        }
        if (day.entries.isEmpty() && day.unavailableDeclaredFr == null) {
            // Inconnu = rien : jamais « repos », jamais vide dramatisé (D5.4).
        }
    }
}

@Composable
private fun EntryLine(entry: DayEntryFr, onMoveEntry: (String) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f, fill = false)) {
            // Fait = plein ; prévu = contour ; proposé = contour + mot — jamais une couleur seule.
            Text(
                when (entry.state) {
                    DayEntryFr.EntryState.DONE -> "● ${entry.titleFr}"
                    DayEntryFr.EntryState.PLANNED -> "○ ${entry.titleFr}"
                    DayEntryFr.EntryState.PROPOSED -> "○ ${entry.titleFr} · proposée"
                },
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                listOfNotNull(
                    entry.timeFr ?: "dans la journée",
                    entry.minutesFr,
                    entry.stateFr,
                ).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (entry.state == DayEntryFr.EntryState.PLANNED) {
            TextButton(onClick = { onMoveEntry(entry.id) }, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Déplacer")
            }
        }
    }
}
