package com.example.habittracker.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "habits")
data class HabitEntity(
        @PrimaryKey(autoGenerate = true) val id: Long = 0,
        val name: String,
        /** 每次打卡成功获得的积分 */
        val points: Int = 10,
        val reminderTime: String = "08:00",
        // 新增字段
        val lastCheckDate: String? = null, // 格式 YYYY-MM-DD
        val isEnabled: Boolean = true, // 打卡开关
        val selectedDays: String = "1,2,3,4,5,6,7", // 逗号分隔的数字，1=周一, 7=周日
        /** 累计打卡天数 */
        val targetDays: Int = 0
)
