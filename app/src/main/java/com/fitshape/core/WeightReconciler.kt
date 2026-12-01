package com.fitshape.core

import com.fitshape.model.Profile
import kotlin.math.roundToInt

/**
 * 需求5：体重修改后的目标联动（纯函数，可单测）。
 * 规则：去脂体重守恒，只改变脂肪部分，目标体重随当前体重/体脂变化而重算。
 */
object WeightReconciler {

    /** 目标体脂取目标身材区间的 45% 处，与 AppViewModel.recommendTarget 口径一致 */
    fun goalBodyFat(profile: Profile): Double =
        profile.goal.bfMin + (profile.goal.bfMax - profile.goal.bfMin) * 0.45

    /**
     * @return Pair(新目标体重 kg, 新目标体脂 %)
     */
    fun reconcile(profile: Profile, currentWeightKg: Double, bodyFatPct: Double): Pair<Double, Double> {
        val goalBf = goalBodyFat(profile)
        val weight = CalorieMath.targetWeightForBodyFat(currentWeightKg, bodyFatPct, goalBf)
        val rounded = (weight * 10).roundToInt() / 10.0
        return rounded to ((goalBf * 10).roundToInt() / 10.0)
    }
}

/**
 * 需求2：按身高/体重/体脂/阶段/经验差异化训练参数（纯函数，可单测）。
 * 被 Planner 使用，避免计划对所有人千篇一律。
 */
object PlanScaler {

    /** 体脂越高、越处于减脂期，有氧越多；增肌期不给额外有氧 */
    fun cardioMinutes(target: EnergyTarget, bodyFatPct: Double, weeklyDays: Int, beginner: Boolean): Int {
        if (target.phase == Phase.BULK) return 0
        val base = when (target.phase) {
            Phase.CUT -> if (beginner) 14 else 18
            Phase.RECOMP -> 10
            Phase.MAINTAIN -> 8
            Phase.BULK -> 0
        }
        // 体脂高于目标 8 个点以上，每超出一点加 1 分钟（封顶 20）
        val excess = (bodyFatPct - target.goalBodyFatPct).coerceAtLeast(0.0)
        val bonus = minOf(20, (excess * 1.0).roundToInt())
        // 每周训练天数多的，单次有氧略少（总量已够）
        val weeklyAdj = when {
            weeklyDays >= 5 -> -3
            weeklyDays <= 2 -> 3
            else -> 0
        }
        return (base + bonus + weeklyAdj).coerceIn(5, 40)
    }

    /** 每组次数/组数随经验与体脂微调；体脂高减脂期略多次 */
    fun setsPerExercise(phase: Phase, beginner: Boolean, bodyFatPct: Double): Int {
        val base = when (phase) {
            Phase.CUT -> if (beginner) 3 else 4
            Phase.BULK -> if (beginner) 3 else 4
            else -> 3
        }
        return if (bodyFatPct > 28 && phase == Phase.CUT) base + 1 else base
    }

    /**
     * 体脂高时的处方微调。用户代言人指出：新手体脂>28%直接+2次会到14-17次，偏激进、难坚持；
     * 改为只对中高级用户加次数，新手保持原处方。
     */
    fun adaptPrescription(
        base: Planner.Prescription,
        phase: Phase,
        experience: com.fitshape.model.Experience,
        bodyFatPct: Double,
    ): Planner.Prescription {
        if (phase == Phase.CUT && bodyFatPct > 28.0 && experience != com.fitshape.model.Experience.BEGINNER) {
            return base.copy(reps = base.reps + 2, note = base.note + " · 体脂较高，适当增加次数")
        }
        return base
    }

    fun bmiLabel(bmi: Double): String = when {
        bmi < 18.5 -> "偏瘦"
        bmi < 24.0 -> "正常"
        bmi < 28.0 -> "超重"
        else -> "肥胖"
    }

    /** 按 BMI 与体脂给一句个性化提示 */
    fun bodyHint(bmi: Double, bodyFatPct: Double, gender: Int): String {
        val label = bmiLabel(bmi)
        return when {
            bmi < 18.5 -> "体重偏低，先以力量训练和充足营养为主，不建议减脂。"
            bodyFatPct > 30 -> "体脂偏高，建议以有氧+力量结合、控制饮食，先把体脂降下来。"
            label == "肥胖" -> "优先通过饮食缺口与日常活动降重，保护关节，选择低冲击有氧。"
            label == "超重" -> "保持规律训练与饮食缺口，重点在持续性。"
            else -> "体型在正常范围，可侧重塑形与力量提升。"
        }
    }
}
