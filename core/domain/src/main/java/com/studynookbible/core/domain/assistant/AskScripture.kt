package com.studynookbible.core.domain.assistant

import com.studynookbible.core.domain.BibleRepository
import com.studynookbible.core.domain.Edition
import com.studynookbible.core.domain.ExplanationEngine
import com.studynookbible.core.domain.Language
import com.studynookbible.core.domain.Passage
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/** Verses a question is about, such as the ones selected in the reader. No [verses] means the whole chapter. */
data class Focus(val edition: String, val bookId: String, val chapter: Int, val verses: List<Int> = emptyList())

/** An answer split into what the verses say and how they may be understood. */
data class Answer(val textSays: String, val interpretation: String?, val removedCitations: Int = 0)

sealed interface AnswerEvent {
    /** The verses found; the answer may use only these. */
    data class Evidence(val passages: List<Passage>) : AnswerEvent
    /** The reply so far, while the model writes. */
    data class Writing(val text: String) : AnswerEvent
    data class Complete(val answer: Answer) : AnswerEvent
}

/**
 * Answers a question from the offline Bible: finds the verses first, then lets the model explain only those,
 * citing them as [Book chapter:verse]. Citations of any other verse are removed. Without a model it stops at the verses.
 */
class AskScripture @Inject constructor(private val bible: BibleRepository, private val engine: ExplanationEngine) {

    /** Without a [focus], the question is searched in the Bible of the language it is written in, and answered in that language. */
    operator fun invoke(question: String, edition: Edition, focus: Focus? = null): Flow<AnswerEvent> = flow {
        val source = if (focus != null) Edition.of(focus.edition) ?: edition else Edition.forText(question, edition)
        val evidence = if (focus != null) focusPassages(focus) else bible.relevantPassages(question, source.id, EVIDENCE_LIMIT)
        emit(AnswerEvent.Evidence(evidence))
        if (evidence.isEmpty() || !engine.isModelInstalled()) return@flow
        var reply = ""
        engine.generate(prompt(question, source.language, evidence)).collect {
            reply = it
            emit(AnswerEvent.Writing(it))
        }
        emit(AnswerEvent.Complete(checked(reply, evidence)))
    }

    /** The chosen verses with two on each side for context, or the whole chapter. */
    private suspend fun focusPassages(focus: Focus): List<Passage> {
        val book = bible.books(focus.edition).firstOrNull { it.id == focus.bookId } ?: return emptyList()
        val verses = bible.chapter(focus.edition, focus.bookId, focus.chapter)
        val shown = if (focus.verses.isEmpty()) verses else {
            val range = (focus.verses.min() - CONTEXT).coerceAtLeast(1)..(focus.verses.max() + CONTEXT)
            verses.filter { it.verse in range }
        }
        return shown.map { Passage(book, it.chapter, it.verse, it.text, it.translationId) }
    }

    private fun prompt(question: String, language: Language, evidence: List<Passage>) = """
        You help people read the Bible carefully. Answer in ${language.name}.
        Question: $question

        Use only these verses as evidence:
        ${evidence.joinToString("\n        ") { "[${label(it)}] ${it.text}" }}

        Write two short parts with these exact English headings, even when answering in another language:
        TEXT SAYS: what these verses themselves state, citing them like [${label(evidence.first())}].
        INTERPRETATION: one or two careful sentences on how Christians often understand them. If the verses do not answer the question, say so.
        Do not cite or quote any verse that is not listed above.
    """.trimIndent()

    /** Splits the reply under its two headings and drops citations of verses that were not given. */
    internal fun checked(reply: String, evidence: List<Passage>): Answer {
        val allowed = evidence.map { Triple(it.book.englishName.lowercase(), it.chapter, it.verse) }.toSet()
        var removed = 0
        val cited = Citation.replace(reply.replace("**", "")) { match ->
            val (book, chapter, first, last) = match.destructured
            val verses = first.toInt()..(last.toIntOrNull() ?: first.toInt())
            if (verses.all { Triple(book.trim().lowercase(), chapter.toInt(), it) in allowed }) match.value else { removed++; "" }
        }
        val says = TextSays.find(cited)
        val interpretation = Interpretation.find(cited)
        if (says == null) return Answer(cited.trim(), null, removed)
        if (interpretation == null || interpretation.range.first < says.range.last) {
            return Answer(cited.substring(says.range.last + 1).trim(), null, removed)
        }
        return Answer(
            textSays = cited.substring(says.range.last + 1, interpretation.range.first).trim(),
            interpretation = cited.substring(interpretation.range.last + 1).trim().ifEmpty { null },
            removedCitations = removed,
        )
    }

    private fun label(passage: Passage) = "${passage.book.englishName} ${passage.chapter}:${passage.verse}"

    private companion object {
        const val EVIDENCE_LIMIT = 8
        const val CONTEXT = 2
        val Citation = Regex("""\[((?:[1-3]\s*)?[^\]\d][^\]]*?)\s+(\d{1,3}):(\d{1,3})(?:\s*[-–]\s*(\d{1,3}))?]""")
        val TextSays = Regex("""(?im)^\s*#*\s*TEXT SAYS\s*:?""")
        val Interpretation = Regex("""(?im)^\s*#*\s*INTERPRETATION\s*:?""")
    }
}
