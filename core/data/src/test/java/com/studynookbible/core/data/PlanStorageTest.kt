package com.studynookbible.core.data

import com.studynookbible.core.domain.plan.ChapterRef
import org.junit.Assert.assertEquals
import org.junit.Test

class PlanStorageTest {
    @Test fun `version 3 progress keeps completed days and ticked chapters`() {
        val sessions = "MAT:1|MAT:2\nMAT:3|MAT:4\nMAT:5"
        assertEquals(setOf("MAT:1", "MAT:2", "MAT:5"), legacyCompletedRefs(sessions, completedDays = "0", completedChapters = "MAT:5"))
        assertEquals(emptySet<String>(), legacyCompletedRefs(sessions, completedDays = "", completedChapters = ""))
        assertEquals(setOf("MAT:3", "MAT:4"), legacyCompletedRefs(sessions, completedDays = "1,9", completedChapters = ""))
    }

    @Test fun `days survive a storage round trip`() {
        val days = listOf(listOf(ChapterRef("GEN", 1), ChapterRef("GEN", 2)), listOf(ChapterRef("1CO", 13)))
        assertEquals(days, parseDays(formatDays(days)))
    }
}
