package com.studynookbible.core.data

import android.content.Context
import androidx.room.*
import androidx.datastore.preferences.core.edit
import com.studynookbible.core.domain.*
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import androidx.room.withTransaction
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

@Entity(tableName = "user_notes")
data class NoteEntity(@PrimaryKey val id: String, val translationId: String, val bookId: String, val chapter: Int, val verse: Int, val title: String, val body: String, val tags: String, val updatedAt: Long)
@Entity(tableName = "reading_history")
data class HistoryEntity(@PrimaryKey val id: String, val translationId: String, val bookId: String, val chapter: Int, val verse: Int, val readAt: Long)
@Entity(tableName = "reminder_settings")
data class ReminderEntity(@PrimaryKey val id: Int = 1, val enabled: Boolean, val hour: Int, val minute: Int, val daysMask: Int, val snoozeMinutes: Int)
@Entity(tableName = "user_profile")
data class ProfileEntity(@PrimaryKey val id: Int = 1, val displayName: String, val avatarStyle: String, val traits: String, val privateGoals: String)
@Entity(tableName = "journey_entries")
data class JourneyEntity(@PrimaryKey val id: String, val templateId: String, val action: String, val reflection: String, val createdAt: Long, val followUpDays: Int)
@Entity(tableName = "completed_challenges")
data class ChallengeEntity(@PrimaryKey val id: String, val completedAt: Long)

