package com.studynookbible.feature.reader

import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.clickable
import com.studynookbible.core.domain.Edition
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SheetState
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.studynookbible.core.designsystem.AppIcon
import com.studynookbible.core.designsystem.Icon
import com.studynookbible.core.designsystem.readingLineHeight
import com.studynookbible.core.domain.AppTheme
import com.studynookbible.core.domain.ReadingPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** Book, then chapter (which opens it), then an optional verse. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PickerSheet(state: ReaderState, onOpen: (String, Int, Int) -> Unit, onDismiss: () -> Unit) {
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    var book by rememberSaveable { mutableStateOf<String?>(null) }
    var chapter by rememberSaveable { mutableStateOf<Int?>(null) }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet) {
        val chosenBook = book
        val chosenChapter = chapter
        val current = state.current
        when {
            chosenBook == null -> BookGrid(state) { book = it }
            chosenChapter == null -> {
                val count = state.chapters.count { it.ref.bookId == chosenBook }
                NumberGrid(
                    title = state.bookName(chosenBook),
                    subtitle = stringResource(R.string.picker_chapter),
                    count = count,
                    selected = current?.takeIf { it.bookId == chosenBook }?.chapter,
                    onBack = { book = null },
                    onPick = { chapter = it; onOpen(chosenBook, it, 1) },
                )
            }
            else -> NumberGrid(
                title = "${state.bookName(chosenBook)} $chosenChapter",
                subtitle = stringResource(R.string.picker_verse),
                count = state.chapters.firstOrNull { it.ref.bookId == chosenBook && it.ref.chapter == chosenChapter }?.verses ?: 0,
                selected = null,
                onBack = { chapter = null },
                onPick = { onOpen(chosenBook, chosenChapter, it); scope.close(sheet, onDismiss) },
                footer = { TextButton(onClick = { scope.close(sheet, onDismiss) }) { Text(stringResource(R.string.picker_read_from_start)) } },
            )
        }
    }
}

