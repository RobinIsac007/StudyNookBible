package com.studynookbible.feature.library.history

import com.studynookbible.core.designsystem.readableWidth
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.studynookbible.core.designsystem.AppTopBar
import com.studynookbible.core.designsystem.Spacing
import com.studynookbible.core.domain.ReadingHistoryEntry
import com.studynookbible.feature.library.R
import java.text.DateFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Date

@Composable
internal fun HistoryScreen(state: HistoryState, onBack: () -> Unit, onOpen: (ReadingHistoryEntry) -> Unit) {
    val times = DateFormat.getTimeInstance(DateFormat.SHORT)
    val today = LocalDate.now()
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        AppTopBar(stringResource(R.string.history_title), onBack)
        if (state.isLoading) return@Column
        LazyColumn(Modifier.readableWidth(), contentPadding = PaddingValues(bottom = Spacing.xl)) {
            if (state.days.isEmpty()) item {
                Text(
                    stringResource(R.string.history_empty),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(Spacing.xl),
                )
            }
            state.days.forEach { day ->
                item(key = day.date.toString()) {
                    Text(
                        when (day.date) {
                            today -> stringResource(R.string.history_today)
                            today.minusDays(1) -> stringResource(R.string.history_yesterday)
                            else -> day.date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL))
                        },
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(start = Spacing.xl, end = Spacing.xl, top = Spacing.l, bottom = Spacing.xs),
                    )
                }
                items(day.items, key = { it.entry.id }) { item ->
                    Row(
                        Modifier.fillMaxWidth().clickable { onOpen(item.entry) }.padding(horizontal = Spacing.xl, vertical = Spacing.m),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(item.label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                        Text(times.format(Date(item.entry.readAt)), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
