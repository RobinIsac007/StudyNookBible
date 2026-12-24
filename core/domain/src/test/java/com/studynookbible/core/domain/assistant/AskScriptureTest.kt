package com.studynookbible.core.domain.assistant

import com.studynookbible.core.domain.BibleRepository
import com.studynookbible.core.domain.Book
import com.studynookbible.core.domain.Edition
import com.studynookbible.core.domain.ExplanationEngine
import com.studynookbible.core.domain.Passage
import com.studynookbible.core.domain.Verse
import java.io.InputStream
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class AskScriptureTest {
    private val john = Book("JHN", 43, "யோவான்", "John", "NT")
    private val verses = (1..20).map { Verse("engwebp", "JHN", 3, it, "verse $it") }
    private val engine = FakeEngine()
    private val ask = AskScripture(FakeBible(), engine)

    @Test
    fun `the reply is split under its headings and unknown citations are removed`() {
        val evidence = listOf(Passage(john, 3, 16, "For God so loved", "engwebp"), Passage(john, 3, 17, "not to judge", "engwebp"))
        val reply = "**TEXT SAYS:** God loved the world [John 3:16-17] and [Romans 8:28].\nINTERPRETATION: Many read this as the heart of the gospel [John 3:18]."
        val answer = ask.checked(reply, evidence)
        assertEquals("God loved the world [John 3:16-17] and .", answer.textSays)
        assertEquals("Many read this as the heart of the gospel .", answer.interpretation)
        assertEquals(2, answer.removedCitations)
    }

    @Test
    fun `a reply without headings is kept whole`() {
        assertEquals(Answer("Just text.", null), ask.checked("Just text.", emptyList()))
    }

    @Test
    fun `a focus gives the chosen verses with context, and streams the answer`() = runBlocking {
        engine.installed = true
        val events = ask("Explain", Edition.English, Focus("engwebp", "JHN", 3, listOf(16))).toList()
        val evidence = (events.first() as AnswerEvent.Evidence).passages.map { it.verse }
        assertEquals((14..18).toList(), evidence)
        assertEquals(AnswerEvent.Writing("TEXT SAYS: x"), events[1])
        assertEquals(AnswerEvent.Complete(Answer("x", null)), events.last())
        assertEquals(true, engine.prompt.contains("[John 3:16] verse 16"))
    }

    @Test
    fun `without a model it stops at the verses`() = runBlocking {
        val events = ask("Explain", Edition.English, Focus("engwebp", "JHN", 3)).toList()
        assertEquals(1, events.size)
        assertEquals(20, (events.single() as AnswerEvent.Evidence).passages.size)
    }

    @Test
    fun `a question is searched in the Bible of its own language`() = runBlocking {
        ask("What is love?", Edition.Tamil).toList()
        ask("அன்பு என்றால் என்ன", Edition.English).toList()
        assertEquals(listOf("engwebp", "tamtcv"), searched)
    }

    private val searched = mutableListOf<String>()

    private inner class FakeBible : BibleRepository {
        override suspend fun books(translationId: String?) = listOf(john)
        override suspend fun chapter(translationId: String, bookId: String, chapter: Int) = verses
        override suspend fun searchText(query: String, translationId: String, testament: String?, limit: Int) = TODO()
        override suspend fun relevantPassages(query: String, translationId: String, limit: Int) = emptyList<Passage>().also { searched += translationId }
        override suspend fun verse(translationId: String, bookId: String, chapter: Int, verse: Int) = TODO()
        override suspend fun reference(query: String) = TODO()
        override suspend fun compareVerse(reference: String) = TODO()
        override suspend fun chapterSizes(translationId: String) = TODO()
    }

    private class FakeEngine : ExplanationEngine {
        var installed = false
        var prompt = ""
        override fun isModelInstalled() = installed
        override fun modelStatus() = ""
        override suspend fun importAndVerify(source: InputStream) = TODO()
        override suspend fun downloadRecommendedModel(onProgress: (Long, Long) -> Unit) = TODO()
        override suspend fun removeModel() = TODO()
        override fun generate(prompt: String) = flowOf("TEXT SAYS: x").also { this.prompt = prompt }
        override fun release() = Unit
    }
}
