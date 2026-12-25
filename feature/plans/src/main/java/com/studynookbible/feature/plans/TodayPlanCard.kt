package com.studynookbible.feature.plans

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Surface
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import com.studynookbible.core.domain.plan.PlanStatus
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import com.studynookbible.core.designsystem.Icon
import com.studynookbible.core.designsystem.Spacing
import com.studynookbible.core.domain.plan.ChapterRef
import com.studynookbible.feature.plans.list.PlansViewModel

/**
 * The plan's line inside Home's Today card: today's reading of the current plan with one tap to read it,
 * or a nudge to find one. It takes its colours from the card around it.
 */
@Composable
fun TodayPlanCard(
    onOpenPlans: () -> Unit,
    onOpenPlan: (String) -> Unit,
    onOpenChapter: (ChapterRef, String) -> Unit,
) {
    val viewModel: PlansViewModel = hiltViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    if (state.isLoading) return
    val card = state.active.firstOrNull()
    val ink = LocalContentColor.current
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable { if (card != null) onOpenPlan(card.id) else onOpenPlans() },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        Icon(AppIcon.DateRange, contentDescription = null, modifier = Modifier.size(22.dp))
        Column(Modifier.weight(1f)) {
            if (card != null) {
                Text(
                    if (card.isTodayDone) stringResource(R.string.plan_today_done) else "${stringResource(R.string.plan_day_of, card.dayNumber, card.totalDays)} · ${statusText(card.status)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = ink.copy(alpha = .8f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(card.reading, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            } else {
                Text(stringResource(R.string.plans_find_title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(stringResource(R.string.plans_find_body), style = MaterialTheme.typography.bodySmall, color = ink.copy(alpha = .8f), maxLines = 2)
            }
        }
        val next = card?.nextChapter
        if (card != null && next != null && card.status != PlanStatus.Paused) {
            Surface(onClick = { onOpenChapter(next, card.edition) }, color = ink.copy(alpha = .16f), contentColor = ink, shape = CircleShape) {
                Text(
                    stringResource(if (card.isTodayDone) R.string.plan_read_ahead else R.string.plan_read),
                    Modifier.padding(horizontal = 18.dp, vertical = 9.dp),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        } else if (card == null) {
            Icon(AppIcon.ArrowForward, contentDescription = null, modifier = Modifier.size(20.dp))
        }
    }
}
