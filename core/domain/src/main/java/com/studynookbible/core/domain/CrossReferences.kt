package com.studynookbible.core.domain

/** A passage another verse points to, ending at [endChapter]:[endVerse] (the same verse when it is one verse). */
data class CrossReference(val bookId: String, val chapter: Int, val verse: Int, val endChapter: Int, val endVerse: Int)

/** Related passages for a verse, strongest first, from OpenBible.info. Verse numbers follow English Bibles. */
fun interface CrossReferenceRepository {
    suspend fun crossReferences(bookId: String, chapter: Int, verse: Int): List<CrossReference>
}
