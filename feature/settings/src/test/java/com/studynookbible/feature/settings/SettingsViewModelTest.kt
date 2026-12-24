package com.studynookbible.feature.settings

import com.studynookbible.core.domain.AppLanguage
import com.studynookbible.core.domain.AppTheme
import com.studynookbible.core.domain.BibleRepository
import com.studynookbible.core.domain.Book
import com.studynookbible.core.domain.Canon
import com.studynookbible.core.domain.Edition
import com.studynookbible.core.domain.ExplanationEngine
import com.studynookbible.core.domain.JourneyEntry
import com.studynookbible.core.domain.PersonalRepository
import com.studynookbible.core.domain.PhaseRepository
import com.studynookbible.core.domain.ProfileData
import com.studynookbible.core.domain.ReadingHistoryEntry
import com.studynookbible.core.domain.ReadingPosition
import com.studynookbible.core.domain.ReadingPreferences
import com.studynookbible.core.domain.ReminderController
import com.studynookbible.core.domain.ReminderSettings
import com.studynookbible.core.domain.RestoreSummary
import com.studynookbible.core.domain.SavedPassage
import com.studynookbible.core.domain.UserNote
import java.io.InputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {
    private val personal = FakePersonal()
    private val phase = FakePhase()
    private val scheduled = mutableListOf<ReminderSettings>()

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    private val language = object : AppLanguage {
        var tag: String? = null
        override fun current() = tag
        override fun set(tag: String?) { this.tag = tag }
    }
    private fun settings() = SettingsViewModel(personal, phase, FakeBible, ReminderController { scheduled += it }, FakeEngine, language)

    @Test
    fun `a new app language is kept and redraws the screen, the same one does nothing`() = runTest {
        language.tag = "ta"
        val vm = settings()
        assertEquals("ta", vm.state.value.language)
        vm.onIntent(SettingsIntent.SetLanguage("ta"))
        vm.onIntent(SettingsIntent.SetLanguage(null))
        assertEquals(SettingsEffect.LanguageChanged, vm.effects.first())
        assertEquals(null, language.tag)
        assertEquals(null, vm.state.value.language)
    }

    @Test
    fun `loads saved preferences, editions on this device and the reading edition`() {
        personal.prefs.value = ReadingPreferences(AppTheme.Sepia, fontSize = 24, lineSpacing = 4)
        val state = settings().state.value
        assertFalse(state.isLoading)
        assertEquals(ReadingPreferences(AppTheme.Sepia, 24, 4), state.preferences)
        assertEquals(listOf(Edition.Tamil, Edition.Malayalam, Edition.English), state.editions)
        assertEquals(Edition.Malayalam, state.edition)
    }

    @Test
    fun `selecting a theme saves it`() {
        val viewModel = settings()
        viewModel.onIntent(SettingsIntent.SelectTheme(AppTheme.Dark))
        assertEquals(AppTheme.Dark, personal.prefs.value.theme)
        assertEquals(AppTheme.Dark, viewModel.state.value.preferences.theme)
    }

    @Test
    fun `text size and spacing are kept inside their ranges`() {
        val viewModel = settings()
        viewModel.onIntent(SettingsIntent.ChangeFontSize(99))
        viewModel.onIntent(SettingsIntent.ChangeLineSpacing(-5))
        assertEquals(ReadingPreferences.FontSizeRange.last, personal.prefs.value.fontSize)
        assertEquals(ReadingPreferences.LineSpacingRange.first, personal.prefs.value.lineSpacing)
    }

    @Test
    fun `choosing an edition keeps the reading place`() {
        val viewModel = settings()
        viewModel.onIntent(SettingsIntent.SelectEdition(Edition.English))
        assertEquals(ReadingPosition("engwebp", "ROM", 8, 28, 0), personal.position.value)
        assertEquals(Edition.English, viewModel.state.value.edition)
    }

    @Test
    fun `the reminder is saved and scheduled, and keeps at least one day`() {
        val viewModel = settings()
        viewModel.onIntent(SettingsIntent.SetReminder(6, 30))
        assertEquals(ReminderSettings(enabled = true, hour = 6, minute = 30), phase.reminder.value)
        viewModel.onIntent(SettingsIntent.ToggleReminderDay(0))
        assertFalse(phase.reminder.value.isOn(0))
        (1..6).forEach { viewModel.onIntent(SettingsIntent.ToggleReminderDay(it)) }
        assertTrue(phase.reminder.value.isOn(6))
        viewModel.onIntent(SettingsIntent.TurnOffReminder)
        assertFalse(scheduled.last().enabled)
    }

    @Test
    fun `backup writes the export and restore waits for the choice`() = runTest {
        val viewModel = settings()
        var written = ""
        viewModel.onIntent(SettingsIntent.Backup { written = it })
        assertEquals("{backup}", written)
        assertEquals(SettingsEffect.Message(R.string.settings_backup_done), viewModel.effects.first())

        viewModel.onIntent(SettingsIntent.Restore { "{file}" })
        assertTrue(viewModel.state.value.restorePending)
        assertEquals(null, phase.restored)
        viewModel.onIntent(SettingsIntent.ConfirmRestore(replace = true))
        assertEquals("{file}" to true, phase.restored)
        assertEquals(SettingsEffect.Message(R.string.settings_restore_done, listOf(2, 5, 1)), viewModel.effects.first())
        assertFalse(viewModel.state.value.restorePending || viewModel.state.value.isBusy)
    }

    @Test
    fun `a failed restore says why`() = runTest {
        val viewModel = settings()
        viewModel.onIntent(SettingsIntent.Restore { error("Unsupported backup format") })
        viewModel.onIntent(SettingsIntent.ConfirmRestore(replace = false))
        assertEquals(SettingsEffect.Message(R.string.settings_restore_failed, listOf("Unsupported backup format")), viewModel.effects.first())
    }
}

