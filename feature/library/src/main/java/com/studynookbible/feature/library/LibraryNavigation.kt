package com.studynookbible.feature.library

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.studynookbible.feature.library.history.HistoryScreen
import com.studynookbible.feature.library.history.HistoryViewModel
import com.studynookbible.feature.library.note.NoteEffect
import com.studynookbible.feature.library.note.NoteScreen
import com.studynookbible.feature.library.note.NoteViewModel
import com.studynookbible.feature.library.saved.LibraryEffect
import com.studynookbible.feature.library.saved.LibraryIntent
import com.studynookbible.feature.library.saved.LibraryScreen
import com.studynookbible.feature.library.saved.LibraryViewModel
import kotlinx.serialization.Serializable

@Serializable internal data object LibraryRoute
@Serializable internal data object HistoryRoute
/** A note by id, or the note on a verse (created when it has none). */
@Serializable internal data class NoteRoute(
    val noteId: String? = null,
    val edition: String = "",
    val bookId: String = "",
    val chapter: Int = 0,
    val verse: Int = 0,
)

fun NavController.navigateToLibrary() = navigate(LibraryRoute) { launchSingleTop = true }

fun NavController.navigateToNote(edition: String, bookId: String, chapter: Int, verse: Int) =
    navigate(NoteRoute(edition = edition, bookId = bookId, chapter = chapter, verse = verse))

fun NavDestination.isLibraryTab() = hasRoute(LibraryRoute::class)

/** Public entry point of this feature. [onOpenPassage] opens the reader at a verse of an edition. */
fun NavGraphBuilder.librarySection(
    navController: NavController,
    onOpenPassage: (bookId: String, chapter: Int, verse: Int, edition: String) -> Unit,
) {
    composable<LibraryRoute> {
        LibraryRoute(
            onOpenPassage = onOpenPassage,
            onOpenNote = { navController.navigate(NoteRoute(noteId = it)) },
            onOpenHistory = { navController.navigate(HistoryRoute) { launchSingleTop = true } },
        )
    }
    composable<NoteRoute> {
        val viewModel: NoteViewModel = hiltViewModel()
        val state by viewModel.state.collectAsStateWithLifecycle()
        LaunchedEffect(viewModel) {
            viewModel.effects.collect { effect ->
                when (effect) {
                    NoteEffect.Closed -> navController.popBackStack()
                    is NoteEffect.OpenPassage -> onOpenPassage(effect.bookId, effect.chapter, effect.verse, effect.edition)
                }
            }
        }
        NoteScreen(state, viewModel::onIntent)
    }
    composable<HistoryRoute> {
        val viewModel: HistoryViewModel = hiltViewModel()
        val state by viewModel.state.collectAsStateWithLifecycle()
        HistoryScreen(state, onBack = navController::popBackStack, onOpen = { onOpenPassage(it.bookId, it.chapter, it.verse, it.translationId) })
    }
}

@Composable
private fun LibraryRoute(
    onOpenPassage: (String, Int, Int, String) -> Unit,
    onOpenNote: (String) -> Unit,
    onOpenHistory: () -> Unit,
    viewModel: LibraryViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current
    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is LibraryEffect.Deleted -> {
                    snackbar.currentSnackbarData?.dismiss()
                    val result = snackbar.showSnackbar(context.getString(effect.message), context.getString(R.string.library_undo), duration = SnackbarDuration.Short)
                    if (result == SnackbarResult.ActionPerformed) viewModel.onIntent(LibraryIntent.Undo)
                }
            }
        }
    }
    Box(Modifier.fillMaxSize()) {
        LibraryScreen(state, viewModel::onIntent, onOpenPassage, onOpenNote, onOpenHistory)
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }
}
