package com.studynookbible.core.domain.plan

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class PlanEngineTest {
    private val start = LocalDate.of(2026, 1, 1)

    private fun refs(book: String, count: Int) = (1..count).map { ChapterRef(book, it) }
    private fun plan(days: List<List<ChapterRef>>, done: Set<ChapterRef> = emptySet(), pausedOn: LocalDate? = null) =
        ReadingPlan("p", "t", "Plan", "engwebp", start, days, done.associateWith { start }, pausedOn)

    @Test fun `balance keeps order, covers every chapter and evens out verses`() {
        val sizes = listOf(10, 10, 80, 10, 10, 40, 40).mapIndexed { i, v -> ChapterSize(ChapterRef("B", i + 1), v) }
        val days = PlanEngine.balance(sizes, 3)
        assertEquals(sizes.map { it.ref }, days.flatten())
        assertEquals(3, days.size)
        val verses = days.map { d -> d.sumOf { r -> sizes.first { it.ref == r }.verses } }
        assertEquals(listOf(100, 20, 80), verses)
    }

    @Test fun `balance never makes more days than chapters and never an empty day`() {
        val sizes = refs("B", 4).map { ChapterSize(it, 20) }
        val days = PlanEngine.balance(sizes, 10)
        assertEquals(4, days.size)
        assertTrue(days.all { it.isNotEmpty() })
    }

    @Test fun `on track when everything before today is read`() {
        val p = plan(listOf(refs("A", 2), refs("B", 2), refs("C", 2)), done = refs("A", 2).toSet())
        val s = PlanEngine.snapshot(p, start.plusDays(1))
        assertEquals(PlanStatus.OnTrack, s.status)
        assertEquals(1, s.scheduledDay)
        assertEquals(1, s.nextDay)
        assertEquals(false, s.isTodayDone)
    }

    @Test fun `behind counts unfinished past days`() {
        val p = plan(listOf(refs("A", 1), refs("B", 1), refs("C", 1), refs("D", 1)), done = setOf(ChapterRef("B", 1)))
        assertEquals(PlanStatus.Behind(2), PlanEngine.snapshot(p, start.plusDays(3)).status)
    }

    @Test fun `ahead counts finished future days`() {
        val p = plan(listOf(refs("A", 1), refs("B", 1), refs("C", 1)), done = setOf(ChapterRef("A", 1), ChapterRef("B", 1), ChapterRef("C", 1)).minus(ChapterRef("C", 1)))
        val s = PlanEngine.snapshot(p, start)
        assertEquals(PlanStatus.Ahead(1), s.status)
        assertTrue(s.isTodayDone)
    }

    @Test fun `paused plans freeze and resume moves the start date`() {
        val p = plan(listOf(refs("A", 1), refs("B", 1), refs("C", 1)), pausedOn = start)
        assertEquals(PlanStatus.Paused, PlanEngine.snapshot(p, start.plusDays(10)).status)
        val resumed = PlanEngine.resume(p, start.plusDays(10))
        assertEquals(start.plusDays(10), resumed.startDate)
        assertEquals(PlanStatus.OnTrack, PlanEngine.snapshot(resumed, start.plusDays(10)).status)
    }

    @Test fun `future start is upcoming and a finished plan is completed`() {
        val days = listOf(refs("A", 1))
        assertEquals(PlanStatus.Upcoming(2), PlanEngine.snapshot(plan(days), start.minusDays(2)).status)
        assertEquals(PlanStatus.Completed, PlanEngine.snapshot(plan(days, done = days.flatten().toSet()), start).status)
    }

    @Test fun `shift schedule lines the first unread day up with today`() {
        val p = plan(listOf(refs("A", 1), refs("B", 1), refs("C", 1)), done = setOf(ChapterRef("A", 1)))
        val today = start.plusDays(2)
        val shifted = PlanEngine.catchUp(p, CatchUp.ShiftSchedule, today)
        assertEquals(today.minusDays(1), shifted.startDate)
        assertEquals(PlanStatus.OnTrack, PlanEngine.snapshot(shifted, today).status)
    }

    @Test fun `spread missed shares unread chapters over the next days`() {
        val p = plan(listOf(refs("A", 2), refs("B", 2), refs("C", 1), refs("D", 1)), done = setOf(ChapterRef("A", 1)))
        val today = start.plusDays(2)
        val spread = PlanEngine.catchUp(p, CatchUp.SpreadMissed(2), today)
        assertEquals(listOf(listOf(ChapterRef("A", 1)), listOf(ChapterRef("A", 2), ChapterRef("B", 1), ChapterRef("C", 1)), listOf(ChapterRef("B", 2), ChapterRef("D", 1))), spread.days)
        assertEquals(p.chapters.toSet(), spread.chapters.toSet())
        assertEquals(PlanStatus.OnTrack, PlanEngine.snapshot(spread, today).status)
    }

    @Test fun `skip missed drops unread past chapters`() {
        val p = plan(listOf(refs("A", 1), refs("B", 1), refs("C", 1)))
        val today = start.plusDays(2)
        val skipped = PlanEngine.catchUp(p, CatchUp.SkipMissed, today)
        assertEquals(listOf(refs("C", 1)), skipped.days)
        assertEquals(today, skipped.startDate)
    }

    @Test fun `chapter refs round trip`() {
        assertEquals(ChapterRef("1CO", 13), ChapterRef.parse("1CO:13"))
        assertEquals(null, ChapterRef.parse("bad"))
    }

    @Test fun `stepFor finds the chapter in the day being read and its next unread chapter`() {
        val days = listOf(refs("MAT", 2), listOf(ChapterRef("MAT", 3), ChapterRef("MAT", 4), ChapterRef("MAT", 5)))
        val today = start.plusDays(1)
        val reading = plan(days, done = setOf(ChapterRef("MAT", 1), ChapterRef("MAT", 2), ChapterRef("MAT", 3)))
        val step = PlanEngine.stepFor(listOf(reading), ChapterRef("MAT", 3), today)!!
        assertEquals(2, step.dayNumber)
        assertEquals(1, step.position)
        assertEquals(3, step.count)
        assertEquals(true, step.isRead)
        assertEquals(ChapterRef("MAT", 4), step.next)
        assertEquals(null, PlanEngine.stepFor(listOf(reading), ChapterRef("JHN", 1), today))
    }
}
