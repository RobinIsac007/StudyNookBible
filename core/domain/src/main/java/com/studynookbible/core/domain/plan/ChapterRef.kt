package com.studynookbible.core.domain.plan

/** One chapter of one book, stored as `BOOK:chapter` (for example `ROM:8`). */
data class ChapterRef(val bookId: String, val chapter: Int) {
    val key: String get() = "$bookId:$chapter"

    companion object {
        fun parse(key: String): ChapterRef? {
            val bookId = key.substringBefore(':', "")
            val chapter = key.substringAfter(':', "").toIntOrNull()
            return if (bookId.isNotBlank() && chapter != null && chapter > 0) ChapterRef(bookId, chapter) else null
        }
    }
}

/** A chapter and how many verses it has, used to balance daily readings. */
data class ChapterSize(val ref: ChapterRef, val verses: Int)
