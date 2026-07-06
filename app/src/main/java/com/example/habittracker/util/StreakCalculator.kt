package com.example.habittracker.util

import com.example.habittracker.data.CheckLogEntity
import com.example.habittracker.data.HabitEntity
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * 连续打卡计算器（计划日连续逻辑）
 * 规则：只要没有错过任何一个“设定的计划打卡日”，即视为连续。
 */
object StreakCalculator {

    private val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())

    /**
     * 计算当前连续打卡天数
     *
     * @param logs 该习惯关联的所有打卡记录列表
     * @param habit 习惯实体（包含 selectedDays 频率设定）
     * @return 连续打卡的天数
     */
    fun calculate(logs: List<CheckLogEntity>, habit: HabitEntity): Int {
        if (logs.isEmpty()) return 0

        // 1. 解析频率设定
        // 将字符串 "1,3,5" (1=Mon, 7=Sun) 转换为 Calendar 星期常量 (2=Mon, 1=Sun)
        val scheduledDays = habit.selectedDays
            .split(",")
            .filter { it.isNotBlank() }
            .map {
                val day = it.trim().toInt()
                // UI 逻辑：1(一) 2(二) 3(三) 4(四) 5(五) 6(六) 7(日)
                // Calendar逻辑：2(一) 3(二) 4(三) 5(四) 6(五) 7(六) 1(日)
                if (day == 7) Calendar.SUNDAY else day + 1
            }.toSet()

        if (scheduledDays.isEmpty()) return 0

        // 2. 将历史打卡日期存入 Set，提高查询效率 (O(1))
        val dateSet = logs.asSequence().map { it.date }.toSet()

        val calendar = Calendar.getInstance()
        val todayStr = sdf.format(calendar.time)
        val todayDayOfWeek = calendar.get(Calendar.DAY_OF_WEEK)

        // 3. 确定计算起点
        // 如果今天是计划打卡日：
        //    - 已打卡：从今天开始往回计算。
        //    - 未打卡：从昨天开始往回计算（为了给用户留出今日打卡的时间，不直接判断断开）。
        // 如果今天不是计划打卡日：从昨天开始往回计算。
        val isTodayScheduled = todayDayOfWeek in scheduledDays
        val hasCheckedToday = todayStr in dateSet

        if (!(isTodayScheduled && hasCheckedToday)) {
            calendar.add(Calendar.DAY_OF_YEAR, -1)
        }

        var streak = 0
        // 安全起见，最多回溯 1000 条记录或直到连续中断
        var maxSearchLimit = 1000

        while (maxSearchLimit > 0) {
            val currentDayOfWeek = calendar.get(Calendar.DAY_OF_WEEK)
            val currentDateStr = sdf.format(calendar.time)

            // 如果当前回溯到的日期是计划打卡日
            if (currentDayOfWeek in scheduledDays) {
                if (currentDateStr in dateSet) {
                    streak++
                } else {
                    // 这是一个计划内的打卡日，但没有打卡记录，连续中断
                    break
                }
            } else {
                // 如果当前日期不是计划打卡日（如习惯是一三五，回溯到了周二）
                // 算法会直接跳过这一天，继续往前找，不增加也不中断 streak
            }

            calendar.add(Calendar.DAY_OF_YEAR, -1)
            maxSearchLimit--
        }

        return streak
    }
}