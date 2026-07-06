package com.example.habittracker.util

object HabitWeekFormatter {
    private val labels = mapOf(
        1 to "周一", 2 to "周二", 3 to "周三", 4 to "周四",
        5 to "周五", 6 to "周六", 7 to "周日"
    )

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

        val isContinuous = days.zipWithNext().all { (a, b) -> b - a == 1 }
        return if (isContinuous) {
            "${labels[days.first()] ?: "周一"}到${labels[days.last()] ?: "周日"}"
        } else {
            days.joinToString("、") { labels[it] ?: "周$it" }
        }
    }
}
