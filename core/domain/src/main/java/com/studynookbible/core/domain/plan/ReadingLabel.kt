package com.studynookbible.core.domain.plan

/** Joins runs of chapters: "Genesis 1–3 · Exodus 1". [names] maps book ids to the names to show. */
fun readingLabel(refs: List<ChapterRef>, names: Map<String, String>): String {
    val parts = mutableListOf<String>()
    var i = 0
    while (i < refs.size) {
        val first = refs[i]
        var last = first
        while (i + 1 < refs.size && refs[i + 1].bookId == first.bookId && refs[i + 1].chapter == last.chapter + 1) last = refs[++i]
        val name = names[first.bookId] ?: first.bookId
        parts += if (last == first) "$name ${first.chapter}" else "$name ${first.chapter}–${last.chapter}"
        i++
    }
    return parts.joinToString(" · ")
}
