package com.example.habittracker.util

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import com.example.habittracker.data.HabitEntity
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object HabitExportUtil {
    @RequiresApi(Build.VERSION_CODES.Q)
    fun exportHabits(
        context: Context,
        habits: List<HabitEntity>
    ): Result<String> {
        return runCatching {
            val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
            val fileName = "habits_$timestamp"
            val uri = createDownloadsUri(context, fileName)
            context.contentResolver.openOutputStream(uri).use { stream ->
                requireNotNull(stream) { "无法创建导出文件" }
                writeExcelCompatibleHtml(stream, habits)
            }
            "已导出 Excel 表格到下载目录：$fileName"
        }
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun createDownloadsUri(context: Context, fileName: String): Uri {
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, fileName)
            put(MediaStore.Downloads.MIME_TYPE, "application/vnd.ms-excel")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            }
        }
        return requireNotNull(
            context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
        ) { "无法访问下载目录" }
    }

    private fun writeExcelCompatibleHtml(stream: OutputStream, habits: List<HabitEntity>) {
        val builder = StringBuilder()
        builder.append("<html><head><meta charset=\"UTF-8\"></head><body>")
        builder.append("<table border=\"1\" cellspacing=\"0\" cellpadding=\"6\">")
        builder.append("<tr style=\"background-color:#D1C4E9;font-weight:bold;\">")
        builder.append("<th>习惯名称</th><th>打卡周期</th><th>打卡时间</th>")
        builder.append("</tr>")
        habits.forEach { habit ->
            builder.append("<tr>")
            builder.append("<td>${escapeHtml(habit.name)}</td>")
            builder.append("<td>${escapeHtml(HabitWeekFormatter.format(habit.selectedDays))}</td>")
            builder.append("<td>${escapeHtml(habit.reminderTime)}</td>")
            builder.append("</tr>")
        }
        builder.append("</table></body></html>")
        stream.write(builder.toString().toByteArray(Charsets.UTF_8))
    }

    private fun escapeHtml(value: String): String {
        return value
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
    }

}
