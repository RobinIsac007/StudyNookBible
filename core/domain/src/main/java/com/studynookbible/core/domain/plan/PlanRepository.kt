package com.studynookbible.core.domain.plan

import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

interface PlanRepository {
    fun plans(): Flow<List<ReadingPlan>>
    fun plan(id: String): Flow<ReadingPlan?>
    /** Saves the plan's schedule and settings; reading progress is kept. */
    suspend fun save(plan: ReadingPlan)
    suspend fun setChapterRead(planId: String, ref: ChapterRef, readOn: LocalDate?)
    /** Marks [ref] read in every plan that has it unread. */
    suspend fun markReadInAllPlans(ref: ChapterRef, readOn: LocalDate)
    suspend fun clearProgress(planId: String)
    suspend fun delete(planId: String)
}
