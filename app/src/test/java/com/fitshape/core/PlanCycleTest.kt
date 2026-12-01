package com.fitshape.core

import com.fitshape.model.PlanDay
import com.fitshape.model.WeeklyPlan
import com.fitshape.model.WorkoutRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 计划进度与顺延：
 * - 计划按「第几次训练」推进，而不是死绑星期几，用户临时有事不会丢训练；
 * - 一轮全部完成后可检测到并生成下一轮；
 * - 当天不能练 → 标记顺延，下一次仍是同一个训练日。
 */
class PlanCycleTest {

    private fun plan(days: Int = 3) = WeeklyPlan(
        days = (0 until days).map { PlanDay(index = it, title = "第${it + 1}天", focus = "全身") },
        cycleStartDate = "2026-12-01",
    )

    private fun rec(dayIndex: Int, date: String) = WorkoutRecord(
        id = "w$dayIndex$date", date = date, dayIndex = dayIndex, title = "第${dayIndex + 1}天",
        minutes = 30, kcal = 200, doneSets = 10, totalSets = 12,
    )

    @Test
    fun `first cycle starts at day zero when nothing done`() {
        val p = plan()
        val next = PlanCycle.nextDay(p, workouts = emptyList())
        assertEquals(0, next?.index)
    }

    @Test
    fun `after completing first day next is second`() {
        val p = plan()
        val next = PlanCycle.nextDay(p, workouts = listOf(rec(0, "2026-12-01")))
        assertEquals(1, next?.index)
    }

    @Test
    fun `cycle complete is detected when all days done`() {
        val p = plan(3)
        val done = listOf(rec(0, "2026-12-01"), rec(1, "2026-12-03"), rec(2, "2026-12-05"))
        assertTrue(PlanCycle.isCycleComplete(p, done))
        assertNull("完成后没有待练日", PlanCycle.nextDay(p, done))
    }

    @Test
    fun `workouts before cycle start are ignored`() {
        val p = plan(3)
        val old = listOf(rec(0, "2026-11-01"), rec(1, "2026-11-02"), rec(2, "2026-11-03"))
        assertFalse("上一轮的成绩不应算进本轮", PlanCycle.isCycleComplete(p, old))
        assertEquals(0, PlanCycle.nextDay(p, old)?.index)
    }

    @Test
    fun `completion counts each day only once`() {
        val p = plan(3)
        // 同一天练两次不应跳着推进
        val twice = listOf(rec(0, "2026-12-01"), rec(0, "2026-12-02"))
        assertEquals(1, PlanCycle.nextDay(p, twice)?.index)
    }

    @Test
    fun `skip today keeps the same session for next time`() {
        val p = plan(3).copy(skippedDates = listOf("2026-12-02"))
        val next = PlanCycle.nextDay(p, workouts = listOf(rec(0, "2026-12-01")))
        assertEquals("顺延后仍是第2天", 1, next?.index)
    }

    @Test
    fun `progress reports completed and total`() {
        val p = plan(4)
        val done = listOf(rec(0, "2026-12-01"), rec(2, "2026-12-04"))
        val prog = PlanCycle.progress(p, done)
        assertEquals(2, prog.completed)
        assertEquals(4, prog.total)
        assertEquals(2, prog.remaining)
    }
}
