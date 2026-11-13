package com.studynookbible.feature

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.studynookbible.core.domain.BibleRepository
import com.studynookbible.core.domain.Book
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

@HiltViewModel
class TableOfContentsViewModel @Inject constructor(private val bible: BibleRepository) : ViewModel() {
    private val _chapterCounts = MutableStateFlow<Map<String, Int>>(emptyMap())
    val chapterCounts: StateFlow<Map<String, Int>> = _chapterCounts.asStateFlow()

    fun loadCounts(books: List<Book>) {
        if (_chapterCounts.value.isNotEmpty()) return
        viewModelScope.launch {
            _chapterCounts.value = books.associate { book -> book.id to bible.chapterCount(book.id) }
        }
    }
}

@Composable
fun TableOfContentsScreen(
    books: List<Book>,
    currentBookId: String,
    currentChapter: Int,
    onBack: () -> Unit,
    onSelectChapter: (String, Int) -> Unit,
    vm: TableOfContentsViewModel = hiltViewModel()
) {
    val chapterCounts by vm.chapterCounts.collectAsStateWithLifecycle()
    var testament by remember(currentBookId) { mutableStateOf(books.firstOrNull { it.id == currentBookId }?.testament ?: "OT") }
    var expandedBook by remember(currentBookId) { mutableStateOf(currentBookId) }
    var query by remember { mutableStateOf("") }
    LaunchedEffect(books) { vm.loadCounts(books) }
    val sectionBooks = books.filter { it.testament == testament && (query.isBlank() || it.englishName.contains(query, true) || it.tamilName.contains(query, true) || it.malayalamName.contains(query, true)) }
    val listState = rememberLazyListState()
    LaunchedEffect(testament, currentBookId, query, sectionBooks) {
        val selectedIndex = sectionBooks.indexOfFirst { it.id == currentBookId }
        if (selectedIndex >= 0) listState.scrollToItem(selectedIndex)
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to reading") }
            Column(Modifier.weight(1f)) {
                Text("Table of contents", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                Text("Choose a book, then a chapter", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = testament == "OT", onClick = { testament = "OT" }, label = { Text("Old Testament · 39") }, modifier = Modifier.weight(1f))
            FilterChip(selected = testament == "NT", onClick = { testament = "NT" }, label = { Text("New Testament · 27") }, modifier = Modifier.weight(1f))
        }
        OutlinedTextField(value = query, onValueChange = { query = it }, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), label = { Text("Find a book") }, placeholder = { Text("தமிழ் or English") }, singleLine = true, shape = RoundedCornerShape(16.dp))
        Text(if (testament == "OT") "OLD TESTAMENT" else "NEW TESTAMENT", modifier = Modifier.padding(start = 20.dp, top = 6.dp, bottom = 8.dp), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium, letterSpacing = 1.2.sp)
        LazyColumn(state = listState, modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(sectionBooks, key = { it.id }) { book ->
                val expanded = expandedBook == book.id
                Card(onClick = { expandedBook = if (expanded) "" else book.id }, colors = CardDefaults.cardColors(containerColor = if (book.id == currentBookId) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface)) {
                    Column(Modifier.fillMaxWidth().padding(14.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(book.englishName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text("${book.tamilName} · ${book.malayalamName}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(if (expanded) "−" else "+", color = MaterialTheme.colorScheme.primary, fontSize = 20.sp, modifier = Modifier.padding(horizontal = 8.dp))
                        }
                        if (expanded) {
                            Spacer(Modifier.height(12.dp))
                            val count = chapterCounts[book.id] ?: 0
                            if (count == 0) {
                                LinearProgressIndicator(Modifier.fillMaxWidth())
                            } else {
                                Text("CHAPTER", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, letterSpacing = 1.sp)
                                Spacer(Modifier.height(8.dp))
                                (1..count).toList().chunked(5).forEach { rowChapters ->
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        rowChapters.forEach { chapter ->
                                            val selected = book.id == currentBookId && chapter == currentChapter
                                            Surface(onClick = { onSelectChapter(book.id, chapter) }, modifier = Modifier.weight(1f).height(44.dp), shape = CircleShape, color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant) {
                                                Box(contentAlignment = Alignment.Center) { Text(chapter.toString(), color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, fontSize = 13.sp) }
                                            }
                                        }
                                        repeat(5 - rowChapters.size) { Spacer(Modifier.weight(1f)) }
                                    }
                                    Spacer(Modifier.height(6.dp))
                                }
                            }
                        }
                    }
                }
            }
            if (sectionBooks.isEmpty()) item { Text("No matching books", Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}
