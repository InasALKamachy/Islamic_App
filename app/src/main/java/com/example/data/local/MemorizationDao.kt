package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface MemorizationDao {

    @Query("SELECT * FROM memorization_plans WHERE isActive = 1 ORDER BY createdAt DESC LIMIT 1")
    fun observeActivePlan(): Flow<MemorizationPlanEntity?>

    @Query("SELECT * FROM memorization_tasks WHERE planId = :planId ORDER BY dayNumber ASC")
    fun observeTasksForPlan(planId: Long): Flow<List<MemorizationTaskEntity>>

    @Query("SELECT completedAt FROM memorization_tasks WHERE isCompleted = 1 AND completedAt IS NOT NULL")
    fun observeAllCompletedTimestamps(): Flow<List<Long>>

    @Query("SELECT * FROM recitation_results WHERE planId = :planId ORDER BY recordedAt DESC LIMIT 30")
    fun observeResultsForPlan(planId: Long): Flow<List<RecitationResultEntity>>

    @Query("SELECT * FROM recitation_results ORDER BY recordedAt DESC LIMIT 30")
    fun observeRecentResults(): Flow<List<RecitationResultEntity>>

    @Query("UPDATE memorization_plans SET isActive = 0")
    suspend fun deactivateAllPlans()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlan(plan: MemorizationPlanEntity): Long

    @Update
    suspend fun updatePlan(plan: MemorizationPlanEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTasks(tasks: List<MemorizationTaskEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecitationResult(result: RecitationResultEntity): Long

    @Query("SELECT * FROM memorization_tasks WHERE planId = :planId ORDER BY dayNumber ASC")
    suspend fun getTasksForPlanOnce(planId: Long): List<MemorizationTaskEntity>

    @Transaction
    suspend fun replaceActivePlan(
        plan: MemorizationPlanEntity,
        buildTasks: (Long) -> List<MemorizationTaskEntity>
    ): Long {
        deactivateAllPlans()
        val planId = insertPlan(plan)
        insertTasks(buildTasks(planId))
        return planId
    }

    @Transaction
    suspend fun updatePlanPreservingCompleted(
        updatedPlan: MemorizationPlanEntity,
        buildTasks: (Long, List<MemorizationTaskEntity>) -> List<MemorizationTaskEntity>
    ) {
        val previousTasks = getTasksForPlanOnce(updatedPlan.id)
        updatePlan(updatedPlan)
        deleteTasksForPlan(updatedPlan.id)
        insertTasks(buildTasks(updatedPlan.id, previousTasks))
    }

    @Query("UPDATE memorization_tasks SET isCompleted = :completed, completedAt = :completedAt WHERE id = :taskId")
    suspend fun setTaskCompleted(taskId: Long, completed: Boolean, completedAt: Long?)

    @Query("DELETE FROM memorization_tasks WHERE planId = :planId")
    suspend fun deleteTasksForPlan(planId: Long)

    @Query("DELETE FROM recitation_results WHERE planId = :planId")
    suspend fun deleteResultsForPlan(planId: Long)

    @Query("DELETE FROM memorization_plans WHERE id = :planId")
    suspend fun deletePlanById(planId: Long)

    @Transaction
    suspend fun deletePlanWithTasks(planId: Long) {
        deleteResultsForPlan(planId)
        deleteTasksForPlan(planId)
        deletePlanById(planId)
    }
}
