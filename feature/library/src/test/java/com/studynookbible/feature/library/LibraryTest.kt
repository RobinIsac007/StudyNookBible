package com.studynookbible.feature.library

import androidx.lifecycle.SavedStateHandle
import com.studynookbible.core.domain.BibleRepository
import com.studynookbible.core.domain.Book
import com.studynookbible.core.domain.JourneyEntry
import com.studynookbible.core.domain.PersonalRepository
import com.studynookbible.core.domain.PhaseRepository
import com.studynookbible.core.domain.ProfileData
import com.studynookbible.core.domain.ReadingHistoryEntry
import com.studynookbible.core.domain.ReadingPosition
import com.studynookbible.core.domain.ReadingPreferences
import com.studynookbible.core.domain.ReminderSettings
import com.studynookbible.core.domain.SavedPassage
import com.studynookbible.core.domain.UserNote
import com.studynookbible.core.domain.Verse
import com.studynookbible.feature.library.note.NoteIntent
import com.studynookbible.feature.library.note.NoteViewModel
import com.studynookbible.feature.library.saved.LibraryIntent
import com.studynookbible.feature.library.saved.LibraryViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LibraryTest {
    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    private val bible = object : BibleRepository {
        override suspend fun books(translationId: String?) = listOf(Book("JHN", 43, "யோவான்", "John", "NT", "യോഹന്നാൻ"))
        override suspend fun verse(translationId: String, bookId: String, chapter: Int, verse: Int) = Verse(translationId, bookId, chapter, verse, "text $chapter:$verse")
        override suspend fun chapter(translationId: String, bookId: String, chapter: Int) = TODO()
        override suspend fun searchText(query: String, translationId: String, testament: String?, limit: Int) = TODO()
        override suspend fun relevantPassages(query: String, translationId: String, limit: Int) = TODO()
        override suspend fun reference(query: String) = TODO()
        override suspend fun compareVerse(reference: String) = TODO()
        override suspend fun chapterSizes(translationId: String) = TODO()
    }

    private val saved = MutableStateFlow(
        listOf(
            SavedPassage("a", "engwebp", "JHN", 3, 16, "highlight", 1, 2),
            SavedPassage("b", "engwebp", "JHN", 3, 17, "highlight", 2, 1),
            SavedPassage("c", "tamtcv", "JHN", 1, 1, "bookmark", 0, 3),
        )
    )
    private val personal = object : PersonalRepository {
        override fun savedPassages(): Flow<List<SavedPassage>> = saved
        override suspend fun deleteSaved(id: String) { saved.value = saved.value.filterNot { it.id == id } }
        override suspend fun restoreSaved(item: SavedPassage) { saved.value = saved.value + item }
        override fun readingPosition(): Flow<ReadingPosition?> = TODO()
        override fun toggleBookmark(translationId: String, bookId: String, chapter: Int, verse: Int) = TODO()
        override fun setHighlight(translationId: String, bookId: String, chapter: Int, verse: Int, color: Int?) = TODO()
        override suspend fun saveReadingPosition(position: ReadingPosition) = TODO()
        override fun preferences(): Flow<ReadingPreferences> = TODO()
        override suspend fun savePreferences(preferences: ReadingPreferences) = TODO()
        override fun recentSearches(): Flow<List<String>> = TODO()
        override suspend fun addRecentSearch(query: String) = TODO()
        override suspend fun clearRecentSearches() = TODO()
        override fun isOnboarded() = TODO()
        override suspend fun finishOnboarding() = TODO()
    }

    private val notes = MutableStateFlow<List<UserNote>>(emptyList())
    private val phase = object : PhaseRepository {
        override fun notes(): Flow<List<UserNote>> = notes
        override suspend fun saveNote(note: UserNote) { notes.value = notes.value.filterNot { it.id == note.id } + note }
        override suspend fun deleteNote(id: String) { notes.value = notes.value.filterNot { it.id == id } }
        override suspend fun recordHistory(entry: ReadingHistoryEntry) = TODO()
        override fun history(): Flow<List<ReadingHistoryEntry>> = TODO()
        override suspend fun setReminder(settings: ReminderSettings) = TODO()
        override fun reminder(): Flow<ReminderSettings> = TODO()
        override suspend fun profile(): ProfileData = TODO()
        override suspend fun saveProfile(profile: ProfileData) = TODO()
        override fun journeys(): Flow<List<JourneyEntry>> = TODO()
        override suspend fun saveJourney(entry: JourneyEntry) = TODO()
        override suspend fun deleteJourney(id: String) = TODO()
        override suspend fun completedChallenges(): Set<String> = TODO()
        override suspend fun completeChallenge(id: String) = TODO()
        override suspend fun exportUserData(): String = TODO()
        override suspend fun validateAndRestore(json: String, replace: Boolean) = TODO()
    }

    @Test fun `sorts the library, names passages in their edition and filters by colour`() {
        val vm = LibraryViewModel(bible, personal, phase)
        val s = vm.state.value
        assertEquals(listOf("John 3:16 · English", "John 3:17 · English"), s.highlights.map { it.reference })
        assertEquals("யோவான் 1:1 · தமிழ்", s.bookmarks.single().reference)
        assertEquals("text 3:16", s.highlights.first().text)
        vm.onIntent(LibraryIntent.FilterColor(2))
        assertEquals(listOf("b"), vm.state.value.shownHighlights.map { it.saved.id })
        vm.onIntent(LibraryIntent.FilterColor(2))
        assertEquals(2, vm.state.value.shownHighlights.size)
    }

    @Test fun `undo puts back exactly what was deleted`() = runTest {
        val vm = LibraryViewModel(bible, personal, phase)
        val item = saved.value.first()
        vm.onIntent(LibraryIntent.Delete(item))
        assertEquals(1, vm.state.value.highlights.size)
        vm.onIntent(LibraryIntent.Undo)
        assertTrue(item in saved.value)
        assertEquals("a", vm.state.value.highlights.first().saved.id)
    }

    private fun note(vararg args: Pair<String, Any?>) = NoteViewModel(SavedStateHandle(mapOf(*args)), bible, phase)

    @Test fun `a verse's note is created, found again, and removed when emptied`() = runTest {
        val verse = arrayOf("edition" to "engwebp", "bookId" to "JHN", "chapter" to 3, "verse" to 16)
        note(*verse).run {
            assertTrue(state.value.isNew)
            assertEquals("John 3:16 · English", state.value.reference)
            onIntent(NoteIntent.Close)
        }
        assertTrue(notes.value.isEmpty())
        note(*verse).run {
            onIntent(NoteIntent.BodyChanged("  God so loved  "))
            onIntent(NoteIntent.Close)
        }
        assertEquals("God so loved", notes.value.single().body)
        note(*verse).run {
            assertEquals(false, state.value.isNew)
            onIntent(NoteIntent.BodyChanged(""))
            onIntent(NoteIntent.Close)
        }
        assertTrue(notes.value.isEmpty())
    }
}
