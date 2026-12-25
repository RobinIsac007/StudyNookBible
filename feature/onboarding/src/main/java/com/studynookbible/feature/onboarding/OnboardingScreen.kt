package com.studynookbible.feature.onboarding

import com.studynookbible.core.designsystem.CardPattern
import com.studynookbible.core.designsystem.cardPattern
import com.studynookbible.core.designsystem.readableWidth
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.studynookbible.core.designsystem.BibleTheme
import com.studynookbible.core.designsystem.TimeDialog
import com.studynookbible.core.designsystem.formatTime
import com.studynookbible.core.designsystem.readingLineHeight
import com.studynookbible.core.domain.AppTheme
import com.studynookbible.core.domain.Edition
import com.studynookbible.core.domain.ReadingPreferences

/** First-run setup, shown before the app. [onFinished] says whether the person wants to choose a reading plan. */
@Composable
fun OnboardingRoute(onFinished: (openPlans: Boolean) -> Unit) {
    val viewModel: OnboardingViewModel = hiltViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is OnboardingEffect.Done -> onFinished(effect.openPlans)
            }
        }
    }
    OnboardingScreen(state, viewModel::onIntent)
}

@Composable
private fun OnboardingScreen(state: OnboardingState, onIntent: (OnboardingIntent) -> Unit) {
    BackHandler(enabled = state.step != Step.Bible) { onIntent(OnboardingIntent.Back) }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
    Column(Modifier.fillMaxSize().safeDrawingPadding().readableWidth().padding(horizontal = 24.dp)) {
        Progress(state.step)
        AnimatedContent(state.step, Modifier.weight(1f), label = "step") { step ->
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                when (step) {
                    Step.Bible -> BibleStep(state, onIntent)
                    Step.Comfort -> ComfortStep(state, onIntent)
                    Step.Habit -> HabitStep(state, onIntent)
                }
            }
        }
        Buttons(state, onIntent)
    }
    }
}

@Composable
private fun Progress(step: Step) {
    Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Step.entries.forEach {
            val color = if (it.ordinal <= step.ordinal) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest
            Box(Modifier.weight(1f).height(4.dp).clip(CircleShape).background(color))
        }
    }
}

@Composable
private fun Heading(title: Int, body: Int) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(title), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
        Text(stringResource(body), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun BibleStep(state: OnboardingState, onIntent: (OnboardingIntent) -> Unit) {
    Heading(R.string.onboarding_bible_title, R.string.onboarding_bible_body)
    state.editions.forEach { edition ->
        val selected = edition == state.edition
        Card(
            colors = CardDefaults.cardColors(
                containerColor = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainer,
            ),
            modifier = Modifier.fillMaxWidth().selectable(selected, role = Role.RadioButton) { onIntent(OnboardingIntent.SelectEdition(edition)) },
        ) {
            Row(Modifier.fillMaxWidth().cardPattern(CardPattern.Ribbon).padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(edition.label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(edition.title, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                RadioButton(selected, onClick = null)
            }
        }
    }
    Text(stringResource(R.string.onboarding_bible_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun ComfortStep(state: OnboardingState, onIntent: (OnboardingIntent) -> Unit) {
    Heading(R.string.onboarding_comfort_title, R.string.onboarding_comfort_body)
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        AppTheme.entries.forEachIndexed { index, theme ->
            SegmentedButton(
                selected = theme == state.theme,
                onClick = { onIntent(OnboardingIntent.SelectTheme(theme)) },
                shape = SegmentedButtonDefaults.itemShape(index, AppTheme.entries.size),
                icon = {},
            ) { Text(stringResource(theme.label())) }
        }
    }
    Text(stringResource(R.string.onboarding_text_size), style = MaterialTheme.typography.titleSmall)
    val range = ReadingPreferences.FontSizeRange
    Slider(
        value = state.fontSize.toFloat(),
        onValueChange = { onIntent(OnboardingIntent.ChangeFontSize(it.toInt())) },
        valueRange = range.first.toFloat()..range.last.toFloat(),
        steps = range.last - range.first - 1,
    )
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
        Column(Modifier.fillMaxWidth().cardPattern(CardPattern.Ribbon).padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                state.sample,
                fontSize = state.fontSize.sp,
                lineHeight = readingLineHeight(state.fontSize, state.lineSpacing),
                style = MaterialTheme.typography.bodyLarge,
            )
            Text(
                state.sampleReference,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun HabitStep(state: OnboardingState, onIntent: (OnboardingIntent) -> Unit) {
    var picking by rememberSaveable { mutableStateOf(false) }
    Heading(R.string.onboarding_habit_title, R.string.onboarding_habit_body)
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
        Row(Modifier.fillMaxWidth().cardPattern(CardPattern.Ribbon).padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.onboarding_reminder), style = MaterialTheme.typography.titleMedium)
                Text(
                    if (state.remind) stringResource(R.string.onboarding_reminder_at, formatTime(state.hour, state.minute))
                    else stringResource(R.string.onboarding_reminder_off),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(state.remind, onCheckedChange = { onIntent(OnboardingIntent.SetRemind(it)) })
        }
        if (state.remind) TextButton(onClick = { picking = true }, modifier = Modifier.padding(start = 4.dp, bottom = 4.dp)) {
            Text(stringResource(R.string.onboarding_change_time))
        }
    }
    Text(stringResource(R.string.onboarding_habit_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    if (picking) TimeDialog(stringResource(R.string.onboarding_reminder), state.hour, state.minute, onDismiss = { picking = false }) { hour, minute ->
        picking = false
        onIntent(OnboardingIntent.SetTime(hour, minute))
    }
}

@Composable
private fun Buttons(state: OnboardingState, onIntent: (OnboardingIntent) -> Unit) {
    val context = LocalContext.current
    var openPlans by rememberSaveable { mutableStateOf(false) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        onIntent(OnboardingIntent.Finish(openPlans, remind = granted))
    }
    // The reminder needs notifications; Android 13+ asks for them first.
    val finish = { plans: Boolean ->
        openPlans = plans
        val ask = state.remind && Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        if (ask) permission.launch(Manifest.permission.POST_NOTIFICATIONS) else onIntent(OnboardingIntent.Finish(plans, remind = true))
    }
    Column(Modifier.fillMaxWidth().padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (state.step == Step.Habit) {
            Button(onClick = { finish(true) }, Modifier.fillMaxWidth()) { Text(stringResource(R.string.onboarding_choose_plan)) }
            OutlinedButton(onClick = { finish(false) }, Modifier.fillMaxWidth()) { Text(stringResource(R.string.onboarding_start_reading)) }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (state.step != Step.Bible) TextButton(onClick = { onIntent(OnboardingIntent.Back) }) { Text(stringResource(R.string.onboarding_back)) }
                Spacer(Modifier.weight(1f))
                Button(onClick = { onIntent(OnboardingIntent.Next) }, enabled = state.editions.isNotEmpty()) {
                    Text(stringResource(R.string.onboarding_next))
                }
            }
        }
    }
}

private fun AppTheme.label(): Int = when (this) {
    AppTheme.System -> R.string.onboarding_theme_system
    AppTheme.Light -> R.string.onboarding_theme_light
    AppTheme.Sepia -> R.string.onboarding_theme_sepia
    AppTheme.Dark -> R.string.onboarding_theme_dark
}

@Preview
@Composable
private fun OnboardingPreview() = BibleTheme {
    OnboardingScreen(OnboardingState(editions = listOf(Edition.Tamil, Edition.English), sample = "For God so loved the world…"), onIntent = {})
}
