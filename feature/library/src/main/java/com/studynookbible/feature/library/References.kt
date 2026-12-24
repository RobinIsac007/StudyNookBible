package com.studynookbible.feature.library

import com.studynookbible.core.domain.BibleRepository
import com.studynookbible.core.domain.Book
import com.studynookbible.core.domain.Edition

/** Names passages in their own edition's language ("யோவான் 3:16 · தமிழ்"), loading each edition's books once. */
internal class References(private val bible: BibleRepository) {
    private val books = mutableMapOf<String, Map<String, Book>>()

    suspend fun label(translationId: String, bookId: String, chapter: Int, verse: Int? = null): String {
        val edition = Edition.of(translationId)
        val book = books.getOrPut(translationId) { bible.books(translationId).associateBy(Book::id) }[bookId]
        val name = edition?.bookName(book) ?: book?.englishName ?: bookId
        return buildString {
            append(name).append(' ').append(chapter)
            verse?.let { append(':').append(it) }
            edition?.let { append(" · ").append(it.label) }
        }
    }
}
