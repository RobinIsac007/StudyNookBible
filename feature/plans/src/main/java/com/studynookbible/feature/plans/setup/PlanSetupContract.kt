package com.studynookbible.feature.plans.setup

import java.time.LocalDate

internal data class BookChoice(val id: String, val name: String, val testament: String)

internal data class PlanSetupState(
    val isLoading: Boolean = true,
    val templateId: String = "",
    val isCustom: Boolean = false,
    val catholic: Boolean = false,
    val books: List<BookChoice> = emptyList(),
    val selected: Set<String> = emptySet(),
    val name: String = "",
    val days: Int = 30,
    val startDate: LocalDate = LocalDate.now(),
    val chapterCount: Int = 0,
    val preview: List<String> = emptyList(),
    val isStarting: Boolean = false,
) {
    val canStart: Boolean get() = chapterCount > 0 && !isStarting
    val selectedBooks: List<BookChoice> get() = books.filter { it.id in selected }
}

internal sealed interface PlanSetupIntent {
    data class ToggleBook(val id: String) : PlanSetupIntent
    /** Selects or clears every book of one testament. */
    data class SetTestament(val testament: String, val selected: Boolean) : PlanSetupIntent
    data class SetCatholic(val catholic: Boolean) : PlanSetupIntent
    data class SetDays(val days: Int) : PlanSetupIntent
    data class SetName(val name: String) : PlanSetupIntent
    data class SetStartDate(val date: LocalDate) : PlanSetupIntent
    /** [title] is resolved by the screen, which owns the string resources. */
    data class Start(val title: String) : PlanSetupIntent
}

internal sealed interface PlanSetupEffect {
    data class Started(val planId: String) : PlanSetupEffect
}
