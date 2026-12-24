package com.studynookbible.feature.settings

import androidx.annotation.StringRes
import com.studynookbible.core.domain.AppTheme
import com.studynookbible.core.domain.Edition
import com.studynookbible.core.domain.ReadingPreferences
import com.studynookbible.core.domain.ReminderSettings

internal data class ModelInfo(val installed: Boolean = false, val status: String = "")

internal data class SettingsState(
    val isLoading: Boolean = true,
    val preferences: ReadingPreferences = ReadingPreferences(),
    /** The editions on this device, and the one the reader opens in. */
    val editions: List<Edition> = emptyList(),
    val edition: Edition? = null,
    val reminder: ReminderSettings = ReminderSettings(),
    val model: ModelInfo = ModelInfo(),
    /** The app's language tag, or null when it follows the phone. */
    val language: String? = null,
    /** A backup or restore is running. */
    val isBusy: Boolean = false,
    /** A backup file was chosen; restoring waits for "add to" or "replace". */
    val restorePending: Boolean = false,
)

internal sealed interface SettingsIntent {
    data class SelectTheme(val theme: AppTheme) : SettingsIntent
    data class ChangeFontSize(val size: Int) : SettingsIntent
    data class ChangeLineSpacing(val spacing: Int) : SettingsIntent
    data class SelectEdition(val edition: Edition) : SettingsIntent
    data class SetReminder(val hour: Int, val minute: Int) : SettingsIntent
    data class ToggleReminderDay(val day: Int) : SettingsIntent
    data object TurnOffReminder : SettingsIntent
    /** [write] stores the backup text in the file the user chose. */
    data class Backup(val write: suspend (String) -> Unit) : SettingsIntent
    /** [read] returns the text of the backup file the user chose. */
    data class Restore(val read: suspend () -> String) : SettingsIntent
    data class ConfirmRestore(val replace: Boolean) : SettingsIntent
    data object CancelRestore : SettingsIntent
    data object RemoveModel : SettingsIntent
    data class SetLanguage(val tag: String?) : SettingsIntent
}

internal sealed interface SettingsEffect {
    data class Message(@StringRes val text: Int, val args: List<Any> = emptyList()) : SettingsEffect
    /** Shown words change only once the screen is drawn again. */
    data object LanguageChanged : SettingsEffect
}

/** Bit of a day in [ReminderSettings.daysMask]: Sunday is 0. */
internal fun ReminderSettings.isOn(day: Int) = daysMask and (1 shl day) != 0
