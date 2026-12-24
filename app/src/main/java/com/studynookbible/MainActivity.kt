package com.studynookbible

import com.studynookbible.core.data.AndroidAppLanguage
import android.content.Context
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.rememberNavController
import com.studynookbible.core.designsystem.BibleTheme
import com.studynookbible.core.designsystem.ColorStyle
import com.studynookbible.core.domain.AppTheme
import com.studynookbible.core.domain.DOUAY_RHEIMS_ID
import com.studynookbible.core.domain.plan.ChapterRef
import com.studynookbible.feature.AppTab
import com.studynookbible.feature.BibleAppRoot
import com.studynookbible.feature.library.isLibraryTab
import com.studynookbible.feature.library.librarySection
import com.studynookbible.feature.library.navigateToLibrary
import com.studynookbible.feature.library.navigateToNote
import com.studynookbible.feature.reader.isReaderTab
import com.studynookbible.feature.reader.navigateToReader
import com.studynookbible.feature.reader.readerSection
import com.studynookbible.feature.plans.TodayPlanCard
import com.studynookbible.feature.plans.isPlansTab
import com.studynookbible.feature.plans.navigateToPlan
import com.studynookbible.feature.plans.navigateToPlans
import com.studynookbible.feature.plans.plansSection
import com.studynookbible.feature.search.navigateToSearch
import com.studynookbible.feature.search.searchSection
import com.studynookbible.feature.settings.navigateToSettings
import com.studynookbible.feature.settings.settingsSection
import com.studynookbible.feature.onboarding.OnboardingRoute
import com.studynookbible.feature.widget.TodayWidget
import com.studynookbible.feature.assistant.assistantSection
import com.studynookbible.feature.assistant.navigateToAssistant
import com.studynookbible.feature.assistant.navigateToAssistantSetup
import com.studynookbible.core.domain.LaunchExtras
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    /** Reading or plan changes show on the home-screen widget once the app is left. */
    override fun onStop() {
        super.onStop()
        TodayWidget.refresh(this)
    }

    override fun attachBaseContext(newBase: Context) = super.attachBaseContext(AndroidAppLanguage.wrap(newBase))

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val theme by viewModel.theme.collectAsStateWithLifecycle()
            // Wait for the saved theme (a few ms) so a dark-mode user never sees a light flash.
            val appTheme = theme
            if (appTheme != null) {
                val style = appTheme.colorStyle(isSystemInDarkTheme())
                DisposableEffect(style) {
                    val barStyle = if (style == ColorStyle.Dark) SystemBarStyle.dark(Color.TRANSPARENT)
                    else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    enableEdgeToEdge(statusBarStyle = barStyle, navigationBarStyle = barStyle)
                    onDispose {}
                }
                BibleTheme(style) {
                    val onboarded by viewModel.onboarded.collectAsStateWithLifecycle()
                    // Onboarding stays up until it reports how it finished, even after its flag is saved.
                    var onboarding by rememberSaveable { mutableStateOf(false) }
                    // How onboarding finished: true to choose a plan, false to start reading, null when it was not shown.
                    var firstStop by rememberSaveable { mutableStateOf<Boolean?>(null) }
                    LaunchedEffect(onboarded) { if (onboarded == false) onboarding = true }
                    when {
                        onboarded == null -> Unit
                        onboarded == false || onboarding -> OnboardingRoute { plans ->
                            firstStop = plans
                            onboarding = false
                        }
                        else -> {
                        val nav = rememberNavController()
                        // Onboarding opens the plans or the Bible, as chosen; a reminder or the widget opens where it points (once, not on rotation).
                        LaunchedEffect(Unit) {
                                when {
                                    firstStop == true -> nav.navigateToPlans()
                                    firstStop == false -> nav.navigateToReader("JHN", 1, 1)
                                    savedInstanceState != null -> Unit
                                    intent.getBooleanExtra(LaunchExtras.OPEN_PLANS, false) -> nav.navigateToPlans()
                                    else -> intent.getStringExtra(LaunchExtras.BOOK)?.let { book ->
                                        nav.navigateToReader(
                                            book,
                                            intent.getIntExtra(LaunchExtras.CHAPTER, 1),
                                            intent.getIntExtra(LaunchExtras.VERSE, 1),
                                            intent.getStringExtra(LaunchExtras.EDITION),
                                        )
                                    }
                                }
                            }
                        // A Catholic plan reads in the Douay–Rheims; others read in the language being read.
                        val openPlanChapter: (ChapterRef, String) -> Unit = { ref, edition ->
                            nav.navigateToReader(ref.bookId, ref.chapter, edition = edition.takeIf { it == DOUAY_RHEIMS_ID })
                        }
                        val openPassage: (String, Int, Int, String) -> Unit = { book, chapter, verse, edition -> nav.navigateToReader(book, chapter, verse, edition) }
                        BibleAppRoot(
                            nav = nav,
                            onOpenSettings = nav::navigateToSettings,
                            onOpenPlans = nav::navigateToPlans,
                            onOpenReader = { book, chapter, verse, edition -> nav.navigateToReader(book, chapter, verse, edition) },
                            onOpenPicker = { nav.navigateToReader(picker = true) },
                            onOpenSearch = nav::navigateToSearch,
                            onOpenLibrary = nav::navigateToLibrary,
                            onOpenAssistant = { nav.navigateToAssistant() },
                            featureTab = { destination ->
                                when {
                                    destination.isPlansTab() -> AppTab.Plans
                                    destination.isReaderTab() -> AppTab.Bible
                                    destination.isLibraryTab() -> AppTab.Library
                                    else -> null
                                }
                            },
                            todayPlanCard = {
                                TodayPlanCard(onOpenPlans = nav::navigateToPlans, onOpenPlan = nav::navigateToPlan, onOpenChapter = openPlanChapter)
                            },
                            featureDestinations = {
                                settingsSection(nav, onOpenAssistant = nav::navigateToAssistantSetup)
                                plansSection(nav, openPlanChapter)
                                readerSection(onExplain = { edition, book, chapter, verses -> nav.navigateToAssistant(edition, book, chapter, verses) }, onNote = nav::navigateToNote, onSearch = nav::navigateToSearch)
                                searchSection(onBack = nav::popBackStack, onOpenPassage = openPassage)
                                librarySection(nav, onOpenPassage = openPassage)
                                assistantSection(nav, onOpenPassage = openPassage)
                            },
                        )
                        }
                    }
                }
            }
        }
    }
}

private fun AppTheme.colorStyle(systemDark: Boolean): ColorStyle = when (this) {
    AppTheme.System -> if (systemDark) ColorStyle.Dark else ColorStyle.Light
    AppTheme.Light -> ColorStyle.Light
    AppTheme.Sepia -> ColorStyle.Sepia
    AppTheme.Dark -> ColorStyle.Dark
}
