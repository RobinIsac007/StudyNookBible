package com.studynookbible.feature.reader

import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import com.studynookbible.core.designsystem.Motion
import com.studynookbible.core.designsystem.readableWidth
import com.studynookbible.core.designsystem.ReadableWidth
import com.studynookbible.core.domain.verseRanges
import com.studynookbible.core.domain.Edition
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.studynookbible.core.designsystem.AppIcon
import com.studynookbible.core.designsystem.Icon
import com.studynookbible.core.designsystem.readingLineHeight
import com.studynookbible.core.domain.ReadingPreferences
import com.studynookbible.core.domain.plan.PlanStep
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

/** Highlight colours (ARGB), drawn translucent behind the verse so they suit every theme. */
internal val HighlightColors = listOf(0xFFF5D76E, 0xFFA8D5A2, 0xFF9EC9F2, 0xFFF2A7C3).map { it.toInt() }

private enum class Sheet { Picker, Editions, Text }

@Composable
internal fun ReaderScreen(
    state: ReaderState,
    snackbar: SnackbarHostState,
    startWithPicker: Boolean,
    onIntent: (ReaderIntent) -> Unit,
    onSearch: () -> Unit,
) {
    var sheet by rememberSaveable { mutableStateOf(if (startWithPicker) Sheet.Picker else null) }
    var chrome by remember { mutableStateOf(true) }
    val hideOnScroll = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (available.y < -12f) chrome = false else if (available.y > 12f) chrome = true
                return Offset.Zero
            }
        }
    }
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(Modifier.fillMaxSize()) {
            AnimatedVisibility(
                chrome || state.selection.isNotEmpty() || state.listening != null,
                enter = expandVertically(Motion.spring()) + fadeIn(),
                exit = shrinkVertically(Motion.spring()) + fadeOut(),
            ) {
                TopBar(state, onPicker = { sheet = Sheet.Picker }, onEditions = { sheet = Sheet.Editions }, onText = { sheet = Sheet.Text }, onSearch = onSearch, onListen = { onIntent(ReaderIntent.Listen) })
            }
            Box(Modifier.weight(1f).nestedScroll(hideOnScroll)) {
                when {
                    state.failed -> Failed { onIntent(ReaderIntent.Retry) }
                    state.isLoading -> Loading()
                    else -> key(state.edition) { Pages(state, onIntent) }
                }
            }
            val step = state.planStep
            val listening = state.listening
            when {
                state.selection.isNotEmpty() -> SelectionBar(state, onIntent)
                listening != null -> ListenBar(state, listening, onIntent)
                step != null -> PlanBar(step) { onIntent(ReaderIntent.PlanDone) }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }
    when (sheet) {
        Sheet.Picker -> if (!state.isLoading) PickerSheet(state, onOpen = { book, chapter, verse -> onIntent(ReaderIntent.Open(book, chapter, verse)) }, onDismiss = { sheet = null })
        Sheet.Editions -> EditionSheet(state, onIntent, onDismiss = { sheet = null })
        Sheet.Text -> TextSheet(state.preferences, onIntent, onDismiss = { sheet = null })
        null -> Unit
    }
    state.comparison?.let { CompareSheet(it) { onIntent(ReaderIntent.CloseComparison) } }
    state.related?.let { RelatedSheet(it, onOpen = { p -> onIntent(ReaderIntent.OpenRelated(p)) }) { onIntent(ReaderIntent.CloseRelated) } }
    state.footnote?.let { FootnoteSheet(state, it) { onIntent(ReaderIntent.CloseFootnote) } }
    state.card?.let { VerseCardSheet(it, onShareText = { onIntent(ReaderIntent.ShareText) }, onDismiss = { onIntent(ReaderIntent.CloseCard) }) }
}

/**
 * The passage large on the left with the edition under it, each opening its own chooser, and round buttons for
 * search, listening and text settings on the right.
 */
