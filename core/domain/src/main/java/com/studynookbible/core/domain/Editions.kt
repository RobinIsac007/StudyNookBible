package com.studynookbible.core.domain

/** Editions that share verse numbering; only these can be read in parallel or compared. */
enum class Canon { Protestant, Catholic }

enum class Language { Tamil, Malayalam, English }

/** An offline edition. [label] and [title] are proper names, shown the same in every UI language. */
enum class Edition(val id: String, val label: String, val title: String, val canon: Canon, val language: Language) {
    Tamil(TAMIL_ID, "தமிழ்", "Tamil Old Version · 1957", Canon.Protestant, Language.Tamil),
    Malayalam(MALAYALAM_ID, "മലയാളം", "Sathyavedapusthakam · 1910", Canon.Protestant, Language.Malayalam),
    English(WORLD_ENGLISH_ID, "English", "World English Bible", Canon.Protestant, Language.English),
    DouayRheims(DOUAY_RHEIMS_ID, "Douay–Rheims", "Douay–Rheims · 1899", Canon.Catholic, Language.English),
    Thiruviviliam(THIRUVIVILIAM_ID, "திருவிவிலியம்", "திருவிவிலியம்", Canon.Catholic, Language.Tamil);

    fun bookName(book: Book?): String = when (language) {
        Language.Tamil -> book?.tamilName
        Language.Malayalam -> book?.malayalamName
        Language.English -> book?.englishName
    }.orEmpty().ifBlank { book?.englishName ?: book?.id.orEmpty() }

    companion object {
        fun of(id: String?): Edition? = entries.firstOrNull { it.id == id }

        /** The edition to search for words written in [text]: [reading] when it is in that script's language, else that language's Bible. */
        fun forText(text: String, reading: Edition): Edition {
            val language = when {
                text.any { it in '\u0B80'..'\u0BFF' } -> Language.Tamil
                text.any { it in '\u0D00'..'\u0D7F' } -> Language.Malayalam
                text.any { it in 'a'..'z' || it in 'A'..'Z' } -> Language.English
                else -> return reading
            }
            if (reading.language == language) return reading
            return when (language) {
                Language.Tamil -> Tamil
                Language.Malayalam -> Malayalam
                Language.English -> English
            }
        }
    }
}

/** "16", "16–18", "16–18, 21". */
fun verseRanges(verses: Collection<Int>): String {
    val sorted = verses.sorted()
    val runs = mutableListOf<IntRange>()
    sorted.forEach { v -> if (runs.isNotEmpty() && runs.last().last == v - 1) runs[runs.lastIndex] = runs.last().first..v else runs += v..v }
    return runs.joinToString(", ") { if (it.first == it.last) "${it.first}" else "${it.first}–${it.last}" }
}
