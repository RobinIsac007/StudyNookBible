package com.studynookbible.feature

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.studynookbible.core.domain.ReadingMode
import com.studynookbible.core.domain.Verse
import kotlinx.coroutines.delay

@Composable
internal fun ReaderScreen(
    s: BibleUiState,
    vm: BibleViewModel,
    onSearch: () -> Unit,
    onContents: () -> Unit,
    onNotes: () -> Unit,
    onAsk: () -> Unit,
    onPlans: () -> Unit
) {
    val listState = rememberLazyListState()
    var selectedVerse by remember { mutableIntStateOf(-1) }
    val book = s.books.firstOrNull { it.id == s.bookId }
    val title = when (s.mode) {
        ReadingMode.Malayalam -> book?.malayalamName
        ReadingMode.English -> book?.englishName
        else -> book?.tamilName
    }.orEmpty().ifBlank { book?.englishName ?: "Bible" }
    val modes = listOf(
        ReadingMode.Tamil to "தமிழ்",
        ReadingMode.Malayalam to "മലയാളം",
        ReadingMode.English to "English",
        ReadingMode.SideBySide to "Compare",
        ReadingMode.Stacked to "Stacked"
    )

    LaunchedEffect(s.bookId, s.chapter, s.verses, s.position?.verse) {
        val savedVerse = s.position?.takeIf { it.bookId == s.bookId && it.chapter == s.chapter }?.verse
        if (savedVerse != null) {
            val index = s.verses.indexOfFirst { it.verse == savedVerse }
            if (index >= 0) listState.scrollToItem(index + 2)
        }
    }
    LaunchedEffect(listState.firstVisibleItemIndex, s.verses) {
        val verse = s.verses.getOrNull((listState.firstVisibleItemIndex - 2).coerceAtLeast(0)) ?: return@LaunchedEffect
        delay(500)
        vm.savePosition(verse.verse, listState.firstVisibleItemScrollOffset)
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(onClick = onSearch) { Icon(Icons.Default.Search, "Search Bible") }
            Column(
                modifier = Modifier.weight(1f).clip(RoundedCornerShape(18.dp)).clickable(onClick = onContents).padding(vertical = 5.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("$title ${s.chapter}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                Text("${s.verses.size} verses · choose passage", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = onContents) { Icon(Icons.Default.MenuBook, "Choose book and chapter") }
        }
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            modes.forEach { (mode, label) ->
                val selected = s.mode == mode
                Surface(
                    modifier = Modifier.clip(CircleShape).clickable { vm.setMode(mode) },
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                    shape = CircleShape,
                    shadowElevation = if (selected) 0.dp else 2.dp
                ) {
                    Text(label, Modifier.padding(horizontal = 14.dp, vertical = 9.dp), color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface, fontSize = 12.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
                }
            }
        }

        if (s.verses.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    Text("Loading Scripture…", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${book?.englishName ?: title}  ·  Chapter ${s.chapter}", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                        Text("⋯", Modifier.clip(CircleShape).clickable(onClick = onPlans).padding(horizontal = 12.dp, vertical = 5.dp), fontSize = 24.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                items(s.verses, key = { "${it.bookId}:${it.chapter}:${it.verse}" }) { verse ->
                    VerseContent(
                        verse = verse,
                        english = s.englishVerses[verse.verse],
                        malayalam = s.malayalamVerses[verse.verse],
                        mode = s.mode,
                        fontSize = s.fontSize,
                        lineSpacing = s.lineSpacing,
                        selected = selectedVerse == verse.verse,
                        bookmarked = s.saved.any { it.bookId == verse.bookId && it.chapter == verse.chapter && it.verse == verse.verse && it.kind == "bookmark" },
                        onClick = { selectedVerse = if (selectedVerse == verse.verse) -1 else verse.verse },
                        onBookmark = { vm.toggleBookmark(verse.verse) }
                    )
                }
                item {
                    Row(Modifier.fillMaxWidth().padding(top = 18.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(onClick = vm::previousChapter, modifier = Modifier.weight(1f)) { Text("‹  Previous") }
                        Button(onClick = vm::nextChapter, modifier = Modifier.weight(1f)) { Text("Next  ›") }
                    }
                }
            }
        }

        if (selectedVerse > 0) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ReaderAction("Bookmark", Icons.Default.BookmarkBorder, { vm.toggleBookmark(selectedVerse) }, Modifier.weight(1f))
                ReaderAction("Notes", Icons.Default.Description, onNotes, Modifier.weight(1f))
                ReaderAction("Discuss", Icons.Default.QuestionAnswer, onAsk, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun VerseContent(
    verse: Verse,
    english: Verse?,
    malayalam: Verse?,
    mode: ReadingMode,
    fontSize: Int,
    lineSpacing: Int,
    selected: Boolean,
    bookmarked: Boolean,
    onClick: () -> Unit,
    onBookmark: () -> Unit
) {
    val background = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = background),
        elevation = CardDefaults.cardElevation(defaultElevation = if (selected) 1.dp else 0.dp)
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 15.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(verse.verse.toString(), color = MaterialTheme.colorScheme.primary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text(verse.text, modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurface, fontSize = fontSize.sp, lineHeight = (fontSize + lineSpacing + 6).sp)
                if (selected) Text(if (bookmarked) "Saved" else "Save", Modifier.clickable(onClick = onBookmark).padding(3.dp), color = MaterialTheme.colorScheme.primary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            }
            if (mode == ReadingMode.SideBySide || mode == ReadingMode.Stacked) {
                english?.let { Text(it.text, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = (fontSize - 2).sp, lineHeight = (fontSize + lineSpacing + 3).sp, modifier = Modifier.padding(start = 22.dp)) }
            }
            if (mode == ReadingMode.Malayalam && malayalam != null) {
                Text(malayalam.text, color = MaterialTheme.colorScheme.onSurface, fontSize = fontSize.sp, lineHeight = (fontSize + lineSpacing + 6).sp, modifier = Modifier.padding(start = 22.dp))
            }
        }
    }
}

@Composable
private fun ReaderAction(label: String, icon: BibleIcon, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Card(onClick = onClick, modifier = modifier.height(52.dp), shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Row(Modifier.fillMaxSize().padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            Icon(icon, null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
            Text(label, Modifier.padding(start = 6.dp), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.Center)
        }
    }
}
