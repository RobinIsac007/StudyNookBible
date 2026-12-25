package com.studynookbible.feature.library.saved

import com.studynookbible.core.designsystem.CardPattern
import com.studynookbible.core.designsystem.cardPattern
import com.studynookbible.core.designsystem.readableWidth
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxDefaults
import androidx.compose.material3.SwipeToDismissBoxState
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.studynookbible.core.designsystem.AppIcon
import com.studynookbible.core.designsystem.Icon
import com.studynookbible.core.designsystem.Spacing
import com.studynookbible.core.domain.SavedPassage
import com.studynookbible.core.domain.UserNote
import com.studynookbible.feature.library.R
import java.text.DateFormat
import java.util.Date

@Composable
internal fun LibraryScreen(
    state: LibraryState,
    onIntent: (LibraryIntent) -> Unit,
    onOpenPassage: (bookId: String, chapter: Int, verse: Int, edition: String) -> Unit,
    onOpenNote: (noteId: String) -> Unit,
    onOpenHistory: () -> Unit,
) {
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).readableWidth()) {
        // The header carries the screen's one moving pattern; the list below stays plain.
        Column(Modifier.fillMaxWidth().cardPattern(CardPattern.Ribbon, MaterialTheme.colorScheme.primary.copy(alpha = 0.36f), animate = true)) {
            Row(Modifier.fillMaxWidth().padding(start = Spacing.xl, end = Spacing.s, top = Spacing.l), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.library_title), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                IconButton(onClick = onOpenHistory) { Icon(AppIcon.History, stringResource(R.string.history_title)) }
            }
            PrimaryTabRow(selectedTabIndex = state.tab.ordinal, containerColor = Color.Transparent) {
                LibraryTab.entries.forEach { tab ->
                    val count = when (tab) {
                        LibraryTab.Highlights -> state.highlights.size
                        LibraryTab.Bookmarks -> state.bookmarks.size
                        LibraryTab.Notes -> state.notes.size
                    }
                    Tab(
                        selected = state.tab == tab,
                        onClick = { onIntent(LibraryIntent.SelectTab(tab)) },
                        text = { Text(if (count > 0) "${stringResource(tab.title())} · $count" else stringResource(tab.title()), maxLines = 1) },
                    )
                }
            }
        }
        if (state.isLoading) return@Column
        when (state.tab) {
            LibraryTab.Highlights -> SavedList(
                items = state.shownHighlights,
                empty = R.string.library_empty_highlights,
                header = { if (state.colors.size > 1) ColorFilter(state.colors, state.color) { onIntent(LibraryIntent.FilterColor(it)) } },
                onOpen = { onOpenPassage(it.bookId, it.chapter, it.verse, it.translationId) },
                onDelete = { onIntent(LibraryIntent.Delete(it)) },
            )
            LibraryTab.Bookmarks -> SavedList(
                items = state.bookmarks,
                empty = R.string.library_empty_bookmarks,
                onOpen = { onOpenPassage(it.bookId, it.chapter, it.verse, it.translationId) },
                onDelete = { onIntent(LibraryIntent.Delete(it)) },
            )
            LibraryTab.Notes -> NoteList(state.notes, onOpen = onOpenNote, onDelete = { onIntent(LibraryIntent.DeleteNote(it)) })
        }
    }
}

@Composable
private fun SavedList(
    items: List<SavedItem>,
    @StringRes empty: Int,
    header: @Composable () -> Unit = {},
    onOpen: (SavedPassage) -> Unit,
    onDelete: (SavedPassage) -> Unit,
) {
    LazyColumn(contentPadding = PaddingValues(Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        item { header() }
        if (items.isEmpty()) item { Empty(empty) }
        items(items, key = { it.saved.id }) { item ->
            Deletable(onDelete = { onDelete(item.saved) }) {
                Surface(onClick = { onOpen(item.saved) }, shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface) {
                    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                        val mark = if (item.saved.kind == "highlight") Color(item.saved.color) else MaterialTheme.colorScheme.primary
                        Box(Modifier.width(5.dp).fillMaxHeight().background(mark))
                        Column(Modifier.padding(Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                            Text(item.reference, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                            Text(item.text, style = MaterialTheme.typography.bodyLarge, maxLines = 4, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NoteList(notes: List<NoteItem>, onOpen: (String) -> Unit, onDelete: (UserNote) -> Unit) {
    val dates = DateFormat.getDateInstance(DateFormat.MEDIUM)
    LazyColumn(contentPadding = PaddingValues(Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        if (notes.isEmpty()) item { Empty(R.string.library_empty_notes) }
        items(notes, key = { it.note.id }) { item ->
            Deletable(onDelete = { onDelete(item.note) }) {
                Surface(onClick = { onOpen(item.note.id) }, shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface) {
                    Column(Modifier.fillMaxWidth().padding(Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(item.reference, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
                            Text(dates.format(Date(item.note.updatedAt)), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (item.note.title.isNotBlank()) Text(item.note.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(item.note.body, style = MaterialTheme.typography.bodyMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

/**
 * Swiping the row away either way deletes it, once; the screen then offers Undo.
 * The swipe state is not saved: a saved one would bring a row put back by Undo in swiped away,
 * and SwipeToDismissBox calls onDismiss again on every recomposition while a row is swiped away.
 */
@Composable
private fun Deletable(onDelete: () -> Unit, content: @Composable () -> Unit) {
    val threshold = SwipeToDismissBoxDefaults.positionalThreshold
    val state = remember { SwipeToDismissBoxState(SwipeToDismissBoxValue.Settled, threshold) }
    var deleted by remember { mutableStateOf(false) }
    SwipeToDismissBox(
        state = state,
        backgroundContent = {
            val start = state.dismissDirection == SwipeToDismissBoxValue.StartToEnd
            Box(
                Modifier.fillMaxSize().clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.errorContainer).padding(horizontal = Spacing.xl),
                contentAlignment = if (start) Alignment.CenterStart else Alignment.CenterEnd,
            ) {
                Icon(AppIcon.Delete, stringResource(R.string.library_delete), tint = MaterialTheme.colorScheme.onErrorContainer)
            }
        },
        onDismiss = {
            if (!deleted) {
                deleted = true
                onDelete()
            }
        },
        content = { content() },
    )
}

@Composable
private fun ColorFilter(colors: List<Int>, selected: Int?, onSelect: (Int?) -> Unit) {
    Row(Modifier.padding(bottom = Spacing.s), horizontalArrangement = Arrangement.spacedBy(Spacing.m), verticalAlignment = Alignment.CenterVertically) {
        FilterChip(selected = selected == null, onClick = { onSelect(null) }, label = { Text(stringResource(R.string.library_all_colours)) })
        val description = stringResource(R.string.library_colour)
        colors.forEach { color ->
            Box(
                Modifier.size(28.dp).clip(CircleShape).background(Color(color))
                    .border(if (color == selected) 3.dp else 0.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                    .semantics { contentDescription = description }
                    .clickable { onSelect(color) },
            )
        }
    }
}

@Composable
private fun Empty(@StringRes text: Int) {
    Text(
        stringResource(text),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.fillMaxWidth().padding(vertical = Spacing.xxl, horizontal = Spacing.l),
    )
}

private fun LibraryTab.title() = when (this) {
    LibraryTab.Highlights -> R.string.library_highlights
    LibraryTab.Bookmarks -> R.string.library_bookmarks
    LibraryTab.Notes -> R.string.library_notes
}