@Dao
interface PhaseDao {
    @Query("SELECT * FROM user_notes ORDER BY updatedAt DESC") fun notes(): Flow<List<NoteEntity>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putNote(e: NoteEntity)
    @Query("DELETE FROM user_notes WHERE id=:id") suspend fun deleteNote(id: String)
    @Query("SELECT * FROM reading_history ORDER BY readAt DESC LIMIT 500") fun history(): Flow<List<HistoryEntity>>
    @Query("SELECT * FROM reading_history") suspend fun allHistory(): List<HistoryEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putHistory(e: HistoryEntity)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putHistory(items: List<HistoryEntity>)
    @Query("SELECT * FROM reminder_settings WHERE id=1") fun reminder(): Flow<ReminderEntity?>
    @Query("SELECT * FROM reminder_settings WHERE id=1") suspend fun reminderOnce(): ReminderEntity?
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putReminder(e: ReminderEntity)
    @Query("SELECT * FROM user_profile WHERE id=1") suspend fun profile(): ProfileEntity?
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putProfile(e: ProfileEntity)
    @Query("SELECT * FROM journey_entries ORDER BY createdAt DESC") fun journeys(): Flow<List<JourneyEntity>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putJourney(e: JourneyEntity)
    @Query("DELETE FROM journey_entries WHERE id=:id") suspend fun deleteJourney(id: String)
    @Query("SELECT id FROM completed_challenges") suspend fun completedChallenges(): List<String>
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun completeChallenge(e: ChallengeEntity)
    @Query("SELECT * FROM user_notes") suspend fun allNotes(): List<NoteEntity>
    @Query("SELECT * FROM journey_entries") suspend fun allJourneys(): List<JourneyEntity>
    @Query("SELECT * FROM saved_passages") suspend fun allSaved(): List<SavedPassageEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putSaved(items: List<SavedPassageEntity>)
    @Query("DELETE FROM saved_passages") suspend fun clearSaved()
    @Query("SELECT * FROM completed_challenges") suspend fun allChallenges(): List<ChallengeEntity>
    @Query("DELETE FROM user_notes") suspend fun clearNotes()
    @Query("DELETE FROM reading_history") suspend fun clearHistory()
    @Query("DELETE FROM journey_entries") suspend fun clearJourneys()
    @Query("DELETE FROM completed_challenges") suspend fun clearChallenges()
    @Query("DELETE FROM user_profile") suspend fun clearProfile()
    @Query("DELETE FROM reminder_settings") suspend fun clearReminder()
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putNotes(items: List<NoteEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putJourneys(items: List<JourneyEntity>)
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun putChallenges(items: List<ChallengeEntity>)
    @Transaction
    suspend fun restoreRecords(notes: List<NoteEntity>, history: List<HistoryEntity>, journeys: List<JourneyEntity>, challenges: List<ChallengeEntity>, saved: List<SavedPassageEntity>, profile: ProfileEntity?, reminder: ReminderEntity?, replace: Boolean) {
        if (replace) { clearNotes(); clearHistory(); clearJourneys(); clearChallenges(); clearSaved(); clearProfile(); clearReminder() }
        putNotes(notes); putHistory(history); putJourneys(journeys); putChallenges(challenges); putSaved(saved)
        profile?.let { putProfile(it) }; reminder?.let { putReminder(it) }
    }
}

@Singleton
class RoomPhaseRepository @Inject constructor(
    private val db: PersonalDatabase,
    private val dao: PhaseDao,
    private val planDao: PlanDao,
    private val personalDao: PersonalDao,
    private val bible: BibleRepository,
    @ApplicationContext private val context: Context
) : PhaseRepository {
    override fun notes(): Flow<List<UserNote>> = dao.notes().map { rows -> rows.map { it.model() } }
    override suspend fun saveNote(note: UserNote) = dao.putNote(note.entity())
    override suspend fun deleteNote(id: String) = dao.deleteNote(id)
    override suspend fun recordHistory(entry: ReadingHistoryEntry) = dao.putHistory(HistoryEntity(entry.id,entry.translationId,entry.bookId,entry.chapter,entry.verse,entry.readAt))
    override fun history(): Flow<List<ReadingHistoryEntry>> = dao.history().map { rows -> rows.map { ReadingHistoryEntry(it.id,it.translationId,it.bookId,it.chapter,it.verse,it.readAt) } }
    override suspend fun setReminder(settings: ReminderSettings) = dao.putReminder(settings.entity())
    override fun reminder(): Flow<ReminderSettings> = dao.reminder().map { it?.model() ?: ReminderSettings() }
    override suspend fun profile(): ProfileData = dao.profile()?.model() ?: ProfileData()
    override suspend fun saveProfile(profile: ProfileData) = dao.putProfile(profile.entity())
    override fun journeys(): Flow<List<JourneyEntry>> = dao.journeys().map { rows -> rows.map { it.model() } }
    override suspend fun saveJourney(entry: JourneyEntry) = dao.putJourney(entry.entity())
    override suspend fun deleteJourney(id: String) = dao.deleteJourney(id)
    override suspend fun completedChallenges(): Set<String> = dao.completedChallenges().toSet()
    override suspend fun completeChallenge(id: String) = dao.completeChallenge(ChallengeEntity(id,System.currentTimeMillis()))

    override suspend fun exportUserData(): String {
        val root = JSONObject().put("format","bibleapp-user-data").put("version",2).put("exportedAt",System.currentTimeMillis())
        root.put("notes",JSONArray().also { a -> dao.allNotes().forEach { e -> a.put(JSONObject().put("id",e.id).put("translation",e.translationId).put("book",e.bookId).put("chapter",e.chapter).put("verse",e.verse).put("title",e.title).put("body",e.body).put("tags",e.tags).put("updatedAt",e.updatedAt)) } })
        val progress = planDao.allProgress().groupBy(PlanChapterEntity::planId)
        root.put("plans",JSONArray().also { a -> planDao.allPlans().forEach { e -> a.put(JSONObject().put("id",e.id).put("template",e.templateId).put("title",e.title).put("edition",e.edition).put("startDate",e.startDate).put("pausedOn",e.pausedOn).put("days",e.days)
            .put("progress",JSONArray().also { pa -> progress[e.id].orEmpty().forEach { pa.put(JSONObject().put("ref",it.ref).put("completedAt",it.completedAt)) } })) } })
        root.put("history",JSONArray().also { a -> dao.allHistory().forEach { e -> a.put(JSONObject().put("id",e.id).put("translation",e.translationId).put("book",e.bookId).put("chapter",e.chapter).put("verse",e.verse).put("readAt",e.readAt)) } })
        root.put("saved",JSONArray().also { a -> dao.allSaved().forEach { e -> a.put(JSONObject().put("id",e.id).put("translation",e.translationId).put("book",e.bookId).put("chapter",e.chapter).put("verse",e.verse).put("kind",e.kind).put("color",e.color).put("createdAt",e.createdAt)) } })
        root.put("journeys",JSONArray().also { a -> dao.allJourneys().forEach { e -> a.put(JSONObject().put("id",e.id).put("template",e.templateId).put("action",e.action).put("reflection",e.reflection).put("createdAt",e.createdAt).put("followUpDays",e.followUpDays)) } })
        root.put("challenges",JSONArray().also { a -> dao.allChallenges().forEach { a.put(it.id) } })
        dao.profile()?.let { e -> root.put("profile",JSONObject().put("displayName",e.displayName).put("avatarStyle",e.avatarStyle).put("traits",e.traits).put("privateGoals",e.privateGoals)) }
        dao.reminderOnce()?.let { e -> root.put("reminder",JSONObject().put("enabled",e.enabled).put("hour",e.hour).put("minute",e.minute).put("daysMask",e.daysMask).put("snoozeMinutes",e.snoozeMinutes)) }
        personalDao.position().first()?.let { e -> root.put("position",JSONObject().put("translation",e.translationId).put("book",e.bookId).put("chapter",e.chapter).put("verse",e.verse).put("scrollOffset",e.scrollOffset)) }
        val prefs = context.settingsStore.data.first()
        root.put("preferences",JSONObject().put("theme",prefs[READING_THEME]?:AppTheme.System.key).put("fontSize",prefs[READING_FONT]?:20).put("lineSpacing",prefs[READING_SPACING]?:8))
        return root.toString(2)
    }

    override suspend fun validateAndRestore(json: String, replace: Boolean): RestoreSummary {
        require(json.length <= 10_000_000) { "Backup is larger than 10 MB" }
        val root=JSONObject(json)
        require(root.optString("format")=="bibleapp-user-data" && root.optInt("version") in 1..2) { "Unsupported backup format" }
        val notes=root.optJSONArray("notes")?:JSONArray(); val plans=root.optJSONArray("plans")?:JSONArray(); val history=root.optJSONArray("history")?:JSONArray(); val saved=root.optJSONArray("saved")?:JSONArray(); val journeys=root.optJSONArray("journeys")?:JSONArray(); val challenges=root.optJSONArray("challenges")?:JSONArray()
        require(notes.length()+plans.length()+history.length()+saved.length()+journeys.length()+challenges.length()<=100_000) { "Backup contains too many records" }
        val ns=(0 until notes.length()).map { i -> notes.getJSONObject(i).let { NoteEntity(it.getString("id"),it.getString("translation"),it.getString("book"),it.getInt("chapter"),it.getInt("verse"),it.optString("title"),it.getString("body"),it.optString("tags"),it.optLong("updatedAt")) } }
        val restoredPlans=(0 until plans.length()).map { i -> restoredPlan(plans.getJSONObject(i), root.getInt("version")) }
        val ps=restoredPlans.map { it.first }
        val planProgress=restoredPlans.flatMap { it.second }
        val hs=(0 until history.length()).map { i -> history.getJSONObject(i).let { HistoryEntity(it.getString("id"),it.getString("translation"),it.getString("book"),it.getInt("chapter"),it.getInt("verse"),it.getLong("readAt")) } }
        val ss=(0 until saved.length()).map { i -> saved.getJSONObject(i).let { SavedPassageEntity(it.getString("id"),it.getString("translation"),it.getString("book"),it.getInt("chapter"),it.getInt("verse"),it.getString("kind"),it.optInt("color"),it.optLong("createdAt")) } }
        val js=(0 until journeys.length()).map { i -> journeys.getJSONObject(i).let { JourneyEntity(it.getString("id"),it.getString("template"),it.optString("action"),it.optString("reflection"),it.optLong("createdAt"),it.optInt("followUpDays",7)) } }
        val cs=(0 until challenges.length()).map { i -> ChallengeEntity(challenges.getString(i),System.currentTimeMillis()) }
        val profile=root.optJSONObject("profile")?.let { ProfileEntity(displayName=it.optString("displayName"),avatarStyle=it.optString("avatarStyle","traveler"),traits=it.optString("traits"),privateGoals=it.optString("privateGoals")) }
        val reminder=root.optJSONObject("reminder")?.let { ReminderEntity(enabled=it.optBoolean("enabled"),hour=it.optInt("hour",8).coerceIn(0,23),minute=it.optInt("minute").coerceIn(0,59),daysMask=it.optInt("daysMask",127).coerceIn(0,127),snoozeMinutes=it.optInt("snoozeMinutes",10).coerceIn(1,60)) }
        val position=root.optJSONObject("position")?.let { ReadingPosition(it.getString("translation"),it.getString("book"),it.getInt("chapter"),it.getInt("verse"),it.optInt("scrollOffset")) }
        val preferences=root.optJSONObject("preferences")?.let { ReadingPreferences(AppTheme.fromKey(it.optString("theme")),it.optInt("fontSize",20).coerceIn(ReadingPreferences.FontSizeRange),it.optInt("lineSpacing",8).coerceIn(ReadingPreferences.LineSpacingRange)) }
        require(ns.all { it.id.isNotBlank() && it.translationId in editions && it.chapter>0 && it.verse>0 && it.body.length<=100_000 && it.title.length<=500 && it.tags.length<=2_000 }) { "Backup contains invalid note data" }
        require(ss.all { it.id.isNotBlank() && it.translationId in editions && it.kind in setOf("bookmark","highlight") && it.chapter>0 && it.verse>0 }) { "Backup contains invalid saved passage data" }
        require(hs.all { it.id.isNotBlank() && it.translationId in editions && it.chapter>0 && it.verse>0 }) { "Backup contains invalid reading history" }
        require(ps.all { it.id.isNotBlank() && it.edition in editions && it.days.length<=500_000 && it.days.split('\n').size<=400 }) { "Backup contains invalid plan data" }
        require(js.all { it.id.isNotBlank() && it.templateId.isNotBlank() && it.action.length<=20_000 && it.reflection.length<=100_000 && it.followUpDays in 1..365 }) { "Backup contains invalid journey data" }
        require(cs.all { it.id.isNotBlank() })
        val allPassages=ns.map { Triple(it.translationId,it.bookId,it.chapter to it.verse) } + ss.map { Triple(it.translationId,it.bookId,it.chapter to it.verse) } + hs.map { Triple(it.translationId,it.bookId,it.chapter to it.verse) } + listOfNotNull(position?.let { Triple(it.translationId,it.bookId,it.chapter to it.verse) })
        for ((edition,book,cv) in allPassages) require(bible.verse(edition,book,cv.first,cv.second)!=null) { "Backup passage $book ${cv.first}:${cv.second} is not available in $edition" }
        ps.forEach { plan ->
            val available=bible.chapterSizes(plan.edition).map { it.ref.key }.toSet()
            val scheduled=plan.days.split('\n').flatMap { it.split('|') }.filter(String::isNotBlank).toSet()
            require(scheduled.isNotEmpty() && scheduled.all { it in available }) { "Plan ${plan.title} has passages that are not available" }
            require(planProgress.filter { it.planId==plan.id }.all { it.ref in scheduled }) { "Plan progress points outside its schedule" }
            LocalDate.parse(plan.startDate); plan.pausedOn?.let(LocalDate::parse)
        }
        planProgress.forEach { LocalDate.parse(it.completedAt) }
        val profileEntity=profile ?: if(replace) ProfileEntity(displayName="",avatarStyle="traveler",traits="",privateGoals="") else null
        val reminderEntity=reminder ?: if(replace) ReminderEntity(enabled=false,hour=8,minute=0,daysMask=127,snoozeMinutes=10) else null
        db.withTransaction {
            dao.restoreRecords(ns,hs,js,cs,ss,profileEntity,reminderEntity,replace)
            planDao.restore(ps,planProgress,replace)
        }
        if (position != null) personalDao.position(ReadingPositionEntity(1,position.translationId,position.bookId,position.chapter,position.verse,position.scrollOffset.coerceAtLeast(0))) else if (replace) personalDao.clearPosition()
        val restoredPreferences=preferences ?: if(replace) ReadingPreferences() else null
        restoredPreferences?.let { prefs -> context.settingsStore.edit { p -> p[READING_THEME]=prefs.theme.key; p[READING_FONT]=prefs.fontSize; p[READING_SPACING]=prefs.lineSpacing } }
        return RestoreSummary(ns.size,ps.size,ss.size,js.size,cs.size)
    }
}

private val editions=setOf("tamtcv",WORLD_ENGLISH_ID,"mal1910",THIRUVIVILIAM_ID,DOUAY_RHEIMS_ID)
private val READING_THEME=androidx.datastore.preferences.core.stringPreferencesKey("theme")
private val READING_FONT=androidx.datastore.preferences.core.intPreferencesKey("font_size")
private val READING_SPACING=androidx.datastore.preferences.core.intPreferencesKey("line_spacing")
private fun NoteEntity.model()=UserNote(id,translationId,bookId,chapter,verse,title,body,tags,updatedAt)
private fun UserNote.entity()=NoteEntity(id,translationId,bookId,chapter,verse,title,body,tags,updatedAt)

/** Reads one plan from a backup. Version 1 stored progress inside the plan; it is converted to dated rows. */
private fun restoredPlan(json: JSONObject, version: Int): Pair<PlanEntity, List<PlanChapterEntity>> {
    val id = json.getString("id")
    val startDate = json.getString("startDate")
    if (version == 1) {
        val sessions = json.getString("sessions")
        val pausedOn = if (json.optBoolean("paused")) LocalDate.now().toString() else null
        val progress = legacyCompletedRefs(sessions, json.optString("completed"), json.optString("completedChapters")).map { PlanChapterEntity(id, it, startDate) }
        return PlanEntity(id, json.getString("template"), json.getString("title"), WORLD_ENGLISH_ID, startDate, pausedOn, sessions) to progress
    }
    val progress = json.optJSONArray("progress") ?: JSONArray()
    val rows = (0 until progress.length()).map { i -> progress.getJSONObject(i).let { PlanChapterEntity(id, it.getString("ref"), it.getString("completedAt")) } }
    val pausedOn = json.optString("pausedOn").takeIf { it.isNotBlank() && it != "null" }
    return PlanEntity(id, json.getString("template"), json.getString("title"), json.getString("edition"), startDate, pausedOn, json.getString("days")) to rows
}
private fun ReminderSettings.entity()=ReminderEntity(enabled=enabled,hour=hour,minute=minute,daysMask=daysMask,snoozeMinutes=snoozeMinutes)
private fun ReminderEntity.model()=ReminderSettings(enabled,hour,minute,daysMask,snoozeMinutes)
private fun ProfileEntity.model()=ProfileData(displayName,avatarStyle,traits.split('|').filter(String::isNotBlank).toSet(),privateGoals)
private fun ProfileData.entity()=ProfileEntity(displayName=displayName,avatarStyle=avatarStyle,traits=traits.joinToString("|"),privateGoals=privateGoals)
private fun JourneyEntity.model()=JourneyEntry(id,templateId,action,reflection,createdAt,followUpDays)
private fun JourneyEntry.entity()=JourneyEntity(id,templateId,action,reflection,createdAt,followUpDays)
