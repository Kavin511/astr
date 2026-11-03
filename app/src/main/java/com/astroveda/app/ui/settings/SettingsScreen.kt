package com.astroveda.app.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import android.app.TimePickerDialog
import android.text.format.DateFormat
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.astroveda.app.data.AstroSettings
import com.astroveda.app.data.ConsentStore
import com.astroveda.app.data.ReminderSettings
import com.astroveda.app.notif.DailyReminder
import com.astroveda.app.theme.MyApplicationTheme
import com.astroveda.core.Ayanamsa
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/**
 * Settings screen for chart-calculation preferences.
 *
 * Reads and writes [AstroSettings] observable vars directly — because those
 * vars are backed by [androidx.compose.runtime.mutableStateOf], any composable
 * that reads them will automatically recompose when a sibling row changes them.
 * No ViewModel indirection is needed for in-memory preferences.
 *
 * Navigation: reach this screen from the Profile tab via a "Settings" row/button
 * (see navigation recommendation in the file-level KDoc below).
 */
@Composable
fun SettingsScreen(
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        onBack?.let { com.astroveda.app.ui.BackButton(onBack = it) }
        Text(com.astroveda.app.ui.strings().settings, style = MaterialTheme.typography.headlineMedium)

        LanguageCard()

        DailyReminderCard()

        PrivacyCard()

        AyanamsaCard()

        ChartStyleCard()
    }
}

// -- Privacy / analytics opt-out ---------------------------------------------

@Composable
private fun PrivacyCard() {
    val enabled = ConsentStore.analyticsEnabled
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Share usage & crash reports", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Helps us improve Pushya. Never includes your birth details.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = enabled,
                    onCheckedChange = { ConsentStore.setAnalyticsEnabled(it) },
                )
            }
        }
    }
}

// -- Daily reminder -----------------------------------------------------------

@Composable
private fun DailyReminderCard() {
    val context = LocalContext.current
    val enabled = ReminderSettings.enabled
    val hour = ReminderSettings.hour
    val minute = ReminderSettings.minute

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Daily reminder", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "A gentle nudge to read today's horoscope.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = enabled,
                    onCheckedChange = {
                        ReminderSettings.enabled = it
                        DailyReminder.apply(context)
                    },
                )
            }

            if (enabled) {
                HorizontalDivider(
                    modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
                    color = MaterialTheme.colorScheme.outlineVariant,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            TimePickerDialog(
                                context,
                                { _, h, m ->
                                    ReminderSettings.setTime(h, m)
                                    DailyReminder.apply(context)
                                },
                                hour, minute, DateFormat.is24HourFormat(context),
                            ).show()
                        }
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "Reminder time",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = LocalTime.of(hour, minute).format(DateTimeFormatter.ofPattern("h:mm a")),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}

// -- Language selector --------------------------------------------------------

@Composable
private fun LanguageCard() {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text("Language", style = MaterialTheme.typography.titleSmall)
            Text(
                "Your readings, chat and horoscope are written in this language.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            HorizontalDivider(
                modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
                color = MaterialTheme.colorScheme.outlineVariant,
            )
            Column(modifier = Modifier.selectableGroup()) {
                AstroSettings.Language.entries.forEach { option ->
                    LanguageRow(
                        option = option,
                        selected = AstroSettings.language == option,
                        onSelect = { AstroSettings.language = option },
                    )
                }
            }
        }
    }
}

@Composable
private fun LanguageRow(
    option: AstroSettings.Language,
    selected: Boolean,
    onSelect: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = selected, onClick = onSelect, role = Role.RadioButton)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        RadioButton(
            selected = selected,
            onClick = null,
            colors = RadioButtonDefaults.colors(selectedColor = MaterialTheme.colorScheme.primary),
        )
        // Native label uses the system font so every Indian script renders
        // (the brand fonts are Latin-only).
        Text(
            text = option.nativeLabel,
            style = MaterialTheme.typography.bodyMedium,
            fontFamily = androidx.compose.ui.text.font.FontFamily.Default,
        )
        if (option.nativeLabel != option.label) {
            Text(
                text = "· ${option.label}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

// -- Ayanamsa selector --------------------------------------------------------

@Composable
private fun AyanamsaCard() {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text("Ayanamsa", style = MaterialTheme.typography.titleSmall)

            Text(
                "Lahiri is the standard for Vedic astrology in India. " +
                    "Changing the ayanamsa recomputes your chart the next time you cast.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            HorizontalDivider(
                modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
                color = MaterialTheme.colorScheme.outlineVariant,
            )

            // selectableGroup marks this Column as a mutually-exclusive radio group
            // for accessibility (TalkBack announces "1 of 3 selected" etc.).
            Column(modifier = Modifier.selectableGroup()) {
                Ayanamsa.entries.forEach { option ->
                    AyanamsaRow(
                        option = option,
                        selected = AstroSettings.ayanamsa == option,
                        onSelect = { AstroSettings.ayanamsa = option },
                    )
                }
            }
        }
    }
}

@Composable
private fun AyanamsaRow(
    option: Ayanamsa,
    selected: Boolean,
    onSelect: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(
                selected = selected,
                onClick = onSelect,
                role = Role.RadioButton,
            )
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        RadioButton(
            selected = selected,
            onClick = null, // click handled by the Row's selectable modifier
            colors = RadioButtonDefaults.colors(
                selectedColor = MaterialTheme.colorScheme.primary,
            ),
        )
        Text(
            text = option.label,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

// -- Chart-style selector -----------------------------------------------------

@Composable
private fun ChartStyleCard() {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text("Chart style", style = MaterialTheme.typography.titleSmall)

            Text(
                "Pick the regional layout you're used to.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            HorizontalDivider(
                modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
                color = MaterialTheme.colorScheme.outlineVariant,
            )

            Column(modifier = Modifier.selectableGroup()) {
                AstroSettings.ChartStyle.entries.forEach { option ->
                    ChartStyleRow(
                        option = option,
                        selected = AstroSettings.chartStyle == option,
                        onSelect = { AstroSettings.chartStyle = option },
                    )
                }
            }
        }
    }
}

@Composable
private fun ChartStyleRow(
    option: AstroSettings.ChartStyle,
    selected: Boolean,
    onSelect: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(
                selected = selected,
                onClick = onSelect,
                role = Role.RadioButton,
            )
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        RadioButton(
            selected = selected,
            onClick = null,
            colors = RadioButtonDefaults.colors(
                selectedColor = MaterialTheme.colorScheme.primary,
            ),
        )
        Text(
            text = option.label,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

// -- Preview ------------------------------------------------------------------

@Preview(showBackground = true)
@Composable
private fun SettingsScreenPreview() {
    MyApplicationTheme {
        SettingsScreen()
    }
}
