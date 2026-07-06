package com.example.habittracker.worker

import android.content.Context
import androidx.work.*
import com.example.habittracker.data.HabitEntity
import java.util.*
import java.util.concurrent.TimeUnit

/**
 * WorkManager 任务调度器，负责为每个习惯注册定时提醒。
 *
 * 设计说明：
 * - 使用 [OneTimeWorkRequest] 而非 PeriodicWorkRequest，以便精确到分钟
 * - 每个习惯对应唯一任务名 `habit_unique_work_{id}`，更新时 REPLACE 旧任务
 * - 习惯禁用时调用 [cancelWork] 取消提醒
 */
object HabitWorkScheduler {

    /**
     * 为指定习惯调度下一次提醒。
     * 若习惯已禁用，则取消现有任务并直接返回。
     */
    fun schedule(context: Context, habit: HabitEntity) {
        if (!habit.isEnabled) {
            cancelWork(context, habit.id)
            return
        }

        val delay = calculateNextDelay(habit.reminderTime)

        val data = workDataOf(
            "habitId" to habit.id,
            "habitName" to habit.name
        )

        val workRequest = OneTimeWorkRequestBuilder<HabitReminderWorker>()
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .setInputData(data)
            .addTag("habit_tag_${habit.id}")
            .build()

        // REPLACE 策略：同一习惯重复 schedule 时覆盖旧任务（如修改提醒时间）
        WorkManager.getInstance(context).enqueueUniqueWork(
            "habit_unique_work_${habit.id}",
            ExistingWorkPolicy.REPLACE,
            workRequest
        )
    }

    /** 取消某习惯的全部 WorkManager 任务 */
    fun cancelWork(context: Context, habitId: Long) {
        WorkManager.getInstance(context).cancelUniqueWork("habit_unique_work_${habitId}")
    }

    /**
     * 计算从当前时刻到下一次 [reminderTime] 的毫秒延迟。
     *
     * 若今天的提醒时间已过，则目标设为明天同一时刻。
     *
     * @param reminderTime 格式 `HH:mm`
     */
    private fun calculateNextDelay(reminderTime: String): Long {
        val parts = reminderTime.split(":")
        val hour = parts.getOrNull(0)?.toIntOrNull() ?: 8
        val minute = parts.getOrNull(1)?.toIntOrNull() ?: 0

        val now = Calendar.getInstance()
        val target = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        if (target.before(now)) {
            target.add(Calendar.DAY_OF_YEAR, 1)
        }

        return target.timeInMillis - now.timeInMillis
    }
}
