package com.studynookbible.feature.plans.details

import androidx.annotation.StringRes
import com.studynookbible.core.domain.ReminderSettings
import com.studynookbible.core.domain.plan.CatchUp
import com.studynookbible.core.domain.plan.ChapterRef
import com.studynookbible.feature.plans.PlanCardUi
import java.time.LocalDate

internal data class ChapterUi(val ref: ChapterRef, val label: String, val isRead: Boolean)

internal data class DayUi(val index: Int, val date: LocalDate, val label: String, val chapters: List<ChapterUi>, val isToday: Boolean) {
    val isDone: Boolean get() = chapters.all { it.isRead }
}

internal data class PlanDetailsState(
    val isLoading: Boolean = true,
    val card: PlanCardUi? = null,
    val isPaused: Boolean = false,
    val days: List<DayUi> = emptyList(),
    val readDates: Set<LocalDate> = emptySet(),
    val reminder: ReminderSettings = ReminderSettings(),
)

internal sealed interface PlanDetailsIntent {
    data class ToggleChapter(val ref: ChapterRef) : PlanDetailsIntent
    data class ToggleDay(val index: Int) : PlanDetailsIntent
    data class ApplyCatchUp(val strategy: CatchUp) : PlanDetailsIntent
    data object TogglePause : PlanDetailsIntent
    data object Restart : PlanDetailsIntent
    data object Delete : PlanDetailsIntent
    data class SetReminder(val hour: Int, val minute: Int) : PlanDetailsIntent
    data object TurnOffReminder : PlanDetailsIntent
}

internal sealed interface PlanDetailsEffect {
    data object Deleted : PlanDetailsEffect
    data class Message(@StringRes val text: Int) : PlanDetailsEffect
}
