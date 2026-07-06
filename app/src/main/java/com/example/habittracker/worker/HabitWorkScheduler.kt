package com.example.habittracker.worker

import android.content.Context
import androidx.work.*
import com.example.habittracker.data.HabitEntity
import java.util.*
import java.util.concurrent.TimeUnit

object HabitWorkScheduler {

    fun schedule(context: Context, habit: HabitEntity) {
        if (!habit.isEnabled) {
            cancelWork(context, habit.id)
            return
        }

        // 计算从现在开始到提醒时间的延迟（毫秒）
        val delay = calculateNextDelay(habit.reminderTime)

        // 构建任务数据
        val data = workDataOf(
            "habitId" to habit.id,
            "habitName" to habit.name
        )

        // 使用 OneTimeWorkRequest 模拟每天循环（比直接用 Periodic 更灵活，可以精确到分钟）
        val workRequest = OneTimeWorkRequestBuilder<HabitReminderWorker>()
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .setInputData(data)
            .addTag("habit_tag_${habit.id}")
            .build()

        // 提交唯一任务：如果已存在则替换（更新时间）
        WorkManager.getInstance(context).enqueueUniqueWork(
            "habit_unique_work_${habit.id}",
            ExistingWorkPolicy.REPLACE,
            workRequest
        )
    }

    fun cancelWork(context: Context, habitId: Long) {
        WorkManager.getInstance(context).cancelUniqueWork("habit_unique_work_${habitId}")
    }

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