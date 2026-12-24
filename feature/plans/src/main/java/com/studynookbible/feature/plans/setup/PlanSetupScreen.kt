package com.studynookbible.feature.plans.setup

import com.studynookbible.core.designsystem.readableWidth
import androidx.compose.foundation.background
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
import androidx.compose.material3.Slider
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
import kotlin.math.roundToInt

@Composable
internal fun PlanSetupScreen(state: PlanSetupState, onIntent: (PlanSetupIntent) -> Unit, onBack: () -> Unit) {
    val title = if (state.isCustom) stringResource(R.string.setup_title_custom) else stringResource(templateTitle(state.templateId))
    val defaultName = defaultName(state.selectedBooks)
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        AppTopBar(title, onBack)
        if (state.isLoading) return@Column
        Column(
            Modifier.weight(1f).readableWidth().verticalScroll(rememberScrollState()).padding(horizontal = Spacing.l),
            verticalArrangement = Arrangement.spacedBy(Spacing.l),
        ) {
            if (state.isCustom) {
                OutlinedTextField(
                    value = state.name,
                    onValueChange = { onIntent(PlanSetupIntent.SetName(it)) },
                    label = { Text(stringResource(R.string.setup_name)) },
                    placeholder = { Text(defaultName) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Section(stringResource(R.string.setup_canon)) {
                    CanonPicker(state.catholic) { onIntent(PlanSetupIntent.SetCatholic(it)) }
                    if (state.catholic) Text(stringResource(R.string.setup_catholic_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Section(stringResource(R.string.setup_books)) { BookPicker(state, onIntent) }
                Section(stringResource(R.string.setup_length)) {
                    Text(pluralStringResource(R.plurals.setup_days, state.days, state.days), style = MaterialTheme.typography.titleMedium)
                    Slider(
                        value = state.days.toFloat(),
                        onValueChange = { onIntent(PlanSetupIntent.SetDays(it.roundToInt())) },
                        valueRange = 7f..365f,
                    )
                    PerDay(state)
                }
            } else {
                Text(stringResource(templateDescription(state.templateId)), style = MaterialTheme.typography.bodyLarge)
                Section(stringResource(R.string.setup_length)) {
                    Text(pluralStringResource(R.plurals.setup_days, state.days, state.days), style = MaterialTheme.typography.titleMedium)
                    PerDay(state)
                }
            }
            Section(stringResource(R.string.setup_start)) { StartDatePicker(state.startDate) { onIntent(PlanSetupIntent.SetStartDate(it)) } }
            if (state.preview.isNotEmpty()) Section(stringResource(R.string.setup_preview)) {
                state.preview.forEachIndexed { index, reading ->
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
                        Text(stringResource(R.string.plan_day, index + 1), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        Text(reading, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
        Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = Spacing.xs) {
            Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                if (state.chapterCount == 0) Text(stringResource(R.string.setup_choose_books), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Button(
                    onClick = { onIntent(PlanSetupIntent.Start(if (state.isCustom) state.name.ifBlank { defaultName } else title)) },
                    enabled = state.canStart,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(stringResource(R.string.setup_start_plan)) }
            }
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Card(shape = MaterialTheme.shapes.large, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
            Text(title.uppercase(), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            content()
        }
    }
}

@Composable
private fun PerDay(state: PlanSetupState) {
    if (state.chapterCount == 0) return
    val perDay = state.chapterCount.toDouble() / state.days.coerceAtMost(state.chapterCount)
    Text(
        stringResource(R.string.setup_per_day, "%.1f".format(perDay), state.chapterCount),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StartDatePicker(date: LocalDate, onChange: (LocalDate) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    val today = LocalDate.now()
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            if (date == today) stringResource(R.string.setup_today) else date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)),
            Modifier.weight(1f),
            style = MaterialTheme.typography.titleMedium,
        )
        TextButton(onClick = { open = true }) { Text(stringResource(R.string.setup_change)) }
    }
    if (!open) return
    val picker = rememberDatePickerState(
        initialSelectedDateMillis = date.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(),
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) = !utcDate(utcTimeMillis).isBefore(today)
        },
    )
    DatePickerDialog(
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
