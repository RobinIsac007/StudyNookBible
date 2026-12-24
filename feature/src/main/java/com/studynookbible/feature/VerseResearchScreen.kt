package com.studynookbible.feature

import com.studynookbible.core.designsystem.readableWidth
import androidx.annotation.StringRes
import androidx.compose.ui.res.stringResource
import com.studynookbible.core.designsystem.AppIcon
import com.studynookbible.core.designsystem.Icon
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.studynookbible.core.domain.BibleRepository
import com.studynookbible.core.domain.Verse
import com.studynookbible.core.domain.VerseComparison
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

private const val DefaultReference = "John 3:16"
private const val ReferenceKey = "research_reference"

private enum class ResearchEdition(val id: String, @StringRes val label: Int, val title: String) {
    CatholicEnglish("eng-web-c", R.string.lang_english_catholic, "World English Bible (Catholic Edition)"),
    Tamil("tamtcv", R.string.lang_tamil, "Tamil Old Version (BSI 1957)"),
    Malayalam("mal1910", R.string.lang_malayalam, "Sathyavedapusthakam (1910)"),
    English("engwebp", R.string.research_english_web, "World English Bible (66-book edition)")
}

internal sealed interface ResearchResult {
    data object Loading : ResearchResult
    data object Missing : ResearchResult
    data object Failed : ResearchResult
    data class Found(val comparison: VerseComparison) : ResearchResult
}

@HiltViewModel
internal class VerseResearchViewModel @Inject constructor(
    private val bible: BibleRepository,
    private val savedState: SavedStateHandle
) : ViewModel() {
    private val _result = MutableStateFlow<ResearchResult>(ResearchResult.Loading)
    val result = _result.asStateFlow()
    val reference: String get() = savedState[ReferenceKey] ?: DefaultReference
    private var lookup: Job? = null

    init {
        compare(reference)
    }

    fun compare(reference: String) {
        savedState[ReferenceKey] = reference
        lookup?.cancel()
        _result.value = ResearchResult.Loading
        lookup = viewModelScope.launch {
            _result.value = try {
                bible.compareVerse(reference)?.let(ResearchResult::Found) ?: ResearchResult.Missing
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                ResearchResult.Failed
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun VerseResearchScreen(
    onBack: () -> Unit,
    onCatholicBible: (CatholicBibleEdition) -> Unit,
    vm: VerseResearchViewModel = hiltViewModel()
) {
    val result by vm.result.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf(vm.reference) }
    var selected by rememberSaveable {
        mutableStateOf(ResearchEdition.entries.take(3).map { it.id }.toTypedArray())
    }
    val visibleEditions = ResearchEdition.entries.filter { it.id in selected }
    val focus = LocalFocusManager.current
    fun compare() {
        if (query.isBlank()) return
        focus.clearFocus()
        vm.compare(query.trim())
    }

    Column(Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text(stringResource(R.string.research_title)) },
            navigationIcon = {
                IconButton(onClick = onBack) { Icon(AppIcon.ArrowBack, stringResource(R.string.back)) }
            }
        )
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier.fillMaxHeight().readableWidth(),
                contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                    ) {
                        Column(
                            Modifier.fillMaxWidth().padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(stringResource(R.string.research_compare_title), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                            OutlinedTextField(
                                value = query,
                                onValueChange = { query = it },
                                label = { Text(stringResource(R.string.research_field)) },
                                placeholder = { Text(DefaultReference) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(onSearch = { compare() })
                            )
                            Button(onClick = { compare() }, enabled = query.isNotBlank()) { Text(stringResource(R.string.research_compare)) }
                        }
                    }
                }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(stringResource(R.string.research_offline), style = MaterialTheme.typography.titleMedium)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ResearchEdition.entries.forEach { edition ->
                                val checked = edition.id in selected
                                FilterChip(
                                    selected = checked,
                                    enabled = !checked || selected.size > 1,
                                    onClick = {
                                        selected = if (checked) selected.filter { it != edition.id }.toTypedArray()
                                        else selected + edition.id
                                    },
                                    label = { Text(stringResource(edition.label)) }
                                )
                            }
                        }
                    }
                }
                when (val state = result) {
                    ResearchResult.Loading -> item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
                    ResearchResult.Missing -> item {
                        Text(stringResource(R.string.research_not_found))
                    }
                    ResearchResult.Failed -> item {
                        Text(stringResource(R.string.research_failed))
                        TextButton(onClick = { vm.compare(vm.reference) }) { Text(stringResource(R.string.try_again)) }
                    }
                    is ResearchResult.Found -> {
                        val passage = state.comparison
                        val readings = passage.readings.associateBy { it.translationId }
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    "${passage.book.englishName} ${passage.chapter}:${passage.verse}",
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    stringResource(R.string.research_numbers),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (passage.book.id == "EST" || passage.book.id == "DAN") {
                                    Text(
                                        stringResource(R.string.research_greek, passage.book.englishName),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        items(visibleEditions, key = { it.id }) { edition ->
                            ResearchVerseCard(edition, readings[edition.id])
                        }
                    }
                }
                item {
                    Column {
                        Text(stringResource(R.string.research_online), style = MaterialTheme.typography.titleMedium)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = { onCatholicBible(CatholicBibleEdition.Tamil) }) {
                                Text(stringResource(R.string.research_thiruviviliam))
                            }
                            TextButton(onClick = { onCatholicBible(CatholicBibleEdition.Malayalam) }) {
                                Text(stringResource(R.string.research_poc))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ResearchVerseCard(edition: ResearchEdition, reading: Verse?) {
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(edition.title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            if (reading == null) {
                Text(
                    stringResource(R.string.research_missing),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                SelectionContainer {
                    Text(reading.text, style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
    }
}
