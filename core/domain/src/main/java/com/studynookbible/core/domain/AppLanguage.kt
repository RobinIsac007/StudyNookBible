package com.studynookbible.core.domain

/** The language of the app's own words (not the Bible text): a language tag, or null to follow the phone. */
interface AppLanguage {
    fun current(): String?
    fun set(tag: String?)

    companion object {
        /** The languages the app is translated into. */
        val Tags = listOf("en", "ta", "ml")
    }
}