@Composable
private fun TopBar(state: ReaderState, onPicker: () -> Unit, onEditions: () -> Unit, onText: () -> Unit, onSearch: () -> Unit, onListen: () -> Unit) {
    val choosePassage = stringResource(R.string.reader_choose_passage)
    val chooseEdition = stringResource(R.string.reader_choose_edition)
    Row(
        Modifier.fillMaxWidth().padding(start = 8.dp, end = 12.dp, top = 8.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Row(
                Modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onPicker).semantics { contentDescription = choosePassage }.padding(horizontal = 8.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    state.current?.let { "${state.bookName(it.bookId)} ${it.chapter}" }.orEmpty(),
                    Modifier.weight(1f, fill = false),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text("  ▾", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            val extra = state.parallel.size.takeIf { it > 0 }?.let { stringResource(R.string.reader_parallel_more, it) }.orEmpty()
            Text(
                "${state.edition.title}$extra  ▾",
                Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onEditions).semantics { contentDescription = chooseEdition }.padding(horizontal = 8.dp, vertical = 2.dp),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        BarButton(onSearch) { Icon(AppIcon.Search, stringResource(R.string.reader_search), Modifier.size(20.dp)) }
        if (state.listening == null) BarButton(onListen) { Icon(AppIcon.PlayArrow, stringResource(R.string.reader_listen), Modifier.size(22.dp)) }
        BarButton(onText) { Text(stringResource(R.string.reader_text_button), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold) }
    }
}

@Composable
private fun BarButton(onClick: () -> Unit, content: @Composable () -> Unit) {
    FilledTonalIconButton(
        onClick = onClick,
        modifier = Modifier.size(42.dp),
        colors = IconButtonDefaults.filledTonalIconButtonColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh, contentColor = MaterialTheme.colorScheme.onSurface),
    ) { content() }
}

@Composable
private fun Pages(state: ReaderState, onIntent: (ReaderIntent) -> Unit) {
    val pager = rememberPagerState(initialPage = state.page) { state.chapters.size }
    LaunchedEffect(pager) { snapshotFlow { pager.settledPage }.collect { onIntent(ReaderIntent.PageSettled(it)) } }
    LaunchedEffect(state.page) { if (pager.currentPage != state.page) pager.scrollToPage(state.page) }
    HorizontalPager(pager, Modifier.fillMaxSize(), key = { state.chapters[it].ref.key }) { page ->
        ChapterPage(state, page, isCurrent = page == state.page && pager.settledPage == page, onIntent)
    }
}

@Composable
private fun ChapterPage(state: ReaderState, page: Int, isCurrent: Boolean, onIntent: (ReaderIntent) -> Unit) {
    val lines = state.pages[page] ?: return Loading()
    val ref = state.chapters[page].ref
    val list = rememberLazyListState()
    val target = state.target
    LaunchedEffect(target, lines) {
        if (target?.page != page) return@LaunchedEffect
        list.scrollToItem(lines.indexOfFirst { it.number == target.verse }.takeIf { it > 0 }?.plus(1) ?: 0)
        onIntent(ReaderIntent.TargetHandled)
    }
    val speaking = state.listening?.verse.takeIf { isCurrent }
    // Follows the voice: brings the spoken verse into view when it is not already on screen.
    LaunchedEffect(speaking) {
        val index = lines.indexOfFirst { it.number == speaking }.takeIf { it >= 0 }?.plus(1) ?: return@LaunchedEffect
        val visible = list.layoutInfo.visibleItemsInfo
        val shown = visible.any { it.index == index && it.offset >= 0 && it.offset + it.size <= list.layoutInfo.viewportEndOffset }
        if (!shown) list.animateScrollToItem(index)
    }
    if (isCurrent) {
        LaunchedEffect(list, lines) {
            snapshotFlow { list.firstVisibleItemIndex }.collectLatest { index ->
                delay(500)
                onIntent(ReaderIntent.ScrolledTo(lines.getOrNull(index - 1)?.number ?: 1))
            }
        }
        // Staying at the last verse for two seconds counts as reading the chapter (for reading plans).
        val atEnd by remember(lines) { derivedStateOf { list.layoutInfo.visibleItemsInfo.any { it.index == lines.size } } }
        LaunchedEffect(atEnd) {
            if (!atEnd) return@LaunchedEffect
            delay(2_000)
            onIntent(ReaderIntent.ChapterEndReached)
        }
    }
    val marks = state.marks[ref.key].orEmpty()
    val next = state.chapters.getOrNull(page + 1)?.ref
    // On wide screens the text keeps a readable width (one per edition when they sit side by side).
    val columns = if (state.preferences.parallelColumns) 1 + state.parallel.size else 1
    LazyColumn(state = list, modifier = Modifier.fillMaxSize().readableWidth(ReadableWidth * columns), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp)) {
        item { ChapterHeading(state.bookName(ref.bookId), ref.chapter) }
        items(lines, key = { it.number }) { line ->
            VerseItem(
                line = line,
                mark = marks[line.number],
                selected = isCurrent && line.number in state.selection,
                speaking = line.number == speaking,
                onFootnote = { onIntent(ReaderIntent.ShowFootnote(it)) },
                preferences = state.preferences,
                parallel = state.parallel,
                onClick = { onIntent(ReaderIntent.ToggleVerse(line.number)) },
            )
        }
        if (next != null) item {
            TextButton(onClick = { onIntent(ReaderIntent.Open(next.bookId, next.chapter)) }, modifier = Modifier.fillMaxWidth().padding(top = 20.dp)) {
                Text(stringResource(R.string.reader_next_chapter, state.bookName(next.bookId), next.chapter))
            }
        }
    }
}

@Composable
private fun ChapterHeading(book: String, chapter: Int) {
    Column(Modifier.fillMaxWidth().padding(start = 6.dp, top = 12.dp, bottom = 14.dp)) {
        Text(book, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
        Text(chapter.toString(), style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun VerseItem(
    line: VerseLine,
    mark: VerseMark?,
    selected: Boolean,
    speaking: Boolean,
    onFootnote: (OpenFootnote) -> Unit,
    preferences: ReadingPreferences,
    parallel: List<Edition>,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val background = when {
        selected -> colors.primary.copy(alpha = .16f)
        speaking -> colors.tertiary.copy(alpha = .16f)
        mark?.highlight != null -> Color(mark.highlight).copy(alpha = .38f)
        else -> Color.Transparent
    }
    val size = preferences.fontSize
    val style = MaterialTheme.typography.bodyLarge.copy(fontSize = size.sp, lineHeight = readingLineHeight(size, preferences.lineSpacing))
    val sideStyle = style.copy(fontSize = (size - 3).sp, lineHeight = readingLineHeight(size - 3, preferences.lineSpacing), color = colors.onSurfaceVariant)
    val text = remember(line, colors.primary, size) {
        buildAnnotatedString {
            val superscript = SpanStyle(color = colors.primary, fontSize = (size * .6f).sp, fontWeight = FontWeight.Bold, baselineShift = BaselineShift.Superscript)
            withStyle(superscript) { append(line.number.toString()) }
            append("\u2009")
            // Footnote letters sit where the note belongs; tapping one opens it, tapping elsewhere selects the verse.
            var from = 0
            line.footnotes.forEachIndexed { i, note ->
                val at = note.position.coerceIn(from, line.text.length)
                append(line.text, from, at)
                val letter = 'a' + i % 26
                withLink(LinkAnnotation.Clickable("note$i", TextLinkStyles(superscript)) { onFootnote(OpenFootnote(line.number, letter, note.text)) }) {
                    append(letter)
                }
                from = at
            }
            append(line.text, from, line.text.length)
        }
    }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(background).clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 3.dp).semantics { this.selected = selected },
    ) {
        if (parallel.isNotEmpty() && preferences.parallelColumns) {
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(text, Modifier.weight(1f), style = style)
                parallel.indices.forEach { Text(line.parallel[it], Modifier.weight(1f), style = sideStyle) }
            }
        } else {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(text, style = style)
                parallel.forEachIndexed { i, edition ->
                    Text(
                        buildAnnotatedString {
                            withStyle(SpanStyle(fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = colors.primary)) { append(edition.label) }
                            append("  ")
                            append(line.parallel[i])
                        },
                        Modifier.padding(start = 10.dp, bottom = 6.dp),
                        style = sideStyle,
                    )
                }
            }
        }
        if (mark?.noted == true) Icon(AppIcon.EditNote, stringResource(R.string.reader_has_note), Modifier.padding(start = 4.dp, top = 4.dp).size(16.dp), tint = colors.primary)
        if (mark?.bookmarked == true) Icon(AppIcon.Bookmark, stringResource(R.string.reader_bookmarked), Modifier.padding(start = 4.dp, top = 4.dp).size(16.dp), tint = colors.primary)
    }
}

@Composable
private fun SelectionBar(state: ReaderState, onIntent: (ReaderIntent) -> Unit) {
    val ref = state.current ?: return
    val marks = state.marks[ref.key].orEmpty()
    val highlighted = state.selection.any { marks[it]?.highlight != null }
    Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, shadowElevation = 8.dp) {
        Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "${state.bookName(ref.bookId)} ${ref.chapter}:${verseRanges(state.selection)}",
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                IconButton(onClick = { onIntent(ReaderIntent.ClearSelection) }) { Icon(AppIcon.Close, stringResource(R.string.reader_clear_selection)) }
            }
            Row(Modifier.horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val highlight = stringResource(R.string.reader_highlight)
                HighlightColors.forEach { color ->
                    Box(
                        Modifier.size(34.dp).clip(CircleShape).background(Color(color)).clickable { onIntent(ReaderIntent.Highlight(color)) }
                            .semantics { contentDescription = highlight },
                    )
                }
                if (highlighted) Surface(
                    onClick = { onIntent(ReaderIntent.Highlight(null)) },
                    shape = CircleShape,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    color = Color.Transparent,
                    modifier = Modifier.size(34.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) { Icon(AppIcon.Close, stringResource(R.string.reader_remove_highlight), Modifier.size(18.dp)) }
                }
            }
            // Seven actions are wider than a phone; the row scrolls rather than squeezing labels.
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 6.dp)) {
                val allBookmarked = state.selection.all { marks[it]?.bookmarked == true }
                Action(if (allBookmarked) AppIcon.Bookmark else AppIcon.BookmarkBorder, R.string.reader_bookmark) { onIntent(ReaderIntent.Bookmark) }
                Action(AppIcon.EditNote, R.string.reader_note) { onIntent(ReaderIntent.Note) }
                Action(AppIcon.ContentCopy, R.string.reader_copy) { onIntent(ReaderIntent.Copy) }
                Action(AppIcon.Share, R.string.reader_share) { onIntent(ReaderIntent.Share) }
                Action(AppIcon.VerticalSplit, R.string.reader_compare) { onIntent(ReaderIntent.Compare) }
                Action(AppIcon.Link, R.string.reader_related) { onIntent(ReaderIntent.ShowRelated) }
                Action(AppIcon.QuestionAnswer, R.string.reader_explain) { onIntent(ReaderIntent.Explain) }
            }
        }
    }
}

