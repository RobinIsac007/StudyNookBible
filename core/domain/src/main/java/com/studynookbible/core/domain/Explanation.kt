package com.studynookbible.core.domain

import java.io.InputStream
import javax.inject.Inject

interface ExplanationEngine {
    fun isModelInstalled(): Boolean
    fun modelStatus(): String
    suspend fun importAndVerify(source: InputStream): String
    suspend fun downloadRecommendedModel(onProgress: (Long, Long) -> Unit): String
    suspend fun removeModel()
    suspend fun explain(passageText: String, language: String): String
}

class ExplainPassageUseCase @Inject constructor(private val bible: BibleRepository, private val engine: ExplanationEngine) {
    suspend operator fun invoke(translationId: String, bookId: String, chapter: Int, verse: Int, language: String): Explanation {
        val source = bible.verse(translationId, bookId, chapter, verse) ?: error("The selected passage is unavailable")
        val context = bible.chapter(translationId, bookId, chapter)
            .filter { it.verse in (verse - 2).coerceAtLeast(1)..(verse + 2) }
            .joinToString(" ") { "${it.verse}. ${it.text}" }
        if (!engine.isModelInstalled()) return Explanation(source.text, context, null)
        val prompt = "Selected passage ($bookId $chapter:$verse): ${source.text}\nSurrounding Scripture: $context\n\nIn $language, give a brief explanation. Separate what the text explicitly says from a possible interpretation. Do not cite any other passages. State uncertainty. Do not present this as reviewed teaching."
        val generated = engine.explain(prompt, language).take(3000)
        val pattern = Regex("(?i)(?<![\\p{L}\\d])((?:[1-3]\\s+)?[\\p{L}]+(?:[\\p{L}.]*)(?:\\s+[\\p{L}]+)?)\\s+(\\d{1,3}):(\\d{1,3})(?!\\d)")
        val output = StringBuilder()
        var offset = 0
        for (match in pattern.findAll(generated)) {
            output.append(generated, offset, match.range.first)
            val parsed = bible.chapterNumberForReference("${match.groupValues[1]} ${match.groupValues[2]}:${match.groupValues[3]}")
            val valid = parsed?.let { (book, ch, v) ->
                bible.verse("tamtcv", book, ch, v) != null || bible.verse("engwebp", book, ch, v) != null || bible.verse("mal1910", book, ch, v) != null
            } ?: false
            output.append(if (valid) match.value else "[unverified reference omitted]")
            offset = match.range.last + 1
        }
        output.append(generated, offset, generated.length)
        return Explanation(source.text, context, output.toString(), listOf("$bookId $chapter:$verse"))
    }
}

class AskBibleQuestionUseCase @Inject constructor(private val bible: BibleRepository, private val engine: ExplanationEngine) {
    suspend operator fun invoke(question: String, translationId: String, language: String): Explanation {
        require(question.isNotBlank()) { "Enter a Bible question first" }
        val sources = bible.relevantPassages(question, translationId, 8)
        val references = sources.map { "${it.book.englishName} ${it.chapter}:${it.verse}" }
        val context = sources.joinToString("\n") { "[${it.book.englishName} ${it.chapter}:${it.verse}] ${it.text}" }
        if (sources.isEmpty()) return Explanation(question, "No matching verses were found in the selected offline edition. Try a shorter keyword or a Bible reference such as John 3:16.", null)
        if (!engine.isModelInstalled()) return Explanation(question, context, null, references)
        val prompt = """Answer this Bible question in $language: $question

Use only the retrieved verses below as evidence. Explain what the verses state and distinguish that from interpretation. Cite claims using the exact bracketed references shown below. Do not invent references or quotations. If these passages do not answer the question, say that the local search did not find enough evidence.

Retrieved verses:
$context"""
        val generated = engine.explain(prompt, language).take(3000)
        val allowed = references.map { "[$it]" }.toSet()
        val checked = Regex("\\[[^\\]]+\\]").replace(generated) { match -> if (match.value in allowed) match.value else "[unverified citation removed]" }
        return Explanation(question, context, checked, references)
    }
}
