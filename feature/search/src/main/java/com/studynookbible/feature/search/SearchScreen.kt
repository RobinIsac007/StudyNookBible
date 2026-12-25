package com.studynookbible.feature.search

import com.studynookbible.core.designsystem.CardPattern
import com.studynookbible.core.designsystem.cardPattern
import com.studynookbible.core.designsystem.readableWidth
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.studynookbible.core.designsystem.AppIcon
import com.studynookbible.core.designsystem.Icon
import com.studynookbible.core.designsystem.Spacing

@Composable
internal fun SearchScreen(state: SearchState, onIntent: (SearchIntent) -> Unit, onBack: () -> Unit) {
    val keyboard = LocalSoftwareKeyboardController.current
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).readableWidth()) {
        SearchField(state.query, onIntent, onBack)
        Filters(state, onIntent)
        Box(Modifier.fillMaxWidth().height(2.dp)) {
            if (state.isSearching) LinearProgressIndicator(Modifier.fillMaxWidth())
        }
        if (state.searched == null) Start(state.recent, onIntent)
        else Results(state, onIntent = { keyboard?.hide(); onIntent(it) })
    }
}

@Composable
private fun SearchField(query: String, onIntent: (SearchIntent) -> Unit, onBack: () -> Unit) {
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) { focus.requestFocus() }
    Row(Modifier.fillMaxWidth().padding(horizontal = Spacing.xs, vertical = Spacing.s), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) { Icon(AppIcon.ArrowBack, stringResource(com.studynookbible.core.designsystem.R.string.designsystem_back)) }
        TextField(
            value = query,
            onValueChange = { onIntent(SearchIntent.QueryChanged(it)) },
            modifier = Modifier.weight(1f).padding(end = Spacing.s).focusRequester(focus),
            placeholder = { Text(stringResource(R.string.search_hint)) },
            leadingIcon = { Icon(AppIcon.Search, null) },
            trailingIcon = {
                if (query.isNotEmpty()) IconButton(onClick = { onIntent(SearchIntent.QueryChanged("")); focus.requestFocus() }) {
                    Icon(AppIcon.Close, stringResource(R.string.search_clear))
                }
            },
            singleLine = true,
            shape = MaterialTheme.shapes.extraLarge,
            colors = TextFieldDefaults.colors(
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            ),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { keyboard?.hide(); onIntent(SearchIntent.Submit) }),
        )
    }
}

@Composable
private fun Filters(state: SearchState, onIntent: (SearchIntent) -> Unit) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = Spacing.l),
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items(Testament.entries) { testament ->
            FilterChip(
                selected = state.testament == testament,
                onClick = { onIntent(SearchIntent.SetTestament(testament)) },
                label = { Text(stringResource(testament.label())) },
            )
        }
        item { Box(Modifier.padding(horizontal = Spacing.xs).width(1.dp).height(24.dp).background(MaterialTheme.colorScheme.outlineVariant)) }
        items(state.editions) { edition ->
            FilterChip(
                selected = state.edition == edition,
                onClick = { onIntent(SearchIntent.SetEdition(edition)) },
                label = { Text(edition.label) },
            )
        }
    }
}

@Composable
private fun Start(recent: List<String>, onIntent: (SearchIntent) -> Unit) {
    LazyColumn(contentPadding = PaddingValues(vertical = Spacing.m)) {
        if (recent.isNotEmpty()) {
            item {
                Row(Modifier.fillMaxWidth().padding(start = Spacing.xl, end = Spacing.s), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.search_recent), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                    TextButton(onClick = { onIntent(SearchIntent.ClearRecent) }) { Text(stringResource(R.string.search_clear_recent)) }
                }
            }
            items(recent) { query ->
                Row(
                    Modifier.fillMaxWidth().clickable { onIntent(SearchIntent.UseRecent(query)) }.padding(horizontal = Spacing.xl, vertical = Spacing.m),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.l),
                ) {
                    Icon(AppIcon.History, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(query, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        } else {
            item {
                Column(Modifier.fillMaxWidth().padding(Spacing.xl), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                    Text(stringResource(R.string.search_empty_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(stringResource(R.string.search_empty_body), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun Results(state: SearchState, onIntent: (SearchIntent) -> Unit) {
    val highlight = SpanStyle(background = MaterialTheme.colorScheme.primary.copy(alpha = .18f), fontWeight = FontWeight.SemiBold)
    LazyColumn(contentPadding = PaddingValues(bottom = Spacing.xl)) {
        state.reference?.let { ref -> item(key = "reference") { ReferenceCard(ref) { onIntent(SearchIntent.OpenReference) } } }
        // A reference with no word matches needs no "no verses" line under it.
        if (state.reference == null || state.total > 0) item(key = "count") {
            val count = when {
                state.total == 0 -> stringResource(R.string.search_none, state.searched.orEmpty(), state.edition.label)
                state.total > state.shown -> stringResource(R.string.search_count_limited, state.shown, state.total)
                else -> pluralStringResource(R.plurals.search_count, state.total, state.total)
            }
            Text(
                count,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = Spacing.xl, vertical = Spacing.m),
            )
        }
        state.results.forEach { book ->
            item(key = "book:${book.hits.first().bookId}") {
                Text(
                    "${book.name} · ${book.hits.size}",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background)
                        .padding(start = Spacing.xl, end = Spacing.xl, top = Spacing.l, bottom = Spacing.xs),
                )
            }
            items(book.hits, key = { "${it.bookId}:${it.chapter}:${it.verse}" }) { hit ->
                Column(
                    Modifier.fillMaxWidth().clickable { onIntent(SearchIntent.OpenHit(hit)) }.padding(horizontal = Spacing.xl, vertical = Spacing.m),
                    verticalArrangement = Arrangement.spacedBy(Spacing.xs),
                ) {
                    Text("${book.name} ${hit.chapter}:${hit.verse}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(marked(hit.text, state.terms, highlight), style = MaterialTheme.typography.bodyLarge)
                }
                HorizontalDivider(Modifier.padding(horizontal = Spacing.xl), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .5f))
            }
        }
    }
}

@Composable
private fun ReferenceCard(ref: ReferenceMatch, onOpen: () -> Unit) {
    Surface(
        onClick = onOpen,
        modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.l, vertical = Spacing.s),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.primaryContainer,
    ) {
        Row(Modifier.fillMaxWidth().cardPattern(CardPattern.Dots).padding(Spacing.l), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Text(
                    stringResource(R.string.search_go_to, ref.label),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                Text(ref.preview, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onPrimaryContainer, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Icon(AppIcon.ArrowForward, null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
        }
    }
}

/** [text] with every word containing one of [terms] marked, ignoring case. */
private fun marked(text: String, terms: List<String>, style: SpanStyle): AnnotatedString {
    val ranges = terms.flatMap { term ->
        Regex("[\\p{L}\\p{M}]*${Regex.escape(term)}[\\p{L}\\p{M}]*", RegexOption.IGNORE_CASE).findAll(text).map { it.range }.toList()
    }.sortedBy { it.first }
    return buildAnnotatedString {
        append(text)
        ranges.forEach { addStyle(style, it.first, it.last + 1) }
    }
}

private fun Testament.label() = when (this) {
    Testament.All -> R.string.search_all
    Testament.Old -> R.string.search_old
    Testament.New -> R.string.search_new
}
