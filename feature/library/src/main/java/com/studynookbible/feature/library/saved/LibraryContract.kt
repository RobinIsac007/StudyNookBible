package com.studynookbible.feature.library.saved

import androidx.annotation.StringRes
import com.studynookbible.core.domain.SavedPassage
import com.studynookbible.core.domain.UserNote

internal enum class LibraryTab { Highlights, Bookmarks, Notes }

internal data class SavedItem(val saved: SavedPassage, val reference: String, val text: String)

internal data class NoteItem(val note: UserNote, val reference: String)

internal data class LibraryState(
    val isLoading: Boolean = true,
    val tab: LibraryTab = LibraryTab.Highlights,
    /** Shows only highlights of this colour; null shows all. */
    val color: Int? = null,
    val highlights: List<SavedItem> = emptyList(),
    val bookmarks: List<SavedItem> = emptyList(),
    val notes: List<NoteItem> = emptyList(),
) {
    val colors: List<Int> get() = highlights.map { it.saved.color }.distinct()
    val shownHighlights: List<SavedItem> get() = color?.let { c -> highlights.filter { it.saved.color == c } } ?: highlights
}

internal sealed interface LibraryIntent {
    data class SelectTab(val tab: LibraryTab) : LibraryIntent
    data class FilterColor(val color: Int?) : LibraryIntent
    data class Delete(val item: SavedPassage) : LibraryIntent
    data class DeleteNote(val note: UserNote) : LibraryIntent
    data object Undo : LibraryIntent
}

internal sealed interface LibraryEffect {
    /** Something was deleted; the screen offers Undo. */
    data class Deleted(@StringRes val message: Int) : LibraryEffect
}
