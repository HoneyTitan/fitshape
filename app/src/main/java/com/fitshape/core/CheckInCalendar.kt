package com.fitshape.core

import java.time.LocalDate
import java.time.YearMonth

enum class CheckInStatus { TRAINED, MISSED, REST, FUTURE, TODAY }

data class CheckInStats(
    val trained: Int,
    val missed: Int,
    val scheduledDays: Int,
    val restDays: Int,
) {
    val adherence: Float get() = if (scheduledDays > 0) trained.toFloat() / scheduledDays else 0f
}

/**
 * 健身打卡日历（纯函数）。让用户一眼看到「哪天练了、哪天没练」。
 * 判定顺序：今天 > 已练 > 未来 > 训练日未练(漏练) > 休息日。
 */
object CheckInCalendar {

    fun datesOfMonth(year: Int, month: Int): List<String> {
        val ym = YearMonth.of(year, month)
        return (1..ym.lengthOfMonth()).map { ym.atDay(it).toString() }
    }

    fun statusOf(
        date: String,
        today: String,
        trainedDates: Set<String>,
        scheduledWeekdays: Set<Int>,
    ): CheckInStatus {
        if (date == today) return CheckInStatus.TODAY
        if (date in trainedDates) return CheckInStatus.TRAINED
        if (date > today) return CheckInStatus.FUTURE
        val isScheduled = runCatching { LocalDate.parse(date).dayOfWeek.value in scheduledWeekdays }
            .getOrDefault(false)
        return if (isScheduled) CheckInStatus.MISSED else CheckInStatus.REST
    }

    fun statsOf(
        dates: List<String>,
        today: String,
        trainedDates: Set<String>,
        scheduledWeekdays: Set<Int>,
    ): CheckInStats {
        var trained = 0
        var missed = 0
        var rest = 0
        dates.forEach { d ->
            val isScheduled = runCatching {
                LocalDate.parse(d).dayOfWeek.value in scheduledWeekdays
            }.getOrDefault(false)
            val hasWorkout = d in trainedDates
            when {
                // 在休息日加练也算「练了」，但不计入计划依从率的分母
                hasWorkout -> trained++
                d == today -> Unit
                d > today -> Unit
                isScheduled -> missed++
                else -> rest++
            }
        }
        // 分母 = 已到的计划训练日（含已练与漏练），未来训练日不计入依从率
        val scheduledPast = dates.count { d ->
            d <= today && runCatching {
                LocalDate.parse(d).dayOfWeek.value in scheduledWeekdays
            }.getOrDefault(false)
        }
        return CheckInStats(
            trained = trained,
            missed = missed,
            scheduledDays = scheduledPast,
            restDays = rest,
        )
    }
}
