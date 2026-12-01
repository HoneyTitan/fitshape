package com.fitshape.core

import kotlin.math.roundToInt

/** 工作/学习时的活动强度（影响 MET） */
enum class ActivityIntensity(val workMet: Double) {
    SEDENTARY(1.3),   // 久坐办公/上课
    MODERATE(1.8),    // 偶尔走动
    ACTIVE(2.5),      // 站立/体力工作
}

/** 摄入 vs 消耗的对比状态 */
enum class BurnStatus { DEFICIT, BALANCED, SURPLUS }

/**
 * 一天各项活动的消耗拆分（单位 kcal）。
 * 口径：MET × 3.5 × 体重kg / 200 × 分钟；睡眠 MET 0.95、静息 1.0。
 * 说明：这是「总消耗」估算（含基础代谢），不是额外运动消耗。
 */
data class DailyBurnBreakdown(
    val weightKg: Double,
    val sleepH: Double,
    val workStudyH: Double,
    val choresWalkH: Double,
    val leisureH: Double,
    val restH: Double,
    val sleepKcal: Double,
    val workStudyKcal: Double,
    val choresWalkKcal: Double,
    val leisureKcal: Double,
    val restKcal: Double,
) {
    val totalHours: Double get() = sleepH + workStudyH + choresWalkH + leisureH + restH
    val totalKcal: Double get() = sleepKcal + workStudyKcal + choresWalkKcal + leisureKcal + restKcal
}

data class BurnComparison(
    val intakeKcal: Double,
    val totalDailyBurn: Double,
    val exerciseBurn: Double,
    /** 正数=缺口（消耗>摄入），负数=盈余 */
    val deficitIncludingExercise: Double,
    val status: BurnStatus,
)

/**
 * 日常活动消耗估算。让用户理解：即使不专门运动，睡眠/工作/家务/娱乐也在消耗热量。
 * 纯函数、无 Android 依赖，便于单测。
 */
object DailyBurn {

    /** 完全静息 MET=1 下 hours 小时的代谢消耗 */
    fun restingMetabolic(weightKg: Double, hours: Double): Double =
        metBurn(1.0, weightKg, (hours * 60).roundToInt())

    private fun metBurn(met: Double, weightKg: Double, minutes: Int): Double =
        met * 3.5 * weightKg / 200.0 * minutes

    /**
     * 拆分一天消耗（24 小时）。未分配的时间自动算作静息（MET=1）。
     * 默认工作强度 = 久坐。
     */
    fun breakdown(
        weightKg: Double,
        sleepH: Double,
        workStudyH: Double,
        choresWalkH: Double,
        leisureH: Double,
        intensity: ActivityIntensity = ActivityIntensity.SEDENTARY,
    ): DailyBurnBreakdown {
        val sleepKcal = metBurn(0.95, weightKg, (sleepH * 60).roundToInt())
        val workKcal = metBurn(intensity.workMet, weightKg, (workStudyH * 60).roundToInt())
        val choresKcal = metBurn(2.5, weightKg, (choresWalkH * 60).roundToInt())
        val leisureKcal = metBurn(1.3, weightKg, (leisureH * 60).roundToInt())
        val assigned = sleepH + workStudyH + choresWalkH + leisureH
        val restH = (24.0 - assigned).coerceAtLeast(0.0)
        val restKcal = metBurn(1.0, weightKg, (restH * 60).roundToInt())
        return DailyBurnBreakdown(
            weightKg, sleepH, workStudyH, choresWalkH, leisureH, restH,
            sleepKcal, workKcal, choresKcal, leisureKcal, restKcal,
        )
    }

    /** 「日常活动消耗」= 总消耗 − 静息基础（睡眠+其余静息），即清醒活动带来的额外消耗 */
    fun activeBurn(day: DailyBurnBreakdown): Double {
        val baseline = day.sleepKcal + day.restKcal
        return (day.totalKcal - baseline).coerceAtLeast(0.0)
    }

    /** 摄入与「全天消耗 + 额外训练」的对比 */
    fun compare(intakeKcal: Double, totalDailyBurn: Double, exerciseBurn: Double): BurnComparison {
        val deficit = totalDailyBurn + exerciseBurn - intakeKcal
        val status = when {
            deficit > 150 -> BurnStatus.DEFICIT
            deficit < -150 -> BurnStatus.SURPLUS
            else -> BurnStatus.BALANCED
        }
        return BurnComparison(intakeKcal, totalDailyBurn, exerciseBurn, deficit, status)
    }
}
