package com.example.habittracker.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

/**
 * 数据访问对象（DAO），封装所有 Room 数据库读写操作。
 *
 * 查询方法分为两类：
 * - 返回 [Flow] 的：适合 UI 层 collect，数据库变化时自动推送新值
 * - suspend 同步方法：适合 Worker / BroadcastReceiver 等一次性读取场景
 */
@Dao
interface HabitDao {

    // ── 习惯 CRUD ──────────────────────────────────────────────

    /** 插入或替换习惯，返回新行的 rowId */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHabit(habit: HabitEntity): Long

    @Update suspend fun updateHabit(habit: HabitEntity)

    @Delete suspend fun deleteHabit(habit: HabitEntity)

    /** 按 ID 降序返回全部习惯，新建的习惯排在最前 */
    @Query("SELECT * FROM habits ORDER BY id DESC")
    fun getAllHabits(): Flow<List<HabitEntity>>

    @Query("SELECT * FROM habits WHERE id = :id")
    suspend fun getHabitByIdSync(id: Long): HabitEntity?

    // ── 打卡日志 ──────────────────────────────────────────────

    /** 响应式订阅某习惯的全部打卡记录，按日期降序 */
    @Query("SELECT * FROM check_logs WHERE habitId = :habitId ORDER BY date DESC")
    fun getLogsByHabit(habitId: Long): Flow<List<CheckLogEntity>>

    /** 一次性读取某习惯的全部打卡记录（如计算连胜） */
    @Query("SELECT * FROM check_logs WHERE habitId = :habitId ORDER BY date DESC")
    suspend fun getLogsByHabitSync(habitId: Long): List<CheckLogEntity>

    /** 查询指定日期是否已有打卡记录，用于防重复打卡 */
    @Query("SELECT * FROM check_logs WHERE habitId = :habitId AND date = :date")
    suspend fun getLogByDate(habitId: Long, date: String): CheckLogEntity?

    /** IGNORE 策略：同一天重复插入会被静默忽略 */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCheckLog(log: CheckLogEntity): Long

    @Query("DELETE FROM check_logs WHERE habitId = :habitId AND date = :date")
    suspend fun deleteCheckLog(habitId: Long, date: String)

    // ── 用户设置（单例行 id=1）──────────────────────────────────

    @Query("SELECT * FROM user_settings WHERE id = 1")
    fun getUserSettingsFlow(): Flow<UserSettingsEntity?>

    @Query("SELECT * FROM user_settings WHERE id = 1")
    suspend fun getUserSettingsSync(): UserSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUserSettings(settings: UserSettingsEntity)

    @Update suspend fun updateUserSettings(settings: UserSettingsEntity)

    // ── 奖励计划 ──────────────────────────────────────────────

    @Query("SELECT * FROM reward_plans ORDER BY id DESC")
    fun getAllRewardPlans(): Flow<List<RewardPlanEntity>>

    @Insert suspend fun insertRewardPlan(plan: RewardPlanEntity): Long

    @Update suspend fun updateRewardPlan(plan: RewardPlanEntity)

    @Delete suspend fun deleteRewardPlan(plan: RewardPlanEntity)
}
