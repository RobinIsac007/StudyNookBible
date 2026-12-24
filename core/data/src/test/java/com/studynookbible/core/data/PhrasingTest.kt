package com.studynookbible.core.data

import org.junit.Assert.assertEquals
import org.junit.Test

class PhrasingTest {
    @Test fun `a verse is read in phrases with longer pauses after sentences and at its end`() {
        val phrases = Phrasing.phrases("For God so loved the world, that he gave his only born Son. Whoever believes in him should not perish, but have eternal life.")
        assertEquals(
            listOf(
                "For God so loved the world," to Phrasing.CLAUSE_PAUSE,
                "that he gave his only born Son." to Phrasing.SENTENCE_PAUSE,
                "Whoever believes in him should not perish," to Phrasing.CLAUSE_PAUSE,
                "but have eternal life." to Phrasing.VERSE_PAUSE,
            ),
            phrases,
        )
    }

    @Test fun `short pieces stay with their neighbours and Tamil is phrased too`() {
        assertEquals(listOf("Jesus wept." to Phrasing.VERSE_PAUSE), Phrasing.phrases("Jesus wept."))
        assertEquals(
            listOf("ஆமென், கர்த்தாவே," to Phrasing.CLAUSE_PAUSE, "உம்முடைய சித்தம்," to Phrasing.CLAUSE_PAUSE, "பூமியிலே செய்யப்படுவதாக." to Phrasing.VERSE_PAUSE),
            Phrasing.phrases("ஆமென், கர்த்தாவே, உம்முடைய சித்தம், பூமியிலே செய்யப்படுவதாக."),
        )
    }
}
