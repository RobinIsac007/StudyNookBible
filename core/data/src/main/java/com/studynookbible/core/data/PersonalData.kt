package com.studynookbible.core.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.studynookbible.core.domain.AppTheme
import com.studynookbible.core.domain.PersonalRepository
import com.studynookbible.core.domain.ReadingPosition
import com.studynookbible.core.domain.ReadingPreferences
import com.studynookbible.core.domain.SavedPassage
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

internal val Context.settingsStore by preferencesDataStore(name = "reading_settings")

@Entity(tableName = "saved_passages")
data class SavedPassageEntity(@PrimaryKey val id: String, val translationId: String, val bookId: String, val chapter: Int, val verse: Int, val kind: String, val color: Int, val createdAt: Long)

@Entity(tableName = "reading_position")
data class ReadingPositionEntity(@PrimaryKey val singletonId: Int = 1, val translationId: String, val bookId: String, val chapter: Int, val verse: Int, val scrollOffset: Int)

@Dao
interface PersonalDao {
    @Query("SELECT * FROM saved_passages ORDER BY createdAt DESC") fun saved(): Flow<List<SavedPassageEntity>>
    @Query("SELECT * FROM saved_passages WHERE id=:id LIMIT 1") suspend fun find(id: String): SavedPassageEntity?
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun put(item: SavedPassageEntity)
    @Query("DELETE FROM saved_passages WHERE id=:id") suspend fun delete(id: String)
    @Query("SELECT * FROM reading_position WHERE singletonId=1") fun position(): Flow<ReadingPositionEntity?>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun position(item: ReadingPositionEntity)
    @Query("DELETE FROM reading_position WHERE singletonId=1") suspend fun clearPosition()
}

@Database(entities = [SavedPassageEntity::class, ReadingPositionEntity::class, NoteEntity::class, PlanEntity::class, PlanChapterEntity::class, HistoryEntity::class, ReminderEntity::class, ProfileEntity::class, JourneyEntity::class, ChallengeEntity::class], version = 4, exportSchema = true)
abstract class PersonalDatabase : RoomDatabase() {
    abstract fun dao(): PersonalDao
    abstract fun phaseDao(): PhaseDao
    abstract fun planDao(): PlanDao

    companion object {
        fun build(context: Context): PersonalDatabase = Room.databaseBuilder(context, PersonalDatabase::class.java, "user_data.db")
            .addMigrations(PersonalDatabaseMigration.MIGRATION_1_2, PersonalDatabaseMigration.MIGRATION_2_3, PersonalDatabaseMigration.MIGRATION_3_4)
            .build()
    }
}

object PersonalDatabaseMigration {
    val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("CREATE TABLE IF NOT EXISTS user_notes (id TEXT NOT NULL, translationId TEXT NOT NULL, bookId TEXT NOT NULL, chapter INTEGER NOT NULL, verse INTEGER NOT NULL, title TEXT NOT NULL, body TEXT NOT NULL, tags TEXT NOT NULL, updatedAt INTEGER NOT NULL, PRIMARY KEY(id))")
            db.execSQL("CREATE TABLE IF NOT EXISTS reading_plans (id TEXT NOT NULL, templateId TEXT NOT NULL, title TEXT NOT NULL, startDate TEXT NOT NULL, paused INTEGER NOT NULL, completed TEXT NOT NULL, sessions TEXT NOT NULL, PRIMARY KEY(id))")
            db.execSQL("CREATE TABLE IF NOT EXISTS reading_history (id TEXT NOT NULL, translationId TEXT NOT NULL, bookId TEXT NOT NULL, chapter INTEGER NOT NULL, verse INTEGER NOT NULL, readAt INTEGER NOT NULL, PRIMARY KEY(id))")
            db.execSQL("CREATE TABLE IF NOT EXISTS reminder_settings (id INTEGER NOT NULL, enabled INTEGER NOT NULL, hour INTEGER NOT NULL, minute INTEGER NOT NULL, daysMask INTEGER NOT NULL, snoozeMinutes INTEGER NOT NULL, PRIMARY KEY(id))")
            db.execSQL("CREATE TABLE IF NOT EXISTS user_profile (id INTEGER NOT NULL, displayName TEXT NOT NULL, avatarStyle TEXT NOT NULL, traits TEXT NOT NULL, privateGoals TEXT NOT NULL, PRIMARY KEY(id))")
            db.execSQL("CREATE TABLE IF NOT EXISTS journey_entries (id TEXT NOT NULL, templateId TEXT NOT NULL, action TEXT NOT NULL, reflection TEXT NOT NULL, createdAt INTEGER NOT NULL, followUpDays INTEGER NOT NULL, PRIMARY KEY(id))")
            db.execSQL("CREATE TABLE IF NOT EXISTS completed_challenges (id TEXT NOT NULL, completedAt INTEGER NOT NULL, PRIMARY KEY(id))")
        }
    }
    val MIGRATION_2_3 = object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE reading_plans ADD COLUMN completedChapters TEXT NOT NULL DEFAULT ''")
        }
    }

    /** Per-chapter progress moves to its own table (with dates); plans gain an edition and a pause date. */
    val MIGRATION_3_4 = object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("CREATE TABLE IF NOT EXISTS plan_chapter_progress (planId TEXT NOT NULL, ref TEXT NOT NULL, completedAt TEXT NOT NULL, PRIMARY KEY(planId, ref))")
            db.query("SELECT id, startDate, completed, sessions, completedChapters FROM reading_plans").use { c ->
                while (c.moveToNext()) {
                    legacyCompletedRefs(c.getString(3), c.getString(2), c.getString(4)).forEach { ref ->
                        db.execSQL("INSERT OR IGNORE INTO plan_chapter_progress (planId, ref, completedAt) VALUES (?, ?, ?)", arrayOf(c.getString(0), ref, c.getString(1)))
                    }
                }
            }
            db.execSQL("CREATE TABLE reading_plans_new (id TEXT NOT NULL, templateId TEXT NOT NULL, title TEXT NOT NULL, edition TEXT NOT NULL, startDate TEXT NOT NULL, pausedOn TEXT, days TEXT NOT NULL, PRIMARY KEY(id))")
            db.execSQL("INSERT INTO reading_plans_new SELECT id, templateId, title, 'engwebp', startDate, CASE WHEN paused != 0 THEN date('now', 'localtime') END, sessions FROM reading_plans")
            db.execSQL("DROP TABLE reading_plans")
            db.execSQL("ALTER TABLE reading_plans_new RENAME TO reading_plans")
        }
    }
}

