package com.studynookbible.feature.assistant

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.studynookbible.core.domain.BibleRepository
import com.studynookbible.core.domain.Edition
import com.studynookbible.core.domain.ExplanationEngine
import com.studynookbible.core.domain.Passage
import com.studynookbible.core.domain.PersonalRepository
import com.studynookbible.core.domain.assistant.AnswerEvent
import com.studynookbible.core.domain.assistant.AskScripture
import com.studynookbible.core.domain.assistant.Focus
import com.studynookbible.core.domain.verseRanges
import com.studynookbible.core.ui.MviViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Ask the Bible: the conversation lives here, so it survives rotation and trips to the reader. */
@HiltViewModel
internal class AssistantViewModel @Inject constructor(
    savedState: SavedStateHandle,
    personal: PersonalRepository,
    private val bible: BibleRepository,
    private val askScripture: AskScripture,
    private val engine: ExplanationEngine,
) : MviViewModel<AssistantState, AssistantIntent, AssistantEffect>(AssistantState()) {
    private var answering: Job? = null
    private var nextId = 0

    init {
        val requested = savedState.get<String>(AssistantDestination::edition.name)
        val bookId = savedState.get<String>(AssistantDestination::bookId.name)
        val chapter = savedState.get<Int>(AssistantDestination::chapter.name) ?: 0
        val verses = savedState.get<String>(AssistantDestination::verses.name).orEmpty().split(',').mapNotNull(String::toIntOrNull)
        viewModelScope.launch {
            val edition = Edition.of(requested ?: personal.readingPosition().first()?.translationId) ?: Edition.Tamil
            val focus = if (bookId != null && chapter > 0) Focus(edition.id, bookId, chapter, verses) else null
            val focusLabel = focus?.let { label(it) }.orEmpty()
            setState { copy(edition = edition, focus = focus, focusLabel = focusLabel, modelInstalled = engine.isModelInstalled()) }
        }
    }

    override fun onIntent(intent: AssistantIntent) {
        when (intent) {
            is AssistantIntent.Type -> setState { copy(input = intent.text) }
            AssistantIntent.Send -> ask(state.value.input)
            is AssistantIntent.Ask -> ask(intent.question)
            AssistantIntent.Stop -> {
                answering?.cancel()
                state.value.turns.lastOrNull()?.let { last -> update(last.id) { copy(status = TurnStatus.Stopped) } }
            }
            AssistantIntent.ClearFocus -> setState { copy(focus = null, focusLabel = "") }
            is AssistantIntent.OpenEvidence -> sendEffect(AssistantEffect.OpenPassage(intent.chip))
            AssistantIntent.Refresh -> setState { copy(modelInstalled = engine.isModelInstalled()) }
        }
    }

    private fun ask(text: String) {
        val question = text.trim()
        val s = state.value
        if (question.isEmpty() || s.isAnswering) return
        val id = nextId++
        setState { copy(input = "", turns = turns + Turn(id, question)) }
        answering = viewModelScope.launch {
            try {
                askScripture(question, s.edition, s.focus).collect { event ->
                    when (event) {
                        is AnswerEvent.Evidence -> update(id) {
                            val status = when {
                                event.passages.isEmpty() -> TurnStatus.NothingFound
                                !engine.isModelInstalled() -> TurnStatus.NeedsModel
                                else -> TurnStatus.Searching
                            }
                            copy(evidence = chips(event.passages), status = status)
                        }
                        is AnswerEvent.Writing -> update(id) { copy(draft = event.text, status = TurnStatus.Writing) }
                        is AnswerEvent.Complete -> update(id) { copy(answer = event.answer, status = TurnStatus.Done) }
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                update(id) { copy(status = TurnStatus.Failed) }
            }
        }
    }

    private fun update(id: Int, change: Turn.() -> Turn) = setState { copy(turns = turns.map { if (it.id == id) it.change() else it }) }

    /** Groups runs of verses into one chip each, such as "யோவான் 3:14–18". */
    private fun chips(passages: List<Passage>): List<EvidenceChip> {
        val runs = mutableListOf<MutableList<Passage>>()
        passages.forEach { p ->
            val last = runs.lastOrNull()?.last()
            if (last != null && last.book.id == p.book.id && last.chapter == p.chapter && last.verse + 1 == p.verse) runs.last() += p else runs += mutableListOf(p)
        }
        return runs.map { run ->
            val first = run.first()
            val edition = Edition.of(first.translationId)
            val book = edition?.bookName(first.book) ?: first.book.englishName
            val text = run.joinToString(" ") { if (run.size > 1) "${it.verse} ${it.text}" else it.text }
            EvidenceChip("$book ${first.chapter}:${verseRanges(run.map { it.verse })}", first.translationId, first.book.id, first.chapter, first.verse, text)
        }
    }

    private suspend fun label(focus: Focus): String {
        val edition = Edition.of(focus.edition)
        val book = bible.books(focus.edition).firstOrNull { it.id == focus.bookId }
        val name = edition?.bookName(book) ?: focus.bookId
        return if (focus.verses.isEmpty()) "$name ${focus.chapter}" else "$name ${focus.chapter}:${verseRanges(focus.verses)}"
    }

    override fun onCleared() {
        answering?.cancel()
        engine.release()
    }
}
