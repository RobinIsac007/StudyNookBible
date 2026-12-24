package com.studynookbible.feature.search

import com.studynookbible.core.domain.search.QueryTerms
import com.studynookbible.core.domain.Edition

internal enum class Testament(val code: String?) { All(null), Old("OT"), New("NT") }

/** The passage the query names, with the first verse to preview it. */
internal data class ReferenceMatch(val bookId: String, val chapter: Int, val verse: Int, val label: String, val preview: String)

internal data class SearchHit(val bookId: String, val chapter: Int, val verse: Int, val text: String)

internal data class BookResults(val name: String, val hits: List<SearchHit>)

internal data class SearchState(
    val query: String = "",
    val edition: Edition = Edition.English,
    val editions: List<Edition> = emptyList(),
    val testament: Testament = Testament.All,
    val isSearching: Boolean = false,
    /** The query the results below belong to; null before the first search. */
    val searched: String? = null,
    val reference: ReferenceMatch? = null,
    val results: List<BookResults> = emptyList(),
    val total: Int = 0,
    val recent: List<String> = emptyList(),
) {
    val shown: Int get() = results.sumOf { it.hits.size }

    /** What to mark in each result: the shared part of each searched word's forms. */
    val terms: List<String> get() = searched?.split(' ')?.filter(String::isNotBlank)?.map(QueryTerms::stem).orEmpty()
}

internal sealed interface SearchIntent {
    data class QueryChanged(val text: String) : SearchIntent
    data object Submit : SearchIntent
    data class UseRecent(val query: String) : SearchIntent
    data object ClearRecent : SearchIntent
    data class SetEdition(val edition: Edition) : SearchIntent
    data class SetTestament(val testament: Testament) : SearchIntent
    data object OpenReference : SearchIntent
    data class OpenHit(val hit: SearchHit) : SearchIntent
}

internal sealed interface SearchEffect {
    data class Open(val bookId: String, val chapter: Int, val verse: Int, val edition: String) : SearchEffect
}
