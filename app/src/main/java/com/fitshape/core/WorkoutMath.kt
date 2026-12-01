package com.fitshape.core

import com.fitshape.model.Exercise
import com.fitshape.model.PlanDay
import kotlin.math.roundToInt

/** 把「组数 × 次数 × 休息」折算成时长与热量，用于今日消耗目标与训练总结 */
object WorkoutMath {

    /** 力量动作每分钟 MET 已包含组间休息，直接按动作 MET 计 */
    private const val CARDIO_MET = 5.8

    fun exerciseMinutes(sets: Int, reps: Int, restSec: Int): Double =
        sets * (reps * 4.0 + restSec) / 60.0

    fun estimateMinutes(day: PlanDay): Int {
        val strength = day.exercises.sumOf { exerciseMinutes(it.sets, it.reps, it.restSec) }
        return (day.warmupMin + strength + day.cardioMin).roundToInt().coerceAtLeast(10)
    }

    fun estimateKcal(day: PlanDay, byId: Map<String, Exercise>, weightKg: Double): Int {
        var kcal = 0.0
        day.exercises.forEach { p ->
            val ex = byId[p.exerciseId] ?: return@forEach
            kcal += CalorieMath.netBurn(ex.met, weightKg, exerciseMinutes(p.sets, p.reps, p.restSec).roundToInt())
        }
        if (day.cardioMin > 0) kcal += CalorieMath.netBurn(CARDIO_MET, weightKg, day.cardioMin)
        return kcal.roundToInt()
    }

    fun estimateSets(day: PlanDay): Int = day.exercises.sumOf { it.sets }
}
