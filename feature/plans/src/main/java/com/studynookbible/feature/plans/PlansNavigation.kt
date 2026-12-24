package com.studynookbible.feature.plans

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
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
import com.studynookbible.core.domain.plan.ChapterRef
import com.studynookbible.feature.plans.details.PlanDetailsEffect
import com.studynookbible.feature.plans.details.PlanDetailsScreen
import com.studynookbible.feature.plans.details.PlanDetailsViewModel
import com.studynookbible.feature.plans.list.PlansScreen
import com.studynookbible.feature.plans.list.PlansViewModel
import com.studynookbible.feature.plans.setup.PlanSetupEffect
import com.studynookbible.feature.plans.setup.PlanSetupScreen
import com.studynookbible.feature.plans.setup.PlanSetupViewModel
import kotlinx.serialization.Serializable

@Serializable internal data object PlansRoute
@Serializable internal data class PlanDetailsRoute(val planId: String)
@Serializable internal data class PlanSetupRoute(val templateId: String)

fun NavController.navigateToPlans() = navigate(PlansRoute) { launchSingleTop = true }
fun NavController.navigateToPlan(planId: String) = navigate(PlanDetailsRoute(planId)) { launchSingleTop = true }

/** True for the Plans tab itself, where the app shows its bottom bar. */
fun NavDestination.isPlansTab(): Boolean = hasRoute<PlansRoute>()

/** Public entry point of this feature. [onOpenChapter] opens a plan chapter in the reader, in the plan's edition. */
fun NavGraphBuilder.plansSection(navController: NavController, onOpenChapter: (ChapterRef, String) -> Unit) {
    composable<PlansRoute> {
        val viewModel: PlansViewModel = hiltViewModel()
        val state by viewModel.state.collectAsStateWithLifecycle()
        PlansScreen(
            state = state,
            onOpenPlan = navController::navigateToPlan,
            onOpenSetup = { navController.navigate(PlanSetupRoute(it)) { launchSingleTop = true } },
            onRead = onOpenChapter,
        )
    }
    composable<PlanDetailsRoute> {
        val viewModel: PlanDetailsViewModel = hiltViewModel()
        val state by viewModel.state.collectAsStateWithLifecycle()
        val snackbar = remember { SnackbarHostState() }
        val context = LocalContext.current
        LaunchedEffect(viewModel) {
            viewModel.effects.collect { effect ->
                when (effect) {
                    PlanDetailsEffect.Deleted -> navController.popBackStack()
                    is PlanDetailsEffect.Message -> snackbar.showSnackbar(context.getString(effect.text))
                }
            }
        }
        PlanDetailsScreen(state, snackbar, viewModel::onIntent, onBack = navController::popBackStack, onRead = onOpenChapter)
    }
    composable<PlanSetupRoute> {
        val viewModel: PlanSetupViewModel = hiltViewModel()
        val state by viewModel.state.collectAsStateWithLifecycle()
        LaunchedEffect(viewModel) {
            viewModel.effects.collect { effect ->
                when (effect) {
                    is PlanSetupEffect.Started -> navController.navigate(PlanDetailsRoute(effect.planId)) {
                        popUpTo<PlansRoute>()
                    }
                }
            }
        }
        PlanSetupScreen(state, viewModel::onIntent, onBack = navController::popBackStack)
    }
}
