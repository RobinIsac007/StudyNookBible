package com.studynookbible.feature.plans

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.studynookbible.core.designsystem.AppIcon
import com.studynookbible.core.designsystem.CardPattern
import com.studynookbible.core.designsystem.Icon
import com.studynookbible.core.designsystem.Spacing
import com.studynookbible.core.domain.plan.ChapterRef
import com.studynookbible.feature.plans.list.PlansViewModel

/** The Home screen's plan section: today's reading of the current plan, or a nudge to start one. */
@Composable
fun TodayPlanCard(
    onOpenPlans: () -> Unit,
    onOpenPlan: (String) -> Unit,
    onOpenChapter: (ChapterRef, String) -> Unit,
) {
    val viewModel: PlansViewModel = hiltViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    if (state.isLoading) return
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.plans_today_home_title), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            Text(
                stringResource(R.string.plans_see_all),
                Modifier.clickable(onClick = onOpenPlans).padding(Spacing.s),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        val card = state.active.firstOrNull()
        if (card != null) {
            PlanHeroCard(card, onOpen = { onOpenPlan(card.id) }, onRead = { onOpenChapter(it, card.edition) }, pattern = CardPattern.Waves)
        } else {
            Card(
                onClick = onOpenPlans,
                shape = MaterialTheme.shapes.extraLarge,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Row(Modifier.padding(Spacing.l), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
                    Icon(AppIcon.DateRange, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(stringResource(R.string.plans_find_title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(stringResource(R.string.plans_find_body), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Icon(AppIcon.ArrowForward, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
