package com.studynookbible.feature.reader

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import kotlinx.serialization.Serializable

/** With no [bookId] the reader continues where it was left. [picker] opens the book chooser first. */
@Serializable
internal data class ReaderRoute(
    val bookId: String? = null,
    val chapter: Int = 0,
    val verse: Int = 0,
    val edition: String? = null,
    val picker: Boolean = false,
)

/**
 * Opens the reader. [edition] is needed only to choose one (a saved verse, a Catholic plan);
 * without it a passage opens in the language being read.
 */
fun NavController.navigateToReader(
    bookId: String? = null,
    chapter: Int = 1,
    verse: Int = 1,
    edition: String? = null,
    picker: Boolean = false,
) = navigate(ReaderRoute(bookId, chapter, verse, edition, picker)) { launchSingleTop = true }

/** True for the reader, which is the app's Bible tab. */
fun NavDestination.isReaderTab(): Boolean = hasRoute<ReaderRoute>()

/**
 * Public entry point of this feature. [onExplain] opens Ask the Bible on selected verses of a chapter;
 * [onNote] opens the note on a verse of an edition; [onSearch] opens search.
 */
fun NavGraphBuilder.readerSection(
    onExplain: (edition: String, bookId: String, chapter: Int, verses: List<Int>) -> Unit,
    onNote: (edition: String, bookId: String, chapter: Int, verse: Int) -> Unit,
    onSearch: () -> Unit,
) {
    composable<ReaderRoute> { entry ->
        val viewModel: ReaderViewModel = hiltViewModel()
        val state by viewModel.state.collectAsStateWithLifecycle()
        val snackbar = remember { SnackbarHostState() }
        val context = LocalContext.current
        LaunchedEffect(viewModel) {
            viewModel.effects.collect { effect ->
                when (effect) {
                    is ReaderEffect.Copy -> {
                        context.copy(effect.text)
                        snackbar.showSnackbar(context.getString(R.string.reader_copied))
                    }
                    is ReaderEffect.Share -> context.share(effect.text)
                    is ReaderEffect.Message -> snackbar.showSnackbar(context.getString(effect.text))
                    ReaderEffect.VoiceMissing -> {
                        val install = snackbar.showSnackbar(context.getString(R.string.reader_voice_missing), context.getString(R.string.reader_voice_install))
                        if (install == SnackbarResult.ActionPerformed) context.installVoices()
                    }
                    is ReaderEffect.Explain -> onExplain(effect.edition, effect.bookId, effect.chapter, effect.verses)
                    is ReaderEffect.Note -> onNote(effect.edition, effect.bookId, effect.chapter, effect.verse)
                }
            }
        }
        ReaderScreen(
            state = state,
            snackbar = snackbar,
            startWithPicker = entry.toRoute<ReaderRoute>().picker,
            onIntent = viewModel::onIntent,
            onSearch = onSearch,
        )
    }
}

private fun Context.copy(text: String) {
    getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText(getString(R.string.reader_clip_label), text))
}

/** Opens the phone's text-to-speech settings to download a voice. */
private fun Context.installVoices() {
    val install = Intent(android.speech.tts.TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { startActivity(install) }.onFailure { startActivity(Intent("com.android.settings.TTS_SETTINGS").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

private fun Context.share(text: String) {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    startActivity(Intent.createChooser(send, null))
}
