package com.studynookbible.feature.library.note

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.studynookbible.core.domain.BibleRepository
import com.studynookbible.core.domain.PhaseRepository
import com.studynookbible.core.domain.UserNote
import com.studynookbible.core.ui.MviViewModel
import com.studynookbible.feature.library.NoteRoute
import com.studynookbible.feature.library.References
import dagger.hilt.android.lifecycle.HiltViewModel
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Edits the note [NoteRoute.noteId], or the note on the route's verse (a new one if it has none). */
@HiltViewModel
internal class NoteViewModel @Inject constructor(
    savedState: SavedStateHandle,
    private val bible: BibleRepository,
    private val phase: PhaseRepository,
) : MviViewModel<NoteState, NoteIntent, NoteEffect>(NoteState()) {

    private val noteId: String? = savedState[NoteRoute::noteId.name]
    private val edition: String = savedState[NoteRoute::edition.name] ?: ""
    private val bookId: String = savedState[NoteRoute::bookId.name] ?: ""
    private val chapter: Int = savedState[NoteRoute::chapter.name] ?: 0
    private val verse: Int = savedState[NoteRoute::verse.name] ?: 0

    private var note: UserNote? = null

    init {
        viewModelScope.launch {
            val notes = phase.notes().first()
            val found = if (noteId != null) notes.firstOrNull { it.id == noteId }
            else notes.firstOrNull { it.translationId == edition && it.bookId == bookId && it.chapter == chapter && it.verse == verse }
            val base = found ?: UserNote(UUID.randomUUID().toString(), edition, bookId, chapter, verse, "", "", "", 0)
            note = base
            val reference = References(bible).label(base.translationId, base.bookId, base.chapter, base.verse)
            val text = bible.verse(base.translationId, base.bookId, base.chapter, base.verse)?.text.orEmpty()
            setState {
                copy(
                    isLoading = false,
                    reference = reference,
                    verseText = text,
                    title = base.title,
                    body = base.body,
                    isNew = found == null,
                )
            }
        }
    }

    override fun onIntent(intent: NoteIntent) {
        when (intent) {
            is NoteIntent.TitleChanged -> setState { copy(title = intent.text) }
            is NoteIntent.BodyChanged -> setState { copy(body = intent.text) }
            NoteIntent.Close -> viewModelScope.launch {
                save()
                sendEffect(NoteEffect.Closed)
            }
            NoteIntent.Delete -> setState { copy(confirmingDelete = true) }
            NoteIntent.CancelDelete -> setState { copy(confirmingDelete = false) }
            NoteIntent.ConfirmDelete -> viewModelScope.launch {
                note?.let { phase.deleteNote(it.id) }
                note = null
                sendEffect(NoteEffect.Closed)
            }
            NoteIntent.OpenPassage -> viewModelScope.launch {
                val n = save() ?: note ?: return@launch
                sendEffect(NoteEffect.OpenPassage(n.bookId, n.chapter, n.verse, n.translationId))
            }
        }
    }

    /** Saves what changed and returns the note as stored. */
    private suspend fun save(): UserNote? {
        val current = note ?: return null
        val s = state.value
        val title = s.title.trim()
        val body = s.body.trim()
        if (title == current.title && body == current.body) return current
        if (title.isEmpty() && body.isEmpty()) {
            phase.deleteNote(current.id)
            return null
        }
        val updated = current.copy(title = title, body = body, updatedAt = System.currentTimeMillis())
        phase.saveNote(updated)
        note = updated
        return updated
    }
}
