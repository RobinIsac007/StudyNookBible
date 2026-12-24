package com.studynookbible.feature.plans.list

import com.studynookbible.core.domain.plan.PlanCatalog
import com.studynookbible.core.domain.plan.PlanTemplate
import com.studynookbible.feature.plans.PlanCardUi

internal data class PlansState(
    val isLoading: Boolean = true,
    val active: List<PlanCardUi> = emptyList(),
    val finished: List<PlanCardUi> = emptyList(),
    val templates: List<PlanTemplate> = PlanCatalog.templates,
)
