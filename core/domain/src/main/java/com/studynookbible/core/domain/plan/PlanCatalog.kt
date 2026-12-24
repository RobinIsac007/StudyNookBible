package com.studynookbible.core.domain.plan

import com.studynookbible.core.domain.Book
import com.studynookbible.core.domain.DOUAY_RHEIMS_ID
import com.studynookbible.core.domain.WORLD_ENGLISH_ID

/** Which books a plan reads. */
sealed interface PlanScope {
    data object WholeBible : PlanScope
    data class Testament(val testament: String) : PlanScope
    data class Books(val ids: List<String>) : PlanScope

    fun select(books: List<Book>): List<Book> = when (this) {
        WholeBible -> books
        is Testament -> books.filter { it.testament == testament }
        is Books -> books.filter { it.id in ids }
    }
}

/** A ready-made plan. Titles and descriptions belong to the UI and are looked up by [id]. */
data class PlanTemplate(val id: String, val days: Int, val edition: String, val scope: PlanScope)

object PlanCatalog {
    const val CUSTOM_ID = "custom"

    val templates = listOf(
        PlanTemplate("gospels30", 30, WORLD_ENGLISH_ID, PlanScope.Books(listOf("MAT", "MRK", "LUK", "JHN"))),
        PlanTemplate("psalms-proverbs60", 60, WORLD_ENGLISH_ID, PlanScope.Books(listOf("PSA", "PRO"))),
        PlanTemplate("nt60", 60, WORLD_ENGLISH_ID, PlanScope.Testament("NT")),
        PlanTemplate("nt90", 90, WORLD_ENGLISH_ID, PlanScope.Testament("NT")),
        PlanTemplate("bible180", 180, WORLD_ENGLISH_ID, PlanScope.WholeBible),
        PlanTemplate("bible365", 365, WORLD_ENGLISH_ID, PlanScope.WholeBible),
        PlanTemplate("catholic365", 365, DOUAY_RHEIMS_ID, PlanScope.WholeBible),
    )

    fun template(id: String): PlanTemplate? = templates.firstOrNull { it.id == id }

    /** The chapters a scope covers, in canonical order. */
    fun chapters(scope: PlanScope, books: List<Book>, sizes: List<ChapterSize>): List<ChapterSize> {
        val ids = scope.select(books).map(Book::id).toSet()
        return sizes.filter { it.ref.bookId in ids }
    }
}
