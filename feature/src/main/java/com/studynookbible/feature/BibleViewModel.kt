package com.studynookbible.feature

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.studynookbible.core.domain.BibleRepository
import com.studynookbible.core.domain.Book
import com.studynookbible.core.domain.Passage
import com.studynookbible.core.domain.PersonalRepository
import com.studynookbible.core.domain.PhaseRepository
import com.studynookbible.core.domain.ReadingHistoryEntry
import com.studynookbible.core.domain.ReadingMode
import com.studynookbible.core.domain.ReadingPosition
import com.studynookbible.core.domain.ReadingPreferences
import com.studynookbible.core.domain.SavedPassage
import com.studynookbible.core.domain.Verse
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class BibleUiState(
    val books: List<Book> = emptyList(),
    val bookId: String = "JHN",
    val chapter: Int = 1,
    val verses: List<Verse> = emptyList(),
    val englishVerses: Map<Int, Verse> = emptyMap(),
    val malayalamVerses: Map<Int, Verse> = emptyMap(),
    val translationId: String = "tamtcv",
    val mode: ReadingMode = ReadingMode.Tamil,
    val saved: List<SavedPassage> = emptyList(),
    val position: ReadingPosition? = null,
    val query: String = "",
    val results: List<Passage> = emptyList(),
    val fontSize: Int = 20,
    val lineSpacing: Int = 8,
    val theme: String = "light",
    val activeTab: String = "Home"
)

