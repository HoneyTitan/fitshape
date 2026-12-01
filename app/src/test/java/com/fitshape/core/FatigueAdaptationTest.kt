package com.fitshape.core

import com.fitshape.model.PlanDay
import com.fitshape.model.PlannedExercise
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 用户代言人意见：生病/疲劳时计划页只有一行灰字，没有可操作分支 */
class FatigueAdaptationTest {

    private fun day() = PlanDay(
        index = 0, title = "全身 A", focus = "全身",
        exercises = listOf(
            PlannedExercise("squat", 4, 10, 90),
            PlannedExercise("push_up", 3, 12, 60),
            PlannedExercise("row", 3, 12, 60),
        ),
        cardioMin = 20,
    )

    @Test
    fun `got cold halves sets and drops cardio`() {
        val d = FatigueAdaptation.apply(day(), FatigueAdaptation.State.SICK)
        assertTrue("生病应减组数", d.exercises.all { it.sets <= 2 })
        assertEquals("生病不应安排额外有氧", 0, d.cardioMin)
        assertTrue("应给出说明", d.note.contains("恢复"))
    }

    @Test
    fun `tired halves sets but keeps light cardio`() {
        val d = FatigueAdaptation.apply(day(), FatigueAdaptation.State.TIRED)
        assertTrue("疲劳应减组数", d.exercises.all { it.sets <= 2 })
        assertTrue("疲劳可保留少量有氧", d.cardioMin in 1..10)
    }

    @Test
    fun `sore joint removes high impact and keeps rest`() {
        val d = FatigueAdaptation.apply(day(), FatigueAdaptation.State.JOINT_PAIN)
        assertTrue("关节痛应明显降量", d.exercises.all { it.sets <= 2 })
        assertTrue("应建议就医或休息", d.note.contains("就医") || d.note.contains("休息"))
    }

    @Test
    fun `rest day gives zero training`() {
        val d = FatigueAdaptation.apply(day(), FatigueAdaptation.State.REST)
        assertTrue("选择休息就不应留训练动作", d.exercises.isEmpty())
        assertEquals(0, d.cardioMin)
    }

    @Test
    fun `normal state keeps plan unchanged`() {
        val d = FatigueAdaptation.apply(day(), FatigueAdaptation.State.NORMAL)
        assertEquals(3, d.exercises.size)
        assertEquals(20, d.cardioMin)
    }
}
