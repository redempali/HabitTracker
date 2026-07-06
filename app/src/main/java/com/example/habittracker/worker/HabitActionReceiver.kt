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

/**
 * 通知「立即打卡」按钮的广播接收器。
 *
 * 在后台直接写入打卡日志并更新习惯状态与积分，
 * 逻辑与 [com.example.habittracker.viewmodel.MainViewModel.checkIn] 保持一致。
 *
 * 使用 [CoroutineScope] 在 IO 线程执行数据库操作（BroadcastReceiver 生命周期较短）。
 */
class HabitActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val habitId = intent.getLongExtra("habitId", -1L)
        if (habitId == -1L) return

        val database = AppDatabase.getDatabase(context)
        val dao = database.habitDao()
        val todayStr = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())

        CoroutineScope(Dispatchers.IO).launch {
            val habit = dao.getHabitByIdSync(habitId)
            // 防止重复打卡：今天已有记录则跳过
            if (habit != null && habit.lastCheckDate != todayStr) {
                dao.updateHabit(habit.copy(lastCheckDate = todayStr, targetDays = habit.targetDays + 1))
                dao.insertCheckLog(CheckLogEntity(habitId = habitId, date = todayStr))

                // 同步累加可用积分与累计积分
                val settings = dao.getUserSettingsSync() ?: UserSettingsEntity()
                val pointsToAdd = habit.points.coerceAtLeast(0)

                dao.insertUserSettings(
                    settings.copy(
                        availablePoints = settings.availablePoints + pointsToAdd,
                        totalPoints = settings.totalPoints + pointsToAdd
                    )
                )

                // 打卡成功后关闭对应通知
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                nm.cancel(habitId.toInt())
            }
        }
    }
}
