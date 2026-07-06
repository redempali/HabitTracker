package com.example.habittracker.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface HabitDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHabit(habit: HabitEntity): Long

    @Update suspend fun updateHabit(habit: HabitEntity)

    @Delete suspend fun deleteHabit(habit: HabitEntity)

    @Query("SELECT * FROM habits ORDER BY id DESC") fun getAllHabits(): Flow<List<HabitEntity>>

    @Query("SELECT * FROM check_logs WHERE habitId = :habitId ORDER BY date DESC")
    fun getLogsByHabit(habitId: Long): Flow<List<CheckLogEntity>>

    @Query("SELECT * FROM check_logs WHERE habitId = :habitId AND date = :date")
    suspend fun getLogByDate(habitId: Long, date: String): CheckLogEntity?

    // --- 新增：专门处理日志的插入和删除 ---
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCheckLog(log: CheckLogEntity): Long

    @Query("DELETE FROM check_logs WHERE habitId = :habitId AND date = :date")
    suspend fun deleteCheckLog(habitId: Long, date: String)

    @Query("SELECT * FROM habits WHERE id = :id")
    suspend fun getHabitByIdSync(id: Long): HabitEntity?

    // 新增：挂起函数，用于在协程中同步获取某个习惯的所有打卡记录
    @Query("SELECT * FROM check_logs WHERE habitId = :habitId ORDER BY date DESC")
    suspend fun getLogsByHabitSync(habitId: Long): List<CheckLogEntity>

    // --- 用户与奖励 ---
    @Query("SELECT * FROM user_settings WHERE id = 1")
    fun getUserSettingsFlow(): Flow<UserSettingsEntity?>

    @Query("SELECT * FROM user_settings WHERE id = 1")
    suspend fun getUserSettingsSync(): UserSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUserSettings(settings: UserSettingsEntity)

    @Update suspend fun updateUserSettings(settings: UserSettingsEntity)

    @Query("SELECT * FROM reward_plans ORDER BY id DESC")
    fun getAllRewardPlans(): Flow<List<RewardPlanEntity>>

    @Insert suspend fun insertRewardPlan(plan: RewardPlanEntity): Long

    @Update suspend fun updateRewardPlan(plan: RewardPlanEntity)

    @Delete suspend fun deleteRewardPlan(plan: RewardPlanEntity)
}
