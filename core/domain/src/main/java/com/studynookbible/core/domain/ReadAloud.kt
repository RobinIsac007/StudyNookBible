package com.studynookbible.core.domain

import kotlinx.coroutines.flow.Flow

/** What reading aloud reports while it speaks. */
sealed interface ReadAloudEvent {
    /** Verse [number] has started. */
    data class Speaking(val number: Int) : ReadAloudEvent
    /** Every verse was read. */
    data object Finished : ReadAloudEvent
    /** The phone has no voice for this language; the user can install one. */
    data object VoiceMissing : ReadAloudEvent
}

/** Reads verses aloud with the phone's offline voices. */
interface ReadAloud {
    /**
     * Speaks [verses] (number to text) in [language] at [rate] (1 is normal) and reports progress.
     * Stopping collection stops the voice.
     */
    fun speak(language: Language, verses: List<Pair<Int, String>>, rate: Float = 1f): Flow<ReadAloudEvent>
}