@Composable
private fun Action(icon: AppIcon, label: Int, onClick: () -> Unit) {
    Column(
        Modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, null, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.primary)
        Text(stringResource(label), style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FootnoteSheet(state: ReaderState, note: OpenFootnote, onDismiss: () -> Unit) {
    val ref = state.current ?: return
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(start = 24.dp, end = 24.dp, bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                stringResource(R.string.reader_footnote, "${state.bookName(ref.bookId)} ${ref.chapter}:${note.verse}", note.letter),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(note.text, style = MaterialTheme.typography.bodyLarge)
        }
    }
}

@Composable
private fun ListenBar(state: ReaderState, listening: Listening, onIntent: (ReaderIntent) -> Unit) {
    val ref = state.current ?: return
    Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, shadowElevation = 8.dp) {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.reader_listening), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                Text(
                    "${state.bookName(ref.bookId)} ${ref.chapter}" + listening.verse?.let { ":$it" }.orEmpty(),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            TextButton(onClick = { onIntent(ReaderIntent.NextListenRate) }) {
                Text(stringResource(R.string.reader_listen_rate, listening.rate.toString().removeSuffix(".0")))
            }
            IconButton(onClick = { onIntent(ReaderIntent.StopListening) }) {
                Icon(AppIcon.Stop, stringResource(R.string.reader_listen_stop), tint = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
private fun PlanBar(step: PlanStep, onDone: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.secondaryContainer) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(step.planTitle, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSecondaryContainer, maxLines = 1)
                Text(
                    stringResource(R.string.reader_plan_day, step.dayNumber, step.position, step.count),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
            if (step.isRead && step.next == null) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(AppIcon.CheckCircle, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
                    Text(stringResource(R.string.reader_plan_day_complete), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                }
            } else {
                Button(onClick = onDone) { Text(stringResource(if (step.next != null) R.string.reader_plan_done_next else R.string.reader_plan_done)) }
            }
        }
    }
}

@Composable
private fun Loading() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
}

@Composable
private fun Failed(onRetry: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text(stringResource(R.string.reader_failed_title), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        Text(stringResource(R.string.reader_failed_body), Modifier.padding(vertical = 12.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        Button(onClick = onRetry) { Text(stringResource(R.string.reader_retry)) }
    }
}
