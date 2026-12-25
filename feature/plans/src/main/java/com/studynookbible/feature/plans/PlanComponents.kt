package com.studynookbible.feature.plans

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.studynookbible.core.designsystem.AppIcon
import com.studynookbible.core.designsystem.CardPattern
import com.studynookbible.core.designsystem.Icon
import com.studynookbible.core.designsystem.cardPattern
import com.studynookbible.core.designsystem.Spacing
import com.studynookbible.core.domain.plan.ChapterRef
import com.studynookbible.core.domain.plan.PlanStatus

@Composable
internal fun ProgressRing(progress: Float, size: Dp, color: Color = MaterialTheme.colorScheme.primary, track: Color = MaterialTheme.colorScheme.outlineVariant) {
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(progress = { progress.coerceIn(0f, 1f) }, modifier = Modifier.fillMaxSize(), strokeWidth = 4.dp, color = color, trackColor = track)
        Text("${(progress.coerceIn(0f, 1f) * 100).toInt()}%", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = color)
    }
}

@Composable
internal fun statusText(status: PlanStatus): String = when (status) {
    PlanStatus.OnTrack -> stringResource(R.string.plan_status_on_track)
    PlanStatus.Paused -> stringResource(R.string.plan_status_paused)
    PlanStatus.Completed -> stringResource(R.string.plan_status_completed)
    is PlanStatus.Behind -> pluralStringResource(R.plurals.plan_status_behind, status.days, status.days)
    is PlanStatus.Ahead -> pluralStringResource(R.plurals.plan_status_ahead, status.days, status.days)
    is PlanStatus.Upcoming -> pluralStringResource(R.plurals.plan_status_upcoming, status.inDays, status.inDays)
}

@Composable
internal fun StatusChip(status: PlanStatus, onTint: Boolean = false) {
    val behind = status is PlanStatus.Behind
    val container = when {
        behind -> MaterialTheme.colorScheme.errorContainer
        onTint -> MaterialTheme.colorScheme.surface.copy(alpha = .55f)
        else -> MaterialTheme.colorScheme.primaryContainer
    }
    val content = if (behind) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onPrimaryContainer
    Surface(color = container, shape = CircleShape) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(Modifier.size(7.dp).background(content, CircleShape))
            Text(statusText(status), style = MaterialTheme.typography.labelMedium, color = content, maxLines = 1)
        }
    }
}

/**
 * The main card for a plan, today's reading first: what to read, one tap to start it, then where the plan stands.
 * [lead] tints it as the head of the Plans screen, where its [pattern] also drifts.
 */
@Composable
internal fun PlanHeroCard(
    card: PlanCardUi,
    onOpen: () -> Unit,
    onRead: (ChapterRef) -> Unit,
    modifier: Modifier = Modifier,
    pattern: CardPattern = CardPattern.Waves,
    lead: Boolean = false,
) {
    val container = if (lead) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
    Card(
        onClick = onOpen,
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = container),
        elevation = CardDefaults.cardElevation(defaultElevation = if (lead) 3.dp else 1.dp),
    ) {
        val ink = LocalContentColor.current
        val faint = ink.copy(alpha = .72f)
        val patternColor = if (lead) ink.copy(alpha = .3f) else MaterialTheme.colorScheme.primary.copy(alpha = .28f)
        Column(
            Modifier.fillMaxWidth().cardPattern(pattern, patternColor, animate = lead).padding(Spacing.l),
            verticalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    Text(card.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    StatusChip(card.status, onTint = lead)
                }
                ProgressRing(card.progress, 52.dp, track = ink.copy(alpha = .15f))
            }
            if (card.status == PlanStatus.Completed) {
                Text(stringResource(R.string.plan_complete_title), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        if (card.isTodayDone) stringResource(R.string.plan_today_done) else stringResource(R.string.plan_day_of, card.dayNumber, card.totalDays).uppercase(),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(card.reading, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                val next = card.nextChapter
                if (next != null && card.status != PlanStatus.Paused) Button(onClick = { onRead(next) }, modifier = Modifier.fillMaxWidth()) {
                    Icon(AppIcon.MenuBook, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(
                        if (card.isTodayDone) stringResource(R.string.plan_read_ahead) else stringResource(R.string.plan_read),
                        Modifier.padding(start = Spacing.s),
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                LinearProgressIndicator(
                    progress = { card.progress.coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth(),
                    trackColor = ink.copy(alpha = .12f),
                    drawStopIndicator = {},
                )
                Row(Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.plan_chapters_read, card.readChapters, card.totalChapters), Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, color = faint)
                    if (card.daysReadThisMonth > 0) Text(
                        pluralStringResource(R.plurals.plan_days_read_month, card.daysReadThisMonth, card.daysReadThisMonth),
                        style = MaterialTheme.typography.labelSmall,
                        color = faint,
                    )
                }
            }
        }
    }
}

@Composable
internal fun PlanRowCard(card: PlanCardUi, onOpen: () -> Unit) {
    Card(
        onClick = onOpen,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Row(Modifier.padding(Spacing.m), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
            ProgressRing(card.progress, 44.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(card.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(statusText(card.status), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
