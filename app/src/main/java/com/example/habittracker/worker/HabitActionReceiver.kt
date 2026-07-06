package com.example.habittracker.worker

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.habittracker.data.AppDatabase
import com.example.habittracker.data.CheckLogEntity
import com.example.habittracker.data.UserSettingsEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class HabitActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val habitId = intent.getLongExtra("habitId", -1L)
        if (habitId == -1L) return

        val database = AppDatabase.Companion.getDatabase(context)
        val dao = database.habitDao()
        val todayStr = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())

        CoroutineScope(Dispatchers.IO).launch {
            val habit = dao.getHabitByIdSync(habitId)
            if (habit != null && habit.lastCheckDate != todayStr) {
                // 1. 更新习惯状态
                dao.updateHabit(habit.copy(lastCheckDate = todayStr, targetDays = habit.targetDays + 1))
                // 2. 插入打卡日志
                dao.insertCheckLog(CheckLogEntity(habitId = habitId, date = todayStr))

                // --- 核心修复：增加积分逻辑 ---
                val settings = dao.getUserSettingsSync() ?: UserSettingsEntity()
                val pointsToAdd = habit.points.coerceAtLeast(0)

                dao.insertUserSettings(
                    settings.copy(
                        availablePoints = settings.availablePoints + pointsToAdd,
                        totalPoints = settings.totalPoints + pointsToAdd
                    )
                )
                // 打卡成功后关闭通知
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                nm.cancel(habitId.toInt())
            }
        }
    }
}