@Composable
private fun BookGrid(state: ReaderState, onPick: (String) -> Unit) {
    val readable = state.chapters.mapTo(HashSet()) { it.ref.bookId }
    val books = state.books.filter { it.id in readable }
    val groups = books.groupBy { it.testament }
    // Open at the current book's testament (each group is a heading plus its books).
    val grid = rememberLazyGridState(
        initialFirstVisibleItemIndex = groups.entries.takeWhile { (_, group) -> group.none { it.id == state.current?.bookId } }
            .sumOf { (_, group) -> group.size + 1 }.takeIf { it < books.size + groups.size } ?: 0,
    )
    LazyVerticalGrid(
        state = grid,
        columns = GridCells.Adaptive(108.dp),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        groups.forEach { (testament, group) ->
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    stringResource(if (testament == "NT") R.string.picker_new_testament else R.string.picker_old_testament),
                    Modifier.padding(top = 8.dp, start = 4.dp),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            items(group, key = { it.id }) { book ->
                val selected = book.id == state.current?.bookId
                Surface(
                    onClick = { onPick(book.id) },
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                ) {
                    Text(
                        state.edition.bookName(book),
                        Modifier.padding(horizontal = 8.dp, vertical = 12.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                    )
                }
            }
        }
    }
}

@Composable
private fun NumberGrid(
    title: String,
    subtitle: String,
    count: Int,
    selected: Int?,
    onBack: () -> Unit,
    onPick: (Int) -> Unit,
    footer: @Composable () -> Unit = {},
) {
    Column {
        Row(Modifier.padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(AppIcon.ArrowBack, stringResource(R.string.picker_back)) }
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            footer()
        }
        LazyVerticalGrid(
            columns = GridCells.Adaptive(56.dp),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items((1..count).toList()) { number ->
                val isSelected = number == selected
                Surface(
                    onClick = { onPick(number) },
                    shape = CircleShape,
                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.height(52.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) { Text(number.toString(), style = MaterialTheme.typography.titleSmall) }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun EditionSheet(state: ReaderState, onIntent: (ReaderIntent) -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 28.dp)) {
            SheetTitle(stringResource(R.string.editions_read_in))
            state.available.forEach { edition ->
                EditionRow(edition, Modifier.selectable(edition == state.edition, role = Role.RadioButton) { onIntent(ReaderIntent.SetEdition(edition)) }) {
                    RadioButton(selected = edition == state.edition, onClick = null)
                }
            }
            val others = state.available.filter { it.canon == state.edition.canon && it != state.edition }
            if (others.isNotEmpty()) {
                SheetTitle(stringResource(R.string.editions_alongside), Modifier.padding(top = 20.dp))
                Text(stringResource(R.string.editions_alongside_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                others.forEach { edition ->
                    val on = edition in state.parallel
                    EditionRow(edition, Modifier.toggleable(on, role = Role.Checkbox) { onIntent(ReaderIntent.ToggleParallel(edition)) }) {
                        Checkbox(checked = on, onCheckedChange = null)
                    }
                }
                if (state.parallel.isNotEmpty()) {
                    val options = listOf(false to R.string.editions_layout_under, true to R.string.editions_layout_columns)
                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(top = 12.dp)) {
                        options.forEachIndexed { i, (columns, label) ->
                            SegmentedButton(
                                selected = state.preferences.parallelColumns == columns,
                                onClick = { onIntent(ReaderIntent.SetColumns(columns)) },
                                shape = SegmentedButtonDefaults.itemShape(i, options.size),
                            ) { Text(stringResource(label)) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EditionRow(edition: Edition, modifier: Modifier, control: @Composable () -> Unit) {
    Row(modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        control()
        Column(Modifier.padding(start = 12.dp)) {
            Text(edition.label, style = MaterialTheme.typography.titleSmall)
            Text(edition.title, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TextSheet(preferences: ReadingPreferences, onIntent: (ReaderIntent) -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 28.dp)) {
            Text(
                stringResource(R.string.text_preview),
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontSize = preferences.fontSize.sp,
                    lineHeight = readingLineHeight(preferences.fontSize, preferences.lineSpacing),
                ),
            )
            val sizes = ReadingPreferences.FontSizeRange
            SliderRow(stringResource(R.string.text_size), preferences.fontSize, sizes) { onIntent(ReaderIntent.SetFontSize(it)) }
            SliderRow(stringResource(R.string.text_spacing), preferences.lineSpacing, ReadingPreferences.LineSpacingRange) { onIntent(ReaderIntent.SetLineSpacing(it)) }
            SheetTitle(stringResource(R.string.text_theme), Modifier.padding(top = 12.dp, bottom = 8.dp))
            val themes = listOf(
                AppTheme.System to R.string.theme_system,
                AppTheme.Light to R.string.theme_light,
                AppTheme.Sepia to R.string.theme_sepia,
                AppTheme.Dark to R.string.theme_dark,
            )
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                themes.forEachIndexed { i, (theme, label) ->
                    SegmentedButton(
                        selected = preferences.theme == theme,
                        onClick = { onIntent(ReaderIntent.SetTheme(theme)) },
                        shape = SegmentedButtonDefaults.itemShape(i, themes.size),
                        icon = {},
                    ) { Text(stringResource(label), maxLines = 1) }
                }
            }
        }
    }
}

@Composable
private fun SliderRow(label: String, value: Int, range: IntRange, onChange: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
        Text(value.toString(), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
    }
    Slider(
        value = value.toFloat(),
        onValueChange = { if (it.roundToInt() != value) onChange(it.roundToInt()) },
        valueRange = range.first.toFloat()..range.last.toFloat(),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CompareSheet(comparison: Comparison, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(comparison.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            comparison.readings.forEach { (edition, text) ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(edition.title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    Text(text, style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RelatedSheet(related: Related, onOpen: (RelatedPassage) -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 28.dp)) {
            Text(
                stringResource(R.string.reader_related_title, related.title),
                Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )
            if (related.passages.isEmpty()) {
                Text(stringResource(R.string.reader_related_none), Modifier.padding(20.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            related.passages.forEach { passage ->
                Column(
                    Modifier.fillMaxWidth().clickable { onOpen(passage) }.padding(horizontal = 20.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(passage.label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    Text(passage.text, style = MaterialTheme.typography.bodyLarge, maxLines = 3, overflow = TextOverflow.Ellipsis)
                }
            }
            Text(
                stringResource(R.string.reader_related_source),
                Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SheetTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier.padding(bottom = 4.dp), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
}

@OptIn(ExperimentalMaterial3Api::class)
private fun CoroutineScope.close(sheet: SheetState, onDismiss: () -> Unit) {
    launch { sheet.hide() }.invokeOnCompletion { onDismiss() }
}
