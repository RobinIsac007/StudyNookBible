package com.studynookbible.feature

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.animateLottieCompositionAsState
import com.airbnb.lottie.compose.rememberLottieComposition
import com.studynookbible.core.domain.AskBibleQuestionUseCase
import com.studynookbible.core.domain.BibleRepository
import com.studynookbible.core.domain.ExplanationEngine
import com.studynookbible.core.domain.ReadingMode
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal data class AiChatMessage(val question: String, val answer: String, val references: List<String> = emptyList())

data class AiStudyState(
    val modelInstalled: Boolean = false,
    val modelStatus: String = "Checking offline model…",
    val isBusy: Boolean = false,
    val downloadedBytes: Long = 0,
    val totalBytes: Long = 0,
    val notice: String? = null
) {
    val progress: Float get() = if (totalBytes > 0) (downloadedBytes.toFloat() / totalBytes).coerceIn(0f, 1f) else 0f
}

@HiltViewModel
class AiStudyViewModel @Inject constructor(
    private val bible: BibleRepository,
    private val askQuestion: AskBibleQuestionUseCase,
    private val engine: ExplanationEngine
) : ViewModel() {
    private val _state = kotlinx.coroutines.flow.MutableStateFlow(AiStudyState())
    val state = _state

    init { refreshModel() }

    fun refreshModel() {
        viewModelScope.launch(Dispatchers.IO) {
            val installed = engine.isModelInstalled()
            val status = engine.modelStatus()
            _state.value = _state.value.copy(modelInstalled = installed, modelStatus = status)
        }
    }

    fun downloadModel() {
        if (_state.value.isBusy) return
        viewModelScope.launch {
            _state.value = _state.value.copy(isBusy = true, notice = null, downloadedBytes = 0L, totalBytes = 0L)
            runCatching {
                engine.downloadRecommendedModel { downloaded, total ->
                    _state.value = _state.value.copy(downloadedBytes = downloaded, totalBytes = total)
                }
            }.onSuccess { notice -> _state.value = _state.value.copy(notice = notice, isBusy = false); refreshModel() }
                .onFailure { error -> _state.value = _state.value.copy(notice = error.message ?: "Model download failed.", isBusy = false) }
        }
    }

    fun importModel(input: java.io.InputStream) {
        if (_state.value.isBusy) { input.close(); return }
        viewModelScope.launch {
            _state.value = _state.value.copy(isBusy = true, notice = null)
            runCatching { engine.importAndVerify(input) }
                .onSuccess { notice -> _state.value = _state.value.copy(notice = notice, isBusy = false); refreshModel() }
                .onFailure { error -> _state.value = _state.value.copy(notice = error.message ?: "Could not import this model file.", isBusy = false) }
        }
    }

    fun removeModel() {
        viewModelScope.launch {
            _state.value = _state.value.copy(isBusy = true, notice = null)
            runCatching { engine.removeModel() }
                .onSuccess { _state.value = _state.value.copy(isBusy = false, notice = "Offline model removed."); refreshModel() }
                .onFailure { error -> _state.value = _state.value.copy(isBusy = false, notice = error.message ?: "Could not remove the model.") }
        }
    }

    internal suspend fun ask(question: String, translationId: String, language: String): AiChatMessage {
        val explanation = askQuestion(question, translationId, language)
        val answer = explanation.aiText ?: if (explanation.references.isEmpty()) {
            "I couldn’t find matching verses in the bundled Bible text. Try a shorter phrase or a reference such as John 3:16."
        } else {
            "I found these related Bible passages. Download or import the offline model below to generate an explanation.\n\n${explanation.reviewedContext}"
        }
        return AiChatMessage(question, answer, explanation.references)
    }

    internal suspend fun explainChapter(book: String, bookId: String, chapter: Int, translationId: String, language: String): AiChatMessage {
        val verses = withContext(Dispatchers.IO) { bible.chapter(translationId, bookId, chapter) }
        if (verses.isEmpty()) return AiChatMessage("Explain $book $chapter", "This chapter is unavailable in the selected Bible edition.")
        val reference = "$book $chapter"
        val question = "Explain this chapter"
        if (!engine.isModelInstalled()) {
            return AiChatMessage(question, "Download or import an offline model below to explain $reference. The chapter text is available in your Bible reader.", listOf(reference))
        }
        val fullChapter = verses.joinToString("\n") { "${it.verse}. ${it.text}" }
        val prompt = "Explain $reference in $language using only this chapter text. First summarize what the chapter explicitly says, then offer a brief, clearly labeled interpretation. Do not invent historical details or other Bible references. If the text does not establish something, say so.\n\n$reference:\n$fullChapter"
        val answer = engine.explain(prompt, language)
        return AiChatMessage(question, answer, listOf(reference))
    }
}

