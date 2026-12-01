package com.fitshape.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 日常活动消耗（NEAT + 睡眠 + 基础）测试。
 * 需求：今日摄入不仅要对比训练消耗，还要对比「上班/学习/睡眠/娱乐」等日常活动消耗。
 */
class DailyBurnTest {

    private val weight = 70.0

    @Test
    fun `baseline metabolic burn over 24h equals bmr`() {
        // 24 小时完全静息（MET=1）应约等于 BMR/基础代谢
        val burn = DailyBurn.restingMetabolic(weightKg = weight, hours = 24.0)
        // MET=1: 1*3.5*70/200*1440min = 1764 kcal，接近 Mifflin BMR 量级
        assertEquals(1764.0, burn, 1.0)
    }

    @Test
    fun `daily activity breakdown sums to a full 24 hour day`() {
        // 睡眠 8h(MET .95) + 工作学习 8h(1.5) + 家务走动 3h(2.5) + 娱乐 4h(1.3) + 其余静息 1h(1.0)
        val day = DailyBurn.breakdown(
            weightKg = weight,
            sleepH = 8.0,
            workStudyH = 8.0,
            choresWalkH = 3.0,
            leisureH = 4.0,
        )
        assertEquals(24.0, day.totalHours, 0.01)
        assertEquals(1.0, day.restH, 0.01)
        assertTrue(day.sleepKcal > 0)
        assertTrue(day.workStudyKcal > day.sleepKcal * 0.5)
        // 分项相加 = 总和
        assertEquals(day.totalKcal, day.sleepKcal + day.workStudyKcal + day.choresWalkKcal + day.leisureKcal + day.restKcal, 0.5)
    }

    @Test
    fun `active job burns more than sedentary job`() {
        val sedentary = DailyBurn.breakdown(weight, 8.0, 8.0, 1.0, 5.0, ActivityIntensity.SEDENTARY)
        val active = DailyBurn.breakdown(weight, 8.0, 8.0, 1.0, 5.0, ActivityIntensity.ACTIVE)
        assertTrue("体力工作应比久坐工作消耗更多", active.workStudyKcal > sedentary.workStudyKcal * 1.5)
        assertTrue(active.totalKcal > sedentary.totalKcal)
    }

    @Test
    fun `active burn equals awake activity and excludes sleep baseline`() {
        // 「日常活动消耗」= 工作 + 家务 + 娱乐（即清醒活动），排除睡眠与静息基础
        val day = DailyBurn.breakdown(weight, 8.0, 8.0, 3.0, 4.0)
        val activeBurn = DailyBurn.activeBurn(day)
        assertEquals(day.workStudyKcal + day.choresWalkKcal + day.leisureKcal, activeBurn, 0.5)
        assertTrue(activeBurn > 0)
        assertTrue(activeBurn < day.totalKcal)
    }

    @Test
    fun `intake comparison shows surplus and deficit`() {
        // 摄入 1800，日常活动总消耗 2400 → 缺口 600 + 运动 200 = 800
        val cmp = DailyBurn.compare(intakeKcal = 1800.0, totalDailyBurn = 2400.0, exerciseBurn = 200.0)
        assertEquals(800.0, cmp.deficitIncludingExercise, 0.01)
        assertEquals(BurnStatus.DEFICIT, cmp.status)
        // 摄入 3000 > 消耗 2400 → 盈余
        val over = DailyBurn.compare(3000.0, 2400.0, 0.0)
        assertTrue(over.deficitIncludingExercise < 0)
        assertEquals(BurnStatus.SURPLUS, over.status)
        // 接近平衡
        val even = DailyBurn.compare(2400.0, 2400.0, 0.0)
        assertEquals(BurnStatus.BALANCED, even.status)
    }

    @Test
    fun `heavier person burns more for same activity`() {
        val light = DailyBurn.breakdown(55.0, 8.0, 8.0, 2.0, 4.0)
        val heavy = DailyBurn.breakdown(95.0, 8.0, 8.0, 2.0, 4.0)
        assertTrue(heavy.totalKcal > light.totalKcal * 1.5)
    }
}
