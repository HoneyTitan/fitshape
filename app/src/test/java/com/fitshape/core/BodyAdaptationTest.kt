package com.fitshape.core

import com.fitshape.model.Gender
import com.fitshape.model.GoalBody
import com.fitshape.model.Profile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 需求5：修改体重后，目标体重必须随去脂体重守恒重算（否则「我的」页目标永远不变）。
 * 需求2：计划应随身高/体重/体脂差异而变化。
 */
class BodyAdaptationTest {

    private fun profile(weight: Double, bf: Double? = 20.0) = Profile(
        gender = Gender.MALE,
        age = 28,
        heightCm = 175.0,
        startWeightKg = weight,
        bodyFatPct = bf,
        goal = GoalBody.M_ATHLETIC,
        targetWeightKg = 70.0,
        targetBodyFatPct = 15.0,
    )

    @Test
    fun `target weight recomputes when weight changes`() {
        val p = profile(80.0, 20.0)
        val goalBf = WeightReconciler.goalBodyFat(p)
        val oldTarget = WeightReconciler.reconcile(p, currentWeightKg = 80.0, bodyFatPct = 20.0)
        val newTarget = WeightReconciler.reconcile(p, currentWeightKg = 74.0, bodyFatPct = 17.0)
        assertTrue("体重下降后目标体重也应下降", newTarget.first < oldTarget.first)
        assertEquals(goalBf, newTarget.second, 0.01)
    }

    @Test
    fun `lean mass conservation drives target`() {
        // 去脂体重 80×(1-0.20)=64kg；目标体脂 15% → 64/0.85≈75.3kg
        val t = WeightReconciler.reconcile(profile(80.0, 20.0), 80.0, 20.0)
        assertEquals(75.3, t.first, 0.5)
    }

    @Test
    fun `higher body fat gives lower target weight at same weight`() {
        val lean = WeightReconciler.reconcile(profile(80.0, 14.0), 80.0, 14.0).first
        val fat = WeightReconciler.reconcile(profile(80.0, 30.0), 80.0, 30.0).first
        assertTrue("同为80kg，体脂高者目标体重更低", fat < lean)
    }

    @Test
    fun `cardio prescription scales with body fat`() {
        // 体脂高者应给更多有氧（减脂需求更强）
        val target = EnergyTarget(
            bmr = 1600.0, tdee = 2240.0, kcal = 1750.0, proteinG = 140.0, fatG = 56.0,
            carbG = 175.0, deficit = 490.0, phase = Phase.CUT, weeklyChangeKg = -0.45,
            targetWeightKg = 70.0, goalBodyFatPct = 15.0, etaWeeks = 20,
            assumedBodyFat = false, notes = emptyList(),
        )
        val leanPlan = PlanScaler.cardioMinutes(target, bodyFatPct = 12.0, weeklyDays = 3, beginner = true)
        val fatPlan = PlanScaler.cardioMinutes(target, bodyFatPct = 28.0, weeklyDays = 3, beginner = true)
        assertTrue("高体脂应有更多有氧", fatPlan > leanPlan)
        assertTrue("有氧时长应在合理区间", fatPlan in 10..40)
    }

    @Test
    fun `training volume scales with experience and body metrics`() {
        val beginner = PlanScaler.setsPerExercise(Phase.CUT, beginner = true, bodyFatPct = 28.0)
        val advanced = PlanScaler.setsPerExercise(Phase.CUT, beginner = false, bodyFatPct = 28.0)
        assertTrue(advanced >= beginner)
        assertTrue(beginner in 2..4)
    }

    @Test
    fun `bmi categories are sensible`() {
        assertEquals("偏瘦", PlanScaler.bmiLabel(17.0))
        assertEquals("正常", PlanScaler.bmiLabel(22.0))
        assertEquals("超重", PlanScaler.bmiLabel(27.0))
        assertEquals("肥胖", PlanScaler.bmiLabel(32.0))
    }
}
