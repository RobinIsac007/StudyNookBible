package com.studynookbible.feature

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.studynookbible.core.domain.*
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.delay

data class PhaseState(
    val plans: List<PlanProgress> = emptyList(), val notes: List<UserNote> = emptyList(),
    val history: List<ReadingHistoryEntry> = emptyList(), val journeys: List<JourneyEntry> = emptyList(),
    val reminder: ReminderSettings = ReminderSettings(), val profile: ProfileData = ProfileData(),
    val challengesDone: Set<String> = emptySet(), val templates: List<PlanTemplate> = emptyList(),
    val daily: DailyPassage? = null, val dailyTextTamil: String = "", val dailyTextEnglish: String = "", val dailyTextMalayalam: String = "",
    val message: String? = null, val isBusy: Boolean = false
)

@HiltViewModel
class PhaseViewModel @Inject constructor(private val data: PhaseRepository, private val bible: BibleRepository, private val personal: PersonalRepository, private val reminders: ReminderController) : ViewModel() {
    private val _state = MutableStateFlow(PhaseState())
    val state: StateFlow<PhaseState> = _state.asStateFlow()

    init {
        viewModelScope.launch { data.plans().collect { v -> _state.update { it.copy(plans=v) } } }
        viewModelScope.launch { data.notes().collect { v -> _state.update { it.copy(notes=v) } } }
        viewModelScope.launch { data.history().collect { v -> _state.update { it.copy(history=v) } } }
        viewModelScope.launch { data.journeys().collect { v -> _state.update { it.copy(journeys=v) } } }
        viewModelScope.launch { data.reminder().collect { v -> _state.update { it.copy(reminder=v) } } }
        viewModelScope.launch { _state.update { it.copy(profile=data.profile(), challengesDone=data.completedChallenges(), templates=makeTemplates()) }; loadDaily(); while(true){ delay(15*60*1000L); if(_state.value.daily?.dayKey!=LocalDate.now().toString()) loadDaily() } }
    }

    private suspend fun makeTemplates(): List<PlanTemplate> {
        val books = bible.books()
        val chapters = books.flatMap { b -> (1..bible.chapterCount(b.id)).map { "${b.id}:$it" to b.englishName } }
        val nt = books.filter { it.testament == "NT" }.flatMap { b -> (1..bible.chapterCount(b.id)).map { "${b.id}:$it" to b.englishName } }
        val gospels = books.filter { it.id in setOf("MAT","MRK","LUK","JHN") }.flatMap { b -> (1..bible.chapterCount(b.id)).map { "${b.id}:$it" to b.englishName } }
        fun spread(all: List<Pair<String,String>>, days: Int): List<String> = (0 until days).map { day ->
            val from = day * all.size / days; val to = ((day + 1) * all.size / days).coerceAtLeast(from + 1)
            all.subList(from.coerceAtMost(all.size), to.coerceAtMost(all.size)).joinToString("|") { it.first }
        }
        val intro = if (gospels.size >= 30) List(30) { i -> gospels[(i * gospels.size / 30)].first } else spread(gospels, 30).map { it.substringBefore('|') }
        return listOf(
            PlanTemplate("gospel30","30 Days in the Gospels","A guided selection of Gospel chapters; daily sessions are listed before you start.",30,"Selected Gospel chapters",intro),
            PlanTemplate("nt60","60 Days through the New Testament","Read every New Testament chapter in 60 daily sessions.",60,"All New Testament chapters",spread(nt,60)),
            PlanTemplate("nt90","90 Days through the New Testament","Read every New Testament chapter in 90 daily sessions.",90,"All New Testament chapters",spread(nt,90)),
            PlanTemplate("bible180","180 Days through the Bible","Read every available chapter in the bundled canon over 180 days.",180,"All bundled Bible chapters",spread(chapters,180)),
            PlanTemplate("bible365","365 Days through the Bible","Read every available chapter in the bundled canon over one year.",365,"All bundled Bible chapters",spread(chapters,365))
        )
    }

    private suspend fun loadDaily() {
        val refs = listOf(Triple("PSA",23,1),Triple("JHN",3,16),Triple("PRO",3,5),Triple("MAT",5,9),Triple("ROM",8,28),Triple("ISA",40,31),Triple("PHP",4,6),Triple("1PE",5,7),Triple("JOS",1,9),Triple("LAM",3,22),Triple("1CO",13,4),Triple("HEB",11,1))
        val day = LocalDate.now().toEpochDay(); val pick = refs[Math.floorMod(day, refs.size.toLong()).toInt()]
        val d = DailyPassage(LocalDate.now().toString(),"tamtcv",pick.first,pick.second,pick.third,"Daily reading")
        val tamil = bible.verse("tamtcv",pick.first,pick.second,pick.third)?.text.orEmpty()
        val english = bible.verse("engwebp",pick.first,pick.second,pick.third)?.text.orEmpty()
        val malayalam = bible.verse("mal1910",pick.first,pick.second,pick.third)?.text.orEmpty()
        _state.update { it.copy(daily=d,dailyTextTamil=tamil,dailyTextEnglish=english,dailyTextMalayalam=malayalam) }
    }

