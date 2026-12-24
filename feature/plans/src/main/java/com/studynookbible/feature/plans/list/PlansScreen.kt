package com.studynookbible.feature.plans.list

import com.studynookbible.core.designsystem.readableWidth
import androidx.compose.foundation.background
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
    LazyColumn(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).readableWidth(),
        contentPadding = PaddingValues(horizontal = Spacing.l, vertical = Spacing.l),
        verticalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        item {
            Column(Modifier.padding(bottom = Spacing.s), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Text(stringResource(R.string.plans_title), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
                Text(stringResource(R.string.plans_subtitle), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (state.isLoading) return@LazyColumn
        if (state.active.isEmpty()) {
            item { IntroCard() }
        } else {
            item { SectionLabel(stringResource(R.string.plans_your_plans)) }
            items(state.active, key = { it.id }) { card ->
                if (card == state.active.first()) PlanHeroCard(card, onOpen = { onOpenPlan(card.id) }, onRead = { onRead(it, card.edition) })
                else PlanRowCard(card, onOpen = { onOpenPlan(card.id) })
            }
        }
        item { SectionLabel(stringResource(R.string.plans_start_new), Modifier.padding(top = Spacing.m)) }
        items(state.templates, key = { it.id }) { template -> TemplateCard(template, onClick = { onOpenSetup(template.id) }) }
        item { CreateOwnCard(onClick = { onOpenSetup(PlanCatalog.CUSTOM_ID) }) }
        if (state.finished.isNotEmpty()) {
            item { SectionLabel(stringResource(R.string.plans_finished), Modifier.padding(top = Spacing.m)) }
            items(state.finished, key = { it.id }) { card -> PlanRowCard(card, onOpen = { onOpenPlan(card.id) }) }
        }
    }
}

@Composable
private fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(text.uppercase(), modifier, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
}

@Composable
private fun IntroCard() {
    Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = MaterialTheme.shapes.extraLarge) {
        Column(Modifier.fillMaxWidth().padding(Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Text(stringResource(R.string.plans_empty_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onPrimaryContainer)
            Text(stringResource(R.string.plans_empty_body), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
        }
    }
}

@Composable
private fun TemplateCard(template: PlanTemplate, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Row(Modifier.padding(Spacing.l), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
            Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = MaterialTheme.shapes.medium, modifier = Modifier.size(52.dp)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Text("${template.days}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSecondaryContainer)
                    Text(pluralStringResource(R.plurals.setup_days, template.days, template.days).substringAfter(' '), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSecondaryContainer)
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(stringResource(templateTitle(template.id)), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(stringResource(templateDescription(template.id)), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (template.edition == DOUAY_RHEIMS_ID) Text(stringResource(R.string.plans_catholic_tag), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }
            Icon(AppIcon.ArrowForward, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun CreateOwnCard(onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
    ) {
        Row(Modifier.padding(Spacing.l), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
            Icon(AppIcon.Tune, contentDescription = null)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(stringResource(R.string.plans_create_title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(stringResource(R.string.plans_create_body), style = MaterialTheme.typography.bodySmall)
            }
            Icon(AppIcon.ArrowForward, contentDescription = null)
        }
    }
}

@Preview
@Composable
private fun PlansScreenPreview() {
    val card = PlanCardUi("1", "New Testament in 90 days", "engwebp", PlanStatus.Behind(2), .32f, 83, 260, 29, 90, "Mark 6–7", ChapterRef("MRK", 6), false, 12)
    BibleTheme { PlansScreen(PlansState(isLoading = false, active = listOf(card)), {}, {}, { _, _ -> }) }
}
