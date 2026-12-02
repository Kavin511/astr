package com.astroveda.app.data.planner

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Update
import com.astroveda.core.GoalKind
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

/** A Life Planner goal. [kind] is a [GoalKind] name; [title] is set only for CUSTOM goals. */
@Entity(tableName = "life_goal")
data class GoalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val kind: String,
    val title: String? = null,
    val done: Boolean = false,
    @ColumnInfo(name = "chosen_date") val chosenDate: String? = null,
    @ColumnInfo(name = "created_at") val createdAt: Long,
)

@Entity(
    tableName = "goal_step",
    foreignKeys = [ForeignKey(entity = GoalEntity::class, parentColumns = ["id"], childColumns = ["goal_id"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("goal_id")],
)
data class StepEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "goal_id") val goalId: Long,
    val text: String,
    val done: Boolean = false,
    val position: Int,
)

enum class CriterionSection { MUST, PREFER, TEST }

/** One line of the partner checklist. [section] is a [CriterionSection] name. */
@Entity(tableName = "partner_criterion")
data class CriterionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val section: String,
    val text: String,
    val met: Boolean = false,
    val position: Int,
    @ColumnInfo(name = "created_at") val createdAt: Long,
)

@Dao
interface PlannerDao {
    @Query("SELECT * FROM life_goal ORDER BY done, created_at")
    fun goals(): Flow<List<GoalEntity>>

    @Query("SELECT * FROM goal_step ORDER BY goal_id, position")
    fun steps(): Flow<List<StepEntity>>

    @Insert
    suspend fun insert(goal: GoalEntity): Long

    @Insert
    suspend fun insertSteps(steps: List<StepEntity>)

    @Update
    suspend fun update(goal: GoalEntity)

    @Update
    suspend fun update(step: StepEntity)

    @Delete
    suspend fun delete(goal: GoalEntity)

    @Delete
    suspend fun delete(step: StepEntity)

    @Query("SELECT COALESCE(MAX(position), -1) + 1 FROM goal_step WHERE goal_id = :goalId")
    suspend fun nextPosition(goalId: Long): Int

    @Transaction
    suspend fun insertWithSteps(goal: GoalEntity, steps: List<String>): Long {
        val id = insert(goal)
        insertSteps(steps.mapIndexed { i, s -> StepEntity(goalId = id, text = s, position = i) })
        return id
    }

    @Query("SELECT * FROM partner_criterion ORDER BY position")
    fun criteria(): Flow<List<CriterionEntity>>

    @Insert
    suspend fun insertCriteria(items: List<CriterionEntity>)

    @Update
    suspend fun update(item: CriterionEntity)

    @Delete
    suspend fun delete(item: CriterionEntity)

    @Query("SELECT COALESCE(MAX(position), -1) + 1 FROM partner_criterion")
    suspend fun nextCriterionPosition(): Int

    @Transaction
    suspend fun appendCriteria(items: List<Pair<CriterionSection, String>>, now: Long) {
        val start = nextCriterionPosition()
        insertCriteria(items.mapIndexed { i, (section, text) ->
            CriterionEntity(section = section.name, text = text, position = start + i, createdAt = now)
        })
    }

    @Query("DELETE FROM life_goal")
    suspend fun clearGoals()

    @Query("DELETE FROM partner_criterion")
    suspend fun clearCriteria()

    @Transaction
    suspend fun clear() {
        clearGoals()
        clearCriteria()
    }
}

@Database(
    entities = [GoalEntity::class, StepEntity::class, CriterionEntity::class],
    version = 2,
    exportSchema = true,
    autoMigrations = [AutoMigration(from = 1, to = 2)],
)
abstract class PlannerDatabase : RoomDatabase() {
    abstract fun dao(): PlannerDao
}

/** The on-device goal store; wiped with the account. */
object PlannerStore {
    private lateinit var db: PlannerDatabase
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val dao: PlannerDao get() = db.dao()

    fun init(context: Context) {
        db = Room.databaseBuilder(context.applicationContext, PlannerDatabase::class.java, "planner.db").build()
    }

    fun add(kind: GoalKind, title: String?, steps: List<String>) {
        scope.launch { dao.insertWithSteps(GoalEntity(kind = kind.name, title = title, createdAt = System.currentTimeMillis()), steps) }
    }

    fun update(goal: GoalEntity) { scope.launch { dao.update(goal) } }

    fun update(step: StepEntity) { scope.launch { dao.update(step) } }

    fun remove(goal: GoalEntity) { scope.launch { dao.delete(goal) } }

    fun remove(step: StepEntity) { scope.launch { dao.delete(step) } }

    fun addStep(goalId: Long, text: String) {
        scope.launch { dao.insertSteps(listOf(StepEntity(goalId = goalId, text = text, position = dao.nextPosition(goalId)))) }
    }

    fun addCriteria(items: List<Pair<CriterionSection, String>>) {
        scope.launch { dao.appendCriteria(items, System.currentTimeMillis()) }
    }

    fun update(item: CriterionEntity) { scope.launch { dao.update(item) } }

    fun remove(item: CriterionEntity) { scope.launch { dao.delete(item) } }

    suspend fun clear() = dao.clear()
}
