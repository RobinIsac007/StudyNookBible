package com.studynookbible.feature.plans.setup

import com.studynookbible.core.designsystem.popIn
import com.studynookbible.core.designsystem.AppSlider
import com.studynookbible.core.designsystem.readableWidth
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.studynookbible.core.designsystem.CardPattern
import com.studynookbible.core.designsystem.cardPattern
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import com.studynookbible.core.designsystem.AppTopBar
import com.studynookbible.core.designsystem.Spacing
import com.studynookbible.feature.plans.R
import com.studynookbible.feature.plans.templateDescription
import com.studynookbible.feature.plans.templateTitle
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
internal fun PlanSetupScreen(state: PlanSetupState, onIntent: (PlanSetupIntent) -> Unit, onBack: () -> Unit) {
    val title = if (state.isCustom) stringResource(R.string.setup_title_custom) else stringResource(templateTitle(state.templateId))
    val defaultName = defaultName(state.selectedBooks)
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        AppTopBar(stringResource(if (state.isCustom) R.string.plans_create_title else R.string.plans_start_new), onBack)
        if (state.isLoading) return@Column
        Column(
            Modifier.weight(1f).readableWidth().verticalScroll(rememberScrollState()).padding(horizontal = Spacing.l).padding(bottom = Spacing.l),
            verticalArrangement = Arrangement.spacedBy(Spacing.l),
        ) {
            SummaryCard(
                name = if (state.isCustom) state.name.ifBlank { defaultName } else title,
                description = if (state.isCustom) null else stringResource(templateDescription(state.templateId)),
                state = state,
            )
            if (state.isCustom) {
                OutlinedTextField(
                    value = state.name,
                    onValueChange = { onIntent(PlanSetupIntent.SetName(it)) },
                    label = { Text(stringResource(R.string.setup_name)) },
                    placeholder = { Text(defaultName) },
                    singleLine = true,
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth(),
                )
                Section(stringResource(R.string.setup_canon)) {
                    CanonPicker(state.catholic) { onIntent(PlanSetupIntent.SetCatholic(it)) }
                    if (state.catholic) Text(stringResource(R.string.setup_catholic_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Section(stringResource(R.string.setup_books)) { BookPicker(state, onIntent) }
                Section(stringResource(R.string.setup_length)) { LengthPicker(state.days) { onIntent(PlanSetupIntent.SetDays(it)) } }
            }
            Section(stringResource(R.string.setup_start)) { StartDatePicker(state.startDate) { onIntent(PlanSetupIntent.SetStartDate(it)) } }
            if (state.preview.isNotEmpty()) Section(stringResource(R.string.setup_preview)) { Preview(state.preview) }
        }
        Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = Spacing.xs) {
            Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                Text(
                    if (state.chapterCount == 0) stringResource(R.string.setup_choose_books) else stringResource(R.string.setup_finish_on, finishDate(state)),
                    Modifier.fillMaxWidth(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Button(
                    onClick = { onIntent(PlanSetupIntent.Start(if (state.isCustom) state.name.ifBlank { defaultName } else title)) },
                    enabled = state.canStart,
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                ) { Text(stringResource(R.string.setup_start_plan), style = MaterialTheme.typography.titleSmall) }
            }
        }
    }
}

/** The plan at a glance, kept current as the choices below change: its name, length, pace and size. */
@Composable
private fun SummaryCard(name: String, description: String?, state: PlanSetupState) {
    val ink = MaterialTheme.colorScheme.onPrimaryContainer
    Surface(color = MaterialTheme.colorScheme.primaryContainer, contentColor = ink, shape = MaterialTheme.shapes.extraLarge) {
        Column(
            Modifier.fillMaxWidth().cardPattern(CardPattern.Waves, ink.copy(alpha = .3f), animate = true).padding(Spacing.l),
            verticalArrangement = Arrangement.spacedBy(Spacing.s),
        ) {
            Text(name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
            if (description != null) Text(description, style = MaterialTheme.typography.bodyMedium, color = ink.copy(alpha = .8f))
            Row(Modifier.fillMaxWidth().padding(top = Spacing.s), horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                Stat(pluralStringResource(R.plurals.setup_days, state.days, state.days), Modifier.weight(1f))
                if (state.chapterCount > 0) {
                    Stat(stringResource(R.string.setup_per_day_short, "%.1f".format(perDay(state))), Modifier.weight(1f))
                    Stat(stringResource(R.string.setup_chapters_total, state.chapterCount), Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun Stat(text: String, modifier: Modifier = Modifier) {
    Surface(color = MaterialTheme.colorScheme.surface.copy(alpha = .55f), shape = MaterialTheme.shapes.medium, modifier = modifier) {
        Text(
            text,
            Modifier.padding(horizontal = Spacing.s, vertical = Spacing.m),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            maxLines = 2,
        )
    }
}

private fun perDay(state: PlanSetupState) = state.chapterCount.toDouble() / state.days.coerceAtMost(state.chapterCount).coerceAtLeast(1)

@Composable
private fun finishDate(state: PlanSetupState): String =
    state.startDate.plusDays(state.days.coerceAtMost(state.chapterCount.coerceAtLeast(1)) - 1L).format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Card(shape = MaterialTheme.shapes.large, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
            Text(title.uppercase(), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            content()
        }
    }
}

/** Common lengths one tap away, with the slider for anything between. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LengthPicker(days: Int, onChange: (Int) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
        listOf(7, 30, 90, 180, 365).forEach { option ->
            FilterChip(selected = days == option, onClick = { onChange(option) }, label = { Text(pluralStringResource(R.plurals.setup_days, option, option)) })
        }
    }
    AppSlider(days, onChange, 7..365)
}

/** The first days as a short timeline, so the pace is felt before starting. */
@Composable
private fun Preview(days: List<String>) {
    days.forEachIndexed { index, reading ->
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
            Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = CircleShape, modifier = Modifier.size(32.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    Text("${index + 1}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSecondaryContainer)
                }
            }
            Column {
                Text(stringResource(R.string.plan_day, index + 1), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(reading, style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

@Composable
private fun CanonPicker(catholic: Boolean, onChange: (Boolean) -> Unit) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        listOf(false to R.string.setup_protestant, true to R.string.setup_catholic).forEachIndexed { index, (value, label) ->
            SegmentedButton(
                selected = catholic == value,
                onClick = { onChange(value) },
                shape = SegmentedButtonDefaults.itemShape(index, 2),
            ) { Text(stringResource(label), maxLines = 1) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BookPicker(state: PlanSetupState, onIntent: (PlanSetupIntent) -> Unit) {
    listOf("OT" to R.string.setup_ot, "NT" to R.string.setup_nt).forEach { (testament, label) ->
        val books = state.books.filter { it.testament == testament }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(label), Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
            TextButton(onClick = { onIntent(PlanSetupIntent.SetTestament(testament, true)) }) { Text(stringResource(R.string.setup_all)) }
            TextButton(onClick = { onIntent(PlanSetupIntent.SetTestament(testament, false)) }) { Text(stringResource(R.string.setup_none)) }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
            books.forEach { book ->
                FilterChip(
                    selected = book.id in state.selected,
                    onClick = { onIntent(PlanSetupIntent.ToggleBook(book.id)) },
                    label = { Text(book.name) },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun StartDatePicker(date: LocalDate, onChange: (LocalDate) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    val today = LocalDate.now()
    val tomorrow = today.plusDays(1)
    val picked = date != today && date != tomorrow
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
        FilterChip(selected = date == today, onClick = { onChange(today) }, label = { Text(stringResource(R.string.setup_today)) })
        FilterChip(selected = date == tomorrow, onClick = { onChange(tomorrow) }, label = { Text(stringResource(R.string.setup_tomorrow)) })
        FilterChip(
            selected = picked,
            onClick = { open = true },
            label = { Text(if (picked) date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)) else stringResource(R.string.setup_pick_date)) },
        )
    }
    if (!open) return
    val picker = rememberDatePickerState(
        initialSelectedDateMillis = date.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(),
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) = !utcDate(utcTimeMillis).isBefore(today)
        },
    )
    DatePickerDialog(
        modifier = Modifier.popIn(),
        onDismissRequest = { open = false },
        confirmButton = {
            TextButton(onClick = { picker.selectedDateMillis?.let { onChange(utcDate(it)) }; open = false }) { Text(stringResource(R.string.plan_set)) }
        },
        dismissButton = { TextButton(onClick = { open = false }) { Text(stringResource(R.string.plan_cancel)) } },
    ) { DatePicker(picker) }
}

private fun utcDate(millis: Long): LocalDate = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()

@Composable
private fun defaultName(books: List<BookChoice>): String = when (books.size) {
    0 -> stringResource(R.string.setup_title_custom)
    1 -> books.first().name
    2 -> stringResource(R.string.setup_two_books, books[0].name, books[1].name)
    else -> stringResource(R.string.setup_many_books, books.first().name, books.last().name)
}
