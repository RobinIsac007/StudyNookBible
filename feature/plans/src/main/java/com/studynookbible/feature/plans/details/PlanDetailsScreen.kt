package com.studynookbible.feature.plans.details

import com.studynookbible.core.designsystem.popIn
import com.studynookbible.core.designsystem.readableWidth
import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.studynookbible.core.designsystem.AppIcon
import com.studynookbible.core.designsystem.AppTopBar
import com.studynookbible.core.designsystem.Icon
import com.studynookbible.core.designsystem.Spacing
import com.studynookbible.core.domain.plan.CatchUp
import com.studynookbible.core.domain.plan.ChapterRef
import com.studynookbible.core.domain.plan.PlanStatus
import com.studynookbible.feature.plans.PlanCardUi
import com.studynookbible.feature.plans.ProgressRing
import com.studynookbible.feature.plans.R
import com.studynookbible.feature.plans.StatusChip
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PlanDetailsScreen(
    state: PlanDetailsState,
    snackbar: SnackbarHostState,
    onIntent: (PlanDetailsIntent) -> Unit,
    onBack: () -> Unit,
    onRead: (ChapterRef, String) -> Unit,
) {
    var showCatchUp by rememberSaveable { mutableStateOf(false) }
    var showReminder by rememberSaveable { mutableStateOf(false) }
    var confirm by rememberSaveable { mutableStateOf<String?>(null) }
    val card = state.card

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(Modifier.fillMaxSize()) {
            AppTopBar(card?.title.orEmpty(), onBack) {
                if (card != null) PlanMenu(
                    state = state,
                    onIntent = onIntent,
                    onReminder = { showReminder = true },
                    onConfirm = { confirm = it },
                )
            }
            when {
                state.isLoading -> Unit
                card == null -> Text(stringResource(R.string.plan_not_found), Modifier.padding(Spacing.xl), color = MaterialTheme.colorScheme.onSurfaceVariant)
                else -> PlanContent(state, card, onIntent, onRead, onCatchUp = { showCatchUp = true })
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }

    if (showCatchUp) CatchUpSheet(onDismiss = { showCatchUp = false }) { strategy ->
        showCatchUp = false
        onIntent(PlanDetailsIntent.ApplyCatchUp(strategy))
    }
    if (showReminder) ReminderDialog(state.reminder.hour, state.reminder.minute, onDismiss = { showReminder = false }) { hour, minute ->
        showReminder = false
        onIntent(PlanDetailsIntent.SetReminder(hour, minute))
    }
    when (confirm) {
        "restart" -> ConfirmDialog(R.string.plan_reset_title, R.string.plan_reset_body, onDismiss = { confirm = null }) { confirm = null; onIntent(PlanDetailsIntent.Restart) }
        "delete" -> ConfirmDialog(R.string.plan_delete_title, R.string.plan_delete_body, onDismiss = { confirm = null }) { confirm = null; onIntent(PlanDetailsIntent.Delete) }
    }
}

@Composable
private fun PlanMenu(state: PlanDetailsState, onIntent: (PlanDetailsIntent) -> Unit, onReminder: () -> Unit, onConfirm: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val notifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { onReminder() }
    Box {
        IconButton(onClick = { expanded = true }) { Icon(AppIcon.MoreVert, stringResource(R.string.plan_options)) }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            if (state.card?.status != PlanStatus.Completed) DropdownMenuItem(
                text = { Text(stringResource(if (state.isPaused) R.string.plan_resume else R.string.plan_pause)) },
                onClick = { expanded = false; onIntent(PlanDetailsIntent.TogglePause) },
            )
            DropdownMenuItem(
                text = {
                    Text(
                        if (state.reminder.enabled) stringResource(R.string.plan_reminder_at, formatTime(state.reminder.hour, state.reminder.minute))
                        else stringResource(R.string.plan_reminder)
                    )
                },
                onClick = {
                    expanded = false
                    if (Build.VERSION.SDK_INT >= 33) notifications.launch(Manifest.permission.POST_NOTIFICATIONS) else onReminder()
                },
            )
            if (state.reminder.enabled) DropdownMenuItem(
                text = { Text(stringResource(R.string.plan_reminder_off)) },
                onClick = { expanded = false; onIntent(PlanDetailsIntent.TurnOffReminder) },
            )
            DropdownMenuItem(text = { Text(stringResource(R.string.plan_reset)) }, onClick = { expanded = false; onConfirm("restart") })
            DropdownMenuItem(text = { Text(stringResource(R.string.plan_delete)) }, onClick = { expanded = false; onConfirm("delete") })
        }
    }
}