@OptIn(FlowPreview::class)
@HiltViewModel
class BibleViewModel @Inject constructor(
    private val bible: BibleRepository,
    private val personal: PersonalRepository,
    private val phase: PhaseRepository
) : ViewModel() {
    private val _state = MutableStateFlow(BibleUiState())
    val state: StateFlow<BibleUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val books = bible.books()
            val start = books.firstOrNull { it.id == "JHN" } ?: books.first()
            _state.update { it.copy(books = books, bookId = start.id) }
            loadChapter()
        }
        viewModelScope.launch {
            personal.savedPassages().collect { saved -> _state.update { it.copy(saved = saved) } }
        }
        viewModelScope.launch {
            personal.readingPosition().collect { position ->
                _state.update { current ->
                    if (current.position == null && position != null) current.copy(
                        position = position,
                        bookId = position.bookId,
                        chapter = position.chapter,
                        translationId = position.translationId,
                        mode = when (position.translationId) { "engwebp" -> ReadingMode.English; "mal1910" -> ReadingMode.Malayalam; else -> ReadingMode.Tamil }
                    ) else current.copy(position = position)
                }
                if (position != null) loadChapter()
            }
        }
        viewModelScope.launch {
            personal.preferences().collect { prefs -> _state.update { it.copy(theme = prefs.theme, fontSize = prefs.fontSize, lineSpacing = prefs.lineSpacing) } }
        }
        viewModelScope.launch { _state.debounce(250).distinctUntilChanged { a, b -> a.query == b.query }.collect { s -> if (s.query.isNotBlank()) searchNow(s.query) } }
    }

    private suspend fun loadChapter() {
        val s = _state.value
        val primary = when (s.mode) { ReadingMode.English -> "engwebp"; ReadingMode.Malayalam -> "mal1910"; else -> "tamtcv" }
        val tamil = bible.chapter("tamtcv", s.bookId, s.chapter)
        val english = bible.chapter("engwebp", s.bookId, s.chapter).associateBy { it.verse }
        val malayalam = bible.chapter("mal1910", s.bookId, s.chapter).associateBy { it.verse }
        _state.update { it.copy(verses = if (s.mode == ReadingMode.SideBySide || s.mode == ReadingMode.Stacked) tamil else bible.chapter(primary, s.bookId, s.chapter), englishVerses = english, malayalamVerses = malayalam, translationId = primary) }
    }

    fun openReader(bookId: String? = null, chapter: Int? = null, verse: Int? = null, translationId: String? = null) {
        viewModelScope.launch {
            _state.update { current -> current.copy(
                bookId = bookId ?: current.bookId,
                chapter = chapter ?: current.chapter,
                activeTab = "Bible",
                mode = when (translationId) { "engwebp" -> ReadingMode.English; "mal1910" -> ReadingMode.Malayalam; "tamtcv" -> ReadingMode.Tamil; else -> current.mode }
            ) }
            loadChapter()
            if (verse != null) _state.update { it.copy(position = ReadingPosition(it.translationId, it.bookId, it.chapter, verse, 0)) }
            logHistory()
        }
    }
    fun setMode(mode: ReadingMode) { viewModelScope.launch { _state.update { it.copy(mode = mode) }; loadChapter(); logHistory() } }
    fun nextChapter() { viewModelScope.launch { val s = _state.value; val max = bible.chapterCount(s.bookId); _state.update { if (s.chapter < max) it.copy(chapter = s.chapter + 1) else { val next = s.books.getOrNull(s.books.indexOfFirst { b -> b.id == s.bookId } + 1); it.copy(bookId = next?.id ?: s.bookId, chapter = 1) } }; loadChapter(); logHistory() } }
    fun previousChapter() { viewModelScope.launch { val s = _state.value; if (s.chapter > 1) _state.update { it.copy(chapter = it.chapter - 1) } else { val i = s.books.indexOfFirst { it.id == s.bookId }; val previous = s.books.getOrNull(i - 1); if (previous != null) _state.update { it.copy(bookId = previous.id, chapter = bible.chapterCount(previous.id)) } }; loadChapter(); logHistory() } }
    private fun logHistory() { val s=_state.value; viewModelScope.launch { phase.recordHistory(ReadingHistoryEntry(java.util.UUID.randomUUID().toString(),s.translationId,s.bookId,s.chapter,s.position?.verse?:1,System.currentTimeMillis())) } }
    fun setQuery(value: String) { _state.update { it.copy(query = value) } }
    private suspend fun searchNow(query: String) { val results = bible.search(query); _state.update { it.copy(results = results) } }
    fun search() { viewModelScope.launch { searchNow(_state.value.query) } }
    fun openSearchResult(passage: Passage) = openReader(passage.book.id, passage.chapter, passage.verse, passage.translationId)
    fun toggleBookmark(verse: Int) { val s = _state.value; personal.toggleBookmark(s.translationId, s.bookId, s.chapter, verse) }
    fun setHighlight(verse: Int, color: Int?) { val s = _state.value; personal.setHighlight(s.translationId, s.bookId, s.chapter, verse, color) }
    fun removeSaved(item: SavedPassage) {
        if (item.kind == "bookmark") personal.toggleBookmark(item.translationId, item.bookId, item.chapter, item.verse)
        else personal.setHighlight(item.translationId, item.bookId, item.chapter, item.verse, null)
    }
    fun savePosition(verse: Int, offset: Int) { val s = _state.value; val position = ReadingPosition(s.translationId, s.bookId, s.chapter, verse, offset); _state.update { it.copy(position = position) }; viewModelScope.launch { personal.saveReadingPosition(position) } }
    fun setFontSize(size: Int) { _state.update { it.copy(fontSize = size.coerceIn(16, 34)) }; persistPreferences() }
    fun setLineSpacing(size: Int) { _state.update { it.copy(lineSpacing = size.coerceIn(0, 24)) }; persistPreferences() }
    fun setTheme(theme: String) { _state.update { it.copy(theme = theme) }; persistPreferences() }
    private fun persistPreferences() { val s = _state.value; viewModelScope.launch { personal.savePreferences(ReadingPreferences(s.theme,s.fontSize,s.lineSpacing)) } }
    fun setTab(tab: String) { _state.update { it.copy(activeTab = tab) } }
    fun currentBook() = _state.value.books.firstOrNull { it.id == _state.value.bookId }
}
