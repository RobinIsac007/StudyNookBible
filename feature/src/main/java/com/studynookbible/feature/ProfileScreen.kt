package com.studynookbible.feature

import com.studynookbible.core.designsystem.popIn
import com.studynookbible.core.designsystem.CardPattern
import com.studynookbible.core.designsystem.cardPattern
import com.studynookbible.core.designsystem.readableWidth
import androidx.compose.ui.res.stringResource
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.studynookbible.core.domain.ReadingMode

@Composable
internal fun ProfileScreen(
    bibleState: BibleUiState,
    bibleVm: BibleViewModel,
    onCatholicBible: (CatholicBibleEdition) -> Unit,
    onVerseResearch: () -> Unit,
    vm: PhaseViewModel = hiltViewModel()
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val profile = state.profile
    var name by remember(profile.displayName) { mutableStateOf(profile.displayName) }
    var goals by remember(profile.privateGoals) { mutableStateOf(profile.privateGoals) }
    var showBibleSelector by remember { mutableStateOf(false) }
    val selectedBible = when (bibleState.mode) {
        ReadingMode.English -> stringResource(R.string.edition_web_english)
        ReadingMode.DouayRheims -> stringResource(R.string.edition_dra_english)
        ReadingMode.Malayalam -> stringResource(R.string.edition_mal)
        ReadingMode.Thiruviviliam -> stringResource(R.string.edition_thiruviviliam)
        else -> stringResource(R.string.edition_tamil)
    }

    if (showBibleSelector) {
        BibleSelectorDialog(
            selectedMode = bibleState.mode,
            thiruviviliamAvailable = bibleState.hasEdition(ReadingMode.Thiruviviliam),
            douayRheimsAvailable = bibleState.hasEdition(ReadingMode.DouayRheims),
            onDismiss = { showBibleSelector = false },
            onSelect = { mode ->
                bibleVm.setMode(mode)
                showBibleSelector = false
            },
            onCatholicBible = { edition ->
                showBibleSelector = false
                onCatholicBible(edition)
            }
        )
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).readableWidth().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(stringResource(R.string.profile_title), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
        Text(stringResource(R.string.profile_line), color = MaterialTheme.colorScheme.onSurfaceVariant)
        Card(shape = RoundedCornerShape(26.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)) {
            Row(Modifier.fillMaxWidth().cardPattern(CardPattern.Rosette).padding(18.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(62.dp)) {
                    Box(contentAlignment = Alignment.Center) { Text(name.trim().firstOrNull()?.uppercase() ?: "✦", fontSize = 26.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold) }
                }
                Column {
                    Text(name.ifBlank { stringResource(R.string.profile_name_empty) }, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                    Text(stringResource(R.string.profile_device), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        Card(shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.profile_details), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                OutlinedTextField(value = name, onValueChange = { name = it }, modifier = Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.profile_name)) }, singleLine = true, shape = RoundedCornerShape(16.dp))
                OutlinedTextField(value = goals, onValueChange = { goals = it }, modifier = Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.profile_goal)) }, minLines = 2, shape = RoundedCornerShape(16.dp))
                Button(onClick = { vm.saveProfile(profile.copy(displayName = name.trim(), privateGoals = goals.trim())) }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.profile_save)) }
            }
        }
        Text(stringResource(R.string.tab_bible), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        ProfileLinkCard(stringResource(R.string.profile_select), selectedBible) { showBibleSelector = true }
        ProfileLinkCard(stringResource(R.string.research_title), stringResource(R.string.research_line), onVerseResearch)
        Text(stringResource(R.string.profile_private), modifier = Modifier.padding(top = 4.dp), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun BibleSelectorDialog(
    selectedMode: ReadingMode,
    thiruviviliamAvailable: Boolean,
    douayRheimsAvailable: Boolean,
    onDismiss: () -> Unit,
    onSelect: (ReadingMode) -> Unit,
    onCatholicBible: (CatholicBibleEdition) -> Unit
) {
    data class Edition(val title: String, val subtitle: String, val selected: Boolean = false, val open: () -> Unit)
    val editions = listOf(
        Edition(stringResource(R.string.lang_english), "World English Bible", selectedMode == ReadingMode.English) {
            onSelect(ReadingMode.English)
        },
        Edition(stringResource(R.string.lang_tamil), stringResource(R.string.edition_tamil_ov_short), selectedMode == ReadingMode.Tamil) {
            onSelect(ReadingMode.Tamil)
        },
        Edition(stringResource(R.string.lang_malayalam), "Sathyavedapusthakam · 1910", selectedMode == ReadingMode.Malayalam) {
            onSelect(ReadingMode.Malayalam)
        },
    ) + listOfNotNull(
        Edition(stringResource(R.string.lang_english_catholic), stringResource(R.string.edition_dra_offline), selectedMode == ReadingMode.DouayRheims) {
            onSelect(ReadingMode.DouayRheims)
        }.takeIf { douayRheimsAvailable }
    ) + CatholicBibleEdition.entries.map { edition ->
        val offline = edition == CatholicBibleEdition.Tamil && thiruviviliamAvailable
        Edition(stringResource(edition.title), stringResource(if (offline) R.string.edition_offline else R.string.edition_online, edition.translation),
            offline && selectedMode == ReadingMode.Thiruviviliam) {
            onCatholicBible(edition)
        }
    }
    AlertDialog(
        modifier = Modifier.popIn(),
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.profile_select)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                editions.forEach { edition ->
                    Surface(
                        onClick = edition.open,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = if (edition.selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(edition.title, fontWeight = FontWeight.SemiBold)
                            Text(edition.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        },
        confirmButton = { Button(onClick = onDismiss) { Text(stringResource(R.string.done)) } }
    )
}

@Composable
private fun ProfileLinkCard(title: String, subtitle: String, onClick: () -> Unit) {
    Card(onClick = onClick, shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)) {
        Row(Modifier.fillMaxWidth().cardPattern(CardPattern.Rosette).padding(horizontal = 16.dp, vertical = 15.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text("›", color = MaterialTheme.colorScheme.primary, fontSize = 26.sp)
        }
    }
}
