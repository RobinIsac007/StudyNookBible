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
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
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

@Database(entities = [SavedPassageEntity::class, ReadingPositionEntity::class, NoteEntity::class, PlanEntity::class, HistoryEntity::class, ReminderEntity::class, ProfileEntity::class, JourneyEntity::class, ChallengeEntity::class], version = 3, exportSchema = true)
abstract class PersonalDatabase : RoomDatabase() { abstract fun dao(): PersonalDao; abstract fun phaseDao(): PhaseDao }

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
}

@Module
@InstallIn(SingletonComponent::class)
object PersonalDataModule {
    @Provides @Singleton fun db(@ApplicationContext context: Context): PersonalDatabase = Room.databaseBuilder(context, PersonalDatabase::class.java, "user_data.db").addMigrations(PersonalDatabaseMigration.MIGRATION_1_2, PersonalDatabaseMigration.MIGRATION_2_3).build()
    @Provides fun dao(db: PersonalDatabase): PersonalDao = db.dao()
    @Provides fun phaseDao(db: PersonalDatabase): PhaseDao = db.phaseDao()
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
    override suspend fun saveReadingPosition(position: ReadingPosition) = dao.position(ReadingPositionEntity(1,position.translationId,position.bookId,position.chapter,position.verse,position.scrollOffset))
    override fun preferences(): Flow<ReadingPreferences> = context.settingsStore.data.map { p ->
        ReadingPreferences(p[THEME] ?: "light", p[FONT_SIZE] ?: 20, p[LINE_SPACING] ?: 8)
    }
    override suspend fun savePreferences(preferences: ReadingPreferences) {
        context.settingsStore.edit { p -> p[THEME] = preferences.theme; p[FONT_SIZE] = preferences.fontSize; p[LINE_SPACING] = preferences.lineSpacing }
    }

    private companion object {
        val THEME = stringPreferencesKey("theme")
        val FONT_SIZE = intPreferencesKey("font_size")
        val LINE_SPACING = intPreferencesKey("line_spacing")
    }
}
