package com.studynookbible.feature.library.note

internal data class NoteState(
    val isLoading: Boolean = true,
    val reference: String = "",
    val verseText: String = "",
    val title: String = "",
    val body: String = "",
    val isNew: Boolean = true,
    val confirmingDelete: Boolean = false,
)

internal sealed interface NoteIntent {
    data class TitleChanged(val text: String) : NoteIntent
    data class BodyChanged(val text: String) : NoteIntent
    /** Leaving the editor saves the note; an emptied note is removed. */
    data object Close : NoteIntent
    data object Delete : NoteIntent
    data object ConfirmDelete : NoteIntent
    data object CancelDelete : NoteIntent
    data object OpenPassage : NoteIntent
}

internal sealed interface NoteEffect {
    data object Closed : NoteEffect
    data class OpenPassage(val bookId: String, val chapter: Int, val verse: Int, val edition: String) : NoteEffect
}
