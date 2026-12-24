package com.studynookbible.feature.settings

import androidx.lifecycle.viewModelScope
import com.studynookbible.core.domain.AppLanguage
import com.studynookbible.core.domain.BibleRepository
import com.studynookbible.core.domain.Canon
import com.studynookbible.core.domain.Edition
import com.studynookbible.core.domain.ExplanationEngine
import com.studynookbible.core.domain.PersonalRepository
import com.studynookbible.core.domain.PhaseRepository
import com.studynookbible.core.domain.ReadingPosition
import com.studynookbible.core.domain.ReadingPreferences
import com.studynookbible.core.domain.ReminderController
import com.studynookbible.core.domain.ReminderSettings
import com.studynookbible.core.ui.MviViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@HiltViewModel
internal class SettingsViewModel @Inject constructor(
    private val personal: PersonalRepository,
    private val phase: PhaseRepository,
    private val bible: BibleRepository,
    private val reminders: ReminderController,
    private val engine: ExplanationEngine,
    private val appLanguage: AppLanguage,
) : MviViewModel<SettingsState, SettingsIntent, SettingsEffect>(SettingsState()) {

    private var restoreFrom: (suspend () -> String)? = null

    init {
        viewModelScope.launch {
            personal.preferences().collect { saved -> setState { copy(isLoading = false, preferences = saved) } }
        }
        viewModelScope.launch {
            val available = Edition.entries.filter { it.canon == Canon.Protestant || bible.books(it.id).isNotEmpty() }
            setState { copy(editions = available, model = modelInfo(), language = appLanguage.current()) }
            personal.readingPosition().collect { position ->
                setState { copy(edition = Edition.of(position?.translationId)?.takeIf { it in available } ?: Edition.Tamil) }
            }
        }
        viewModelScope.launch { phase.reminder().collect { setState { copy(reminder = it) } } }
    }

    override fun onIntent(intent: SettingsIntent) {
        when (intent) {
            is SettingsIntent.SetLanguage -> if (intent.tag != state.value.language) {
                appLanguage.set(intent.tag)
                setState { copy(language = intent.tag) }
                sendEffect(SettingsEffect.LanguageChanged)
            }
            is SettingsIntent.SelectTheme -> savePreferences { copy(theme = intent.theme) }
            is SettingsIntent.ChangeFontSize -> savePreferences { copy(fontSize = intent.size.coerceIn(ReadingPreferences.FontSizeRange)) }
            is SettingsIntent.ChangeLineSpacing -> savePreferences { copy(lineSpacing = intent.spacing.coerceIn(ReadingPreferences.LineSpacingRange)) }
            is SettingsIntent.SelectEdition -> viewModelScope.launch {
                // The reader opens where it was left, now in this edition (or that book's nearest chapter).
                val at = personal.readingPosition().first() ?: ReadingPosition(intent.edition.id, "JHN", 1, 1, 0)
                personal.saveReadingPosition(at.copy(translationId = intent.edition.id))
            }
            is SettingsIntent.SetReminder -> {
                val current = state.value.reminder
                updateReminder(current.copy(enabled = true, hour = intent.hour, minute = intent.minute, daysMask = current.daysMask.takeIf { it != 0 } ?: ALL_DAYS))
                sendEffect(SettingsEffect.Message(R.string.settings_reminder_set))
            }
            is SettingsIntent.ToggleReminderDay -> {
                val current = state.value.reminder
                val mask = current.daysMask xor (1 shl intent.day)
                if (mask != 0) updateReminder(current.copy(daysMask = mask))
            }
            SettingsIntent.TurnOffReminder -> updateReminder(state.value.reminder.copy(enabled = false))
            is SettingsIntent.Backup -> busy(R.string.settings_backup_failed) {
                intent.write(phase.exportUserData())
                sendEffect(SettingsEffect.Message(R.string.settings_backup_done))
            }
            is SettingsIntent.Restore -> {
                restoreFrom = intent.read
                setState { copy(restorePending = true) }
            }
            SettingsIntent.CancelRestore -> {
                restoreFrom = null
                setState { copy(restorePending = false) }
            }
            is SettingsIntent.ConfirmRestore -> {
                val read = restoreFrom ?: return
                restoreFrom = null
                setState { copy(restorePending = false) }
                busy(R.string.settings_restore_failed) {
                    val summary = phase.validateAndRestore(read(), intent.replace)
                    sendEffect(SettingsEffect.Message(R.string.settings_restore_done, listOf(summary.notes, summary.bookmarks, summary.plans)))
                }
            }
            SettingsIntent.RemoveModel -> busy(R.string.settings_model_remove_failed) {
                engine.removeModel()
                setState { copy(model = modelInfo()) }
            }
        }
    }

    private fun modelInfo() = ModelInfo(engine.isModelInstalled(), engine.modelStatus())

    private fun updateReminder(settings: ReminderSettings) {
        setState { copy(reminder = settings) }
        viewModelScope.launch {
            phase.setReminder(settings)
            reminders.schedule(settings)
        }
    }

    /** Runs [work] with the screen marked busy; a failure shows [failed]. */
    private fun busy(failed: Int, work: suspend () -> Unit) {
        setState { copy(isBusy = true) }
        viewModelScope.launch {
            try {
                work()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                sendEffect(SettingsEffect.Message(failed, listOf(e.message.orEmpty())))
            } finally {
                setState { copy(isBusy = false) }
            }
        }
    }

    private fun savePreferences(change: ReadingPreferences.() -> ReadingPreferences) {
        val current = state.value.preferences
        val updated = current.change()
        if (updated == current) return
        setState { copy(preferences = updated) }
        viewModelScope.launch { personal.savePreferences(updated) }
    }

    private companion object {
        const val ALL_DAYS = 0b1111111
    }
}
