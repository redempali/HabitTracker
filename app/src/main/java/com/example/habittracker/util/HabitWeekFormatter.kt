package com.example.habittracker.util

/**
 * 将 [HabitEntity.selectedDays] 的逗号分隔数字格式化为可读中文。
 *
 * 编码规则：1=周一 … 7=周日。
 *
 * 格式化策略：
 * - 全选 → 「周一到周日」
 * - 连续区间 → 「周一到周五」
 * - 离散日期 → 「周一、周三、周五」
 */
object HabitWeekFormatter {
    private val labels = mapOf(
        1 to "周一", 2 to "周二", 3 to "周三", 4 to "周四",
        5 to "周五", 6 to "周六", 7 to "周日"
    )

    /**
     * @param selectedDays 逗号分隔的星期数字，如 `"1,3,5"`
     * @return 人类可读的中文周期描述
     */
    fun format(selectedDays: String): String {
        val days = selectedDays
            .split(",")
            .mapNotNull { it.toIntOrNull() }
            .filter { it in 1..7 }
            .distinct()
            .sorted()

        if (days.isEmpty()) return "未设置"
        if (days.size == 7) return "周一到周日"
        if (days.size == 1) return labels[days.first()] ?: "未设置"

        // 判断是否连续（如 1,2,3,4,5）
        val isContinuous = days.zipWithNext().all { (a, b) -> b - a == 1 }
        return if (isContinuous) {
            "${labels[days.first()] ?: "周一"}到${labels[days.last()] ?: "周日"}"
        } else {
            days.joinToString("、") { labels[it] ?: "周$it" }
        }
    }
}
