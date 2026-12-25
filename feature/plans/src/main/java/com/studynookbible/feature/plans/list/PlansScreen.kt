package com.studynookbible.feature.plans.list

import com.studynookbible.core.designsystem.readableWidth
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedCard
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import com.studynookbible.core.designsystem.CardPattern
import com.studynookbible.core.designsystem.cardPattern
import com.studynookbible.feature.plans.statusText
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.studynookbible.core.designsystem.AppIcon
import com.studynookbible.core.designsystem.BibleTheme
import com.studynookbible.core.designsystem.Icon
import com.studynookbible.core.designsystem.Spacing
import com.studynookbible.core.domain.DOUAY_RHEIMS_ID
import com.studynookbible.core.domain.plan.ChapterRef
import com.studynookbible.core.domain.plan.PlanCatalog
import com.studynookbible.core.domain.plan.PlanStatus
import com.studynookbible.core.domain.plan.PlanTemplate
import com.studynookbible.feature.plans.PlanCardUi
import com.studynookbible.feature.plans.PlanHeroCard
import com.studynookbible.feature.plans.PlanRowCard
import com.studynookbible.feature.plans.R
import com.studynookbible.feature.plans.templateDescription
import com.studynookbible.feature.plans.templateTitle

@Composable
internal fun PlansScreen(
    state: PlansState,
    onOpenPlan: (String) -> Unit,
    onOpenSetup: (String) -> Unit,
    onRead: (ChapterRef, String) -> Unit,
) {
    var showFinished by rememberSaveable { mutableStateOf(false) }
    LazyColumn(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).readableWidth(),
        contentPadding = PaddingValues(horizontal = Spacing.l, vertical = Spacing.l),
        verticalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        item { Header(state.active.firstOrNull()) }
        if (state.isLoading) return@LazyColumn
        if (state.active.isEmpty()) {
            item { IntroCard(onStart = { onOpenSetup(QUICK_START) }) }
        } else {
            items(state.active, key = { it.id }) { card ->
                if (card == state.active.first()) PlanHeroCard(card, onOpen = { onOpenPlan(card.id) }, onRead = { onRead(it, card.edition) }, lead = true)
                else PlanRowCard(card, onOpen = { onOpenPlan(card.id) })
            }
        }
        item { SectionLabel(stringResource(R.string.plans_start_new), Modifier.padding(top = Spacing.m)) }
        item {
            Row(
                Modifier.bleed(Spacing.l).horizontalScroll(rememberScrollState()).padding(horizontal = Spacing.l).height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(Spacing.m),
            ) {
                state.templates.forEach { template -> TemplateTile(template, suggested = state.active.isEmpty() && template.id == QUICK_START, onClick = { onOpenSetup(template.id) }) }
            }
        }
        item { CreateOwnCard(onClick = { onOpenSetup(PlanCatalog.CUSTOM_ID) }) }
        if (state.finished.isNotEmpty()) {
            item { FinishedToggle(state.finished.size, showFinished, onToggle = { showFinished = !showFinished }) }
            if (showFinished) items(state.finished, key = { it.id }) { card -> PlanRowCard(card, onOpen = { onOpenPlan(card.id) }) }
        }
    }
}

/** The title, with where the current plan stands in place of the tagline once one is running. */
@Composable
private fun Header(current: PlanCardUi?) {
    Column(Modifier.padding(bottom = Spacing.xs), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Text(stringResource(R.string.plans_title), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
        Text(
            if (current == null || current.status == PlanStatus.Completed) stringResource(R.string.plans_subtitle)
            else "${stringResource(R.string.plan_day_of, current.dayNumber, current.totalDays)} · ${statusText(current.status)}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Widens content past the list's side padding of [by], so a scrolling row runs to the screen edges. */
private fun Modifier.bleed(by: Dp) = layout { measurable, constraints ->
    val extra = by.roundToPx() * 2
    val placeable = measurable.measure(constraints.copy(minWidth = constraints.minWidth + extra, maxWidth = constraints.maxWidth + extra))
    layout(placeable.width - extra, placeable.height) { placeable.place(-extra / 2, 0) }
}

/** The plan offered first to someone with none: short enough to finish. */
private const val QUICK_START = "gospels30"

@Composable
private fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(text.uppercase(), modifier, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
}

@Composable
private fun IntroCard(onStart: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = MaterialTheme.shapes.extraLarge) {
        Column(
            Modifier.fillMaxWidth()
                .cardPattern(CardPattern.Waves, MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = .3f), animate = true)
                .padding(Spacing.l),
            verticalArrangement = Arrangement.spacedBy(Spacing.s),
        ) {
            Icon(AppIcon.DateRange, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(32.dp))
            Text(stringResource(R.string.plans_empty_title), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onPrimaryContainer)
            Text(stringResource(R.string.plans_empty_body), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
            Button(onClick = onStart, modifier = Modifier.fillMaxWidth().padding(top = Spacing.xs)) { Text(stringResource(R.string.plans_quick_start)) }
        }
    }
}

@Composable
private fun TemplateTile(template: PlanTemplate, suggested: Boolean, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = Modifier.width(188.dp).fillMaxHeight(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = if (suggested) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
    ) {
        Column(Modifier.padding(Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Text("${template.days}", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                Text(
                    pluralStringResource(R.plurals.setup_days, template.days, template.days).substringAfter(' '),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(bottom = 5.dp),
                )
            }
            Text(stringResource(templateTitle(template.id)), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(stringResource(templateDescription(template.id)), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (suggested) Tag(stringResource(R.string.plans_suggested))
            if (template.edition == DOUAY_RHEIMS_ID) Tag(stringResource(R.string.plans_catholic_tag))
        }
    }
}

@Composable
private fun Tag(text: String) {
    Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = CircleShape, modifier = Modifier.padding(top = Spacing.xs)) {
        Text(text, Modifier.padding(horizontal = 10.dp, vertical = 4.dp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSecondaryContainer)
    }
}

@Composable
private fun CreateOwnCard(onClick: () -> Unit) {
    OutlinedCard(onClick = onClick, modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large) {
        Row(Modifier.padding(Spacing.l), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
            Icon(AppIcon.Tune, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(stringResource(R.string.plans_create_title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(stringResource(R.string.plans_create_body), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(AppIcon.ArrowForward, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Finished plans fold into one row, so they don't push the plans being read down the screen. */
@Composable
private fun FinishedToggle(count: Int, expanded: Boolean, onToggle: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(top = Spacing.s).clip(MaterialTheme.shapes.medium).clickable(onClick = onToggle).padding(vertical = Spacing.s),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
    ) {
        Icon(AppIcon.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        Text(pluralStringResource(R.plurals.plans_finished_count, count, count), Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
        Icon(AppIcon.ArrowForward, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp).rotate(if (expanded) 90f else 0f))
    }
}

@Preview
@Composable
private fun PlansScreenPreview() {
    val card = PlanCardUi("1", "New Testament in 90 days", "engwebp", PlanStatus.Behind(2), .32f, 83, 260, 29, 90, "Mark 6–7", ChapterRef("MRK", 6), false, 12)
    BibleTheme { PlansScreen(PlansState(isLoading = false, active = listOf(card)), {}, {}, { _, _ -> }) }
}
