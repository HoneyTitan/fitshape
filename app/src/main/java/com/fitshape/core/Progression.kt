package com.fitshape.core

import com.fitshape.model.Experience
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * 适应期与渐进。
 *
 * 为什么要它：用户选了「每周降 1%」不代表第一周就要满负荷。
 * 身体需要 2–4 周适应（神经募集、肌腱耐受、心肺），新手尤其明显；
 * 有训练史的人恢复更快，但也不能第一周就上满量——所以是**不同的爬升曲线**，不是同一个模板。
 *
 * 依据：
 * - 新手 2–4 周适应期是力量训练通行的起步建议（ACSM 渐进超负荷原则）；
 * - BMI≥30 时关节与心肺负荷更大，额外加一周适应并限制冲击类有氧（见 CardioMath）；
 * - 每 4 周安排一次减量（deload）以消化疲劳，避免累积过度。
 */
object Progression {

    enum class Phase(val label: String) {
        ADAPTATION("适应期"),
        BUILD("建设期"),
        DELOAD("减量周"),
    }

    data class Plan(
        val week: Int,
        val phase: Phase,
        /** 训练量的百分比（组数、有氧时长都按它缩放） */
        val volumePct: Int,
        val note: String,
    )

    /** 需要几周适应：新手 3 周，中级 2 周，高级 1 周；BMI≥30 的新手再加 1 周 */
    fun adaptationWeeks(experience: Experience, bmi: Double): Int {
        val base = when (experience) {
            Experience.BEGINNER -> 3
            Experience.INTERMEDIATE -> 2
            Experience.ADVANCED -> 1
        }
        val obeseBonus = if (bmi >= 30.0 && experience != Experience.ADVANCED) 1 else 0
        return base + obeseBonus
    }

    fun of(week: Int, experience: Experience, bmi: Double): Plan {
        val w = week.coerceAtLeast(1)
        val adapt = adaptationWeeks(experience, bmi)

        if (w <= adapt) {
            // 适应期内从 50% 线性爬到 85%，绝不直接满量
            val start = if (experience == Experience.BEGINNER) 50 else if (experience == Experience.INTERMEDIATE) 65 else 80
            val end = 85
            val step = if (adapt <= 1) 0.0 else (end - start).toDouble() / (adapt - 1)
            val pct = (start + step * (w - 1)).toInt().coerceIn(40, 85)
            val why = when {
                w == 1 && bmi >= 30.0 -> "首周是适应期：先让关节和心肺习惯负荷，量只给一半左右，别急着追速度。"
                w == 1 -> "首周是适应期：先建立动作习惯，训练量只给一半左右。"
                w == adapt -> "适应期最后一周，下周开始进入正常训练量。"
                else -> "适应期第 ${w} 周，训练量逐步加上来。"
            }
            return Plan(w, Phase.ADAPTATION, pct, why)
        }

        val buildWeek = w - adapt
        // 每第 4 个建设周做减量
        if (buildWeek % 4 == 0) {
            return Plan(w, Phase.DELOAD, 60, "本周减量：组数和有氧都降到 6 成，让身体把前面的疲劳消化掉。")
        }
        val pct = when (experience) {
            Experience.BEGINNER -> if (buildWeek <= 4) 90 else 100
            Experience.INTERMEDIATE -> 100
            Experience.ADVANCED -> 100
        }
        return Plan(w, Phase.BUILD, pct, "正常训练周，按计划量执行。")
    }

    /** 从本轮开始日算到今天是第几周（第 1 周 = 开始当天所在周） */
    fun weekIndexFor(startDate: String, today: String): Int {
        if (startDate.isBlank()) return 1
        return runCatching {
            val s = LocalDate.parse(startDate)
            val t = LocalDate.parse(today)
            val days = ChronoUnit.DAYS.between(s, t).coerceAtLeast(0)
            (days / 7).toInt() + 1
        }.getOrDefault(1)
    }

    fun bmiOf(heightCm: Double, weightKg: Double): Double {
        if (heightCm <= 0 || weightKg <= 0) return 22.0
        val m = heightCm / 100.0
        return weightKg / (m * m)
    }
}
