package com.studynookbible.feature.settings

import com.studynookbible.core.designsystem.popIn
import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import com.studynookbible.core.designsystem.Spacing
import com.studynookbible.core.designsystem.TimeDialog
import com.studynookbible.core.designsystem.formatTime
import com.studynookbible.core.domain.AppLanguage
import com.studynookbible.core.domain.Edition
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Each language is named in its own script, so it can be found whatever the app is showing. */
private val LanguageNames = mapOf("en" to "English", "ta" to "தமிழ்", "ml" to "മലയാളം")

@Composable
internal fun LanguageSection(state: SettingsState, onIntent: (SettingsIntent) -> Unit) {
    Column(Modifier.padding(vertical = Spacing.s)) {
        (listOf(null) + AppLanguage.Tags).forEach { tag ->
            Row(
                Modifier.fillMaxWidth()
                    .selectable(state.language == tag, role = Role.RadioButton) { onIntent(SettingsIntent.SetLanguage(tag)) }
                    .padding(horizontal = Spacing.s),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = state.language == tag, onClick = null, modifier = Modifier.padding(Spacing.m))
                Text(tag?.let(LanguageNames::getValue) ?: stringResource(R.string.settings_language_phone), style = MaterialTheme.typography.titleSmall)
            }
        }
        Text(
            stringResource(R.string.settings_language_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = Spacing.l, vertical = Spacing.s),
        )
    }
}

@Composable
internal fun BiblesSection(state: SettingsState, onIntent: (SettingsIntent) -> Unit) {
    Column(Modifier.padding(vertical = Spacing.s)) {
        Text(
            stringResource(R.string.settings_read_in),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = Spacing.l, vertical = Spacing.xs),
        )
        state.editions.forEach { edition ->
            Row(
                Modifier.fillMaxWidth()
                    .selectable(state.edition == edition, role = Role.RadioButton) { onIntent(SettingsIntent.SelectEdition(edition)) }
                    .padding(horizontal = Spacing.s),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = state.edition == edition, onClick = null, modifier = Modifier.padding(Spacing.m))
                Column {
                    Text(edition.label, style = MaterialTheme.typography.titleSmall)
                    Text(edition.title, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Text(
            stringResource(R.string.settings_read_in_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = Spacing.l, vertical = Spacing.s),
        )
    }
}

@Composable
internal fun ReminderSection(state: SettingsState, onIntent: (SettingsIntent) -> Unit) {
    val reminder = state.reminder
    var picking by rememberSaveable { mutableStateOf(false) }
    // Android 13+ asks for permission to notify; the reminder is set either way (Android shows nothing until it is allowed).
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { picking = true }
    val turnOn = { if (Build.VERSION.SDK_INT >= 33) permission.launch(Manifest.permission.POST_NOTIFICATIONS) else picking = true }
    Column(Modifier.padding(Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).clickable(enabled = reminder.enabled) { picking = true }) {
                Text(stringResource(R.string.settings_reminder), style = MaterialTheme.typography.titleSmall)
                Text(
                    if (reminder.enabled) stringResource(R.string.settings_reminder_at, formatTime(reminder.hour, reminder.minute))
                    else stringResource(R.string.settings_reminder_off),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(checked = reminder.enabled, onCheckedChange = { on -> if (on) turnOn() else onIntent(SettingsIntent.TurnOffReminder) })
        }
        if (reminder.enabled) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            // Sunday is day 0, as in ReminderSettings.daysMask; the row starts on the locale's first day.
            weekDays().forEach { (day, letter) ->
                FilterChip(selected = reminder.isOn(day), onClick = { onIntent(SettingsIntent.ToggleReminderDay(day)) }, label = { Text(letter) })
            }
        }
    }
    if (picking) TimeDialog(stringResource(R.string.settings_reminder), reminder.hour, reminder.minute, onDismiss = { picking = false }) { hour, minute ->
        picking = false
        onIntent(SettingsIntent.SetReminder(hour, minute))
    }
}

@Composable
internal fun BackupSection(state: SettingsState, onIntent: (SettingsIntent) -> Unit) {
    val resolver = LocalContext.current.contentResolver
    val create = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        onIntent(SettingsIntent.Backup { text ->
            withContext(Dispatchers.IO) {
                checkNotNull(resolver.openOutputStream(uri, "wt")).bufferedWriter().use { it.write(text) }
            }
        })
    }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        onIntent(SettingsIntent.Restore {
            withContext(Dispatchers.IO) { checkNotNull(resolver.openInputStream(uri)).bufferedReader().use { it.readText() } }
        })
    }
    Column(Modifier.padding(Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
        Text(stringResource(R.string.settings_backup_summary), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
            OutlinedButton(onClick = { create.launch("study-nook-bible-${LocalDate.now()}.json") }, enabled = !state.isBusy) {
                Text(stringResource(R.string.settings_backup))
            }
            OutlinedButton(onClick = { open.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }, enabled = !state.isBusy) {
                Text(stringResource(R.string.settings_restore))
            }
        }
    }
    if (state.restorePending) AlertDialog(
        modifier = Modifier.popIn(),
        onDismissRequest = { onIntent(SettingsIntent.CancelRestore) },
        title = { Text(stringResource(R.string.settings_restore_title)) },
        text = { Text(stringResource(R.string.settings_restore_body)) },
        confirmButton = {
            Column(horizontalAlignment = Alignment.End) {
                TextButton(onClick = { onIntent(SettingsIntent.ConfirmRestore(replace = false)) }) { Text(stringResource(R.string.settings_restore_merge)) }
                TextButton(onClick = { onIntent(SettingsIntent.ConfirmRestore(replace = true)) }) {
                    Text(stringResource(R.string.settings_restore_replace), color = MaterialTheme.colorScheme.error)
                }
                TextButton(onClick = { onIntent(SettingsIntent.CancelRestore) }) { Text(stringResource(R.string.settings_cancel)) }
            }
        },
    )
}

@Composable
internal fun ModelSection(state: SettingsState, onIntent: (SettingsIntent) -> Unit, onOpenAssistant: () -> Unit) {
    Column(Modifier.padding(Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
        Text(
            stringResource(if (state.model.installed) R.string.settings_model_installed else R.string.settings_model_missing),
            style = MaterialTheme.typography.titleSmall,
        )
        if (state.model.status.isNotBlank()) Text(state.model.status, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
            OutlinedButton(onClick = onOpenAssistant) {
                Text(stringResource(if (state.model.installed) R.string.settings_model_open else R.string.settings_model_set_up))
            }
            if (state.model.installed) TextButton(onClick = { onIntent(SettingsIntent.RemoveModel) }, enabled = !state.isBusy) {
                Text(stringResource(R.string.settings_model_remove), color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

/** The seven days from the locale's first day, as (Sunday-based index, one-letter name). */
private fun weekDays(): List<Pair<Int, String>> {
    val first = java.time.temporal.WeekFields.of(Locale.getDefault()).firstDayOfWeek
    return (0 until 7).map { first.plus(it.toLong()) }.map { day: DayOfWeek ->
        day.value % 7 to day.getDisplayName(TextStyle.NARROW, Locale.getDefault())
    }
}

