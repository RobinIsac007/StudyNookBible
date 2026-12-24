package com.studynookbible.feature.assistant

import com.studynookbible.core.domain.Edition
import com.studynookbible.core.domain.assistant.Answer
import com.studynookbible.core.domain.assistant.Focus

internal enum class TurnStatus { Searching, Writing, Done, Stopped, NeedsModel, NothingFound, Failed }

/** A run of verses the answer rests on, with their [text]; opening it goes to [verse] in the reader. */
internal data class EvidenceChip(val label: String, val edition: String, val bookId: String, val chapter: Int, val verse: Int, val text: String = "")

internal data class Turn(
    val id: Int,
    val question: String,
    val status: TurnStatus = TurnStatus.Searching,
    val evidence: List<EvidenceChip> = emptyList(),
    /** The answer as the model writes it. */
    val draft: String = "",
    val answer: Answer? = null,
)

internal data class AssistantState(
    val edition: Edition = Edition.Tamil,
    /** Passage every question is about, from the reader; null asks about the whole Bible. */
    val focus: Focus? = null,
    val focusLabel: String = "",
    val modelInstalled: Boolean = false,
    val turns: List<Turn> = emptyList(),
    val input: String = "",
) {
    val isAnswering get() = turns.lastOrNull()?.status.let { it == TurnStatus.Searching || it == TurnStatus.Writing }
}

internal sealed interface AssistantIntent {
    data class Type(val text: String) : AssistantIntent
    data object Send : AssistantIntent
    data class Ask(val question: String) : AssistantIntent
    data object Stop : AssistantIntent
    data object ClearFocus : AssistantIntent
    data class OpenEvidence(val chip: EvidenceChip) : AssistantIntent
    /** Back from setup: the model may have been installed or removed. */
    data object Refresh : AssistantIntent
}

internal sealed interface AssistantEffect {
    data class OpenPassage(val chip: EvidenceChip) : AssistantEffect
}
