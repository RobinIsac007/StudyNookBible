package com.studynookbible.core.domain.search

/** Turns a typed word into the text to look for in verses, which are searched by substring. */
object QueryTerms {
    /**
     * The part of an English word shared by its forms, so "worried" and "worries" find "worry", and "loved" finds "loving".
     * Other scripts, and words under five letters, are kept as typed: Tamil and Malayalam roots already lead the word.
     */
    fun stem(word: String): String {
        val w = word.lowercase()
        if (w.length < 5 || !w.all { it in 'a'..'z' }) return w
        return when {
            w.endsWith("ies") || w.endsWith("ied") -> w.dropLast(3)
            w.endsWith("ing") && w.length > 5 -> w.dropLast(3)
            w.endsWith("ed") -> w.dropLast(2)
            w.endsWith("s") && !w.endsWith("ss") -> stem(w.dropLast(1))
            w.endsWith("y") && w[w.length - 2] !in "aeiou" -> w.dropLast(1)
            w.endsWith("e") -> w.dropLast(1)
            else -> w
        }
    }

    /** Words the English Bibles use for the same idea, for answering questions ("worry" → "anxious"). */
    fun related(word: String): List<String> = Related[stem(word)].orEmpty()

    private val Related: Map<String, List<String>> = listOf(
        "worry" to listOf("anxious", "anxiety"),
        "anxiety" to listOf("anxious", "worry"),
        "fear" to listOf("afraid", "dread", "terror"),
        "anger" to listOf("wrath", "angry", "fury"),
        "forgive" to listOf("pardon", "forgiveness"),
        "grace" to listOf("favor", "mercy", "kindness"),
        "mercy" to listOf("compassion", "lovingkindness", "grace"),
        "sin" to listOf("transgression", "iniquity", "trespass"),
        "joy" to listOf("rejoice", "glad", "gladness"),
        "happy" to listOf("blessed", "joy", "glad"),
        "peace" to listOf("rest", "quiet"),
        "hope" to listOf("trust", "wait"),
        "faith" to listOf("believe", "trust", "faithful"),
        "salvation" to listOf("save", "deliver", "redeem"),
        "money" to listOf("wealth", "riches", "treasure"),
        "sad" to listOf("sorrow", "grief", "mourn", "weep"),
        "pray" to listOf("prayer", "intercede", "supplication"),
        "death" to listOf("die", "dead", "grave"),
        "heaven" to listOf("kingdom", "paradise"),
        "sick" to listOf("heal", "disease", "infirmity"),
        "strength" to listOf("strong", "power", "might"),
        "patience" to listOf("endure", "perseverance", "longsuffering"),
        "pride" to listOf("proud", "arrogant", "haughty"),
        "lonely" to listOf("alone", "forsaken"),
        "tired" to listOf("weary", "rest"),
        "marriage" to listOf("wife", "husband", "married"),
        "children" to listOf("child", "son", "daughter"),
        "humble" to listOf("humility", "lowly", "meek"),
        "love" to listOf("lovingkindness", "charity", "beloved"),
    ).associate { (word, others) -> stem(word) to others }
}