    fun startPlan(template: PlanTemplate,onStarted:(String)->Unit = {}) { viewModelScope.launch {
        val plan = PlanProgress(UUID.randomUUID().toString(),template.id,template.title,LocalDate.now().toString(),false,emptySet(),template.sessions)
        data.savePlan(plan); message("Plan started"); onStarted(plan.id)
    } }
    fun bookmarkDaily(daily: DailyPassage) { personal.toggleBookmark(daily.translationId,daily.bookId,daily.chapter,daily.verse) }
    fun updatePlan(plan: PlanProgress) { viewModelScope.launch { data.updatePlan(plan) } }
    fun completeSession(plan: PlanProgress, index: Int) {
        if (index !in plan.sessions.indices) return
        val doneRefs = plan.completedPassageRefs() + plan.sessions[index].split('|').filter(String::isNotBlank)
        val doneSessions = plan.sessions.indices.filter { sessionIndex ->
            plan.sessions[sessionIndex].split('|').filter(String::isNotBlank).all { it in doneRefs }
        }.toSet()
        viewModelScope.launch { data.updatePlan(plan.copy(completed=doneSessions, completedChapters=doneRefs)); message("Session completed") }
    }
    fun setChapterCompletion(planId: String, reference: String, isComplete: Boolean) {
        val plan = _state.value.plans.firstOrNull { it.id == planId } ?: return
        if (reference !in plan.allPassageRefs()) return
        val doneRefs = plan.completedPassageRefs().toMutableSet()
        if (isComplete) doneRefs.add(reference) else doneRefs.remove(reference)
        val doneSessions = plan.sessions.indices.filter { sessionIndex ->
            plan.sessions[sessionIndex].split('|').filter(String::isNotBlank).all { it in doneRefs }
        }.toSet()
        viewModelScope.launch { data.updatePlan(plan.copy(completed=doneSessions, completedChapters=doneRefs)) }
    }
    fun pausePlan(plan: PlanProgress) = updatePlan(plan.copy(paused=!plan.paused))
    fun catchUp(plan: PlanProgress) { runCatching { LocalDate.parse(plan.startDate).plusDays(1).toString() }.getOrNull()?.let { updatePlan(plan.copy(startDate=it)) } }
    fun resetPlan(plan: PlanProgress) { updatePlan(plan.copy(startDate=LocalDate.now().toString(),paused=false,completed=emptySet(),completedChapters=emptySet())) }
    fun saveNote(note: UserNote) { viewModelScope.launch { data.saveNote(note); message("Note saved") } }
    fun deleteNote(id: String) { viewModelScope.launch { data.deleteNote(id) } }
    fun setReminder(value: ReminderSettings) { viewModelScope.launch { data.setReminder(value); reminders.schedule(value); message(if (value.enabled) "Reminder preference saved" else "Reminder turned off") } }
    fun saveProfile(value: ProfileData) { viewModelScope.launch { data.saveProfile(value); _state.update { it.copy(profile=value) }; message("Profile saved") } }
    fun saveJourney(template: JourneyTemplate, action: String, reflection: String, days: Int) { viewModelScope.launch { data.saveJourney(JourneyEntry(UUID.randomUUID().toString(),template.id,action,reflection,System.currentTimeMillis(),days)); message("Journey saved privately on this device") } }
    fun deleteJourney(id: String) { viewModelScope.launch { data.deleteJourney(id) } }
    fun completeChallenge(id: String) { viewModelScope.launch { data.completeChallenge(id); _state.update { it.copy(challengesDone=it.challengesDone+id) }; message("Cosmetic reward unlocked") } }
    fun openReference(book: String, chapter: Int, verse: Int) = ReadingPosition("tamtcv",book,chapter,verse,0)
    suspend fun exportData() = data.exportUserData()
    suspend fun restoreData(json: String, replace: Boolean): RestoreSummary { val result=data.validateAndRestore(json,replace); reminders.schedule(data.reminder().first()); return result }
    fun acknowledgeMessage() { _state.update { it.copy(message=null) } }
    private fun message(v: String) { _state.update { it.copy(message=v) } }
}
