package com.example.habittracker.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "user_settings")
data class UserSettingsEntity(
    @PrimaryKey val id: Int = 1,
    val availablePoints: Int = 0,
    val totalPoints: Int = 0,
    val darkModeEnabled: Boolean = false
)