private object FakeBible : BibleRepository {
    override suspend fun books(translationId: String?) =
        if (Edition.of(translationId)?.canon == Canon.Catholic) emptyList() else listOf(Book("ROM", 45, "ரோமர்", "Romans", "NT", "റോമർ"))
    override suspend fun chapter(translationId: String, bookId: String, chapter: Int) = TODO()
    override suspend fun searchText(query: String, translationId: String, testament: String?, limit: Int) = TODO()
    override suspend fun relevantPassages(query: String, translationId: String, limit: Int) = TODO()
    override suspend fun verse(translationId: String, bookId: String, chapter: Int, verse: Int) = TODO()
    override suspend fun reference(query: String) = TODO()
    override suspend fun compareVerse(reference: String) = TODO()
    override suspend fun chapterSizes(translationId: String) = TODO()
}

private object FakeEngine : ExplanationEngine {
    override fun isModelInstalled() = false
    override fun modelStatus() = "Not installed"
    override suspend fun importAndVerify(source: InputStream) = TODO()
    override suspend fun downloadRecommendedModel(onProgress: (Long, Long) -> Unit) = TODO()
    override suspend fun removeModel() = TODO()
    override fun generate(prompt: String) = TODO()
    override fun release() = Unit
}

private class FakePersonal : PersonalRepository {
    val prefs = MutableStateFlow(ReadingPreferences())
    val position = MutableStateFlow<ReadingPosition?>(ReadingPosition("mal1910", "ROM", 8, 28, 0))
    override fun preferences(): Flow<ReadingPreferences> = prefs
    override suspend fun savePreferences(preferences: ReadingPreferences) { prefs.value = preferences }
    override fun readingPosition(): Flow<ReadingPosition?> = position
    override suspend fun saveReadingPosition(position: ReadingPosition) { this.position.value = position }
    override fun recentSearches(): Flow<List<String>> = TODO()
    override suspend fun deleteSaved(id: String) = TODO()
    override suspend fun restoreSaved(item: SavedPassage) = TODO()
    override suspend fun addRecentSearch(query: String) = TODO()
    override suspend fun clearRecentSearches() = TODO()
    override fun isOnboarded() = TODO()
    override suspend fun finishOnboarding() = TODO()
    override fun savedPassages(): Flow<List<SavedPassage>> = emptyFlow()
    override fun toggleBookmark(translationId: String, bookId: String, chapter: Int, verse: Int) = Unit
    override fun setHighlight(translationId: String, bookId: String, chapter: Int, verse: Int, color: Int?) = Unit
}

private class FakePhase : PhaseRepository {
    val reminder = MutableStateFlow(ReminderSettings())
    var restored: Pair<String, Boolean>? = null
    override fun reminder(): Flow<ReminderSettings> = reminder
    override suspend fun setReminder(settings: ReminderSettings) { reminder.value = settings }
    override suspend fun exportUserData() = "{backup}"
    override suspend fun validateAndRestore(json: String, replace: Boolean): RestoreSummary {
        restored = json to replace
        return RestoreSummary(notes = 2, plans = 1, bookmarks = 5, journeys = 0, challenges = 0)
    }
    override fun notes(): Flow<List<UserNote>> = TODO()
    override suspend fun saveNote(note: UserNote) = TODO()
    override suspend fun deleteNote(id: String) = TODO()
    override suspend fun recordHistory(entry: ReadingHistoryEntry) = TODO()
    override fun history(): Flow<List<ReadingHistoryEntry>> = TODO()
    override suspend fun profile(): ProfileData = TODO()
    override suspend fun saveProfile(profile: ProfileData) = TODO()
    override fun journeys(): Flow<List<JourneyEntry>> = TODO()
    override suspend fun saveJourney(entry: JourneyEntry) = TODO()
    override suspend fun deleteJourney(id: String) = TODO()
    override suspend fun completedChallenges(): Set<String> = TODO()
    override suspend fun completeChallenge(id: String) = TODO()
}
