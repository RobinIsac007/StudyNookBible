package com.studynookbible.feature.library.history

import androidx.lifecycle.viewModelScope
import com.studynookbible.core.domain.BibleRepository
import com.studynookbible.core.domain.PhaseRepository
import com.studynookbible.core.domain.ReadingHistoryEntry
import com.studynookbible.core.ui.MviViewModel
import com.studynookbible.feature.library.References
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

internal data class HistoryItem(val entry: ReadingHistoryEntry, val label: String)

internal data class HistoryDay(val date: LocalDate, val items: List<HistoryItem>)

internal data class HistoryState(val isLoading: Boolean = true, val days: List<HistoryDay> = emptyList())

/** Chapters read, newest first, by day; reading the same chapter again the same day is listed once. */
@HiltViewModel
internal class HistoryViewModel @Inject constructor(
    bible: BibleRepository,
    phase: PhaseRepository,
) : MviViewModel<HistoryState, Nothing, Nothing>(HistoryState()) {
    private val references = References(bible)
    private val zone = ZoneId.systemDefault()

    init {
        viewModelScope.launch {
            phase.history().collectLatest { entries ->
                val days = entries.sortedByDescending { it.readAt }
                    .groupBy { Instant.ofEpochMilli(it.readAt).atZone(zone).toLocalDate() }
                    .map { (date, read) ->
                        HistoryDay(date, read.distinctBy { "${it.translationId}:${it.bookId}:${it.chapter}" }.map {
                            HistoryItem(it, references.label(it.translationId, it.bookId, it.chapter))
                        })
                    }
                setState { copy(isLoading = false, days = days) }
            }
        }
    }

    override fun onIntent(intent: Nothing) = Unit
}
