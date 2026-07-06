package com.example.habittracker.worker

//noinspection SuspiciousImport
import android.R
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.habittracker.MainActivity

/**
 * 习惯提醒 Worker：到达设定时间后发送系统通知。
 *
 * 通知包含两个交互入口：
 * - 点击通知体 → 打开 [MainActivity]
 * - 「立即打卡」按钮 → 触发 [HabitActionReceiver] 直接完成打卡
 *
 * 注意：当前实现为一次性任务；如需每日重复，Worker 完成后需重新 schedule。
 */
class HabitReminderWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val habitId = inputData.getLong("habitId", -1L)
        val habitName = inputData.getString("habitName") ?: "习惯打卡"

        if (habitId == -1L) {
            return Result.failure()
        }

        sendNotification(habitId, habitName)
        return Result.success()
    }

    /** 构建并展示高优先级通知，同时注册通知渠道（Android 8+） */
    private fun sendNotification(habitId: Long, habitName: String) {
        val context = applicationContext
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channelId = "habit_reminders"

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(channelId, "习惯提醒", NotificationManager.IMPORTANCE_HIGH)
            nm.createNotificationChannel(channel)
        }

        // 点击通知进入主界面
        val intent = Intent(context, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            context, habitId.toInt(), intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        // 「立即打卡」广播动作
        val actionIntent = Intent(context, HabitActionReceiver::class.java).apply {
            putExtra("habitId", habitId)
        }
        val actionPendingIntent = PendingIntent.getBroadcast(
            context, habitId.toInt() + 1000, actionIntent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_lock_idle_alarm)
            .setContentTitle("提醒")
            .setContentText("到了完成 [${habitName}] 的时间啦！")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .addAction(R.drawable.ic_menu_edit, "立即打卡", actionPendingIntent)
            .build()

        // 使用 habitId 作为 notificationId，同一习惯的新通知会覆盖旧通知
        nm.notify(habitId.toInt(), notification)
    }
}
