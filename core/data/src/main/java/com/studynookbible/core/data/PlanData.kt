package com.studynookbible.core.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.studynookbible.core.domain.plan.ChapterRef
import com.studynookbible.core.domain.plan.PlanRepository
import com.studynookbible.core.domain.plan.ReadingPlan
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/** [days] holds one line per day, each a `|`-separated list of `BOOK:chapter` refs. */
@Entity(tableName = "reading_plans")
data class PlanEntity(
    @PrimaryKey val id: String,
    val templateId: String,
    val title: String,
    val edition: String,
    val startDate: String,
    val pausedOn: String?,
    val days: String,
)

@Entity(tableName = "plan_chapter_progress", primaryKeys = ["planId", "ref"])
data class PlanChapterEntity(val planId: String, val ref: String, val completedAt: String)

@Dao
interface PlanDao {
    @Query("SELECT * FROM reading_plans ORDER BY startDate DESC") fun plans(): Flow<List<PlanEntity>>
    @Query("SELECT * FROM reading_plans WHERE id = :id") fun plan(id: String): Flow<PlanEntity?>
    @Query("SELECT * FROM plan_chapter_progress") fun progress(): Flow<List<PlanChapterEntity>>
    @Query("SELECT * FROM plan_chapter_progress WHERE planId = :planId") fun progress(planId: String): Flow<List<PlanChapterEntity>>
    @Query("SELECT * FROM reading_plans") suspend fun allPlans(): List<PlanEntity>
    @Query("SELECT * FROM plan_chapter_progress") suspend fun allProgress(): List<PlanChapterEntity>
    @Upsert suspend fun put(plan: PlanEntity)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun put(progress: PlanChapterEntity)
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun putIfAbsent(progress: List<PlanChapterEntity>)
    @Query("DELETE FROM plan_chapter_progress WHERE planId = :planId AND ref = :ref") suspend fun removeProgress(planId: String, ref: String)
    @Query("DELETE FROM plan_chapter_progress WHERE planId = :planId") suspend fun clearProgress(planId: String)
    @Query("DELETE FROM reading_plans WHERE id = :planId") suspend fun deletePlan(planId: String)
    @Query("DELETE FROM plan_chapter_progress") suspend fun clearAllProgress()
    @Query("DELETE FROM reading_plans") suspend fun clearAllPlans()
    @Upsert suspend fun putPlans(plans: List<PlanEntity>)
    @Upsert suspend fun putProgress(progress: List<PlanChapterEntity>)

    @Transaction suspend fun delete(planId: String) { clearProgress(planId); deletePlan(planId) }

    @Transaction suspend fun restore(plans: List<PlanEntity>, progress: List<PlanChapterEntity>, replace: Boolean) {
        if (replace) { clearAllProgress(); clearAllPlans() }
        putPlans(plans); putProgress(progress)
    }
}

@Singleton
class RoomPlanRepository @Inject constructor(private val dao: PlanDao) : PlanRepository {
    override fun plans(): Flow<List<ReadingPlan>> = combine(dao.plans(), dao.progress()) { plans, progress ->
        val byPlan = progress.groupBy(PlanChapterEntity::planId)
        plans.map { it.model(byPlan[it.id].orEmpty()) }
    }

    override fun plan(id: String): Flow<ReadingPlan?> =
        combine(dao.plan(id), dao.progress(id)) { plan, progress -> plan?.model(progress) }

    override suspend fun save(plan: ReadingPlan) = dao.put(plan.entity())

    override suspend fun setChapterRead(planId: String, ref: ChapterRef, readOn: LocalDate?) {
        if (readOn == null) dao.removeProgress(planId, ref.key)
        else dao.put(PlanChapterEntity(planId, ref.key, readOn.toString()))
    }

    override suspend fun markReadInAllPlans(ref: ChapterRef, readOn: LocalDate) {
        val rows = dao.allPlans().filter { ref in parseDays(it.days).flatten() }
            .map { PlanChapterEntity(it.id, ref.key, readOn.toString()) }
        if (rows.isNotEmpty()) dao.putIfAbsent(rows)
    }

    override suspend fun clearProgress(planId: String) = dao.clearProgress(planId)
    override suspend fun delete(planId: String) = dao.delete(planId)
}

internal fun parseDays(days: String): List<List<ChapterRef>> =
    days.split('\n').filter(String::isNotBlank).map { line -> line.split('|').mapNotNull(ChapterRef::parse) }

internal fun formatDays(days: List<List<ChapterRef>>): String =
    days.joinToString("\n") { day -> day.joinToString("|") { it.key } }

/** Chapters a version-3 plan row counts as read: ticked chapters plus every chapter of a completed day. */
internal fun legacyCompletedRefs(sessions: String, completedDays: String, completedChapters: String): Set<String> {
    val days = sessions.split('\n').filter(String::isNotBlank)
    val fromDays = completedDays.split(',').mapNotNull(String::toIntOrNull)
        .flatMap { days.getOrNull(it)?.split('|').orEmpty() }
    return (fromDays + completedChapters.split('|')).filter(String::isNotBlank).toSet()
}

private fun PlanEntity.model(progress: List<PlanChapterEntity>) = ReadingPlan(
    id = id,
    templateId = templateId,
    title = title,
    edition = edition,
    startDate = LocalDate.parse(startDate),
    days = parseDays(days),
    completed = progress.mapNotNull { row -> ChapterRef.parse(row.ref)?.let { it to LocalDate.parse(row.completedAt) } }.toMap(),
    pausedOn = pausedOn?.let(LocalDate::parse),
)

private fun ReadingPlan.entity() =
    PlanEntity(id, templateId, title, edition, startDate.toString(), pausedOn?.toString(), formatDays(days))
