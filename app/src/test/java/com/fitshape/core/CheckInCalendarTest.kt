package com.fitshape.core

import org.junit.Assert.assertEquals
import org.junit.Test

/** 打卡日历：每天要么「练了」、要么「计划练但没练」、要么「休息日」 */
class CheckInCalendarTest {

    // 2026-12 的训练日：周一/周三/周五（weeklyDays=3）
    private val scheduled = Planner.trainingWeekdays(3) // {1,3,5}

    @Test
    fun `trained day wins over everything`() {
        // 2026-12-01 是周一（训练日），且有训练记录
        val s = CheckInCalendar.statusOf("2026-12-01", "2026-12-10", setOf("2026-12-01"), scheduled)
        assertEquals(CheckInStatus.TRAINED, s)
    }

    @Test
    fun `past scheduled day without workout is missed`() {
        // 2026-12-02 是周三（训练日），今天 12-10，没练 → 漏练
        val s = CheckInCalendar.statusOf("2026-12-02", "2026-12-10", emptySet(), scheduled)
        assertEquals(CheckInStatus.MISSED, s)
    }

    @Test
    fun `past non scheduled day is rest`() {
        // 2026-12-06 是周日，非训练日
        val s = CheckInCalendar.statusOf("2026-12-06", "2026-12-10", emptySet(), scheduled)
        assertEquals(CheckInStatus.REST, s)
    }

    @Test
    fun `future day is future`() {
        val s = CheckInCalendar.statusOf("2026-12-20", "2026-12-10", emptySet(), scheduled)
        assertEquals(CheckInStatus.FUTURE, s)
    }

    @Test
    fun `today is today regardless of schedule`() {
        val s = CheckInCalendar.statusOf("2026-12-10", "2026-12-10", emptySet(), scheduled)
        assertEquals(CheckInStatus.TODAY, s)
    }

    @Test
    fun `month stats count trained and missed correctly`() {
        val dates = CheckInCalendar.datesOfMonth(2026, 12)
        assertEquals(31, dates.size)
        // 2026-12 共 13 个周一/三/五；练了其中 3 天（12-02 周三 / 12-04 周五 / 12-07 周一）
        val stats = CheckInCalendar.statsOf(
            dates = dates,
            today = "2026-12-31",
            trainedDates = setOf("2026-12-02", "2026-12-04", "2026-12-07"),
            scheduledWeekdays = scheduled,
        )
        assertEquals(3, stats.trained)
        assertEquals("已到的计划训练日 = 本月周一/三/五总数", 13, stats.scheduledDays)
        assertEquals(10, stats.missed)
    }

    @Test
    fun `training on a rest day counts as trained but not as scheduled`() {
        val dates = CheckInCalendar.datesOfMonth(2026, 12)
        val stats = CheckInCalendar.statsOf(
            dates = dates,
            today = "2026-12-31",
            trainedDates = setOf("2026-12-01"), // 12-01 是周二，休息日加练
            scheduledWeekdays = scheduled,
        )
        assertEquals("休息日加练也算练了", 1, stats.trained)
        assertEquals("但不进计划分母", 13, stats.scheduledDays)
    }

    @Test
    fun `dates of month handles February and leap year`() {
        assertEquals(28, CheckInCalendar.datesOfMonth(2026, 2).size)
        assertEquals(29, CheckInCalendar.datesOfMonth(2028, 2).size)
    }
}