@Composable
private fun PlanContent(
    state: PlanDetailsState,
    card: PlanCardUi,
    onIntent: (PlanDetailsIntent) -> Unit,
    onRead: (ChapterRef, String) -> Unit,
    onCatchUp: () -> Unit,
) {
    var expanded by rememberSaveable(card.id) { mutableStateOf(setOf(card.dayNumber - 1)) }
    LazyColumn(
        Modifier.readableWidth(),
        contentPadding = PaddingValues(start = Spacing.l, end = Spacing.l, bottom = Spacing.xxl),
        verticalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        item { Overview(card) }
        val status = card.status
        if (status is PlanStatus.Behind) item { BehindBanner(status.days, onCatchUp) }
        item { UpNext(card, state.isPaused, onRead, onResume = { onIntent(PlanDetailsIntent.TogglePause) }) }
        item { MonthCalendar(state.readDates) }
        item {
            Text(stringResource(R.string.plan_schedule), Modifier.padding(top = Spacing.s), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        }
        items(state.days, key = { it.index }) { day ->
            DayRow(
                day = day,
                isExpanded = day.index in expanded,
                onExpand = { expanded = if (day.index in expanded) expanded - day.index else expanded + day.index },
                onToggleDay = { onIntent(PlanDetailsIntent.ToggleDay(day.index)) },
                onToggleChapter = { onIntent(PlanDetailsIntent.ToggleChapter(it)) },
                onRead = { onRead(it, card.edition) },
            )
        }
    }
}

@Composable
private fun Overview(card: PlanCardUi) {
    Surface(color = MaterialTheme.colorScheme.primary, shape = MaterialTheme.shapes.extraLarge) {
        Row(Modifier.fillMaxWidth().padding(Spacing.l), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.l)) {
            ProgressRing(card.progress, 72.dp, color = MaterialTheme.colorScheme.onPrimary, track = MaterialTheme.colorScheme.onPrimary.copy(alpha = .25f))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Text(stringResource(R.string.plan_day_of, card.dayNumber, card.totalDays), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onPrimary)
                Text(stringResource(R.string.plan_chapters_read, card.readChapters, card.totalChapters), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimary.copy(alpha = .85f))
                if (card.daysReadThisMonth > 0) Text(
                    pluralStringResource(R.plurals.plan_days_read_month, card.daysReadThisMonth, card.daysReadThisMonth),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = .85f),
                )
                StatusChip(card.status)
            }
        }
    }
}

@Composable
private fun BehindBanner(days: Int, onCatchUp: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.errorContainer, shape = MaterialTheme.shapes.large) {
        Row(Modifier.fillMaxWidth().padding(Spacing.m), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
            Text(pluralStringResource(R.plurals.plan_behind_banner, days, days), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onErrorContainer)
            Button(onClick = onCatchUp) { Text(stringResource(R.string.plan_catch_up)) }
        }
    }
}

