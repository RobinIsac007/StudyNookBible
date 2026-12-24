package com.studynookbible.feature.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import android.app.Activity
import android.os.Build
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.getValue
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import kotlinx.serialization.Serializable

@Serializable internal data object SettingsDestination
@Serializable internal data object LicencesDestination

fun NavController.navigateToSettings() = navigate(SettingsDestination) { launchSingleTop = true }

/** Public entry point of this feature. [onOpenAssistant] opens the offline model's setup. */
fun NavGraphBuilder.settingsSection(navController: NavController, onOpenAssistant: () -> Unit) {
    composable<SettingsDestination> {
        SettingsRoute(
            onBack = navController::popBackStack,
            onOpenLicences = { navController.navigate(LicencesDestination) { launchSingleTop = true } },
            onOpenAssistant = onOpenAssistant,
        )
    }
    composable<LicencesDestination> {
        LicencesScreen(onBack = navController::popBackStack)
    }
}

@Composable
private fun SettingsRoute(
    onBack: () -> Unit,
    onOpenLicences: () -> Unit,
    onOpenAssistant: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current
    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                // Android 13+ redraws by itself once the language is set.
                SettingsEffect.LanguageChanged -> if (Build.VERSION.SDK_INT < 33) (context as? Activity)?.recreate()
                is SettingsEffect.Message -> {
                    snackbar.currentSnackbarData?.dismiss()
                    snackbar.showSnackbar(context.getString(effect.text, *effect.args.toTypedArray()))
                }
            }
        }
    }
    Box(Modifier.fillMaxSize()) {
        SettingsScreen(state, viewModel::onIntent, onBack, onOpenLicences, onOpenAssistant)
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }
}