@Module
@InstallIn(SingletonComponent::class)
object PersonalDataModule {
    @Provides @Singleton fun db(@ApplicationContext context: Context): PersonalDatabase = PersonalDatabase.build(context)
    @Provides fun dao(db: PersonalDatabase): PersonalDao = db.dao()
    @Provides fun phaseDao(db: PersonalDatabase): PhaseDao = db.phaseDao()
    @Provides fun planDao(db: PersonalDatabase): PlanDao = db.planDao()
}

@Singleton
class RoomPersonalRepository @Inject constructor(private val dao: PersonalDao, @ApplicationContext private val context: Context) : PersonalRepository {
    private val writes = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    override fun savedPassages(): Flow<List<SavedPassage>> = dao.saved().map { list -> list.map { SavedPassage(it.id,it.translationId,it.bookId,it.chapter,it.verse,it.kind,it.color,it.createdAt) } }
    override fun readingPosition(): Flow<ReadingPosition?> = dao.position().map { it?.let { p -> ReadingPosition(p.translationId,p.bookId,p.chapter,p.verse,p.scrollOffset) } }
    override fun toggleBookmark(translationId: String, bookId: String, chapter: Int, verse: Int) {
        val id = "$translationId:$bookId:$chapter:$verse:bookmark"
        writes.launch { if (dao.find(id) != null) dao.delete(id) else dao.put(SavedPassageEntity(id,translationId,bookId,chapter,verse,"bookmark",0xFFB58A45.toInt(),System.currentTimeMillis())) }
    }
    override fun setHighlight(translationId: String, bookId: String, chapter: Int, verse: Int, color: Int?) {
        val id = "$translationId:$bookId:$chapter:$verse:highlight"
        writes.launch { if (color == null) dao.delete(id) else dao.put(SavedPassageEntity(id,translationId,bookId,chapter,verse,"highlight",color,System.currentTimeMillis())) }
    }
    override suspend fun deleteSaved(id: String) = dao.delete(id)
    override suspend fun restoreSaved(item: SavedPassage) =
        dao.put(SavedPassageEntity(item.id, item.translationId, item.bookId, item.chapter, item.verse, item.kind, item.color, item.createdAt))
    override suspend fun saveReadingPosition(position: ReadingPosition) = dao.position(ReadingPositionEntity(1,position.translationId,position.bookId,position.chapter,position.verse,position.scrollOffset))
    override fun preferences(): Flow<ReadingPreferences> = context.settingsStore.data.map { p ->
        ReadingPreferences(
            theme = AppTheme.fromKey(p[THEME]),
            fontSize = p[FONT_SIZE] ?: 20,
            lineSpacing = p[LINE_SPACING] ?: 8,
            parallel = p[PARALLEL]?.split(',')?.filter { it.isNotBlank() }.orEmpty(),
            parallelColumns = p[PARALLEL_COLUMNS] ?: false,
        )
    }
    override suspend fun savePreferences(preferences: ReadingPreferences) {
        context.settingsStore.edit { p ->
            p[THEME] = preferences.theme.key
            p[FONT_SIZE] = preferences.fontSize
            p[LINE_SPACING] = preferences.lineSpacing
            p[PARALLEL] = preferences.parallel.joinToString(",")
            p[PARALLEL_COLUMNS] = preferences.parallelColumns
        }
    }

    override fun recentSearches(): Flow<List<String>> = context.settingsStore.data.map { p ->
        p[RECENT_SEARCHES]?.split('\n')?.filter(String::isNotBlank).orEmpty()
    }
    override suspend fun addRecentSearch(query: String) {
        val text = query.trim().takeIf(String::isNotEmpty) ?: return
        context.settingsStore.edit { p ->
            val kept = p[RECENT_SEARCHES]?.split('\n').orEmpty().filter { it.isNotBlank() && !it.equals(text, ignoreCase = true) }
            p[RECENT_SEARCHES] = (listOf(text) + kept).take(RECENT_LIMIT).joinToString("\n")
        }
    }
    override suspend fun clearRecentSearches() {
        context.settingsStore.edit { it.remove(RECENT_SEARCHES) }
    }

    override fun isOnboarded(): Flow<Boolean> =
        combine(context.settingsStore.data, dao.position()) { p, position -> p[ONBOARDED] == true || position != null }
    override suspend fun finishOnboarding() {
        context.settingsStore.edit { it[ONBOARDED] = true }
    }

    private companion object {
        const val RECENT_LIMIT = 8
        val ONBOARDED = booleanPreferencesKey("onboarded")
        val RECENT_SEARCHES = stringPreferencesKey("recent_searches")
        val THEME = stringPreferencesKey("theme")
        val FONT_SIZE = intPreferencesKey("font_size")
        val LINE_SPACING = intPreferencesKey("line_spacing")
        val PARALLEL = stringPreferencesKey("parallel_editions")
        val PARALLEL_COLUMNS = booleanPreferencesKey("parallel_columns")
    }
}
