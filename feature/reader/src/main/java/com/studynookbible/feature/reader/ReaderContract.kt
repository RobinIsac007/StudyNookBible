package com.studynookbible.feature.reader

import com.studynookbible.core.domain.Footnote
import com.studynookbible.core.domain.Edition
import androidx.annotation.StringRes
import com.studynookbible.core.domain.AppTheme
import com.studynookbible.core.domain.Book
import com.studynookbible.core.domain.ReadingPreferences
import com.studynookbible.core.domain.plan.ChapterRef
import com.studynookbible.core.domain.plan.ChapterSize
import com.studynookbible.core.domain.plan.PlanStep

internal data class VerseLine(val number: Int, val text: String, val parallel: List<String>, val footnotes: List<Footnote> = emptyList())

/** A footnote being read: its verse and text. */
internal data class OpenFootnote(val verse: Int, val letter: Char, val text: String)

internal data class VerseMark(val highlight: Int? = null, val bookmarked: Boolean = false, val noted: Boolean = false)

/** Asks the page to scroll to [verse] once its text is there. */
internal data class ScrollTarget(val page: Int, val verse: Int)

/** Reading aloud: the verse being spoken (null while the voice starts) and the speed. */
internal data class Listening(val verse: Int? = null, val rate: Float = 1f)

/** Selected verses being shared: as an image made from [text] and [reference], or as text. */
internal data class VerseCard(val text: String, val reference: String, val edition: String) {
    val quote get() = "$text\n— $reference ($edition)"
}

internal data class Comparison(val title: String, val readings: List<Pair<Edition, String>>)

/** A passage linked to the verse in [Related.title], with the text of its first verse. */
internal data class RelatedPassage(val label: String, val bookId: String, val chapter: Int, val verse: Int, val text: String)

internal data class Related(val title: String, val passages: List<RelatedPassage>)

/** [page] indexes [chapters]: every chapter of [edition] in order, so swiping crosses books. */
internal data class ReaderState(
    val isLoading: Boolean = true,
    val failed: Boolean = false,
    val edition: Edition = Edition.Tamil,
    val available: List<Edition> = emptyList(),
    val books: List<Book> = emptyList(),
    val chapters: List<ChapterSize> = emptyList(),
    val page: Int = 0,
    val pages: Map<Int, List<VerseLine>> = emptyMap(),
    val target: ScrollTarget? = null,
    /** Highlights, bookmarks and notes of [edition], by [ChapterRef.key] and verse. */
    val marks: Map<String, Map<Int, VerseMark>> = emptyMap(),
    val selection: Set<Int> = emptySet(),
    val preferences: ReadingPreferences = ReadingPreferences(),
    val planStep: PlanStep? = null,
    val comparison: Comparison? = null,
    val listening: Listening? = null,
    val card: VerseCard? = null,
    val footnote: OpenFootnote? = null,
    val related: Related? = null,
) {
    val current: ChapterRef? get() = chapters.getOrNull(page)?.ref
    val parallel: List<Edition> get() = parallelFor(edition, preferences.parallel, available)
    fun bookName(bookId: String): String = edition.bookName(books.firstOrNull { it.id == bookId })
}

internal fun parallelFor(edition: Edition, ids: List<String>, available: List<Edition>): List<Edition> =
    ids.mapNotNull(Edition::of).filter { it in available && it != edition && it.canon == edition.canon }

internal sealed interface ReaderIntent {
    data class PageSettled(val page: Int) : ReaderIntent
    data class ScrolledTo(val verse: Int) : ReaderIntent
    data object ChapterEndReached : ReaderIntent
    data object TargetHandled : ReaderIntent
    data class Open(val bookId: String, val chapter: Int, val verse: Int = 1) : ReaderIntent
    data class SetEdition(val edition: Edition) : ReaderIntent
    data class ToggleParallel(val edition: Edition) : ReaderIntent
    data class SetColumns(val columns: Boolean) : ReaderIntent
    data class ToggleVerse(val verse: Int) : ReaderIntent
    data object ClearSelection : ReaderIntent
    data class Highlight(val color: Int?) : ReaderIntent
    data object Bookmark : ReaderIntent
    data object Copy : ReaderIntent
    /** Opens the share sheet for the selection. */
    data object Share : ReaderIntent
    data object ShareText : ReaderIntent
    data object CloseCard : ReaderIntent
    data class ShowFootnote(val footnote: OpenFootnote) : ReaderIntent
    data object CloseFootnote : ReaderIntent
    data object Compare : ReaderIntent
    /** Shows passages linked to the first selected verse. */
    data object ShowRelated : ReaderIntent
    data class OpenRelated(val passage: RelatedPassage) : ReaderIntent
    data object CloseRelated : ReaderIntent
    data object Note : ReaderIntent
    data object CloseComparison : ReaderIntent
    data class SetFontSize(val size: Int) : ReaderIntent
    data class SetLineSpacing(val spacing: Int) : ReaderIntent
    data class SetTheme(val theme: AppTheme) : ReaderIntent
    data object PlanDone : ReaderIntent
    /** Reads aloud from the first selected verse, or from where the reader is. */
    data object Listen : ReaderIntent
    /** Asks the Bible about the selected verses. */
    data object Explain : ReaderIntent
    data object StopListening : ReaderIntent
    data object NextListenRate : ReaderIntent
    data object Retry : ReaderIntent
}

internal sealed interface ReaderEffect {
    data class Copy(val text: String) : ReaderEffect
    data class Share(val text: String) : ReaderEffect
    data class Message(@StringRes val text: Int) : ReaderEffect
    /** The phone has no voice for the language; the screen offers to install one. */
    data object VoiceMissing : ReaderEffect
    data class Explain(val edition: String, val bookId: String, val chapter: Int, val verses: List<Int>) : ReaderEffect
    data class Note(val edition: String, val bookId: String, val chapter: Int, val verse: Int) : ReaderEffect
}
