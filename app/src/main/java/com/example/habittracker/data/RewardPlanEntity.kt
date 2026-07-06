package com.example.habittracker.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * 奖励计划实体，对应 `reward_plans` 表。
 *
 * 用户可自定义积分兑换目标（如「看一场电影」），在「更多」页管理并兑换。
 *
 * @property title 奖励名称
 * @property pointsRequired 兑换所需积分
 * @property description 可选说明文字
 */
@Entity(tableName = "reward_plans")
data class RewardPlanEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val pointsRequired: Int,
    val description: String = ""
)
