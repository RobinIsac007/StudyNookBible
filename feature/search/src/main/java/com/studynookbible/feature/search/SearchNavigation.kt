package com.studynookbible.feature.search

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import kotlinx.serialization.Serializable

@Serializable internal data object SearchRoute

fun NavController.navigateToSearch() = navigate(SearchRoute) { launchSingleTop = true }

/** Public entry point of this feature. [onOpenPassage] opens the reader at a verse of an edition. */
fun NavGraphBuilder.searchSection(
    onBack: () -> Unit,
    onOpenPassage: (bookId: String, chapter: Int, verse: Int, edition: String) -> Unit,
) {
    composable<SearchRoute> { SearchRoute(onBack, onOpenPassage) }
}

@Composable
private fun SearchRoute(
    onBack: () -> Unit,
    onOpenPassage: (String, Int, Int, String) -> Unit,
    viewModel: SearchViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is SearchEffect.Open -> onOpenPassage(effect.bookId, effect.chapter, effect.verse, effect.edition)
            }
        }
    }
    SearchScreen(state, viewModel::onIntent, onBack)
}