@Composable
internal fun AiStudyScreen(s: BibleUiState, onBack: () -> Unit, vm: AiStudyViewModel = hiltViewModel()) {
    val ai by vm.state.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val messages = remember { mutableStateListOf<AiChatMessage>() }
    var question by remember { mutableStateOf("") }
    var showModelDialog by remember { mutableStateOf(false) }
    val book = s.books.firstOrNull { it.id == s.bookId }
    val bookName = when (s.mode) {
        ReadingMode.Malayalam -> book?.malayalamName
        ReadingMode.English -> book?.englishName
        else -> book?.tamilName
    }.orEmpty().ifBlank { book?.englishName ?: "Bible" }
    val language = when (s.mode) {
        ReadingMode.Malayalam -> "Malayalam"
        ReadingMode.English -> "English"
        else -> "Tamil"
    }
    val translation = when (s.mode) {
        ReadingMode.Malayalam -> "mal1910"
        ReadingMode.English -> "engwebp"
        else -> "tamtcv"
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) runCatching { context.contentResolver.openInputStream(uri) }
            .onSuccess { stream -> if (stream != null) vm.importModel(stream) }
            .onFailure { /* the error is shown through the model status on the next refresh */ }
    }

    fun submit(text: String, explainChapter: Boolean = false) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        question = ""
        scope.launch {
            runCatching {
                if (explainChapter) vm.explainChapter(bookName, s.bookId, s.chapter, translation, language)
                else vm.ask(clean, translation, language)
            }.onSuccess { messages.add(it) }
                .onFailure { messages.add(AiChatMessage(clean, it.message ?: "I couldn’t prepare an answer.")) }
        }
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).imePadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Ask the Bible", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                Text("${book?.englishName ?: bookName} ${s.chapter} · $language", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            TextButton(onClick = { showModelDialog = true }) { Text("Model") }
        }

        Card(
            onClick = { showModelDialog = true },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(color = if (ai.modelInstalled) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant, shape = CircleShape) {
                        Text(if (ai.modelInstalled) "READY" else "OFFLINE MODEL", Modifier.padding(horizontal = 9.dp, vertical = 5.dp), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    }
                    Text(if (ai.modelInstalled) "On-device AI is ready" else "Set up Ask the Bible", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                }
                Text(ai.modelStatus, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                if (ai.isBusy && ai.totalBytes > 0) {
                    LinearProgressIndicator(progress = { ai.progress }, modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape))
                    Text("${(ai.downloadedBytes / (1024 * 1024)).coerceAtLeast(0)} MB of ${(ai.totalBytes / (1024 * 1024)).coerceAtLeast(1)} MB", style = MaterialTheme.typography.labelSmall)
                }
            }
        }

        if (messages.isEmpty()) {
            Column(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 22.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                val composition by rememberLottieComposition(LottieCompositionSpec.Asset("lottie/bible_assistant_orb.json"))
                val progress by animateLottieCompositionAsState(composition, iterations = Int.MAX_VALUE)
                LottieAnimation(composition, progress, modifier = Modifier.size(150.dp))
                Spacer(Modifier.height(8.dp))
                Text("How can I help you with\n${book?.englishName ?: bookName} ${s.chapter}?", style = MaterialTheme.typography.headlineSmall, textAlign = androidx.compose.ui.text.style.TextAlign.Center, fontWeight = FontWeight.SemiBold)
                Text("Ask a question or explore the chapter.", modifier = Modifier.padding(top = 7.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                Button(onClick = { submit("Explain this chapter", explainChapter = true) }, modifier = Modifier.padding(top = 16.dp)) { Text("Explain this chapter") }
                Row(Modifier.fillMaxWidth().padding(top = 15.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Who is in this chapter?", "What can I learn here?").forEach { prompt ->
                        Surface(modifier = Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).clickable { submit(prompt) }, shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, shadowElevation = 1.dp) {
                            Text(prompt, Modifier.padding(12.dp), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        } else {
            LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items(messages) { message ->
                    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        Surface(modifier = Modifier.align(Alignment.End), shape = RoundedCornerShape(19.dp), color = MaterialTheme.colorScheme.primary) {
                            Text(message.question, Modifier.padding(horizontal = 15.dp, vertical = 12.dp), color = MaterialTheme.colorScheme.onPrimary)
                        }
                        Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                                Text(message.answer, style = MaterialTheme.typography.bodyLarge)
                                if (message.references.isNotEmpty()) Text("Related passages · ${message.references.joinToString()}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
        }

        if (ai.notice != null) Text(ai.notice.orEmpty(), Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            OutlinedTextField(
                value = question,
                onValueChange = { question = it },
                modifier = Modifier.weight(1f),
                placeholder = { Text("Ask anything about the Bible") },
                shape = RoundedCornerShape(25.dp),
                maxLines = 3,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { submit(question) })
            )
            Button(onClick = { submit(question) }, enabled = question.isNotBlank() && !ai.isBusy, shape = CircleShape, contentPadding = PaddingValues(horizontal = 16.dp, vertical = 15.dp)) { Text("↑") }
        }
    }

    if (showModelDialog) {
        AlertDialog(
            onDismissRequest = { showModelDialog = false },
            title = { Text("Offline Bible assistant") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Answers are generated on this device. The recommended model needs around 2 GB of free space and a one-time internet download.")
                    Text(ai.modelStatus, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (ai.isBusy) {
                        CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally))
                    }
                }
            },
            confirmButton = {
                Column(horizontalAlignment = Alignment.End) {
                    Button(onClick = { vm.downloadModel() }, enabled = !ai.isBusy && !ai.modelInstalled) { Text("Download recommended model") }
                    OutlinedButton(onClick = { picker.launch(arrayOf("*/*")) }, enabled = !ai.isBusy) { Text("Import .litertlm file") }
                }
            },
            dismissButton = {
                Row {
                    if (ai.modelInstalled) TextButton(onClick = { vm.removeModel() }, enabled = !ai.isBusy) { Text("Remove model") }
                    TextButton(onClick = { showModelDialog = false }) { Text("Done") }
                }
            }
        )
    }
}
