package com.studynookbible.feature.onboarding

import com.studynookbible.core.domain.AppTheme
import com.studynookbible.core.domain.BibleRepository
import com.studynookbible.core.domain.Book
import com.studynookbible.core.domain.Canon
import com.studynookbible.core.domain.Edition
import com.studynookbible.core.domain.JourneyEntry
import com.studynookbible.core.domain.PersonalRepository
import com.studynookbible.core.domain.PhaseRepository
import com.studynookbible.core.domain.ProfileData
import com.studynookbible.core.domain.ReadingHistoryEntry
import com.studynookbible.core.domain.ReadingPosition
import com.studynookbible.core.domain.ReadingPreferences
import com.studynookbible.core.domain.ReminderSettings
import com.studynookbible.core.domain.RestoreSummary
import com.studynookbible.core.domain.SavedPassage
import com.studynookbible.core.domain.UserNote
import com.studynookbible.core.domain.Verse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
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
class OnboardingViewModelTest {
    private val personal = FakePersonal()
    private val phase = FakePhase()
    private val scheduled = mutableListOf<ReminderSettings>()

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    private fun onboarding() = OnboardingViewModel(personal, phase, FakeBible, { scheduled += it })

    @Test
    fun `offers the offline editions and shows the sample verse in the chosen one`() {
        val vm = onboarding()
        assertEquals(listOf(Edition.Tamil, Edition.Malayalam, Edition.English), vm.state.value.editions)
        vm.onIntent(OnboardingIntent.SelectEdition(Edition.English))
        assertEquals("engwebp John", vm.state.value.sample)
        assertEquals("John 3:16", vm.state.value.sampleReference)
    }

    @Test
    fun `the look applies at once and steps move forward and back`() {
        val vm = onboarding()
        vm.onIntent(OnboardingIntent.SelectTheme(AppTheme.Sepia))
        vm.onIntent(OnboardingIntent.ChangeFontSize(99))
        assertEquals(AppTheme.Sepia, personal.prefs.value.theme)
        assertEquals(ReadingPreferences.FontSizeRange.last, personal.prefs.value.fontSize)
        vm.onIntent(OnboardingIntent.Next)
        vm.onIntent(OnboardingIntent.Next)
        vm.onIntent(OnboardingIntent.Next)
        assertEquals(Step.Habit, vm.state.value.step)
        vm.onIntent(OnboardingIntent.Back)
        assertEquals(Step.Comfort, vm.state.value.step)
    }

    @Test
    fun `finishing saves the edition and reminder, then says where to go`() = runTest {
        val vm = onboarding()
        vm.onIntent(OnboardingIntent.SelectEdition(Edition.Malayalam))
        vm.onIntent(OnboardingIntent.SetTime(6, 15))
        vm.onIntent(OnboardingIntent.Finish(openPlans = true, remind = true))
        assertEquals(ReadingPosition("mal1910", "JHN", 1, 1, 0), personal.position.value)
        assertEquals(ReminderSettings(enabled = true, hour = 6, minute = 15), scheduled.single())
        assertTrue(personal.onboarded.value)
        assertEquals(OnboardingEffect.Done(openPlans = true), vm.effects.first())
    }

    @Test
    fun `no reminder when notifications were refused`() = runTest {
        val vm = onboarding()
        vm.onIntent(OnboardingIntent.Finish(openPlans = false, remind = false))
        assertTrue(scheduled.isEmpty())
        assertFalse(phase.reminder.value.enabled)
        assertEquals(OnboardingEffect.Done(openPlans = false), vm.effects.first())
    }
}

private object FakeBible : BibleRepository {
    override suspend fun books(translationId: String?) =
        if (Edition.of(translationId)?.canon == Canon.Catholic) emptyList() else listOf(Book("JHN", 43, "யோவான்", "John", "NT", "യോഹന്നാൻ"))
    override suspend fun verse(translationId: String, bookId: String, chapter: Int, verse: Int) =
        Verse(translationId, bookId, chapter, verse, "$translationId John")
    override suspend fun chapter(translationId: String, bookId: String, chapter: Int) = TODO()
    override suspend fun searchText(query: String, translationId: String, testament: String?, limit: Int) = TODO()
    override suspend fun relevantPassages(query: String, translationId: String, limit: Int) = TODO()
    override suspend fun reference(query: String) = TODO()
    override suspend fun compareVerse(reference: String) = TODO()
    override suspend fun chapterSizes(translationId: String) = TODO()
}

private class FakePersonal : PersonalRepository {
    val prefs = MutableStateFlow(ReadingPreferences())
    val position = MutableStateFlow<ReadingPosition?>(null)
    val onboarded = MutableStateFlow(false)
    override fun preferences(): Flow<ReadingPreferences> = prefs
    override suspend fun savePreferences(preferences: ReadingPreferences) { prefs.value = preferences }
    override fun readingPosition(): Flow<ReadingPosition?> = position
    override suspend fun saveReadingPosition(position: ReadingPosition) { this.position.value = position }
    override fun isOnboarded(): Flow<Boolean> = onboarded
    override suspend fun finishOnboarding() { onboarded.value = true }
    override fun savedPassages(): Flow<List<SavedPassage>> = TODO()
    override fun toggleBookmark(translationId: String, bookId: String, chapter: Int, verse: Int) = TODO()
    override fun setHighlight(translationId: String, bookId: String, chapter: Int, verse: Int, color: Int?) = TODO()
    override suspend fun deleteSaved(id: String) = TODO()
    override suspend fun restoreSaved(item: SavedPassage) = TODO()
    override fun recentSearches(): Flow<List<String>> = TODO()
    override suspend fun addRecentSearch(query: String) = TODO()
    override suspend fun clearRecentSearches() = TODO()
}

private class FakePhase : PhaseRepository {
    val reminder = MutableStateFlow(ReminderSettings())
    override fun reminder(): Flow<ReminderSettings> = reminder
    override suspend fun setReminder(settings: ReminderSettings) { reminder.value = settings }
    override suspend fun exportUserData(): String = TODO()
    override suspend fun validateAndRestore(json: String, replace: Boolean): RestoreSummary = TODO()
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
