package com.example.habittracker.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 打卡日志实体，对应 `check_logs` 表。
 *
 * 每条记录表示某习惯在某一自然日完成了一次打卡。
 * 通过外键关联 [HabitEntity]；删除习惯时级联删除其全部日志。
 *
 * @property habitId 关联的习惯 ID
 * @property date 打卡日期，格式 `yyyy-MM-dd`；同一习惯同一天只允许一条记录
 * @property timestamp 打卡写入时的毫秒时间戳，用于排序或审计
 */
@Entity(
    tableName = "check_logs",
    foreignKeys = [ForeignKey(
        entity = HabitEntity::class,
        parentColumns = ["id"],
        childColumns = ["habitId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index("habitId")]
)
data class CheckLogEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val habitId: Long,
    val date: String,
    val timestamp: Long = System.currentTimeMillis()
)