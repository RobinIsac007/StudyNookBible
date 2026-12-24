package com.studynookbible.feature.plans.setup

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.studynookbible.core.domain.BibleRepository
import com.studynookbible.core.domain.Book
import com.studynookbible.core.domain.DOUAY_RHEIMS_ID
import com.studynookbible.core.domain.WORLD_ENGLISH_ID
import com.studynookbible.core.domain.plan.ChapterRef
import com.studynookbible.core.domain.plan.PlanCatalog
import com.studynookbible.core.domain.plan.PlanEngine
import com.studynookbible.core.domain.plan.PlanRepository
import com.studynookbible.core.domain.plan.PlanScope
import com.studynookbible.core.domain.plan.ReadingPlan
import com.studynookbible.core.ui.MviViewModel
import com.studynookbible.feature.plans.PlanSetupRoute
import com.studynookbible.core.domain.plan.readingLabel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

@HiltViewModel
internal class PlanSetupViewModel @Inject constructor(
    savedState: SavedStateHandle,
    private val bible: BibleRepository,
    private val plans: PlanRepository,
) : MviViewModel<PlanSetupState, PlanSetupIntent, PlanSetupEffect>(PlanSetupState()) {

    private val template = PlanCatalog.template(checkNotNull(savedState[PlanSetupRoute::templateId.name]))
    private var schedule: List<List<ChapterRef>> = emptyList()

    init {
        setState {
            copy(
                templateId = template?.id ?: PlanCatalog.CUSTOM_ID,
                isCustom = template == null,
                catholic = template?.edition == DOUAY_RHEIMS_ID,
                days = template?.days ?: 60,
            )
        }
        viewModelScope.launch { reload() }
    }

    override fun onIntent(intent: PlanSetupIntent) {
        when (intent) {
            is PlanSetupIntent.ToggleBook -> update { copy(selected = if (intent.id in selected) selected - intent.id else selected + intent.id) }
            is PlanSetupIntent.SetTestament -> update {
                val ids = books.filter { it.testament == intent.testament }.map(BookChoice::id).toSet()
                copy(selected = if (intent.selected) selected + ids else selected - ids)
            }
            is PlanSetupIntent.SetCatholic -> {
                setState { copy(catholic = intent.catholic) }
                viewModelScope.launch { reload() }
            }
            is PlanSetupIntent.SetDays -> update { copy(days = intent.days) }
            is PlanSetupIntent.SetName -> setState { copy(name = intent.name) }
            is PlanSetupIntent.SetStartDate -> setState { copy(startDate = intent.date) }
            is PlanSetupIntent.Start -> start(intent.title)
        }
    }

    private val edition get() = if (state.value.catholic) DOUAY_RHEIMS_ID else WORLD_ENGLISH_ID

    /** Loads the books of the chosen canon, keeping the selection where the books still exist. */
    private suspend fun reload() {
        val books = bible.books(edition)
        setState {
            val choices = books.map { BookChoice(it.id, it.englishName, it.testament) }
            val ids = choices.map(BookChoice::id).toSet()
            copy(
                isLoading = false,
                books = choices,
                selected = template?.scope?.select(books)?.map(Book::id)?.toSet() ?: selected.intersect(ids),
            )
        }
        refreshSchedule()
    }

    private fun update(reduce: PlanSetupState.() -> PlanSetupState) {
        setState(reduce)
        viewModelScope.launch { refreshSchedule() }
    }

    private suspend fun refreshSchedule() {
        val current = state.value
        val books = bible.books(edition)
        val scope = PlanScope.Books(current.selected.toList())
        val chapters = PlanCatalog.chapters(scope, books, bible.chapterSizes(edition))
        schedule = PlanEngine.balance(chapters, current.days)
        val names = books.associate { it.id to it.englishName }
        setState { copy(chapterCount = chapters.size, preview = schedule.take(3).map { readingLabel(it, names) }) }
    }

    private fun start(title: String) {
        val current = state.value
        if (!current.canStart) return
        setState { copy(isStarting = true) }
        viewModelScope.launch {
            refreshSchedule()
            val plan = ReadingPlan(
                id = UUID.randomUUID().toString(),
                templateId = current.templateId,
                title = title,
                edition = edition,
                startDate = current.startDate,
                days = schedule,
            )
            plans.save(plan)
            sendEffect(PlanSetupEffect.Started(plan.id))
        }
    }
}
