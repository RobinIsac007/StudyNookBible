package com.studynookbible.core.domain

data class Book(val id: String, val order: Int, val tamilName: String, val englishName: String, val testament: String, val malayalamName: String = "")
/** A verse; [footnotes] are filled for a whole chapter, from editions that have them. */
data class Verse(val translationId: String, val bookId: String, val chapter: Int, val verse: Int, val text: String, val footnotes: List<Footnote> = emptyList())

/** A translator's note that belongs after the character at [position] of its verse's text. */
data class Footnote(val position: Int, val text: String)
data class Passage(val book: Book, val chapter: Int, val verse: Int, val text: String, val translationId: String)
data class SearchResults(val passages: List<Passage>, val total: Int)
data class VerseComparison(val book: Book, val chapter: Int, val verse: Int, val readings: List<Verse>)
data class ReadingPosition(val translationId: String, val bookId: String, val chapter: Int, val verse: Int, val scrollOffset: Int)
data class SavedPassage(val id: String, val translationId: String, val bookId: String, val chapter: Int, val verse: Int, val kind: String, val color: Int, val createdAt: Long)
/**
 * [parallel] lists the editions shown under (or beside, with [parallelColumns]) the main text in the reader.
 */
data class ReadingPreferences(
    val theme: AppTheme = AppTheme.System,
    val fontSize: Int = 20,
    val lineSpacing: Int = 8,
    val parallel: List<String> = emptyList(),
    val parallelColumns: Boolean = false,
) {
    companion object {
        val FontSizeRange = 16..34
        val LineSpacingRange = 0..24
    }
}

enum class AppTheme(val key: String) {
    System("system"), Light("light"), Sepia("sepia"), Dark("dark");

    companion object {
        fun fromKey(key: String?): AppTheme = entries.firstOrNull { it.key == key } ?: System
    }
}
const val TAMIL_ID = "tamtcv"
const val MALAYALAM_ID = "mal1910"
const val WORLD_ENGLISH_ID = "engwebp"
const val THIRUVIVILIAM_ID = "tam-thiruviviliam"
const val DOUAY_RHEIMS_ID = "engDRA"

enum class ReadingMode(val editionId: String? = null) {
    Tamil, Malayalam, English,
    Thiruviviliam(THIRUVIVILIAM_ID),
    DouayRheims(DOUAY_RHEIMS_ID)
}

interface BibleRepository {
    suspend fun books(translationId: String? = null): List<Book>
    suspend fun chapter(translationId: String, bookId: String, chapter: Int): List<Verse>
    /**
     * Verses of [translationId] containing every word of [query] (case-insensitive), in canonical
     * order, optionally only in one [testament] ("OT" or "NT"); [SearchResults.total] counts all matches.
     */
    suspend fun searchText(query: String, translationId: String, testament: String? = null, limit: Int = 300): SearchResults
    suspend fun relevantPassages(query: String, translationId: String, limit: Int = 8): List<Passage>
    suspend fun verse(translationId: String, bookId: String, chapter: Int, verse: Int): Verse?
    /** The passage a typed reference such as "jn 3:16" or "ரோமர் 8:28" points to, if it names a book. */
    suspend fun reference(query: String): com.studynookbible.core.domain.reference.PassageReference?
    suspend fun compareVerse(reference: String): VerseComparison?
    /** Every chapter of an edition with its verse count, in canonical order. */
    suspend fun chapterSizes(translationId: String): List<com.studynookbible.core.domain.plan.ChapterSize>
}

interface PersonalRepository {
    fun savedPassages(): kotlinx.coroutines.flow.Flow<List<SavedPassage>>
    fun readingPosition(): kotlinx.coroutines.flow.Flow<ReadingPosition?>
    fun toggleBookmark(translationId: String, bookId: String, chapter: Int, verse: Int)
    fun setHighlight(translationId: String, bookId: String, chapter: Int, verse: Int, color: Int?)
    suspend fun deleteSaved(id: String)
    /** Puts back a deleted bookmark or highlight exactly as it was (for undo). */
    suspend fun restoreSaved(item: SavedPassage)
    suspend fun saveReadingPosition(position: ReadingPosition)
    fun preferences(): kotlinx.coroutines.flow.Flow<ReadingPreferences>
    suspend fun savePreferences(preferences: ReadingPreferences)
    /** The latest searches, newest first. */
    fun recentSearches(): kotlinx.coroutines.flow.Flow<List<String>>
    suspend fun addRecentSearch(query: String)
    suspend fun clearRecentSearches()
    /** True once the first-run setup is finished, or for anyone who has already read in the app. */
    fun isOnboarded(): kotlinx.coroutines.flow.Flow<Boolean>
    suspend fun finishOnboarding()
}
