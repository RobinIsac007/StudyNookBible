package com.studynookbible.feature.search

import androidx.lifecycle.viewModelScope
import com.studynookbible.core.domain.BibleRepository
import com.studynookbible.core.domain.Book
import com.studynookbible.core.domain.Canon
import com.studynookbible.core.domain.Edition
import com.studynookbible.core.domain.PersonalRepository
import com.studynookbible.core.ui.MviViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@HiltViewModel
internal class SearchViewModel @Inject constructor(
    private val bible: BibleRepository,
    private val personal: PersonalRepository,
) : MviViewModel<SearchState, SearchIntent, SearchEffect>(SearchState()) {

    private var books: Map<String, Book> = emptyMap()
    private var search: Job? = null

    /** The edition being read, which searches start in. */
    private var reading = Edition.English
    private var picked = false

    init {
        viewModelScope.launch {
            val available = Edition.entries.filter { it.canon == Canon.Protestant || bible.books(it.id).isNotEmpty() }
            val reading = Edition.of(personal.readingPosition().first()?.translationId)?.takeIf { it in available }
            this@SearchViewModel.reading = reading ?: Edition.English
            setEdition(this@SearchViewModel.reading, available)
        }
        viewModelScope.launch { personal.recentSearches().collect { setState { copy(recent = it) } } }
    }

    override fun onIntent(intent: SearchIntent) {
        when (intent) {
            is SearchIntent.QueryChanged -> {
                setState { copy(query = intent.text) }
                viewModelScope.launch {
                    followLanguage(intent.text)
                    run(debounce = true)
                }
            }
            SearchIntent.Submit -> {
                run(debounce = false)
                remember(state.value.query)
            }
            is SearchIntent.UseRecent -> {
                setState { copy(query = intent.query) }
                viewModelScope.launch {
                    followLanguage(intent.query)
                    run(debounce = false)
                }
            }
            SearchIntent.ClearRecent -> viewModelScope.launch { personal.clearRecentSearches() }
            is SearchIntent.SetEdition -> viewModelScope.launch {
                picked = true
                setEdition(intent.edition, state.value.editions)
                run(debounce = false)
            }
            is SearchIntent.SetTestament -> {
                setState { copy(testament = intent.testament) }
                run(debounce = false)
            }
            SearchIntent.OpenReference -> state.value.reference?.let { open(it.bookId, it.chapter, it.verse) }
            is SearchIntent.OpenHit -> open(intent.hit.bookId, intent.hit.chapter, intent.hit.verse)
        }
    }

    /**
     * Words are searched in the Bible of the language they are typed in, until an edition is picked by hand.
     * References ("jn 3:16") keep the reading edition, since they name a place rather than words.
     */
    private suspend fun followLanguage(text: String) {
        if (picked || text.any(Char::isDigit)) return
        val wanted = Edition.forText(text, reading)
        if (wanted != state.value.edition && wanted in state.value.editions) setEdition(wanted, state.value.editions)
    }

    private suspend fun setEdition(edition: Edition, available: List<Edition>) {
        books = bible.books(edition.id).associateBy(Book::id)
        setState { copy(edition = edition, editions = available) }
    }

    private fun open(bookId: String, chapter: Int, verse: Int) {
        remember(state.value.query)
        sendEffect(SearchEffect.Open(bookId, chapter, verse, state.value.edition.id))
    }

    private fun remember(query: String) {
        if (query.isNotBlank()) viewModelScope.launch { personal.addRecentSearch(query) }
    }

    private fun run(debounce: Boolean) {
        search?.cancel()
        val query = state.value.query.trim().replace(Whitespace, " ")
        if (query.length < MinLength) {
            setState { copy(isSearching = false, searched = null, reference = null, results = emptyList(), total = 0) }
            return
        }
        search = viewModelScope.launch {
            if (debounce) delay(DebounceMillis)
            setState { copy(isSearching = true) }
            val edition = state.value.edition
            val reference = bible.reference(query)?.let { ref ->
                val book = books[ref.bookId] ?: return@let null
                val verse = ref.verse ?: 1
                val preview = bible.verse(edition.id, ref.bookId, ref.chapter, verse)?.text ?: return@let null
                val label = buildString {
                    append(edition.bookName(book)).append(' ').append(ref.chapter)
                    ref.verse?.let { append(':').append(it) }
                    ref.endVerse?.let { append('–').append(it) }
                }
                ReferenceMatch(ref.bookId, ref.chapter, verse, label, preview)
            }
            val found = bible.searchText(query, edition.id, state.value.testament.code)
            val grouped = found.passages.groupBy { it.book.id }.map { (_, passages) ->
                BookResults(edition.bookName(passages.first().book), passages.map { SearchHit(it.book.id, it.chapter, it.verse, it.text) })
            }
            setState { copy(isSearching = false, searched = query, reference = reference, results = grouped, total = found.total) }
        }
    }

    private companion object {
        const val MinLength = 2
        const val DebounceMillis = 300L
        val Whitespace = Regex("""\s+""")
    }
}
