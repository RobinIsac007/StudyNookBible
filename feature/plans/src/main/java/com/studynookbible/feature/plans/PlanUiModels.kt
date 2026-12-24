package com.studynookbible.feature.plans

import androidx.annotation.StringRes
import com.studynookbible.core.domain.BibleRepository
import com.studynookbible.core.domain.DOUAY_RHEIMS_ID
import com.studynookbible.core.domain.WORLD_ENGLISH_ID
import com.studynookbible.core.domain.plan.ChapterRef
import com.studynookbible.core.domain.plan.PlanEngine
import com.studynookbible.core.domain.plan.readingLabel
import com.studynookbible.core.domain.plan.PlanStatus
import com.studynookbible.core.domain.plan.ReadingPlan
import java.time.LocalDate

/** What a plan card shows: where the plan stands and what to read next. */
internal data class PlanCardUi(
    val id: String,
    val title: String,
    val edition: String,
    val status: PlanStatus,
    val progress: Float,
    val readChapters: Int,
    val totalChapters: Int,
    val dayNumber: Int,
    val totalDays: Int,
    val reading: String,
    val nextChapter: ChapterRef?,
    val isTodayDone: Boolean,
    val daysReadThisMonth: Int,
)

internal fun ReadingPlan.toCard(names: Map<String, String>, today: LocalDate): PlanCardUi {
    val snapshot = PlanEngine.snapshot(this, today)
    val day = snapshot.nextDay ?: days.lastIndex
    val refs = days.getOrNull(day).orEmpty()
    return PlanCardUi(
        id = id,
        title = title,
        edition = edition,
        status = snapshot.status,
        progress = snapshot.progress,
        readChapters = snapshot.readChapters,
        totalChapters = snapshot.totalChapters,
        dayNumber = day + 1,
        totalDays = days.size,
        reading = readingLabel(refs, names),
        nextChapter = refs.firstOrNull { it !in completed },
        isTodayDone = snapshot.isTodayDone,
        daysReadThisMonth = snapshot.daysReadThisMonth,
    )
}

internal fun chapterLabel(ref: ChapterRef, names: Map<String, String>) = "${names[ref.bookId] ?: ref.bookId} ${ref.chapter}"

/** English book names for both canons (the Catholic one adds Tobit, Judith, Wisdom and others). */
internal suspend fun BibleRepository.bookNames(): Map<String, String> =
    (books(WORLD_ENGLISH_ID) + books(DOUAY_RHEIMS_ID)).associate { it.id to it.englishName }

@StringRes
internal fun templateTitle(id: String): Int = when (id) {
    "gospels30" -> R.string.template_gospels30
    "psalms-proverbs60" -> R.string.template_psalms_proverbs60
    "nt60" -> R.string.template_nt60
    "nt90" -> R.string.template_nt90
    "bible180" -> R.string.template_bible180
    "bible365" -> R.string.template_bible365
    "catholic365" -> R.string.template_catholic365
    else -> R.string.setup_title_custom
}

@StringRes
internal fun templateDescription(id: String): Int = when (id) {
    "gospels30" -> R.string.template_gospels30_body
    "psalms-proverbs60" -> R.string.template_psalms_proverbs60_body
    "nt60" -> R.string.template_nt60_body
    "nt90" -> R.string.template_nt90_body
    "bible180" -> R.string.template_bible180_body
    "bible365" -> R.string.template_bible365_body
    "catholic365" -> R.string.template_catholic365_body
    else -> R.string.plans_create_body
}
