package com.studynookbible.feature.reader

import com.studynookbible.core.domain.Canon
import com.studynookbible.core.domain.Edition
import com.studynookbible.core.domain.BibleRepository
import com.studynookbible.core.domain.Book
import com.studynookbible.core.domain.PersonalRepository
import com.studynookbible.core.domain.PhaseRepository
import com.studynookbible.core.domain.ReadingHistoryEntry
import com.studynookbible.core.domain.ReadingPosition
import com.studynookbible.core.domain.ReadingPreferences
import com.studynookbible.core.domain.SavedPassage
import com.studynookbible.core.domain.Verse
import com.studynookbible.core.domain.plan.ChapterRef
import com.studynookbible.core.domain.plan.ChapterSize
import com.studynookbible.core.domain.plan.PlanRepository
import com.studynookbible.core.domain.plan.ReadingPlan
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/** John 1–3 and Romans 1, three verses each, in the three Protestant editions; no Catholic text. */
internal class FakeBible : BibleRepository {
    private val books = listOf(Book("JHN", 43, "யோவான்", "John", "NT", "യോഹന്നാൻ"), Book("ROM", 45, "ரோமர்", "Romans", "NT", "റോമർ"))
    private val refs = (1..3).map { ChapterRef("JHN", it) } + ChapterRef("ROM", 1)
    override suspend fun books(translationId: String?) = if (Edition.of(translationId)?.canon == Canon.Catholic) emptyList() else books
    override suspend fun chapterSizes(translationId: String) = refs.map { ChapterSize(it, 3) }
    override suspend fun chapter(translationId: String, bookId: String, chapter: Int) =
        (1..3).map { v ->
            val notes = if (v == 2) listOf(com.studynookbible.core.domain.Footnote(4, "or, a note")) else emptyList()
            Verse(translationId, bookId, chapter, v, "$translationId $bookId $chapter:$v", notes)
        }
    override suspend fun verse(translationId: String, bookId: String, chapter: Int, verse: Int) =
        Verse(translationId, bookId, chapter, verse, "$translationId $bookId $chapter:$verse")
    override suspend fun searchText(query: String, translationId: String, testament: String?, limit: Int) = TODO()
    override suspend fun relevantPassages(query: String, translationId: String, limit: Int) = TODO()
    override suspend fun reference(query: String) = TODO()
    override suspend fun compareVerse(reference: String) = TODO()
}

internal class FakePersonal(position: ReadingPosition? = null) : PersonalRepository {
    val position = MutableStateFlow(position)
    val prefs = MutableStateFlow(ReadingPreferences())
    val saved = MutableStateFlow<List<SavedPassage>>(emptyList())
    override fun savedPassages(): Flow<List<SavedPassage>> = saved
    override fun readingPosition(): Flow<ReadingPosition?> = position
    override fun toggleBookmark(translationId: String, bookId: String, chapter: Int, verse: Int) {
        val id = "$translationId:$bookId:$chapter:$verse:bookmark"
        saved.value = if (saved.value.any { it.id == id }) saved.value.filterNot { it.id == id }
        else saved.value + SavedPassage(id, translationId, bookId, chapter, verse, "bookmark", 0, 0)
    }
    override fun setHighlight(translationId: String, bookId: String, chapter: Int, verse: Int, color: Int?) {
        val id = "$translationId:$bookId:$chapter:$verse:highlight"
        saved.value = saved.value.filterNot { it.id == id } +
            listOfNotNull(color?.let { SavedPassage(id, translationId, bookId, chapter, verse, "highlight", it, 0) })
    }
    override suspend fun saveReadingPosition(position: ReadingPosition) { this.position.value = position }
    override fun preferences(): Flow<ReadingPreferences> = prefs
    override suspend fun savePreferences(preferences: ReadingPreferences) { prefs.value = preferences }
    override fun recentSearches(): Flow<List<String>> = TODO()
    override suspend fun deleteSaved(id: String) = TODO()
    override suspend fun restoreSaved(item: SavedPassage) = TODO()
    override suspend fun addRecentSearch(query: String) = TODO()
    override suspend fun clearRecentSearches() = TODO()
    override fun isOnboarded() = TODO()
    override suspend fun finishOnboarding() = TODO()
}

/** Speaks instantly: every verse starts, then it finishes, unless [voiceMissing]. Remembers what it was asked. */
internal class FakeReadAloud : com.studynookbible.core.domain.ReadAloud {
    var voiceMissing = false
    val asked = mutableListOf<Pair<List<Int>, Float>>()
    override fun speak(language: com.studynookbible.core.domain.Language, verses: List<Pair<Int, String>>, rate: Float) = kotlinx.coroutines.flow.flow {
        asked += verses.map { it.first } to rate
        if (voiceMissing) return@flow emit(com.studynookbible.core.domain.ReadAloudEvent.VoiceMissing)
        verses.forEach { emit(com.studynookbible.core.domain.ReadAloudEvent.Speaking(it.first)) }
        if (asked.size < 2) emit(com.studynookbible.core.domain.ReadAloudEvent.Finished)
    }
}

internal class FakePlans(initial: List<ReadingPlan> = emptyList()) : PlanRepository {
    val plans = MutableStateFlow(initial)
    override fun plans(): Flow<List<ReadingPlan>> = plans
    override suspend fun markReadInAllPlans(ref: ChapterRef, readOn: LocalDate) {
        plans.value = plans.value.map { if (ref in it.chapters) it.copy(completed = it.completed + (ref to readOn)) else it }
    }
    override fun plan(id: String): Flow<ReadingPlan?> = TODO()
    override suspend fun save(plan: ReadingPlan) = TODO()
    override suspend fun setChapterRead(planId: String, ref: ChapterRef, readOn: LocalDate?) = TODO()
    override suspend fun clearProgress(planId: String) = TODO()
    override suspend fun delete(planId: String) = TODO()
}

internal class FakeHistory : PhaseRepository {
    val history = mutableListOf<ReadingHistoryEntry>()
    override suspend fun recordHistory(entry: ReadingHistoryEntry) { history += entry }
    val notes = MutableStateFlow<List<com.studynookbible.core.domain.UserNote>>(emptyList())
    override fun notes(): Flow<List<com.studynookbible.core.domain.UserNote>> = notes
    override suspend fun saveNote(note: com.studynookbible.core.domain.UserNote) = TODO()
    override suspend fun deleteNote(id: String) = TODO()
    override fun history() = TODO()
    override suspend fun setReminder(settings: com.studynookbible.core.domain.ReminderSettings) = TODO()
    override fun reminder() = TODO()
    override suspend fun profile() = TODO()
    override suspend fun saveProfile(profile: com.studynookbible.core.domain.ProfileData) = TODO()
    override fun journeys() = TODO()
    override suspend fun saveJourney(entry: com.studynookbible.core.domain.JourneyEntry) = TODO()
    override suspend fun deleteJourney(id: String) = TODO()
    override suspend fun completedChallenges() = TODO()
    override suspend fun completeChallenge(id: String) = TODO()
    override suspend fun exportUserData() = TODO()
    override suspend fun validateAndRestore(json: String, replace: Boolean) = TODO()
}
