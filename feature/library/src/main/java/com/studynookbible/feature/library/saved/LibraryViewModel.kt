package com.studynookbible.feature.library.saved

import androidx.lifecycle.viewModelScope
import com.studynookbible.core.domain.BibleRepository
import com.studynookbible.core.domain.PersonalRepository
import com.studynookbible.core.domain.PhaseRepository
import com.studynookbible.core.domain.SavedPassage
import com.studynookbible.core.domain.UserNote
import com.studynookbible.core.ui.MviViewModel
import com.studynookbible.feature.library.R
import com.studynookbible.feature.library.References
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

@HiltViewModel
internal class LibraryViewModel @Inject constructor(
    private val bible: BibleRepository,
    private val personal: PersonalRepository,
    private val phase: PhaseRepository,
) : MviViewModel<LibraryState, LibraryIntent, LibraryEffect>(LibraryState()) {

    private val references = References(bible)
    private val texts = mutableMapOf<String, String>()
    /** The last thing deleted, kept until the next delete so it can be put back. */
    private var lastDeleted: Any? = null

    init {
        viewModelScope.launch {
            combine(personal.savedPassages(), phase.notes(), ::Pair).collectLatest { (saved, notes) ->
                val items = saved.sortedByDescending { it.createdAt }.map { item(it) }
                val noteItems = notes.sortedByDescending { it.updatedAt }.map {
                    NoteItem(it, references.label(it.translationId, it.bookId, it.chapter, it.verse))
                }
                setState {
                    val highlights = items.filter { it.saved.kind == HIGHLIGHT }
                    copy(
                        isLoading = false,
                        highlights = highlights,
                        bookmarks = items.filter { it.saved.kind == BOOKMARK },
                        notes = noteItems,
                        color = color?.takeIf { c -> highlights.any { it.saved.color == c } },
                    )
                }
            }
        }
    }

    override fun onIntent(intent: LibraryIntent) {
        when (intent) {
            is LibraryIntent.SelectTab -> setState { copy(tab = intent.tab) }
            is LibraryIntent.FilterColor -> setState { copy(color = intent.color.takeIf { it != color }) }
            is LibraryIntent.Delete -> viewModelScope.launch {
                personal.deleteSaved(intent.item.id)
                lastDeleted = intent.item
                sendEffect(LibraryEffect.Deleted(if (intent.item.kind == HIGHLIGHT) R.string.library_highlight_removed else R.string.library_bookmark_removed))
            }
            is LibraryIntent.DeleteNote -> viewModelScope.launch {
                phase.deleteNote(intent.note.id)
                lastDeleted = intent.note
                sendEffect(LibraryEffect.Deleted(R.string.library_note_deleted))
            }
            LibraryIntent.Undo -> viewModelScope.launch {
                when (val item = lastDeleted) {
                    is SavedPassage -> personal.restoreSaved(item)
                    is UserNote -> phase.saveNote(item)
                }
                lastDeleted = null
            }
        }
    }

    private suspend fun item(saved: SavedPassage): SavedItem {
        val key = "${saved.translationId}:${saved.bookId}:${saved.chapter}:${saved.verse}"
        val text = texts.getOrPut(key) { bible.verse(saved.translationId, saved.bookId, saved.chapter, saved.verse)?.text.orEmpty() }
        return SavedItem(saved, references.label(saved.translationId, saved.bookId, saved.chapter, saved.verse), text)
    }

    private companion object {
        const val HIGHLIGHT = "highlight"
        const val BOOKMARK = "bookmark"
    }
}