@Composable
private fun UpNext(card: PlanCardUi, isPaused: Boolean, onRead: (ChapterRef, String) -> Unit, onResume: () -> Unit) {
    Card(shape = MaterialTheme.shapes.large, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
            if (card.status == PlanStatus.Completed) {
                Text(stringResource(R.string.plan_complete_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                Text(stringResource(R.string.plan_complete_body), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                return@Column
            }
            Text(
                (if (card.isTodayDone) stringResource(R.string.plan_today_done) else stringResource(R.string.plan_up_next)).uppercase(),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(stringResource(R.string.plan_day, card.dayNumber) + " · " + card.reading, style = MaterialTheme.typography.titleMedium)
            val next = card.nextChapter
            when {
                isPaused -> Button(onClick = onResume) { Text(stringResource(R.string.plan_resume)) }
                next != null -> Button(onClick = { onRead(next, card.edition) }) {
                    Text(if (card.isTodayDone) stringResource(R.string.plan_read_ahead) else stringResource(R.string.plan_read_day, card.dayNumber))
                }
            }
        }
    }
}

@Composable
private fun MonthCalendar(readDates: Set<LocalDate>) {
    val today = LocalDate.now()
    var month by rememberSaveable { mutableStateOf(YearMonth.from(today)) }
    val locale = Locale.getDefault()
    Card(shape = MaterialTheme.shapes.large, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(Spacing.m), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { month = month.minusMonths(1) }) { Icon(AppIcon.ArrowBack, null, Modifier.size(18.dp)) }
                Text(
                    "${month.month.getDisplayName(TextStyle.FULL, locale)} ${month.year}",
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.titleSmall,
                    textAlign = TextAlign.Center,
                )
                IconButton(onClick = { month = month.plusMonths(1) }) { Icon(AppIcon.ArrowForward, null, Modifier.size(18.dp)) }
            }
            Row {
                java.time.DayOfWeek.entries.forEach {
                    Text(it.getDisplayName(TextStyle.NARROW, locale), Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                }
            }
            val offset = month.atDay(1).dayOfWeek.value - 1
            val cells = offset + month.lengthOfMonth()
            for (week in 0 until (cells + 6) / 7) {
                Row {
                    for (column in 0 until 7) {
                        val dayOfMonth = week * 7 + column - offset + 1
                        Box(Modifier.weight(1f).aspectRatio(1f).padding(3.dp), contentAlignment = Alignment.Center) {
                            if (dayOfMonth in 1..month.lengthOfMonth()) {
                                val date = month.atDay(dayOfMonth)
                                val read = date in readDates
                                val modifier = when {
                                    read -> Modifier.background(MaterialTheme.colorScheme.primary, CircleShape)
                                    date == today -> Modifier.border(1.5.dp, MaterialTheme.colorScheme.primary, CircleShape)
                                    else -> Modifier
                                }
                                Box(Modifier.fillMaxSize().then(modifier), contentAlignment = Alignment.Center) {
                                    Text(
                                        "$dayOfMonth",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (read) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DayRow(
    day: DayUi,
    isExpanded: Boolean,
    onExpand: () -> Unit,
    onToggleDay: () -> Unit,
    onToggleChapter: (ChapterRef) -> Unit,
    onRead: (ChapterRef) -> Unit,
) {
    val dateFormat = remember { DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault()) }
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = if (day.isToday) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface),
    ) {
        Column {
            Row(Modifier.fillMaxWidth().clickable(onClick = onExpand).padding(start = Spacing.xs, end = Spacing.l, top = Spacing.xs, bottom = Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onToggleDay) {
                    Icon(
                        if (day.isDone) AppIcon.CheckCircle else AppIcon.CheckCircleOutline,
                        stringResource(if (day.isDone) R.string.plan_unmark_day else R.string.plan_mark_day),
                        tint = if (day.isDone) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.plan_day, day.index + 1) + " · " + day.date.format(dateFormat), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(day.label, style = MaterialTheme.typography.bodyLarge, maxLines = if (isExpanded) 3 else 1, overflow = TextOverflow.Ellipsis)
                }
            }
            if (isExpanded) day.chapters.forEach { chapter ->
                Row(Modifier.fillMaxWidth().padding(start = Spacing.xs, end = Spacing.s), verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = chapter.isRead, onCheckedChange = { onToggleChapter(chapter.ref) })
                    Text(chapter.label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    TextButton(onClick = { onRead(chapter.ref) }) { Text(stringResource(R.string.plan_read)) }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CatchUpSheet(onDismiss: () -> Unit, onChoose: (CatchUp) -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(bottom = Spacing.xl)) {
            Text(stringResource(R.string.plan_catch_up_title), Modifier.padding(horizontal = Spacing.xl, vertical = Spacing.s), style = MaterialTheme.typography.titleLarge)
            listOf(
                Triple(CatchUp.ShiftSchedule, R.string.plan_catch_up_shift, R.string.plan_catch_up_shift_body),
                Triple(CatchUp.SpreadMissed(7), R.string.plan_catch_up_spread, R.string.plan_catch_up_spread_body),
                Triple(CatchUp.SkipMissed, R.string.plan_catch_up_skip, R.string.plan_catch_up_skip_body),
            ).forEach { (strategy, title, body) ->
                ListItem(
                    headlineContent = { Text(stringResource(title), fontWeight = FontWeight.SemiBold) },
                    supportingContent = { Text(stringResource(body)) },
                    modifier = Modifier.clickable { onChoose(strategy) },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReminderDialog(hour: Int, minute: Int, onDismiss: () -> Unit, onSet: (Int, Int) -> Unit) {
    val picker = rememberTimePickerState(initialHour = hour, initialMinute = minute)
    AlertDialog(
        modifier = Modifier.popIn(),
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.plan_reminder)) },
        text = { TimePicker(picker) },
        confirmButton = { TextButton(onClick = { onSet(picker.hour, picker.minute) }) { Text(stringResource(R.string.plan_set)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.plan_cancel)) } },
    )
}

@Composable
private fun ConfirmDialog(title: Int, body: Int, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        modifier = Modifier.popIn(),
        onDismissRequest = onDismiss,
        title = { Text(stringResource(title)) },
        text = { Text(stringResource(body)) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(stringResource(R.string.plan_confirm)) } },
        dismissButton = { OutlinedButton(onClick = onDismiss) { Text(stringResource(R.string.plan_cancel)) } },
    )
}

private fun formatTime(hour: Int, minute: Int): String =
    LocalTime.of(hour, minute).format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT))
