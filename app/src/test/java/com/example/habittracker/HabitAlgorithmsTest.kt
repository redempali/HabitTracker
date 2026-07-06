package com.example.habittracker

import com.example.habittracker.data.CheckLogEntity
import com.example.habittracker.util.HabitWeekFormatter
import com.example.habittracker.util.StreakCalculator
import org.junit.Assert.assertEquals
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * 核心算法单元测试：周期格式化与连续打卡计算。
 *
 * 使用固定日期构造测试数据，验证 [HabitWeekFormatter] 和 [StreakCalculator] 的边界行为。
 */
class HabitAlgorithmsTest {

    @Test
    fun cycleFormatter_returnsRange_forContinuousDays() {
        assertEquals("周一到周五", HabitWeekFormatter.format("1,2,3,4,5"))
    }

    @Test
    fun cycleFormatter_returnsList_forNonContinuousDays() {
        assertEquals("周一、周三、周五", HabitWeekFormatter.format("1,3,5"))
    }

    @Test
    fun cycleFormatter_returnsSingle_forSingleDay() {
        assertEquals("周日", HabitWeekFormatter.format("7"))
    }

    @Test
    fun streakCalculator_countsFromToday_whenTodayChecked() {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        val cal = Calendar.getInstance()
        val today = sdf.format(cal.time)
        cal.add(Calendar.DAY_OF_YEAR, -1)
        val yesterday = sdf.format(cal.time)
        cal.add(Calendar.DAY_OF_YEAR, -1)
        val dayBefore = sdf.format(cal.time)

        val logs = listOf(
            CheckLogEntity(habitId = 1, date = today),
            CheckLogEntity(habitId = 1, date = yesterday),
            CheckLogEntity(habitId = 1, date = dayBefore)
        )
        assertEquals(3, StreakCalculator.calculate(logs))
    }

    @Test
    fun streakCalculator_countsFromYesterday_whenTodayNotChecked() {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -1)
        val yesterday = sdf.format(cal.time)
        cal.add(Calendar.DAY_OF_YEAR, -1)
        val dayBefore = sdf.format(cal.time)

        val logs = listOf(
            CheckLogEntity(habitId = 1, date = yesterday),
            CheckLogEntity(habitId = 1, date = dayBefore)
        )
        assertEquals(2, StreakCalculator.calculate(logs))
    }
}
