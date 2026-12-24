package com.studynookbible.core.domain.reference

import com.studynookbible.core.domain.Book
import java.util.Locale

/** A typed reference: a book and chapter, with an optional verse or verse range. */
data class PassageReference(val bookId: String, val chapter: Int, val verse: Int? = null, val endVerse: Int? = null)

/**
 * Reads references such as "John 3:16", "jn 3 16", "1 cor 13:4-7", "ஆதி 1", "ரோமர் 8:28" or "Ps 23".
 *
 * A book is found by its code, its English, Tamil or Malayalam name, a common English abbreviation,
 * or the start of any of those names (the first book in canonical order wins a shared start).
 */
class ReferenceParser(books: List<Book>) {
    private val ordered = books.sortedBy(Book::order)
    private val exact: Map<String, String> = buildMap {
        ordered.forEach { book ->
            names(book).forEach { putIfAbsent(it, book.id) }
        }
        EnglishAbbreviations.forEach { (abbreviation, id) -> if (ordered.any { it.id == id }) put(abbreviation, id) }
    }

    fun parse(query: String): PassageReference? {
        val match = Pattern.matchEntire(foldDigits(query).trim()) ?: return null
        val bookId = bookId(match.groupValues[1]) ?: return null
        val chapter = match.groupValues[2].toIntOrNull() ?: 1
        val verse = match.groupValues[3].toIntOrNull()
        val end = match.groupValues[4].toIntOrNull()?.takeIf { verse != null && it > verse }
        if (chapter < 1 || (verse != null && verse < 1)) return null
        return PassageReference(bookId, chapter, verse, end)
    }

    /** The book a name or abbreviation means, or null. */
    fun bookId(name: String): String? {
        val key = normalize(name)
        if (key.length < 2 && key.none(Char::isDigit)) return null
        exact[key]?.let { return it }
        if (key.length < 2 || key.all(Char::isDigit)) return null
        return ordered.firstOrNull { book -> names(book).any { it.startsWith(key) } }?.id
    }

    private fun names(book: Book) = listOf(book.id, book.englishName, book.tamilName, book.malayalamName)
        .filter(String::isNotBlank).map(::normalize)

    private companion object {
        /** Book, then chapter, then verse, separated by spaces, ":" or "."; then an optional "-" end verse. */
        val Pattern = Regex("""^(\d?\.?\s*[\p{L}\p{M}][\p{L}\p{M}\u200C\u200D.\s()]*?)\s*(?:(\d{1,3})(?:\s*[:.\s]\s*(\d{1,3})(?:\s*[-–]\s*(\d{1,3}))?)?)?$""")

        /** Tamil (௧) and Malayalam (൧) digits read as 1, 2, 3…; the Malayalam book names are numbered with them. */
        fun foldDigits(text: String) = buildString(text.length) {
            text.forEach { c ->
                append(
                    when (c) {
                        in '\u0BE6'..'\u0BEF' -> '0' + (c - '\u0BE6')
                        in '\u0D66'..'\u0D6F' -> '0' + (c - '\u0D66')
                        else -> c
                    }
                )
            }
        }

        fun normalize(name: String) = foldDigits(name).lowercase(Locale.ROOT)
            .replace(".", "")
            .replace(Regex("""^(i{1,3})\s+""")) { "${it.groupValues[1].length}" }
            .replace(Regex("""^(first|second|third)\s+""")) { (listOf("first", "second", "third").indexOf(it.groupValues[1]) + 1).toString() }
            .replace(Regex("""\s+"""), "")

        /** Common English abbreviations whose letters are not simply the start of the book's name. */
        val EnglishAbbreviations = mapOf(
            "gn" to "GEN", "ex" to "EXO", "lv" to "LEV", "nm" to "NUM", "dt" to "DEU", "jsh" to "JOS",
            "jg" to "JDG", "jdg" to "JDG", "rth" to "RUT", "1sm" to "1SA", "2sm" to "2SA", "1kgs" to "1KI", "2kgs" to "2KI",
            "ps" to "PSA", "psa" to "PSA", "pss" to "PSA", "pr" to "PRO", "prv" to "PRO", "qoh" to "ECC", "sos" to "SNG",
            "song" to "SNG", "songofsongs" to "SNG", "canticles" to "SNG", "is" to "ISA", "jr" to "JER", "ezk" to "EZK",
            "dn" to "DAN", "jl" to "JOL", "am" to "AMO", "ob" to "OBA", "jnh" to "JON", "mi" to "MIC", "na" to "NAM",
            "hb" to "HAB", "zp" to "ZEP", "hg" to "HAG", "zc" to "ZEC", "ml" to "MAL",
            "mt" to "MAT", "matt" to "MAT", "mk" to "MRK", "mrk" to "MRK", "lk" to "LUK", "jn" to "JHN", "jhn" to "JHN",
            "ac" to "ACT", "rm" to "ROM", "1cor" to "1CO", "2cor" to "2CO", "gl" to "GAL", "eph" to "EPH",
            "php" to "PHP", "phil" to "PHP", "pp" to "PHP", "col" to "COL", "1thess" to "1TH", "2thess" to "2TH",
            "1tm" to "1TI", "2tm" to "2TI", "ti" to "TIT", "phm" to "PHM", "phlm" to "PHM", "philem" to "PHM",
            "jas" to "JAS", "jm" to "JAS", "1pt" to "1PE", "2pt" to "2PE", "1jn" to "1JN", "2jn" to "2JN", "3jn" to "3JN",
            "jud" to "JUD", "jude" to "JUD", "rv" to "REV", "apocalypse" to "REV",
            "tb" to "TOB", "jdt" to "JDT", "ws" to "WIS", "wisdomofsolomon" to "WIS", "sir" to "SIR", "ecclesiasticus" to "SIR",
            "1mc" to "1MA", "2mc" to "2MA", "1macc" to "1MA", "2macc" to "2MA",
        )
    }
}
