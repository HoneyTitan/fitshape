package com.fitshape.core

import com.fitshape.model.PlanDay
import com.fitshape.model.WeeklyPlan
import com.fitshape.model.WorkoutRecord

/**
 * 计划周期推进（纯函数，可单测）。
 *
 * 设计理由：把计划从「周一到周五排死」改成「按第几次训练推进」。
 * 用户临时有事不能练时，未完成的训练自然成为下一次，不需要重排、也不会丢训练量。
 */
object PlanCycle {

    data class Progress(val completed: Int, val total: Int) {
        val remaining: Int get() = (total - completed).coerceAtLeast(0)
        val ratio: Float get() = if (total > 0) completed.toFloat() / total else 0f
        val isComplete: Boolean get() = total > 0 && completed >= total
    }

    private fun inCycle(plan: WeeklyPlan, w: WorkoutRecord): Boolean =
        plan.cycleStartDate.isBlank() || w.date >= plan.cycleStartDate

    /** 本轮已完成的训练日 index 集合（同一天练两次只算一次） */
    fun completedDayIndices(plan: WeeklyPlan, workouts: List<WorkoutRecord>): Set<Int> =
        workouts.filter { inCycle(plan, it) }.map { it.dayIndex }.toSet()

    fun progress(plan: WeeklyPlan, workouts: List<WorkoutRecord>): Progress =
        Progress(
            completed = completedDayIndices(plan, workouts).count { i -> plan.days.any { it.index == i } },
            total = plan.days.size,
        )

    fun isCycleComplete(plan: WeeklyPlan, workouts: List<WorkoutRecord>): Boolean =
        progress(plan, workouts).run { total > 0 && completed >= total }

    /** 下一个该练的计划日；全部完成返回 null */
    fun nextDay(plan: WeeklyPlan, workouts: List<WorkoutRecord>): PlanDay? {
        val done = completedDayIndices(plan, workouts)
        return plan.days.sortedBy { it.index }.firstOrNull { it.index !in done }
    }

    /** 下一训练日的累计序号（用于文案「第 N 次训练」） */
    fun nextSessionNumber(plan: WeeklyPlan, workouts: List<WorkoutRecord>): Int =
        completedDayIndices(plan, workouts).size + 1
}
