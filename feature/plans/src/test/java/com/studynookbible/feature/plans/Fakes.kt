package com.studynookbible.feature.plans

import com.studynookbible.core.domain.BibleRepository
import com.studynookbible.core.domain.Book
import com.studynookbible.core.domain.JourneyEntry
import com.studynookbible.core.domain.PhaseRepository
import com.studynookbible.core.domain.ProfileData
import com.studynookbible.core.domain.ReadingHistoryEntry
import com.studynookbible.core.domain.ReminderController
import com.studynookbible.core.domain.ReminderSettings
import com.studynookbible.core.domain.UserNote
import com.studynookbible.core.domain.plan.ChapterRef
import com.studynookbible.core.domain.plan.ChapterSize
import com.studynookbible.core.domain.plan.PlanRepository
import com.studynookbible.core.domain.plan.ReadingPlan
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import java.time.LocalDate

/** A small Bible: Matthew 28, Mark 16, Luke 24, John 21 chapters (89 in all) plus Romans 16. */
internal class FakeBible : BibleRepository {
    private val books = listOf(
        Book("MAT", 40, "", "Matthew", "NT"), Book("MRK", 41, "", "Mark", "NT"),
        Book("LUK", 42, "", "Luke", "NT"), Book("JHN", 43, "", "John", "NT"), Book("ROM", 45, "", "Romans", "NT"),
    )
    private val chapters = mapOf("MAT" to 28, "MRK" to 16, "LUK" to 24, "JHN" to 21, "ROM" to 16)
    override suspend fun books(translationId: String?) = books
    override suspend fun chapterSizes(translationId: String) =
        books.flatMap { b -> (1..chapters.getValue(b.id)).map { ChapterSize(ChapterRef(b.id, it), 20 + it) } }
    override suspend fun chapter(translationId: String, bookId: String, chapter: Int) = TODO()
    override suspend fun searchText(query: String, translationId: String, testament: String?, limit: Int) = TODO()
    override suspend fun relevantPassages(query: String, translationId: String, limit: Int) = TODO()
    override suspend fun verse(translationId: String, bookId: String, chapter: Int, verse: Int) = TODO()
    override suspend fun reference(query: String) = TODO()
    override suspend fun compareVerse(reference: String) = TODO()
}

internal class FakePlans(initial: List<ReadingPlan> = emptyList()) : PlanRepository {
    val plans = MutableStateFlow(initial)
    override fun plans(): Flow<List<ReadingPlan>> = plans
    override fun plan(id: String): Flow<ReadingPlan?> = plans.map { list -> list.firstOrNull { it.id == id } }
    override suspend fun save(plan: ReadingPlan) {
        plans.value = plans.value.filterNot { it.id == plan.id } + plan.copy(completed = plans.value.firstOrNull { it.id == plan.id }?.completed ?: plan.completed)
    }
    override suspend fun setChapterRead(planId: String, ref: ChapterRef, readOn: LocalDate?) = edit(planId) {
        copy(completed = if (readOn == null) completed - ref else completed + (ref to readOn))
    }
    override suspend fun markReadInAllPlans(ref: ChapterRef, readOn: LocalDate) {
        plans.value = plans.value.map { if (ref in it.chapters && ref !in it.completed) it.copy(completed = it.completed + (ref to readOn)) else it }
    }
    override suspend fun clearProgress(planId: String) = edit(planId) { copy(completed = emptyMap()) }
    override suspend fun delete(planId: String) { plans.value = plans.value.filterNot { it.id == planId } }
    private fun edit(id: String, change: ReadingPlan.() -> ReadingPlan) { plans.value = plans.value.map { if (it.id == id) it.change() else it } }
}

internal class FakePhase : PhaseRepository {
    val reminder = MutableStateFlow(ReminderSettings())
    override fun reminder(): Flow<ReminderSettings> = reminder
    override suspend fun setReminder(settings: ReminderSettings) { reminder.value = settings }
    override fun notes(): Flow<List<UserNote>> = TODO()
    override suspend fun saveNote(note: UserNote) = TODO()
    override suspend fun deleteNote(id: String) = TODO()
    override suspend fun recordHistory(entry: ReadingHistoryEntry) = TODO()
    override fun history(): Flow<List<ReadingHistoryEntry>> = TODO()
    override suspend fun profile(): ProfileData = TODO()
    override suspend fun saveProfile(profile: ProfileData) = TODO()
    override fun journeys(): Flow<List<JourneyEntry>> = TODO()
    override suspend fun saveJourney(entry: JourneyEntry) = TODO()
    override suspend fun deleteJourney(id: String) = TODO()
    override suspend fun completedChallenges(): Set<String> = TODO()
    override suspend fun completeChallenge(id: String) = TODO()
    override suspend fun exportUserData(): String = TODO()
    override suspend fun validateAndRestore(json: String, replace: Boolean) = TODO()
}

internal class FakeReminders : ReminderController {
    val scheduled = mutableListOf<ReminderSettings>()
    override fun schedule(settings: ReminderSettings) { scheduled += settings }
}
