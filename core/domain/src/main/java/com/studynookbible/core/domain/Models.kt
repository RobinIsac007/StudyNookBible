package com.studynookbible.core.domain

data class Book(val id: String, val order: Int, val tamilName: String, val englishName: String, val testament: String, val malayalamName: String = "")
data class Verse(val translationId: String, val bookId: String, val chapter: Int, val verse: Int, val text: String)
data class Passage(val book: Book, val chapter: Int, val verse: Int, val text: String, val translationId: String)
data class ReadingPosition(val translationId: String, val bookId: String, val chapter: Int, val verse: Int, val scrollOffset: Int)
data class SavedPassage(val id: String, val translationId: String, val bookId: String, val chapter: Int, val verse: Int, val kind: String, val color: Int, val createdAt: Long)
data class ReadingPreferences(val theme: String = "light", val fontSize: Int = 20, val lineSpacing: Int = 8)
enum class ReadingMode { Tamil, Malayalam, English, SideBySide, Stacked }

interface BibleRepository {
    suspend fun books(): List<Book>
    suspend fun chapter(translationId: String, bookId: String, chapter: Int): List<Verse>
    suspend fun search(query: String, translationId: String? = null): List<Passage>
    suspend fun relevantPassages(query: String, translationId: String, limit: Int = 8): List<Passage>
    suspend fun verse(translationId: String, bookId: String, chapter: Int, verse: Int): Verse?
    suspend fun chapterCount(bookId: String): Int
    suspend fun chapterNumberForReference(query: String): Triple<String, Int, Int>?
}

interface PersonalRepository {
    fun savedPassages(): kotlinx.coroutines.flow.Flow<List<SavedPassage>>
    fun readingPosition(): kotlinx.coroutines.flow.Flow<ReadingPosition?>
    fun toggleBookmark(translationId: String, bookId: String, chapter: Int, verse: Int)
    fun setHighlight(translationId: String, bookId: String, chapter: Int, verse: Int, color: Int?)
    suspend fun saveReadingPosition(position: ReadingPosition)
    fun preferences(): kotlinx.coroutines.flow.Flow<ReadingPreferences>
    suspend fun savePreferences(preferences: ReadingPreferences)
}

class ParsePassageReference(private val bibleRepository: BibleRepository) {
    suspend operator fun invoke(query: String) = bibleRepository.chapterNumberForReference(query)
}
