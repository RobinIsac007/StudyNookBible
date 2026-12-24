package com.studynookbible.feature.plans.details

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.studynookbible.core.domain.BibleRepository
import com.studynookbible.core.domain.PhaseRepository
import com.studynookbible.core.domain.ReminderController
import com.studynookbible.core.domain.ReminderSettings
import com.studynookbible.core.domain.plan.PlanEngine
import com.studynookbible.core.domain.plan.PlanRepository
import com.studynookbible.core.domain.plan.ReadingPlan
import com.studynookbible.core.ui.MviViewModel
import com.studynookbible.feature.plans.PlanDetailsRoute
import com.studynookbible.feature.plans.R
import com.studynookbible.feature.plans.bookNames
import com.studynookbible.feature.plans.chapterLabel
import com.studynookbible.core.domain.plan.readingLabel
import com.studynookbible.feature.plans.toCard
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

@HiltViewModel
internal class PlanDetailsViewModel @Inject constructor(
    savedState: SavedStateHandle,
    private val plans: PlanRepository,
    private val bible: BibleRepository,
    private val phase: PhaseRepository,
    private val reminders: ReminderController,
) : MviViewModel<PlanDetailsState, PlanDetailsIntent, PlanDetailsEffect>(PlanDetailsState()) {

    private val planId: String = checkNotNull(savedState[PlanDetailsRoute::planId.name])
    private var plan: ReadingPlan? = null

    init {
        viewModelScope.launch {
            val names = bible.bookNames()
            plans.plan(planId).collect { current ->
                plan = current
                val today = LocalDate.now()
                setState {
                    if (current == null) copy(isLoading = false, card = null)
                    else copy(
                        isLoading = false,
                        card = current.toCard(names, today),
                        isPaused = current.pausedOn != null,
                        days = current.dayUis(names, today),
                        readDates = current.completed.values.toSet(),
                    )
                }
            }
        }
        viewModelScope.launch { phase.reminder().collect { setState { copy(reminder = it) } } }
    }

    override fun onIntent(intent: PlanDetailsIntent) {
        val current = plan ?: return
        val today = LocalDate.now()
        viewModelScope.launch {
            when (intent) {
                is PlanDetailsIntent.ToggleChapter ->
                    plans.setChapterRead(current.id, intent.ref, if (intent.ref in current.completed) null else today)
                is PlanDetailsIntent.ToggleDay -> {
                    val day = current.days.getOrNull(intent.index) ?: return@launch
                    val markRead = !current.isDayDone(intent.index)
                    day.filter { (it in current.completed) != markRead }
                        .forEach { plans.setChapterRead(current.id, it, if (markRead) today else null) }
                }
                is PlanDetailsIntent.ApplyCatchUp -> {
                    plans.save(PlanEngine.catchUp(current, intent.strategy, today))
                    sendEffect(PlanDetailsEffect.Message(R.string.plan_caught_up))
                }
                PlanDetailsIntent.TogglePause ->
                    plans.save(if (current.pausedOn != null) PlanEngine.resume(current, today) else PlanEngine.pause(current, today))
                PlanDetailsIntent.Restart -> {
                    plans.clearProgress(current.id)
                    plans.save(current.copy(startDate = today, pausedOn = null))
                }
                PlanDetailsIntent.Delete -> {
                    plans.delete(current.id)
                    sendEffect(PlanDetailsEffect.Deleted)
                }
                is PlanDetailsIntent.SetReminder -> {
                    updateReminder(state.value.reminder.copy(enabled = true, hour = intent.hour, minute = intent.minute))
                    sendEffect(PlanDetailsEffect.Message(R.string.plan_reminder_set))
                }
                PlanDetailsIntent.TurnOffReminder -> {
                    updateReminder(state.value.reminder.copy(enabled = false))
                    sendEffect(PlanDetailsEffect.Message(R.string.plan_reminder_cleared))
                }
            }
        }
    }

    private suspend fun updateReminder(settings: ReminderSettings) {
        phase.setReminder(settings)
        reminders.schedule(settings)
    }
}

private fun ReadingPlan.dayUis(names: Map<String, String>, today: LocalDate): List<DayUi> {
    val scheduledDay = PlanEngine.snapshot(this, today).scheduledDay
    return days.mapIndexed { index, refs ->
        DayUi(
            index = index,
            date = startDate.plusDays(index.toLong()),
            label = readingLabel(refs, names),
            chapters = refs.map { ChapterUi(it, chapterLabel(it, names), it in completed) },
            isToday = index == scheduledDay && pausedOn == null,
        )
    }
}
