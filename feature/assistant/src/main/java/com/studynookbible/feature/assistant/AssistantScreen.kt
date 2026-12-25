package com.studynookbible.feature.assistant

import com.studynookbible.core.designsystem.CardPattern
import com.studynookbible.core.designsystem.cardPattern
import com.studynookbible.core.designsystem.readableWidth
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.studynookbible.core.designsystem.AppIcon
import com.studynookbible.core.designsystem.AppTopBar
import com.studynookbible.core.designsystem.BibleTheme
import com.studynookbible.core.designsystem.Icon
import com.studynookbible.core.domain.assistant.Answer

@Composable
internal fun AssistantScreen(state: AssistantState, onIntent: (AssistantIntent) -> Unit, onBack: () -> Unit, onOpenSetup: () -> Unit) {
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).imePadding()) {
        AppTopBar(stringResource(R.string.assistant_title), onBack) {
            IconButton(onClick = onOpenSetup) { Icon(AppIcon.Settings, stringResource(R.string.assistant_model_settings)) }
        }
        Column(Modifier.weight(1f).readableWidth()) {
            if (!state.modelInstalled) ModelBanner(onOpenSetup)
            if (state.focus != null) InputChip(
                selected = true,
                onClick = { onIntent(AssistantIntent.ClearFocus) },
                label = { Text(stringResource(R.string.assistant_about, state.focusLabel)) },
                trailingIcon = { Icon(AppIcon.Close, stringResource(R.string.assistant_clear_focus), Modifier.size(16.dp)) },
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            val list = rememberLazyListState()
            val last = state.turns.lastOrNull()
            LaunchedEffect(state.turns.size, last?.draft?.length, last?.status) { if (state.turns.isNotEmpty()) list.animateScrollToItem(state.turns.lastIndex) }
            if (state.turns.isEmpty()) Welcome(state, onIntent, Modifier.weight(1f))
            else LazyColumn(Modifier.weight(1f), state = list, contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                items(state.turns, key = Turn::id) { TurnItem(it, onIntent, onOpenSetup) }
            }
            InputBar(state, onIntent)
        }
    }
}

@Composable
private fun ModelBanner(onOpenSetup: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
        Row(Modifier.padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.assistant_no_model), Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSecondaryContainer)
            TextButton(onClick = onOpenSetup) { Text(stringResource(R.string.assistant_set_up)) }
        }
    }
}

