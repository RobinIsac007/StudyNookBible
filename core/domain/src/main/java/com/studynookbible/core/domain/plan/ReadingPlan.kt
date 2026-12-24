package com.studynookbible.core.domain.plan

import java.time.LocalDate

/**
 * A plan the user has started. Day `i` of [days] is scheduled on `startDate + i`.
 * While [pausedOn] is set the schedule is frozen; resuming moves [startDate] forward.
 */
data class ReadingPlan(
    val id: String,
    val templateId: String,
    val title: String,
    val edition: String,
    val startDate: LocalDate,
    val days: List<List<ChapterRef>>,
    val completed: Map<ChapterRef, LocalDate> = emptyMap(),
    val pausedOn: LocalDate? = null,
) {
    val chapters: List<ChapterRef> get() = days.flatten()
    fun isDayDone(index: Int): Boolean = days[index].all { it in completed }
}

sealed interface PlanStatus {
    data class Upcoming(val inDays: Int) : PlanStatus
    data object OnTrack : PlanStatus
    data class Behind(val days: Int) : PlanStatus
    data class Ahead(val days: Int) : PlanStatus
    data object Paused : PlanStatus
    data object Completed : PlanStatus
}

/** Where a plan stands on a given date. */
data class PlanSnapshot(
    val status: PlanStatus,
    /** The scheduled day for the date, clamped to the plan's length. */
    val scheduledDay: Int,
    /** The first day that still has unread chapters, or null when the plan is finished. */
    val nextDay: Int?,
    val readChapters: Int,
    val totalChapters: Int,
    val daysReadThisMonth: Int,
) {
    val progress: Float get() = if (totalChapters == 0) 0f else readChapters.toFloat() / totalChapters
    /** True when today's scheduled reading (and everything before it) is done. */
    val isTodayDone: Boolean get() = nextDay == null || nextDay > scheduledDay
}

sealed interface CatchUp {
    /** Move the whole schedule so the first unread day is today. */
    data object ShiftSchedule : CatchUp
    /** Keep today's date; share the missed chapters over the next [days] days. */
    data class SpreadMissed(val days: Int) : CatchUp
    /** Drop the missed chapters and carry on from today. */
    data object SkipMissed : CatchUp
}

/** The open chapter's place in a plan's day, as the reader shows it ("Day 2 · 1 of 4"). */
data class PlanStep(
    val planTitle: String,
    val edition: String,
    val dayNumber: Int,
    val position: Int,
    val count: Int,
    val isRead: Boolean,
    val next: ChapterRef?,
)
