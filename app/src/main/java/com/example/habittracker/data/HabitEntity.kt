package com.example.habittracker.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * 习惯实体，对应 Room 数据库 `habits` 表。
 *
 * 一条记录代表用户创建的一个可追踪习惯，包含名称、提醒时间、重复周期、
 * 积分奖励以及最近一次打卡状态等核心字段。
 *
 * @property id 主键，自增；新建时为 0，插入后由 Room 分配真实 ID
 * @property name 习惯名称，在 UI 各页面展示
 * @property points 每次打卡成功获得的积分，默认 10 分
 * @property reminderTime 每日提醒时间，格式 `HH:mm`（24 小时制）
 * @property lastCheckDate 最近一次打卡日期，格式 `yyyy-MM-dd`；null 表示今天尚未打卡
 * @property isEnabled 习惯开关；关闭后不会出现在今日任务列表，也不会触发提醒
 * @property selectedDays 每周重复日，逗号分隔；1=周一 … 7=周日，如 `"1,3,5"` 表示周一三五
 * @property targetDays 累计打卡天数（含补签），用于统计展示
 */
@Entity(tableName = "habits")
data class HabitEntity(
        @PrimaryKey(autoGenerate = true) val id: Long = 0,
        val name: String,
        val points: Int = 10,
        val reminderTime: String = "08:00",
        val lastCheckDate: String? = null,
        val isEnabled: Boolean = true,
        val selectedDays: String = "1,2,3,4,5,6,7",
        val targetDays: Int = 0
)
