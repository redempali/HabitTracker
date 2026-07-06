package com.example.habittracker.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * 用户全局设置，对应 `user_settings` 表。
 *
 * 采用单例行设计（id 固定为 1），存储积分与主题偏好等应用级配置。
 *
 * @property availablePoints 当前可用积分，兑换奖励时从此字段扣减
 * @property totalPoints 历史累计获得积分，只增不减（撤销打卡时会同步扣减）
 * @property darkModeEnabled 是否启用应用内夜间模式
 */
@Entity(tableName = "user_settings")
data class UserSettingsEntity(
    @PrimaryKey val id: Int = 1,
    val availablePoints: Int = 0,
    val totalPoints: Int = 0,
    val darkModeEnabled: Boolean = false
)
