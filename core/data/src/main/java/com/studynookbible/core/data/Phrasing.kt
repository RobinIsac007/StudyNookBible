package com.studynookbible.core.data

/**
 * How a verse is read aloud: in phrases, with the pauses a reader would take. Speaking a whole verse in one go
 * is what makes text-to-speech sound hurried and flat.
 */
internal object Phrasing {
    const val CLAUSE_PAUSE = 220L
    const val SENTENCE_PAUSE = 420L
    const val VERSE_PAUSE = 650L

    /** Short pieces ("and", "Lord,") are kept with the next phrase rather than said on their own. */
    private const val SHORTEST = 14

    private val boundary = Regex("""(?<=[,;:.?!—])\s+""")

    /** The phrases of [text] in order, each with the silence after it in milliseconds. */
    fun phrases(text: String): List<Pair<String, Long>> {
        val pieces = text.trim().split(boundary).filter(String::isNotBlank)
        val merged = mutableListOf<String>()
        var pending = ""
        for (piece in pieces) {
            pending = if (pending.isEmpty()) piece else "$pending $piece"
            if (pending.length >= SHORTEST) { merged += pending; pending = "" }
        }
        if (pending.isNotEmpty()) {
            if (merged.isEmpty()) merged += pending else merged[merged.lastIndex] = "${merged.last()} $pending"
        }
        return merged.mapIndexed { i, phrase ->
            val pause = when {
                i == merged.lastIndex -> VERSE_PAUSE
                phrase.last() in ".?!" -> SENTENCE_PAUSE
                else -> CLAUSE_PAUSE
            }
            phrase to pause
        }
    }
}
