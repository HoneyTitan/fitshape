package com.fitshape.core

import com.fitshape.model.Experience
import kotlinx.serialization.Serializable
import kotlin.math.roundToInt

/** 有氧器械 */
enum class CardioModality(val label: String, val unit: String) {
    BRISK_WALK("快走", "km/h"),
    INCLINE_WALK("爬坡走", "km/h"),
    RUN("跑步", "km/h"),
    ELLIPTICAL("椭圆机", "档"),
    BIKE("动感单车", "档"),
    ROWER("划船机", "档"),
    ;

    val usesSpeed: Boolean get() = this == BRISK_WALK || this == INCLINE_WALK || this == RUN
    val usesIncline: Boolean get() = usesSpeed
    val usesResistance: Boolean get() = !usesSpeed
}

/**
 * 一次有氧的具体处方。
 * 用户要求有氧不能只有「20 分钟」这种话，要能设坡度、配速、阻力，并据此算消耗。
 */
@Serializable
data class CardioBlock(
    val modality: CardioModality,
    val minutes: Int,
    /** 走/跑速度 km/h */
    val speedKmh: Double = 0.0,
    /** 坡度 % （跑步机 incline） */
    val inclinePct: Double = 0.0,
    /** 椭圆机/单车阻力档 1–20 */
    val resistance: Int = 0,
    /** 步频/踏频 rpm（单车/椭圆机可选） */
    val cadenceRpm: Int = 0,
    val note: String = "",
) {
    val valid: Boolean get() = minutes > 0
}

/**
 * 有氧耗能计算。
 *
 * 用 ACSM 代谢方程而不是拍脑袋的 MET 常数，因为用户会改坡度与配速——
 * 参数一变，消耗就该跟着变，否则「设了坡度」只是摆设。
 *
 * ACSM（单位 ml/kg/min，v 为 m/min，grade 为小数）：
 * - 走：VO2 = 3.5 + 0.1v + 1.8v·grade
 * - 跑：VO2 = 3.5 + 0.2v + 0.9v·grade
 * - 功率车/椭圆机无标准 ACSM 走跑式，按阻力档映射 MET（1 MET = 3.5 ml/kg/min）
 *
 * 热量：每消耗 1 L O2 ≈ 5 kcal → kcal = VO2 · 体重 / 1000 · 5 · 分钟
 */
object CardioMath {

    /** 阻力档 → MET（椭圆机/单车/划船机经验区间，1–20 档映射 4.0–12.0） */
    private fun resistanceMet(resistance: Int, modality: CardioModality): Double {
        val r = resistance.coerceIn(1, 20)
        val base = when (modality) {
            CardioModality.ELLIPTICAL -> 4.0
            CardioModality.BIKE -> 3.5
            CardioModality.ROWER -> 4.5
            else -> 4.0
        }
        val span = when (modality) {
            CardioModality.ELLIPTICAL -> 7.0
            CardioModality.BIKE -> 8.0
            CardioModality.ROWER -> 8.5
            else -> 7.0
        }
        return base + (r - 1) / 19.0 * span
    }

    fun vo2(block: CardioBlock): Double {
        if (!block.valid) return 0.0
        return if (block.modality.usesSpeed) {
            val v = block.speedKmh * 1000.0 / 60.0      // m/min
            val grade = (block.inclinePct / 100.0).coerceAtLeast(0.0)
            when (block.modality) {
                CardioModality.RUN -> 3.5 + 0.2 * v + 0.9 * v * grade
                else -> 3.5 + 0.1 * v + 1.8 * v * grade
            }
        } else {
            resistanceMet(block.resistance, block.modality) * 3.5
        }
    }

    fun kcal(block: CardioBlock, weightKg: Double): Int {
        if (!block.valid || weightKg <= 0) return 0
        val perMin = vo2(block) * weightKg / 1000.0 * 5.0
        return (perMin * block.minutes).roundToInt()
    }

    /** 给用户看的一句话，参数必须显式写出来 */
    fun describe(block: CardioBlock): String {
        val dur = "${block.minutes} 分钟"
        return when {
            block.modality == CardioModality.RUN ->
                "跑步 ${fmt(block.speedKmh)} km/h · 坡度 ${fmt(block.inclinePct)}% · $dur"
            block.modality == CardioModality.BRISK_WALK ->
                "快走 ${fmt(block.speedKmh)} km/h · $dur"
            block.modality == CardioModality.INCLINE_WALK ->
                "爬坡走 ${fmt(block.speedKmh)} km/h · 坡度 ${fmt(block.inclinePct)}% · $dur"
            else -> {
                val rpm = if (block.cadenceRpm > 0) " · ${block.cadenceRpm} rpm" else ""
                "${block.modality.label} 阻力 ${block.resistance} 档$rpm · $dur"
            }
        }
    }

    private fun fmt(v: Double): String =
        if (v == v.toInt().toDouble()) v.toInt().toString() else String.format("%.1f", v)

    /**
     * 按人群给有氧处方。
     * - BMI≥30 或新手：低冲击（爬坡走 / 椭圆机），避免一开始就跑步伤膝
     * - 老手：允许跑步，坡度更高
     * - 时长按阶段与目标部位给，再由适应期比例缩放（调用方传 minutes 已缩放）
     */
    fun forProfile(
        phase: Phase,
        experience: Experience,
        bmi: Double,
        minutes: Int,
        focusFull: Boolean,
    ): CardioBlock {
        val heavy = bmi >= 30.0
        val beginner = experience == Experience.BEGINNER
        // 时长上浮：有氧是这类人群的主要缺口工具
        val dur = (minutes + if (focusFull) 0 else 5).coerceAtLeast(8)

        return when {
            heavy || beginner -> {
                if (heavy && !beginner) {
                    // 大体重的进阶者：椭圆机对膝踝更友好
                    CardioBlock(
                        CardioModality.ELLIPTICAL, dur,
                        resistance = if (heavy) 6 else 5,
                        cadenceRpm = 60,
                        note = "低冲击优先，膝踝压力小；全程能说短句的强度。",
                    )
                } else {
                    CardioBlock(
                        CardioModality.INCLINE_WALK, dur,
                        speedKmh = if (heavy) 4.5 else 5.0,
                        inclinePct = if (heavy) 6.0 else 8.0,
                        note = "爬坡走比跑步更省膝盖；觉得吃力就把坡度降 2%。",
                    )
                }
            }
            experience == Experience.ADVANCED -> CardioBlock(
                CardioModality.RUN, dur,
                speedKmh = 9.0,
                inclinePct = 2.0,
                note = "能正常说话的强度；心率过高就把速度降 1 km/h。",
            )
            else -> CardioBlock(
                CardioModality.INCLINE_WALK, dur,
                speedKmh = 6.0,
                inclinePct = 10.0,
                note = "爬坡走兼顾消耗与关节负担，比平地快走更省时间。",
            )
        }
    }
}
