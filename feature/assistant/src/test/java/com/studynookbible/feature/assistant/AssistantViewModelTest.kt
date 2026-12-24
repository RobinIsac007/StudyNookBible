package com.studynookbible.feature.assistant

import androidx.lifecycle.SavedStateHandle
import com.studynookbible.core.domain.BibleRepository
import com.studynookbible.core.domain.Book
import com.studynookbible.core.domain.Edition
import com.studynookbible.core.domain.ExplanationEngine
import com.studynookbible.core.domain.Passage
import com.studynookbible.core.domain.PersonalRepository
import com.studynookbible.core.domain.ReadingPosition
import com.studynookbible.core.domain.ReadingPreferences
import com.studynookbible.core.domain.SavedPassage
import com.studynookbible.core.domain.Verse
import com.studynookbible.core.domain.assistant.Answer
import com.studynookbible.core.domain.assistant.AskScripture
import com.studynookbible.core.domain.assistant.Focus
import java.io.InputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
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
class AssistantViewModelTest {
    private val john = Book("JHN", 43, "யோவான்", "John", "NT")
    private val engine = FakeEngine()
    private val bible = FakeBible()

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    private fun assistant(vararg args: Pair<String, Any?>) =
        AssistantViewModel(SavedStateHandle(mapOf(*args)), FakePersonal(), bible, AskScripture(bible, engine), engine)

    @Test
    fun `without a model a question shows its verses grouped into chips`() {
        val vm = assistant()
        assertEquals(Edition.English, vm.state.value.edition)
        vm.onIntent(AssistantIntent.Type("love"))
        vm.onIntent(AssistantIntent.Send)
        val turn = vm.state.value.turns.single()
        assertEquals("love", turn.question)
        assertEquals(TurnStatus.NeedsModel, turn.status)
        assertEquals(listOf("John 3:16–17", "John 3:19"), turn.evidence.map { it.label })
        assertEquals("", vm.state.value.input)
    }

    @Test
    fun `with a model the answer streams, then is split and checked`() {
        engine.installed = true
        engine.replies = listOf("TEXT SAYS: God loved", "TEXT SAYS: God loved [John 3:16].\nINTERPRETATION: Grace.")
        val vm = assistant()
        vm.onIntent(AssistantIntent.Ask("love"))
        val turn = vm.state.value.turns.single()
        assertEquals(TurnStatus.Done, turn.status)
        assertEquals(Answer("God loved [John 3:16].", "Grace."), turn.answer)
        assertFalse(vm.state.value.isAnswering)
    }

    @Test
    fun `stop ends the answer and keeps what was written`() {
        engine.installed = true
        engine.hang = true
        val vm = assistant()
        vm.onIntent(AssistantIntent.Ask("love"))
        assertTrue(vm.state.value.isAnswering)
        vm.onIntent(AssistantIntent.Stop)
        val turn = vm.state.value.turns.single()
        assertEquals(TurnStatus.Stopped, turn.status)
        assertEquals("TEXT SAYS: partial", turn.draft)
    }

    @Test
    fun `opened from the reader, questions are about the selected verses until cleared`() = runTest {
        val vm = assistant(
            AssistantDestination::edition.name to "tamtcv",
            AssistantDestination::bookId.name to "JHN",
            AssistantDestination::chapter.name to 3,
            AssistantDestination::verses.name to "16,17",
        )
        assertEquals(Focus("tamtcv", "JHN", 3, listOf(16, 17)), vm.state.value.focus)
        assertEquals("யோவான் 3:16–17", vm.state.value.focusLabel)
        vm.onIntent(AssistantIntent.Ask("Explain this passage"))
        val chip = vm.state.value.turns.single().evidence.single()
        assertEquals("யோவான் 3:14–19", chip.label)
        vm.onIntent(AssistantIntent.OpenEvidence(chip))
        assertEquals(AssistantEffect.OpenPassage(chip), vm.effects.first())
        vm.onIntent(AssistantIntent.ClearFocus)
        assertEquals(null, vm.state.value.focus)
    }

    private inner class FakeBible : BibleRepository {
        override suspend fun books(translationId: String?) = listOf(john)
        override suspend fun relevantPassages(query: String, translationId: String, limit: Int) =
            listOf(16, 17, 19).map { Passage(john, 3, it, "verse $it", translationId) }
        override suspend fun chapter(translationId: String, bookId: String, chapter: Int) = (1..21).map { Verse(translationId, bookId, chapter, it, "verse $it") }
        override suspend fun searchText(query: String, translationId: String, testament: String?, limit: Int) = TODO()
        override suspend fun verse(translationId: String, bookId: String, chapter: Int, verse: Int) = TODO()
        override suspend fun reference(query: String) = TODO()
        override suspend fun compareVerse(reference: String) = TODO()
        override suspend fun chapterSizes(translationId: String) = TODO()
    }

    private class FakeEngine : ExplanationEngine {
        var installed = false
        var hang = false
        var replies = listOf<String>()
        override fun isModelInstalled() = installed
        override fun modelStatus() = ""
        override suspend fun importAndVerify(source: InputStream) = TODO()
        override suspend fun downloadRecommendedModel(onProgress: (Long, Long) -> Unit) = TODO()
        override suspend fun removeModel() = TODO()
        override fun generate(prompt: String): Flow<String> = flow {
            if (hang) {
                emit("TEXT SAYS: partial")
                awaitCancellation()
            }
            replies.forEach { emit(it) }
        }
        override fun release() = Unit
    }

    private class FakePersonal : PersonalRepository {
        override fun readingPosition(): Flow<ReadingPosition?> = MutableStateFlow(ReadingPosition("engwebp", "JHN", 3, 1, 0))
        override fun savedPassages(): Flow<List<SavedPassage>> = TODO()
        override fun toggleBookmark(translationId: String, bookId: String, chapter: Int, verse: Int) = TODO()
        override fun setHighlight(translationId: String, bookId: String, chapter: Int, verse: Int, color: Int?) = TODO()
        override suspend fun deleteSaved(id: String) = TODO()
        override suspend fun restoreSaved(item: SavedPassage) = TODO()
        override suspend fun saveReadingPosition(position: ReadingPosition) = TODO()
        override fun preferences(): Flow<ReadingPreferences> = TODO()
        override suspend fun savePreferences(preferences: ReadingPreferences) = TODO()
        override fun recentSearches(): Flow<List<String>> = TODO()
        override suspend fun addRecentSearch(query: String) = TODO()
        override suspend fun clearRecentSearches() = TODO()
        override fun isOnboarded(): Flow<Boolean> = TODO()
        override suspend fun finishOnboarding() = TODO()
    }
}
