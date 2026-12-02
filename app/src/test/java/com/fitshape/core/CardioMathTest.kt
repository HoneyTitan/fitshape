package com.fitshape.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 有氧参数化与耗能估算。
 * 用户要求：快走/爬坡/跑步要能设坡度与配速，椭圆机要能设阻力，并据此算消耗。
 */
class CardioMathTest {

    @Test
    fun `walking uses ACSM walking equation`() {
        // 5.5 km/h 平地 30 分钟 70kg
        val b = CardioBlock(CardioModality.BRISK_WALK, minutes = 30, speedKmh = 5.5, inclinePct = 0.0)
        val vo2 = CardioMath.vo2(b)
        // v = 5.5*1000/60 = 91.67 m/min → 3.5 + 0.1*91.67 = 12.67
        assertEquals(12.67, vo2, 0.05)
        val kcal = CardioMath.kcal(b, 70.0)
        // 12.67 * 70 / 1000 * 5 * 30 ≈ 133
        assertTrue("应约 120–145 kcal，实际 $kcal", kcal in 120..145)
    }

    @Test
    fun `incline increases burn noticeably`() {
        val flat = CardioBlock(CardioModality.INCLINE_WALK, 30, speedKmh = 5.5, inclinePct = 0.0)
        val up = CardioBlock(CardioModality.INCLINE_WALK, 30, speedKmh = 5.5, inclinePct = 12.0)
        val flatK = CardioMath.kcal(flat, 80.0)
        val upK = CardioMath.kcal(up, 80.0)
        assertTrue("12% 坡度应明显高于平地：$flatK vs $upK", upK > flatK * 1.5)
    }

    @Test
    fun `running burns more than walking at same duration`() {
        val walk = CardioBlock(CardioModality.BRISK_WALK, 30, speedKmh = 5.5)
        val run = CardioBlock(CardioModality.RUN, 30, speedKmh = 9.0)
        assertTrue("跑 9km/h 应高于走 5.5km/h", CardioMath.kcal(run, 70.0) > CardioMath.kcal(walk, 70.0))
    }

    @Test
    fun `elliptical resistance raises burn`() {
        val low = CardioBlock(CardioModality.ELLIPTICAL, 25, resistance = 4)
        val high = CardioBlock(CardioModality.ELLIPTICAL, 25, resistance = 12)
        assertTrue("阻力 12 应高于阻力 4", CardioMath.kcal(high, 75.0) > CardioMath.kcal(low, 75.0))
    }

    @Test
    fun `heavier person burns more on same block`() {
        val b = CardioBlock(CardioModality.BRISK_WALK, 30, speedKmh = 5.5)
        assertTrue(CardioMath.kcal(b, 95.0) > CardioMath.kcal(b, 60.0))
    }

    @Test
    fun `zero minutes is zero kcal`() {
        assertEquals(0, CardioMath.kcal(CardioBlock(CardioModality.RUN, 0, speedKmh = 9.0), 70.0))
    }

    @Test
    fun `describe mentions the actual parameters`() {
        val b = CardioBlock(CardioModality.INCLINE_WALK, 20, speedKmh = 5.5, inclinePct = 10.0)
        val d = CardioMath.describe(b)
        assertTrue("应包含坡度：$d", d.contains("10"))
        assertTrue("应包含速度：$d", d.contains("5.5"))
        assertTrue("应包含时长：$d", d.contains("20"))
    }

    @Test
    fun `obese beginner gets low impact modality`() {
        val b = CardioMath.forProfile(
            phase = Phase.CUT, experience = com.fitshape.model.Experience.BEGINNER,
            bmi = 33.0, minutes = 20, focusFull = true,
        )
        assertTrue("大体重新手不该一上来就跑步", b.modality != CardioModality.RUN)
        assertTrue("应给爬坡走或椭圆机这类低冲击", b.modality in listOf(CardioModality.INCLINE_WALK, CardioModality.ELLIPTICAL))
    }

    @Test
    fun `advanced gets running option`() {
        val b = CardioMath.forProfile(
            phase = Phase.CUT, experience = com.fitshape.model.Experience.ADVANCED,
            bmi = 23.0, minutes = 25, focusFull = true,
        )
        assertTrue("老手可以安排跑步", b.modality == CardioModality.RUN || b.modality == CardioModality.INCLINE_WALK)
    }
}