@Composable
private fun Welcome(state: AssistantState, onIntent: (AssistantIntent) -> Unit, modifier: Modifier) {
    Column(modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(72.dp)) {
            Box(contentAlignment = Alignment.Center) { Icon(AppIcon.QuestionAnswer, null, Modifier.size(34.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer) }
        }
        Text(
            if (state.focus != null) stringResource(R.string.assistant_welcome_focus, state.focusLabel) else stringResource(R.string.assistant_welcome),
            Modifier.padding(top = 16.dp),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
        )
        Text(
            stringResource(R.string.assistant_welcome_body),
            Modifier.padding(top = 8.dp, bottom = 20.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        val suggestions = if (state.focus != null) listOf(R.string.assistant_suggest_explain, R.string.assistant_suggest_god, R.string.assistant_suggest_apply)
        else listOf(R.string.assistant_suggest_worry, R.string.assistant_suggest_grace, R.string.assistant_suggest_forgive)
        suggestions.forEach { suggestion ->
            val text = stringResource(suggestion)
            OutlinedCard(onClick = { onIntent(AssistantIntent.Ask(text)) }, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                Text(text, Modifier.fillMaxWidth().cardPattern(CardPattern.Waves).padding(horizontal = 16.dp, vertical = 12.dp), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TurnItem(turn: Turn, onIntent: (AssistantIntent) -> Unit, onOpenSetup: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(
            shape = RoundedCornerShape(18.dp, 18.dp, 4.dp, 18.dp),
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.align(Alignment.End).widthIn(max = 300.dp),
        ) {
            Text(turn.question, Modifier.padding(horizontal = 14.dp, vertical = 10.dp), color = MaterialTheme.colorScheme.onPrimary)
        }
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer), modifier = Modifier.fillMaxWidth().animateContentSize()) {
            Column(Modifier.fillMaxWidth().cardPattern(CardPattern.Waves).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                when (turn.status) {
                    TurnStatus.Searching -> Working(R.string.assistant_reading)
                    TurnStatus.Writing -> {
                        Working(R.string.assistant_writing)
                        Text(turn.draft, style = MaterialTheme.typography.bodyLarge)
                    }
                    TurnStatus.Done -> turn.answer?.let { AnswerParts(it) }
                    TurnStatus.Stopped -> {
                        if (turn.draft.isNotBlank()) Text(turn.draft, style = MaterialTheme.typography.bodyLarge)
                        Text(stringResource(R.string.assistant_stopped), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    TurnStatus.NeedsModel -> {
                        Text(stringResource(R.string.assistant_verses_only), style = MaterialTheme.typography.bodyMedium)
                        TextButton(onClick = onOpenSetup, contentPadding = PaddingValues(0.dp)) { Text(stringResource(R.string.assistant_set_up_model)) }
                        turn.evidence.forEach { chip ->
                            Column(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable { onIntent(AssistantIntent.OpenEvidence(chip)) }.padding(vertical = 4.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(chip.label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                                Text(chip.text, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                    TurnStatus.NothingFound -> Text(stringResource(R.string.assistant_nothing_found), style = MaterialTheme.typography.bodyMedium)
                    TurnStatus.Failed -> Text(stringResource(R.string.assistant_failed), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                }
                if (turn.evidence.isNotEmpty() && turn.status != TurnStatus.NeedsModel) {
                    HorizontalDivider()
                    Text(stringResource(R.string.assistant_verses), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        turn.evidence.forEach { chip ->
                            AssistChip(
                                onClick = { onIntent(AssistantIntent.OpenEvidence(chip)) },
                                label = { Text(chip.label) },
                                leadingIcon = { Icon(AppIcon.MenuBook, null, Modifier.size(16.dp)) },
                            )
                        }
                    }
                }
                if (turn.status == TurnStatus.Done) Text(
                    stringResource(R.string.assistant_check),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun Working(text: Int) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
        Text(stringResource(text), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun AnswerParts(answer: Answer) {
    Section(R.string.assistant_text_says, answer.textSays, MaterialTheme.colorScheme.primary)
    answer.interpretation?.let { Section(R.string.assistant_interpretation, it, MaterialTheme.colorScheme.tertiary) }
    if (answer.removedCitations > 0) Text(
        stringResource(R.string.assistant_removed, answer.removedCitations),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun Section(title: Int, text: String, color: androidx.compose.ui.graphics.Color) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(title), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = color)
        Text(text, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun InputBar(state: AssistantState, onIntent: (AssistantIntent) -> Unit) {
    Row(
        Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OutlinedTextField(
            value = state.input,
            onValueChange = { onIntent(AssistantIntent.Type(it)) },
            modifier = Modifier.weight(1f),
            placeholder = { Text(stringResource(R.string.assistant_hint)) },
            shape = RoundedCornerShape(24.dp),
            maxLines = 4,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { onIntent(AssistantIntent.Send) }),
        )
        if (state.isAnswering) FilledIconButton(onClick = { onIntent(AssistantIntent.Stop) }, modifier = Modifier.size(52.dp)) {
            Icon(AppIcon.Stop, stringResource(R.string.assistant_stop))
        } else FilledIconButton(onClick = { onIntent(AssistantIntent.Send) }, enabled = state.input.isNotBlank(), modifier = Modifier.size(52.dp)) {
            Icon(AppIcon.Send, stringResource(R.string.assistant_send))
        }
    }
}

@Preview
@Composable
private fun AssistantPreview() = BibleTheme {
    AssistantScreen(
        AssistantState(
            modelInstalled = true,
            turns = listOf(
                Turn(
                    0, "What is grace?", TurnStatus.Done,
                    evidence = listOf(EvidenceChip("Ephesians 2:8–9", "engwebp", "EPH", 2, 8)),
                    answer = Answer("We are saved by grace through faith [Ephesians 2:8].", "Grace is often understood as God's undeserved kindness."),
                ),
            ),
        ),
        onIntent = {}, onBack = {}, onOpenSetup = {},
    )
}
