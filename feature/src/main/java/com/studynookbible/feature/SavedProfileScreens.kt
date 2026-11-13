package com.studynookbible.feature

import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.studynookbible.core.domain.BibleRepository
import com.studynookbible.core.domain.ProfileData
import com.studynookbible.core.domain.SavedPassage
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

@HiltViewModel
class SavedVerseTextViewModel @Inject constructor(private val bible: BibleRepository) : ViewModel() {
    private val _texts = MutableStateFlow<Map<String, String>>(emptyMap())
    val texts: StateFlow<Map<String, String>> = _texts.asStateFlow()

    fun load(items: List<SavedPassage>) {
        viewModelScope.launch {
            val loaded = items.associate { saved ->
                saved.id to bible.verse(saved.translationId, saved.bookId, saved.chapter, saved.verse)?.text.orEmpty()
            }
            _texts.value = loaded
        }
    }
}

@Composable
internal fun SavedScreen(s: BibleUiState, vm: BibleViewModel, onOpen: (SavedPassage) -> Unit, onNotes: () -> Unit) {
    val textVm: SavedVerseTextViewModel = hiltViewModel()
    val verseTexts by textVm.texts.collectAsStateWithLifecycle()
    var filter by remember { mutableStateOf("All") }
    LaunchedEffect(s.saved) { textVm.load(s.saved) }
    val visible = s.saved.filter { saved ->
        when (filter) {
            "Bookmarks" -> saved.kind == "bookmark"
            "Highlights" -> saved.kind == "highlight"
            else -> true
        }
    }.sortedByDescending { it.createdAt }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text("Saved verses", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
            Text("Keep meaningful passages close at hand.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
                listOf("All", "Bookmarks", "Highlights").forEach { option ->
                    FilterChip(selected = filter == option, onClick = { filter = option }, label = { Text(option) })
                }
            }
        }
        if (visible.isEmpty()) {
            Column(Modifier.fillMaxSize().padding(horizontal = 28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(76.dp)) {
                    Box(contentAlignment = Alignment.Center) { Text("♡", fontSize = 34.sp, color = MaterialTheme.colorScheme.primary) }
                }
                Spacer(Modifier.height(16.dp))
                Text(if (s.saved.isEmpty()) "Your saved verses will appear here" else "No $filter yet", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text("Tap a verse while reading to bookmark or highlight it.", modifier = Modifier.padding(top = 6.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedButton(onClick = onNotes, modifier = Modifier.padding(top = 14.dp)) { Text("Open notes") }
            }
        } else {
            LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(visible, key = { it.id }) { saved ->
                    val book = s.books.firstOrNull { it.id == saved.bookId }
                    Card(onClick = { onOpen(saved) }, shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)) {
                        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                Column(Modifier.weight(1f)) {
                                    Text("${book?.englishName ?: saved.bookId} ${saved.chapter}:${saved.verse}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                                    Text(book?.tamilName.orEmpty().ifBlank { book?.malayalamName.orEmpty() }, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(if (saved.kind == "bookmark") "BOOKMARK" else "HIGHLIGHT", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(verseTexts[saved.id].orEmpty().ifBlank { "Loading saved verse…" }, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface, maxLines = 4, overflow = TextOverflow.Ellipsis)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = { onOpen(saved) }) { Text("Read") }
                                OutlinedButton(onClick = { vm.removeSaved(saved) }) { Text("Remove") }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun ProfileScreen(onChallenges: () -> Unit, onJourneys: () -> Unit, onHistory: () -> Unit, vm: PhaseViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val profile = state.profile
    var name by remember(profile.displayName) { mutableStateOf(profile.displayName) }
    var goals by remember(profile.privateGoals) { mutableStateOf(profile.privateGoals) }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Your space", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
        Text("A private place for your reading journey.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Card(shape = RoundedCornerShape(26.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)) {
            Row(Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(62.dp)) {
                    Box(contentAlignment = Alignment.Center) { Text(name.trim().firstOrNull()?.uppercase() ?: "✦", fontSize = 26.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold) }
                }
                Column {
                    Text(name.ifBlank { "Your reading profile" }, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                    Text("Saved only on this device", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        Card(shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Personal details", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                OutlinedTextField(value = name, onValueChange = { name = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Name") }, singleLine = true, shape = RoundedCornerShape(16.dp))
                OutlinedTextField(value = goals, onValueChange = { goals = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Private reading goal") }, minLines = 2, shape = RoundedCornerShape(16.dp))
                Button(onClick = { vm.saveProfile(profile.copy(displayName = name.trim(), privateGoals = goals.trim())) }, modifier = Modifier.fillMaxWidth()) { Text("Save profile") }
            }
        }
        Text("Your journey", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        ProfileLinkCard("Reading history", "Return to chapters you have read", onHistory)
        ProfileLinkCard("Reading journeys", "Reflect on what you are learning", onJourneys)
        ProfileLinkCard("Challenges", "Try a short Bible knowledge challenge", onChallenges)
        Text("Your profile and reading activity stay on this device.", modifier = Modifier.padding(top = 4.dp), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun ProfileLinkCard(title: String, subtitle: String, onClick: () -> Unit) {
    Card(onClick = onClick, shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 15.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text("›", color = MaterialTheme.colorScheme.primary, fontSize = 26.sp)
        }
    }
}
