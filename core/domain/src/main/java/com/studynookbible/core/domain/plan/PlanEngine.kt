package com.studynookbible.core.domain.plan

import java.time.LocalDate
import java.time.temporal.ChronoUnit

object PlanEngine {

    /**
     * Splits [chapters] into [days] readings of similar length, measured in verses.
     * Chapters stay whole and in order, and every day gets at least one chapter.
     */
    fun balance(chapters: List<ChapterSize>, days: Int): List<List<ChapterRef>> {
        if (chapters.isEmpty()) return emptyList()
        val dayCount = days.coerceIn(1, chapters.size)
        val prefix = LongArray(chapters.size + 1)
        chapters.forEachIndexed { i, c -> prefix[i + 1] = prefix[i] + c.verses.coerceAtLeast(1) }
        val total = prefix.last().toDouble()
        val cuts = IntArray(dayCount + 1).also { it[dayCount] = chapters.size }
        for (k in 1 until dayCount) {
            val target = total * k / dayCount
            val last = chapters.size - (dayCount - k)
            var i = cuts[k - 1] + 1
            while (i < last && kotlin.math.abs(prefix[i + 1] - target) <= kotlin.math.abs(prefix[i] - target)) i++
            cuts[k] = i
        }
        return (0 until dayCount).map { d -> chapters.subList(cuts[d], cuts[d + 1]).map(ChapterSize::ref) }
    }

    fun snapshot(plan: ReadingPlan, today: LocalDate): PlanSnapshot {
        val reference = plan.pausedOn ?: today
        val elapsed = ChronoUnit.DAYS.between(plan.startDate, reference).toInt()
        val scheduledDay = elapsed.coerceIn(0, (plan.days.size - 1).coerceAtLeast(0))
        val nextDay = plan.days.indices.firstOrNull { !plan.isDayDone(it) }
        val expectedDone = elapsed.coerceIn(0, plan.days.size)
        val status = when {
            nextDay == null -> PlanStatus.Completed
            plan.pausedOn != null -> PlanStatus.Paused
            elapsed < 0 -> PlanStatus.Upcoming(-elapsed)
            else -> {
                val behind = (0 until expectedDone).count { !plan.isDayDone(it) }
                val ahead = (expectedDone + 1 until plan.days.size).count { plan.isDayDone(it) }
                when {
                    behind > 0 -> PlanStatus.Behind(behind)
                    ahead > 0 -> PlanStatus.Ahead(ahead)
                    else -> PlanStatus.OnTrack
                }
            }
        }
        val all = plan.chapters.toSet()
        return PlanSnapshot(
            status = status,
            scheduledDay = scheduledDay,
            nextDay = nextDay,
            readChapters = plan.completed.keys.count { it in all },
            totalChapters = all.size,
            daysReadThisMonth = plan.completed.values
                .filter { it.year == today.year && it.month == today.month }
                .distinct().size,
        )
    }

    fun pause(plan: ReadingPlan, today: LocalDate): ReadingPlan =
        if (plan.pausedOn != null) plan else plan.copy(pausedOn = today)

    fun resume(plan: ReadingPlan, today: LocalDate): ReadingPlan {
        val pausedOn = plan.pausedOn ?: return plan
        val pausedDays = ChronoUnit.DAYS.between(pausedOn, today).coerceAtLeast(0)
        return plan.copy(startDate = plan.startDate.plusDays(pausedDays), pausedOn = null)
    }

    fun catchUp(plan: ReadingPlan, strategy: CatchUp, today: LocalDate): ReadingPlan {
        val snapshot = snapshot(plan, today)
        val nextDay = snapshot.nextDay ?: return plan
        if (strategy == CatchUp.ShiftSchedule) return plan.copy(startDate = today.minusDays(nextDay.toLong()))

        val elapsed = ChronoUnit.DAYS.between(plan.startDate, today).toInt().coerceIn(0, plan.days.size)
        val past = plan.days.take(elapsed)
        val missed = past.flatten().filterNot { it in plan.completed }
        val keptPast = past.map { day -> day.filter { it in plan.completed } }.filter { it.isNotEmpty() }
        val future = plan.days.drop(elapsed).map { it.toMutableList() }.toMutableList()
        if (strategy is CatchUp.SpreadMissed && missed.isNotEmpty()) {
            val spreadDays = strategy.days.coerceIn(1, missed.size)
            while (future.size < spreadDays) future.add(mutableListOf())
            for (d in 0 until spreadDays) {
                // Round up, so the earlier days take any extra chapter and the user catches up sooner.
                val share = missed.subList((d * missed.size + spreadDays - 1) / spreadDays, ((d + 1) * missed.size + spreadDays - 1) / spreadDays)
                future[d].addAll(0, share)
            }
        }
        return plan.copy(
            startDate = today.minusDays(keptPast.size.toLong()),
            days = keptPast + future.filter { it.isNotEmpty() },
        )
    }

    /**
     * Where [ref] sits in the first plan that has it in the day being read now (the next unread day,
     * the day just finished, or today's scheduled day), or null when no active plan is reading it.
     */
    fun stepFor(plans: List<ReadingPlan>, ref: ChapterRef, today: LocalDate): PlanStep? = plans.firstNotNullOfOrNull { plan ->
        val snapshot = snapshot(plan, today)
        val next = snapshot.nextDay ?: return@firstNotNullOfOrNull null
        val day = listOf(next, next - 1, snapshot.scheduledDay).firstOrNull { ref in plan.days.getOrNull(it).orEmpty() }
            ?: return@firstNotNullOfOrNull null
        val chapters = plan.days[day]
        PlanStep(
            planTitle = plan.title,
            edition = plan.edition,
            dayNumber = day + 1,
            position = chapters.indexOf(ref) + 1,
            count = chapters.size,
            isRead = ref in plan.completed,
            next = chapters.firstOrNull { it != ref && it !in plan.completed },
        )
    }
}
