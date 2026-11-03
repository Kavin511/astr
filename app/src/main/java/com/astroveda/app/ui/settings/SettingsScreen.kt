package com.astroveda.app.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import android.Manifest
import android.app.Activity
import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.astroveda.app.data.AstroSettings
import com.astroveda.app.data.ConsentStore
import com.astroveda.app.data.ReminderSettings
import com.astroveda.app.notif.DailyReminder
import com.astroveda.app.notif.NotificationPermission
import com.astroveda.app.notif.rememberNotificationPermissionRequester
import com.astroveda.app.theme.MyApplicationTheme
import com.astroveda.app.ui.l10n.AppFormat
import com.astroveda.core.Ayanamsa
import java.time.LocalTime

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
    val t = SettingsText.current()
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
                    Text(t.shareUsageTitle, style = MaterialTheme.typography.titleSmall)
                    Text(
                        t.shareUsageBody,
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
    val t = SettingsText.current()
    val enabled = ReminderSettings.enabled
    val hour = ReminderSettings.hour
    val minute = ReminderSettings.minute
    var allowed by remember { mutableStateOf(notificationsAllowed(context)) }
    LifecycleResumeEffect(Unit) {
        allowed = notificationsAllowed(context)
        onPauseOrDispose { }
    }
    val requestPermission = rememberNotificationPermissionRequester { granted ->
        allowed = notificationsAllowed(context)
        if (granted) {
            ReminderSettings.enabled = true
            DailyReminder.apply(context)
        }
    }
    val setReminder: (Boolean) -> Unit = { on ->
        val action = ReminderToggle.onToggle(
            turnOn = on,
            notificationsAllowed = allowed,
            needsRuntimePermission = NotificationPermission.needsRuntimePermission(context),
            permissionAsked = ReminderSettings.permissionAsked,
            showRationale = showsNotificationRationale(context),
        )
        when (action) {
            ReminderToggle.Action.ENABLE, ReminderToggle.Action.DISABLE -> {
                ReminderSettings.enabled = on
                DailyReminder.apply(context)
            }
            ReminderToggle.Action.REQUEST_PERMISSION -> requestPermission()
            ReminderToggle.Action.OPEN_SETTINGS -> {
                ReminderSettings.enabled = true
                DailyReminder.apply(context)
                openNotificationSettings(context)
            }
        }
    }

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
                    Text(t.reminderTitle, style = MaterialTheme.typography.titleSmall)
                    Text(
                        t.reminderBody,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = enabled && allowed,
                    onCheckedChange = setReminder,
                )
            }

            if (enabled && !allowed) {
                Text(
                    t.notificationsBlocked,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
                TextButton(onClick = { setReminder(true) }) { Text(t.turnOnNotifications) }
            }

            if (enabled && allowed) {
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
                        t.reminderTime,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = AppFormat.time(
                            LocalTime.of(hour, minute),
                            DateFormat.is24HourFormat(context),
                            AstroSettings.language,
                        ),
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
    val t = SettingsText.current()
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(t.languageTitle, style = MaterialTheme.typography.titleSmall)
            Text(
                t.languageBody,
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
    val t = SettingsText.current()
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(t.ayanamsaTitle, style = MaterialTheme.typography.titleSmall)

            Text(
                t.ayanamsaBody,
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
                        label = t.ayanamsaNames.getValue(option),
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
    label: String,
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
            text = label,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

// -- Chart-style selector -----------------------------------------------------

@Composable
private fun ChartStyleCard() {
    val t = SettingsText.current()
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(t.chartStyleTitle, style = MaterialTheme.typography.titleSmall)

            Text(
                t.chartStyleBody,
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
                        label = t.chartStyleNames.getValue(option),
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
    label: String,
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
            text = label,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

private fun notificationsAllowed(context: Context): Boolean =
    NotificationManagerCompat.from(context).areNotificationsEnabled()

private fun showsNotificationRationale(context: Context): Boolean =
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        (context as? Activity)?.let {
            ActivityCompat.shouldShowRequestPermissionRationale(it, Manifest.permission.POST_NOTIFICATIONS)
        } == true

private fun openNotificationSettings(context: Context) {
    val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
    } else {
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
    }
    runCatching { context.startActivity(intent) }
}

// -- Preview ------------------------------------------------------------------

@Preview(showBackground = true)
@Composable
private fun SettingsScreenPreview() {
    MyApplicationTheme {
        SettingsScreen()
    }
}
