package com.studynookbible.core.domain

import com.studynookbible.core.domain.reference.PassageReference
import java.time.LocalDate

/** The verse of the day: the same for everyone on a date, going round a short list of well-loved verses. */
object DailyVerse {
    private val verses = listOf(
        PassageReference("PSA", 23, 1), PassageReference("JHN", 3, 16), PassageReference("PRO", 3, 5),
        PassageReference("MAT", 5, 9), PassageReference("ROM", 8, 28), PassageReference("ISA", 40, 31),
        PassageReference("PHP", 4, 6), PassageReference("1PE", 5, 7), PassageReference("JOS", 1, 9),
        PassageReference("LAM", 3, 22), PassageReference("1CO", 13, 4), PassageReference("HEB", 11, 1),
    )

    fun on(date: LocalDate): PassageReference = verses[Math.floorMod(date.toEpochDay(), verses.size.toLong()).toInt()]
}
