package com.studynookbible.feature

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.studynookbible.core.domain.BibleRepository
import com.studynookbible.core.domain.Book
import com.studynookbible.core.domain.PersonalRepository
import com.studynookbible.core.domain.PhaseRepository
import com.studynookbible.core.domain.ReadingMode
import com.studynookbible.core.domain.ReadingPosition
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What Home, Me and Ask share: the reading position, kept by the reader. */
data class BibleUiState(
    val books: List<Book> = emptyList(),
    val editionBooks: Map<String, List<Book>> = emptyMap(),
    val position: ReadingPosition? = null,
    /** Nothing read yet; the reading position alone cannot tell, as onboarding saves the chosen Bible in it. */
    val firstVisit: Boolean = false,
) {
    val translationId: String get() = position?.translationId ?: "tamtcv"
    val bookId: String get() = position?.bookId ?: "JHN"
    val chapter: Int get() = position?.chapter ?: 1
    val mode: ReadingMode
        get() = when (translationId) {
            "engwebp" -> ReadingMode.English
            "mal1910" -> ReadingMode.Malayalam
            else -> ReadingMode.entries.firstOrNull { it.editionId == translationId } ?: ReadingMode.Tamil
        }
    val readerBooks: List<Book>
        get() = mode.editionId?.let(editionBooks::get).orEmpty().ifEmpty { books }

    fun hasEdition(mode: ReadingMode): Boolean =
        mode.editionId?.let(editionBooks::get)?.isNotEmpty() == true
}

@HiltViewModel
class BibleViewModel @Inject constructor(
    private val bible: BibleRepository,
    private val personal: PersonalRepository,
    private val phase: PhaseRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(BibleUiState())
    val state: StateFlow<BibleUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val books = bible.books()
            val editionBooks = ReadingMode.entries.mapNotNull { it.editionId }.associateWith { bible.books(it) }
            _state.update { it.copy(books = books, editionBooks = editionBooks) }
        }
        viewModelScope.launch { personal.readingPosition().collect { p -> _state.update { it.copy(position = p) } } }
        viewModelScope.launch { phase.history().collect { h -> _state.update { it.copy(firstVisit = h.isEmpty()) } } }
    }

    /** Reads on in another language from the same place; the reader picks it up from the saved position. */
    fun setMode(mode: ReadingMode) {
        val s = _state.value
        val translation = mode.editionId ?: when (mode) {
            ReadingMode.English -> "engwebp"
            ReadingMode.Malayalam -> "mal1910"
            else -> "tamtcv"
        }
        viewModelScope.launch {
            personal.saveReadingPosition(ReadingPosition(translation, s.bookId, s.chapter, s.position?.verse ?: 1, 0))
        }
    }
}
