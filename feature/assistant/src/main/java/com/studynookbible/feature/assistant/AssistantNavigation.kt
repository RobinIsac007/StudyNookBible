package com.studynookbible.feature.assistant

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.studynookbible.feature.assistant.setup.SetupRoute
import kotlinx.serialization.Serializable

/** Ask the Bible, optionally about [verses] (comma-separated; empty for the whole chapter) of [bookId] [chapter]. */
@Serializable
internal data class AssistantDestination(val edition: String? = null, val bookId: String? = null, val chapter: Int = 0, val verses: String = "")

@Serializable
internal data object AssistantSetupDestination

fun NavController.navigateToAssistant(edition: String? = null, bookId: String? = null, chapter: Int = 0, verses: List<Int> = emptyList()) =
    navigate(AssistantDestination(edition, bookId, chapter, verses.joinToString(","))) { launchSingleTop = true }

/** The offline model's setup: download, import or remove. */
fun NavController.navigateToAssistantSetup() = navigate(AssistantSetupDestination) { launchSingleTop = true }

/** Public entry point of this feature. [onOpenPassage] opens a verse (book, chapter, verse, edition) in the reader. */
fun NavGraphBuilder.assistantSection(navController: NavController, onOpenPassage: (String, Int, Int, String) -> Unit) {
    composable<AssistantDestination> {
        AssistantRoute(onBack = navController::popBackStack, onOpenSetup = navController::navigateToAssistantSetup, onOpenPassage = onOpenPassage)
    }
    composable<AssistantSetupDestination> { SetupRoute(onBack = navController::popBackStack) }
}

@Composable
private fun AssistantRoute(
    onBack: () -> Unit,
    onOpenSetup: () -> Unit,
    onOpenPassage: (String, Int, Int, String) -> Unit,
    viewModel: AssistantViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LifecycleResumeEffect(viewModel) {
        viewModel.onIntent(AssistantIntent.Refresh)
        onPauseOrDispose {}
    }
    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is AssistantEffect.OpenPassage -> with(effect.chip) { onOpenPassage(bookId, chapter, verse, edition) }
            }
        }
    }
    AssistantScreen(state, viewModel::onIntent, onBack, onOpenSetup)
}
