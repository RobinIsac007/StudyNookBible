package com.studynookbible.feature.widget

import com.studynookbible.core.domain.BibleRepository
import com.studynookbible.core.domain.DailyVerse
import com.studynookbible.core.domain.Edition
import com.studynookbible.core.domain.PersonalRepository
import com.studynookbible.core.domain.plan.PlanEngine
import com.studynookbible.core.domain.plan.PlanRepository
import com.studynookbible.core.domain.plan.PlanStatus
import com.studynookbible.core.domain.plan.readingLabel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.first

/** What the widget shows: the verse of the day in the edition being read, and today's reading in the first running plan. */
data class TodayContent(
    val reference: String,
    val verse: String,
    val edition: Edition,
    val bookId: String,
    val chapter: Int,
    val verseNumber: Int,
    val plan: TodayPlan?,
)

data class TodayPlan(val title: String, val day: Int, val days: Int, val reading: String, val done: Boolean)

class TodayLoader @Inject constructor(
    private val personal: PersonalRepository,
    private val bible: BibleRepository,
    private val plans: PlanRepository,
) {
    suspend fun load(today: LocalDate): TodayContent {
        val ref = DailyVerse.on(today)
        val number = ref.verse ?: 1
        val reading = Edition.of(personal.readingPosition().first()?.translationId) ?: Edition.Tamil
        // The daily verses are in every edition; Tamil covers an edition that lacks one.
        val (edition, verse) = listOf(reading, Edition.Tamil).firstNotNullOfOrNull { edition ->
            bible.verse(edition.id, ref.bookId, ref.chapter, number)?.let { edition to it.text }
        } ?: (reading to "")
        val book = bible.books(edition.id).firstOrNull { it.id == ref.bookId }
        return TodayContent("${edition.bookName(book)} ${ref.chapter}:$number", verse, edition, ref.bookId, ref.chapter, number, plan(today))
    }

    private suspend fun plan(today: LocalDate): TodayPlan? {
        val (plan, snapshot) = plans.plans().first()
            .map { it to PlanEngine.snapshot(it, today) }
            .firstOrNull { (_, snapshot) -> snapshot.status !is PlanStatus.Completed && snapshot.status !is PlanStatus.Paused && snapshot.status !is PlanStatus.Upcoming }
            ?: return null
        val day = snapshot.nextDay ?: return null
        val edition = Edition.of(plan.edition)
        val names = bible.books(plan.edition).associate { it.id to (edition?.bookName(it) ?: it.englishName) }
        return TodayPlan(plan.title, day + 1, plan.days.size, readingLabel(plan.days[day], names), snapshot.isTodayDone)
    }
}
