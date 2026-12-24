package com.studynookbible.feature.plans.list

import androidx.lifecycle.viewModelScope
import com.studynookbible.core.domain.BibleRepository
import com.studynookbible.core.domain.plan.PlanRepository
import com.studynookbible.core.domain.plan.PlanStatus
import com.studynookbible.core.ui.MviViewModel
import com.studynookbible.feature.plans.bookNames
import com.studynookbible.feature.plans.toCard
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

/** Read-only: every action on this screen is navigation. */
@HiltViewModel
internal class PlansViewModel @Inject constructor(
    plans: PlanRepository,
    bible: BibleRepository,
) : MviViewModel<PlansState, Nothing, Nothing>(PlansState()) {

    init {
        viewModelScope.launch {
            val names = bible.bookNames()
            plans.plans().collect { list ->
                val today = LocalDate.now()
                val (finished, active) = list.map { it.toCard(names, today) }.partition { it.status == PlanStatus.Completed }
                setState { copy(isLoading = false, active = active.sortedBy { it.status == PlanStatus.Paused }, finished = finished) }
            }
        }
    }

    override fun onIntent(intent: Nothing) = Unit
}
