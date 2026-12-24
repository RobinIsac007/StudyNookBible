package com.studynookbible.feature.onboarding

import androidx.lifecycle.viewModelScope
import com.studynookbible.core.domain.BibleRepository
import com.studynookbible.core.domain.Edition
import com.studynookbible.core.domain.PersonalRepository
import com.studynookbible.core.domain.PhaseRepository
import com.studynookbible.core.domain.ReadingPosition
import com.studynookbible.core.domain.ReadingPreferences
import com.studynookbible.core.domain.ReminderController
import com.studynookbible.core.domain.ReminderSettings
import com.studynookbible.core.ui.MviViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** First run: the Bible to read, how it looks, and a daily reminder. Look changes apply at once; the rest is saved at the end. */
@HiltViewModel
internal class OnboardingViewModel @Inject constructor(
    private val personal: PersonalRepository,
    private val phase: PhaseRepository,
    private val bible: BibleRepository,
    private val reminders: ReminderController,
) : MviViewModel<OnboardingState, OnboardingIntent, OnboardingEffect>(OnboardingState()) {

    init {
        viewModelScope.launch {
            val editions = Edition.entries.filter { bible.books(it.id).isNotEmpty() }
            val preferences = personal.preferences().first()
            setState { copy(editions = editions, theme = preferences.theme, fontSize = preferences.fontSize, lineSpacing = preferences.lineSpacing) }
            loadSample(state.value.edition)
        }
    }

    override fun onIntent(intent: OnboardingIntent) {
        when (intent) {
            is OnboardingIntent.SelectEdition -> {
                setState { copy(edition = intent.edition) }
                viewModelScope.launch { loadSample(intent.edition) }
            }
            is OnboardingIntent.SelectTheme -> savePreferences { copy(theme = intent.theme) }
            is OnboardingIntent.ChangeFontSize -> savePreferences { copy(fontSize = intent.size.coerceIn(ReadingPreferences.FontSizeRange)) }
            is OnboardingIntent.SetRemind -> setState { copy(remind = intent.on) }
            is OnboardingIntent.SetTime -> setState { copy(hour = intent.hour, minute = intent.minute, remind = true) }
            OnboardingIntent.Next -> setState { copy(step = Step.entries.getOrElse(step.ordinal + 1) { step }) }
            OnboardingIntent.Back -> setState { copy(step = Step.entries.getOrElse(step.ordinal - 1) { step }) }
            is OnboardingIntent.Finish -> viewModelScope.launch { finish(intent.openPlans, intent.remind) }
        }
    }

    private suspend fun finish(openPlans: Boolean, remind: Boolean) {
        val s = state.value
        if (s.remind && remind) {
            val reminder = ReminderSettings(enabled = true, hour = s.hour, minute = s.minute)
            phase.setReminder(reminder)
            reminders.schedule(reminder)
        }
        personal.saveReadingPosition(ReadingPosition(s.edition.id, SAMPLE_BOOK, 1, 1, 0))
        personal.finishOnboarding()
        sendEffect(OnboardingEffect.Done(openPlans))
    }

    private suspend fun loadSample(edition: Edition) {
        val text = bible.verse(edition.id, SAMPLE_BOOK, 3, 16)?.text.orEmpty()
        val book = bible.books(edition.id).firstOrNull { it.id == SAMPLE_BOOK }
        if (state.value.edition == edition) setState { copy(sample = text, sampleReference = "${edition.bookName(book)} 3:16") }
    }

    private companion object {
        /** The sample verse is John 3:16, and reading starts at John 1. */
        const val SAMPLE_BOOK = "JHN"
    }

    private fun savePreferences(change: ReadingPreferences.() -> ReadingPreferences) {
        viewModelScope.launch {
            val next = personal.preferences().first().change()
            setState { copy(theme = next.theme, fontSize = next.fontSize) }
            personal.savePreferences(next)
        }
    }
}
