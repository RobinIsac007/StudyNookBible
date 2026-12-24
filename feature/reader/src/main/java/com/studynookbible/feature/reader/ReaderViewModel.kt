package com.studynookbible.feature.reader

import com.studynookbible.core.domain.verseRanges
import com.studynookbible.core.domain.Canon
import com.studynookbible.core.domain.Edition
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.studynookbible.core.domain.BibleRepository
import com.studynookbible.core.domain.CrossReferenceRepository
import com.studynookbible.core.domain.PersonalRepository
import com.studynookbible.core.domain.PhaseRepository
import com.studynookbible.core.domain.ReadAloud
import com.studynookbible.core.domain.ReadAloudEvent
import com.studynookbible.core.domain.ReadingHistoryEntry
import com.studynookbible.core.domain.ReadingPosition
import com.studynookbible.core.domain.ReadingPreferences
import com.studynookbible.core.domain.SavedPassage
import com.studynookbible.core.domain.UserNote
import com.studynookbible.core.domain.plan.ChapterRef
import com.studynookbible.core.domain.plan.PlanEngine
import com.studynookbible.core.domain.plan.PlanRepository
import com.studynookbible.core.domain.plan.ReadingPlan
import com.studynookbible.core.ui.MviViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@HiltViewModel
internal class ReaderViewModel @Inject constructor(
    savedState: SavedStateHandle,
    private val bible: BibleRepository,
    private val personal: PersonalRepository,
    private val phase: PhaseRepository,
    private val plans: PlanRepository,
    private val readAloud: ReadAloud,
    private val crossReferences: CrossReferenceRepository,
) : MviViewModel<ReaderState, ReaderIntent, ReaderEffect>(ReaderState()) {
    private val requestedEdition: String? = savedState[ReaderRoute::edition.name]
    private val requestedBook: String? = savedState[ReaderRoute::bookId.name]
    private val requestedChapter: Int = savedState[ReaderRoute::chapter.name] ?: 0
    private val requestedVerse: Int = savedState[ReaderRoute::verse.name] ?: 0

    private var activePlans: List<ReadingPlan> = emptyList()
    private var saved: List<SavedPassage> = emptyList()
    private var notes: List<UserNote> = emptyList()
    private var lastVerse = 1
    private var loggedChapter: ChapterRef? = null
    private var speech: Job? = null

    init {
        viewModelScope.launch {
            val preferences = personal.preferences().first()
            setState { copy(preferences = preferences) }
            start()
            personal.preferences().collect { prefs ->
                val parallelChanged = parallelFor(state.value.edition, prefs.parallel, state.value.available) != state.value.parallel
                setState { copy(preferences = prefs) }
                if (parallelChanged) reloadPages()
            }
        }
        viewModelScope.launch { personal.savedPassages().collect { saved = it; refreshMarks() } }
        viewModelScope.launch { phase.notes().collect { notes = it; refreshMarks() } }
        viewModelScope.launch { plans.plans().collect { activePlans = it; refreshPlanStep() } }
    }

    override fun onIntent(intent: ReaderIntent) {
        val s = state.value
        when (intent) {
            is ReaderIntent.PageSettled -> if (intent.page != s.page && intent.page in s.chapters.indices) {
                stopListening()
                setState { copy(page = intent.page, selection = emptySet()) }
                showPage(intent.page, verse = 1)
            }
            is ReaderIntent.ScrolledTo -> { lastVerse = intent.verse; savePosition() }
            ReaderIntent.ChapterEndReached -> s.current?.let { ref -> viewModelScope.launch { plans.markReadInAllPlans(ref, LocalDate.now()) } }
            ReaderIntent.TargetHandled -> setState { copy(target = null) }
            is ReaderIntent.Open -> open(ChapterRef(intent.bookId, intent.chapter), intent.verse)
            is ReaderIntent.SetEdition -> if (intent.edition != s.edition) viewModelScope.launch {
                show(intent.edition, s.current ?: return@launch, lastVerse)
            }
            is ReaderIntent.ToggleParallel -> {
                val ids = s.parallel.map { it.id }
                val next = if (intent.edition.id in ids) ids - intent.edition.id else (ids + intent.edition.id).takeLast(MAX_PARALLEL)
                savePreferences { copy(parallel = next) }
                reloadPages()
            }
            is ReaderIntent.SetColumns -> savePreferences { copy(parallelColumns = intent.columns) }
            is ReaderIntent.ToggleVerse -> setState {
                copy(selection = if (intent.verse in selection) selection - intent.verse else selection + intent.verse)
            }
            ReaderIntent.ClearSelection -> setState { copy(selection = emptySet()) }
            is ReaderIntent.Highlight -> withSelection { ref, verses ->
                verses.forEach { personal.setHighlight(s.edition.id, ref.bookId, ref.chapter, it, intent.color) }
            }
            ReaderIntent.Bookmark -> withSelection { ref, verses ->
                val marks = s.marks[ref.key].orEmpty()
                val allSaved = verses.all { marks[it]?.bookmarked == true }
                verses.filter { (marks[it]?.bookmarked == true) == allSaved }
                    .forEach { personal.toggleBookmark(s.edition.id, ref.bookId, ref.chapter, it) }
                sendEffect(ReaderEffect.Message(if (allSaved) R.string.reader_bookmark_removed else R.string.reader_bookmarked))
            }
            ReaderIntent.Copy -> withSelection { ref, verses -> sendEffect(ReaderEffect.Copy(quote(ref, verses))) }
            ReaderIntent.Share -> withSelection { ref, verses -> setState { copy(card = card(ref, verses)) } }
            ReaderIntent.ShareText -> s.card?.let {
                setState { copy(card = null) }
                sendEffect(ReaderEffect.Share(it.quote))
            }
            ReaderIntent.CloseCard -> setState { copy(card = null) }
            is ReaderIntent.ShowFootnote -> setState { copy(footnote = intent.footnote) }
            ReaderIntent.CloseFootnote -> setState { copy(footnote = null) }
            ReaderIntent.Explain -> withSelection { ref, verses -> sendEffect(ReaderEffect.Explain(s.edition.id, ref.bookId, ref.chapter, verses)) }
            ReaderIntent.Compare -> compare()
            ReaderIntent.ShowRelated -> related()
            is ReaderIntent.OpenRelated -> {
                setState { copy(related = null) }
                open(ChapterRef(intent.passage.bookId, intent.passage.chapter), intent.passage.verse)
            }
            ReaderIntent.CloseRelated -> setState { copy(related = null) }
            ReaderIntent.Note -> withSelection { ref, verses -> sendEffect(ReaderEffect.Note(s.edition.id, ref.bookId, ref.chapter, verses.first())) }
            ReaderIntent.CloseComparison -> setState { copy(comparison = null) }
            is ReaderIntent.SetFontSize -> savePreferences { copy(fontSize = intent.size.coerceIn(ReadingPreferences.FontSizeRange)) }
            is ReaderIntent.SetLineSpacing -> savePreferences { copy(lineSpacing = intent.spacing.coerceIn(ReadingPreferences.LineSpacingRange)) }
            is ReaderIntent.SetTheme -> savePreferences { copy(theme = intent.theme) }
            ReaderIntent.PlanDone -> {
                val step = s.planStep ?: return
                val ref = s.current ?: return
                viewModelScope.launch { plans.markReadInAllPlans(ref, LocalDate.now()) }
                step.next?.let { open(it, 1) }
            }
            ReaderIntent.Retry -> viewModelScope.launch { start() }
            ReaderIntent.Listen -> {
                val from = s.selection.minOrNull() ?: lastVerse
                setState { copy(selection = emptySet()) }
                listen(from, s.listening?.rate ?: 1f)
            }
            ReaderIntent.StopListening -> stopListening()
            ReaderIntent.NextListenRate -> s.listening?.let { now ->
                val next = ListenRates[(ListenRates.indexOf(now.rate) + 1) % ListenRates.size]
                listen(now.verse ?: lastVerse, next)
            }
        }
    }

    /** Speaks the current chapter from [verse], then goes on to the next chapter. */
    private fun listen(verse: Int, rate: Float) {
        speech?.cancel()
        val s = state.value
        val ref = s.current ?: return
        setState { copy(listening = Listening(rate = rate)) }
        speech = viewModelScope.launch {
            val verses = bible.chapter(s.edition.id, ref.bookId, ref.chapter).filter { it.verse >= verse }.map { it.verse to it.text }
            if (verses.isEmpty()) return@launch stopListening()
            readAloud.speak(s.edition.language, verses, rate).collect { event ->
                when (event) {
                    is ReadAloudEvent.Speaking -> {
                        lastVerse = event.number
                        setState { copy(listening = listening?.copy(verse = event.number)) }
                    }
                    ReadAloudEvent.Finished -> {
                        val next = state.value.chapters.getOrNull(state.value.page + 1)?.ref
                        if (next == null) stopListening() else {
                            open(next, 1)
                            listen(1, rate)
                        }
                    }
                    ReadAloudEvent.VoiceMissing -> {
                        stopListening()
                        sendEffect(ReaderEffect.VoiceMissing)
                    }
                }
            }
        }
    }

    private fun stopListening() {
        speech?.cancel()
        speech = null
        setState { copy(listening = null) }
    }

    private suspend fun start() {
        setState { copy(isLoading = true, failed = false) }
        runCatching {
            val available = Edition.entries.filter { it.canon == Canon.Protestant || bible.books(it.id).isNotEmpty() }
            val position = personal.readingPosition().first()
            val edition = resolveEdition(requestedEdition, requestedBook != null, position?.translationId, available)
            val ref = when {
                requestedBook != null -> ChapterRef(requestedBook, requestedChapter.coerceAtLeast(1))
                position != null -> ChapterRef(position.bookId, position.chapter)
                else -> ChapterRef("JHN", 1)
            }
            val verse = if (requestedBook != null) requestedVerse.coerceAtLeast(1) else position?.verse ?: 1
            setState { copy(available = available) }
            show(edition, ref, verse)
        }.onFailure { setState { copy(isLoading = false, failed = true) } }
    }

    /** Switches to [edition] at [ref] (or the nearest chapter it has). */
    private suspend fun show(edition: Edition, ref: ChapterRef, verse: Int) {
        val chapters = bible.chapterSizes(edition.id)
        check(chapters.isNotEmpty()) { "No text for ${edition.id}" }
        val books = bible.books(edition.id)
        val page = chapters.indexOfFirst { it.ref == ref }.takeIf { it >= 0 }
            ?: chapters.indexOfFirst { it.ref.bookId == ref.bookId }.takeIf { it >= 0 } ?: 0
        val exact = chapters[page].ref == ref
        setState {
            copy(
                isLoading = false, failed = false, edition = edition, books = books, chapters = chapters,
                page = page, pages = emptyMap(), selection = emptySet(),
                target = ScrollTarget(page, if (exact) verse else 1),
            )
        }
        refreshMarks()
        showPage(page, if (exact) verse else 1)
    }

    private fun open(ref: ChapterRef, verse: Int) {
        val page = state.value.chapters.indexOfFirst { it.ref == ref }.takeIf { it >= 0 } ?: return
        setState { copy(page = page, selection = emptySet(), target = ScrollTarget(page, verse)) }
        showPage(page, verse)
    }

    /** The page the reader now shows: loads it and its neighbours, remembers it, logs it once. */
    private fun showPage(page: Int, verse: Int) {
        lastVerse = verse
        savePosition()
        refreshPlanStep()
        val ref = state.value.chapters[page].ref
        if (ref != loggedChapter) {
            loggedChapter = ref
            val edition = state.value.edition.id
            viewModelScope.launch {
                phase.recordHistory(ReadingHistoryEntry(UUID.randomUUID().toString(), edition, ref.bookId, ref.chapter, verse, System.currentTimeMillis()))
            }
        }
        viewModelScope.launch { loadAround(page) }
    }

    /** Loads the pages around [page]; [fresh] reloads them in place (the text stays up meanwhile). */
    private suspend fun loadAround(page: Int, fresh: Boolean = false) {
        val s = state.value
        val wanted = (page - 1..page + 1).filter { it in s.chapters.indices && (fresh || it !in s.pages) }
        val loaded = wanted.associateWith { lines(s.edition, s.parallel, s.chapters[it].ref) }
        setState {
            if (edition != s.edition || parallel != s.parallel) this
            else copy(pages = pages.filterKeys { it in this.page - 2..this.page + 2 } + loaded)
        }
    }

    private fun reloadPages() {
        viewModelScope.launch { loadAround(state.value.page, fresh = true) }
    }

    private suspend fun lines(edition: Edition, parallel: List<Edition>, ref: ChapterRef): List<VerseLine> {
        val others = parallel.map { e -> bible.chapter(e.id, ref.bookId, ref.chapter).associate { it.verse to it.text } }
        return bible.chapter(edition.id, ref.bookId, ref.chapter).map { v ->
            VerseLine(v.verse, v.text, others.map { it[v.verse].orEmpty() }, v.footnotes)
        }
    }

    private fun savePosition() {
        val s = state.value
        val ref = s.current ?: return
        viewModelScope.launch { personal.saveReadingPosition(ReadingPosition(s.edition.id, ref.bookId, ref.chapter, lastVerse, 0)) }
    }

    private fun refreshMarks() {
        val edition = state.value.edition.id
        val savedHere = saved.filter { it.translationId == edition }.groupBy { "${ChapterRef(it.bookId, it.chapter).key}#${it.verse}" }
        val notedHere = notes.filter { it.translationId == edition }.map { "${ChapterRef(it.bookId, it.chapter).key}#${it.verse}" }.toSet()
        val marks = (savedHere.keys + notedHere)
            .groupBy { it.substringBefore('#') }
            .mapValues { (_, keys) ->
                keys.associate { key ->
                    val verse = savedHere[key].orEmpty()
                    key.substringAfter('#').toInt() to VerseMark(
                        highlight = verse.firstOrNull { it.kind == HIGHLIGHT }?.color,
                        bookmarked = verse.any { it.kind == BOOKMARK },
                        noted = key in notedHere,
                    )
                }
            }
        setState { copy(marks = marks) }
    }

    private fun refreshPlanStep() {
        val ref = state.value.current ?: return
        setState { copy(planStep = PlanEngine.stepFor(activePlans, ref, LocalDate.now())) }
    }

    private fun compare() {
        val s = state.value
        val ref = s.current ?: return
        val verse = s.selection.minOrNull() ?: return
        viewModelScope.launch {
            val readings = s.available.filter { it.canon == s.edition.canon }.mapNotNull { edition ->
                bible.verse(edition.id, ref.bookId, ref.chapter, verse)?.let { edition to it.text }
            }
            setState { copy(comparison = Comparison("${bookName(ref.bookId)} ${ref.chapter}:$verse", readings), selection = emptySet()) }
        }
    }

    /** Linked passages that this edition has, in its words; links follow English verse numbers. */
    private fun related() {
        val s = state.value
        val ref = s.current ?: return
        val verse = s.selection.minOrNull() ?: return
        viewModelScope.launch {
            val passages = crossReferences.crossReferences(ref.bookId, ref.chapter, verse).mapNotNull { link ->
                val text = bible.verse(s.edition.id, link.bookId, link.chapter, link.verse)?.text ?: return@mapNotNull null
                val end = when {
                    link.endChapter != link.chapter -> "–${link.endChapter}:${link.endVerse}"
                    link.endVerse != link.verse -> "–${link.endVerse}"
                    else -> ""
                }
                RelatedPassage("${s.bookName(link.bookId)} ${link.chapter}:${link.verse}$end", link.bookId, link.chapter, link.verse, text)
            }
            setState { copy(related = Related("${bookName(ref.bookId)} ${ref.chapter}:$verse", passages), selection = emptySet()) }
        }
    }

    /** "text … — John 3:16–17 (World English Bible)"; numbers mark verses when there are several. */
    private fun quote(ref: ChapterRef, verses: List<Int>) = card(ref, verses).quote

    private fun card(ref: ChapterRef, verses: List<Int>): VerseCard {
        val s = state.value
        val lines = s.pages[s.page].orEmpty().filter { it.number in verses }
        val text = lines.joinToString(" ") { if (lines.size > 1) "${it.number} ${it.text}" else it.text }
        return VerseCard(text, "${s.bookName(ref.bookId)} ${ref.chapter}:${verseRanges(verses)}", s.edition.title)
    }

    private fun withSelection(action: (ChapterRef, List<Int>) -> Unit) {
        val s = state.value
        val ref = s.current ?: return
        if (s.selection.isEmpty()) return
        action(ref, s.selection.sorted())
        setState { copy(selection = emptySet()) }
    }

    private fun savePreferences(change: ReadingPreferences.() -> ReadingPreferences) {
        val next = state.value.preferences.change()
        setState { copy(preferences = next) }
        viewModelScope.launch { personal.savePreferences(next) }
    }

    private companion object {
        const val MAX_PARALLEL = 2
        val ListenRates = listOf(1f, 1.25f, 1.5f, 0.75f)
        const val HIGHLIGHT = "highlight"
        const val BOOKMARK = "bookmark"
    }
}
