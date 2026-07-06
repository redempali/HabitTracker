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
import com.example.habittracker.worker.HabitActionReceiver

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

        // 任务完成后，如果需要每天重复，我们在外部调度时使用 PeriodicWork
        // 或者在这里手动开启下一天的任务（此处建议在调度器里统一处理）
        return Result.success()
    }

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

        // “立即打卡”按钮动作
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

        nm.notify(habitId.toInt(), notification)
    }
}