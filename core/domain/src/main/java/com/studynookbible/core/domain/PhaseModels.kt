package com.studynookbible.core.domain

import kotlinx.coroutines.flow.Flow

data class PlanTemplate(val id: String, val title: String, val description: String, val durationDays: Int, val coverage: String, val sessions: List<String>)
data class PlanProgress(val id: String, val templateId: String, val title: String, val startDate: String, val paused: Boolean, val completed: Set<Int>, val sessions: List<String>, val completedChapters: Set<String> = emptySet()) {
    fun allPassageRefs(): Set<String> = sessions.flatMap { it.split('|').filter(String::isNotBlank) }.toSet()
    fun completedPassageRefs(): Set<String> = completedChapters + completed.flatMap { sessions.getOrNull(it)?.split('|')?.filter(String::isNotBlank).orEmpty() }
}
data class UserNote(val id: String, val translationId: String, val bookId: String, val chapter: Int, val verse: Int, val title: String, val body: String, val tags: String, val updatedAt: Long)
data class DailyPassage(val dayKey: String, val translationId: String, val bookId: String, val chapter: Int, val verse: Int, val theme: String)
data class ReadingHistoryEntry(val id: String, val translationId: String, val bookId: String, val chapter: Int, val verse: Int, val readAt: Long)
data class ReminderSettings(val enabled: Boolean = false, val hour: Int = 8, val minute: Int = 0, val daysMask: Int = 127, val snoozeMinutes: Int = 10)
data class ProfileData(val displayName: String = "", val avatarStyle: String = "traveler", val traits: Set<String> = emptySet(), val privateGoals: String = "")
data class JourneyTemplate(val id: String, val title: String, val theme: String, val translationId: String, val bookId: String, val chapter: Int, val verse: Int, val context: String, val suggestedAction: String, val reflectionPrompt: String)
data class JourneyEntry(val id: String, val templateId: String, val action: String, val reflection: String, val createdAt: Long, val followUpDays: Int)
data class StoryChallenge(val id: String, val title: String, val reference: String, val prompt: String, val options: List<String>, val correctIndex: Int, val feedback: String, val reward: String)
data class ModelPackageInfo(val installed: Boolean, val name: String = "", val version: String = "", val sizeBytes: Long = 0, val sha256: String = "", val status: String = "Unavailable")
data class Explanation(val passageText: String, val reviewedContext: String, val aiText: String?, val references: List<String> = emptyList())

interface PhaseRepository {
    fun notes(): Flow<List<UserNote>>
    suspend fun saveNote(note: UserNote)
    suspend fun deleteNote(id: String)
    suspend fun savePlan(plan: PlanProgress)
    fun plans(): Flow<List<PlanProgress>>
    suspend fun updatePlan(plan: PlanProgress)
    suspend fun recordHistory(entry: ReadingHistoryEntry)
    fun history(): Flow<List<ReadingHistoryEntry>>
    suspend fun setReminder(settings: ReminderSettings)
    fun reminder(): Flow<ReminderSettings>
    suspend fun profile(): ProfileData
    suspend fun saveProfile(profile: ProfileData)
    fun journeys(): Flow<List<JourneyEntry>>
    suspend fun saveJourney(entry: JourneyEntry)
    suspend fun deleteJourney(id: String)
    suspend fun completedChallenges(): Set<String>
    suspend fun completeChallenge(id: String)
    suspend fun exportUserData(): String
    suspend fun validateAndRestore(json: String, replace: Boolean): RestoreSummary
}
data class RestoreSummary(val notes: Int, val plans: Int, val bookmarks: Int, val journeys: Int, val challenges: Int)

interface ReminderController { fun schedule(settings: ReminderSettings) }
