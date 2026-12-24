package com.studynookbible.feature.search

import com.studynookbible.core.domain.BibleRepository
import com.studynookbible.core.domain.Book
import com.studynookbible.core.domain.Edition
import com.studynookbible.core.domain.Passage
import com.studynookbible.core.domain.PersonalRepository
import com.studynookbible.core.domain.ReadingPosition
import com.studynookbible.core.domain.ReadingPreferences
import com.studynookbible.core.domain.SavedPassage
import com.studynookbible.core.domain.SearchResults
import com.studynookbible.core.domain.Verse
import com.studynookbible.core.domain.reference.ReferenceParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SearchViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    @Before fun setUp() = Dispatchers.setMain(dispatcher)
    @After fun tearDown() = Dispatchers.resetMain()

    private val john = Book("JHN", 43, "யோவான்", "John", "NT", "യോഹന്നാൻ")
    private val genesis = Book("GEN", 1, "ஆதியாகமம்", "Genesis", "OT", "ഉല്പത്തി")

    private inner class Bible : BibleRepository {
        val searches = mutableListOf<Triple<String, String, String?>>()
        override suspend fun books(translationId: String?) = if (Edition.of(translationId)?.canon == com.studynookbible.core.domain.Canon.Catholic) emptyList() else listOf(genesis, john)
        override suspend fun searchText(query: String, translationId: String, testament: String?, limit: Int): SearchResults {
            searches += Triple(query, translationId, testament)
            val hits = listOf(Passage(genesis, 1, 1, "In the beginning God", translationId), Passage(john, 1, 1, "In the beginning was the Word", translationId), Passage(john, 1, 2, "in the beginning with God", translationId))
                .filter { testament == null || it.book.testament == testament }
            return SearchResults(hits, hits.size)
        }
        override suspend fun reference(query: String) = ReferenceParser(listOf(genesis, john)).parse(query)
        override suspend fun verse(translationId: String, bookId: String, chapter: Int, verse: Int) = Verse(translationId, bookId, chapter, verse, "$bookId $chapter:$verse")
        override suspend fun chapter(translationId: String, bookId: String, chapter: Int) = TODO()
        override suspend fun relevantPassages(query: String, translationId: String, limit: Int) = TODO()
        override suspend fun compareVerse(reference: String) = TODO()
        override suspend fun chapterSizes(translationId: String) = TODO()
    }

    private class Personal : PersonalRepository {
        val recent = MutableStateFlow<List<String>>(emptyList())
        override fun recentSearches(): Flow<List<String>> = recent
        override suspend fun addRecentSearch(query: String) { recent.value = listOf(query) + recent.value.filterNot { it == query } }
        override suspend fun clearRecentSearches() { recent.value = emptyList() }
        override fun isOnboarded() = TODO()
        override suspend fun finishOnboarding() = TODO()
        override fun readingPosition(): Flow<ReadingPosition?> = MutableStateFlow(ReadingPosition("tamtcv", "JHN", 1, 1, 0))
        override fun savedPassages(): Flow<List<SavedPassage>> = TODO()
        override fun toggleBookmark(translationId: String, bookId: String, chapter: Int, verse: Int) = TODO()
        override fun setHighlight(translationId: String, bookId: String, chapter: Int, verse: Int, color: Int?) = TODO()
        override suspend fun deleteSaved(id: String) = TODO()
        override suspend fun restoreSaved(item: SavedPassage) = TODO()
        override suspend fun saveReadingPosition(position: ReadingPosition) = TODO()
        override fun preferences(): Flow<ReadingPreferences> = TODO()
        override suspend fun savePreferences(preferences: ReadingPreferences) = TODO()
    }

    private val bible = Bible()
    private val personal = Personal()

    @Test fun `english words are searched in the English Bible, grouped by book, after typing stops`() = runTest(dispatcher) {
        val vm = SearchViewModel(bible, personal)
        advanceUntilIdle()
        vm.onIntent(SearchIntent.QueryChanged("beg"))
        vm.onIntent(SearchIntent.QueryChanged("beginning"))
        advanceUntilIdle()
        assertEquals(listOf(Triple("beginning", "engwebp", null)), bible.searches)
        val s = vm.state.value
        assertEquals(Edition.English, s.edition)
        assertEquals(listOf("Genesis" to 1, "John" to 2), s.results.map { it.name to it.hits.size })
        assertEquals(3, s.total)
        assertNull(s.reference)
    }

    @Test fun `a reference offers its passage, and opening it is remembered`() = runTest(dispatcher) {
        val vm = SearchViewModel(bible, personal)
        advanceUntilIdle()
        vm.onIntent(SearchIntent.QueryChanged("jn 3:16"))
        advanceUntilIdle()
        assertEquals(ReferenceMatch("JHN", 3, 16, "யோவான் 3:16", "JHN 3:16"), vm.state.value.reference)
        vm.onIntent(SearchIntent.OpenReference)
        assertEquals(SearchEffect.Open("JHN", 3, 16, "tamtcv"), vm.effects.first())
        advanceUntilIdle()
        assertEquals(listOf("jn 3:16"), vm.state.value.recent)
    }

    @Test fun `tamil words stay in the Tamil edition, and a picked edition stays picked`() = runTest(dispatcher) {
        val vm = SearchViewModel(bible, personal)
        advanceUntilIdle()
        vm.onIntent(SearchIntent.QueryChanged("அன்பு"))
        advanceUntilIdle()
        assertEquals("tamtcv", bible.searches.last().second)
        vm.onIntent(SearchIntent.SetEdition(Edition.Malayalam))
        vm.onIntent(SearchIntent.QueryChanged("love"))
        advanceUntilIdle()
        assertEquals(Triple("love", "mal1910", null), bible.searches.last())
    }

    @Test fun `filters search again at once`() = runTest(dispatcher) {
        val vm = SearchViewModel(bible, personal)
        advanceUntilIdle()
        vm.onIntent(SearchIntent.UseRecent("beginning"))
        vm.onIntent(SearchIntent.SetTestament(Testament.New))
        vm.onIntent(SearchIntent.SetEdition(Edition.English))
        advanceUntilIdle()
        assertEquals(Triple("beginning", "engwebp", "NT"), bible.searches.last())
        assertEquals(listOf("John"), vm.state.value.results.map { it.name })
    }
}
