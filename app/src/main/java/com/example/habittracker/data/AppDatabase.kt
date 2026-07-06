package com.example.habittracker.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/**
 * Room 数据库入口，管理习惯、打卡日志、用户设置与奖励计划四张表。
 *
 * 使用双重检查锁单例，确保进程内只存在一个数据库实例。
 * 当前版本为 6；schema 变更时采用破坏性迁移（会清空旧数据）。
 */
@Database(
    entities = [HabitEntity::class, CheckLogEntity::class, UserSettingsEntity::class, RewardPlanEntity::class],
    version = 6
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun habitDao(): HabitDao

    companion object {
        /** 进程内唯一数据库实例，@Volatile 保证多线程可见性 */
        @Volatile
        private var INSTANCE: AppDatabase? = null

        /**
         * 获取（或创建）数据库单例。
         *
         * @param context 任意 Context，内部会转为 applicationContext 避免内存泄漏
         */
        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "habit_database"
                )
                    // 版本升级时直接重建表，适合开发阶段；生产环境应编写 Migration
                    .fallbackToDestructiveMigration(true)
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}