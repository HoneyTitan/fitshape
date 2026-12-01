package com.fitshape.core

import com.fitshape.model.Gender
import com.fitshape.model.GoalBody
import com.fitshape.model.Profile
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 用户代言人意见：0-100 评分 +「今天没达标」有审判感，对「人」不友好。
 * 柔性复盘：文案改为陪伴式，不说教、不judge。
 */
class CompassionateReviewTest {

    private fun target() = CalorieMath.target(
        Profile(Gender.MALE, 30, 175.0, 70.0, 18.0, goal = GoalBody.M_ATHLETIC,
            targetWeightKg = 66.0, targetBodyFatPct = 15.0), 70.0
    )

    private fun review(intake: Double, protein: Double, burned: Double = 0.0) = Review.daily(
        target = target(), intakeKcal = intake, proteinG = protein,
        burnedKcal = burned, trainedMinutes = 0, isTrainingDay = false,
        slopeKgPerWeek = null, logDays = 3,
    )

    @Test
    fun `missed target does not use judgmental wording`() {
        val r = review(2400.0, 40.0) // 明显超预算
        assertFalse("不该说『今天没达标』", r.headline.contains("没达标"))
        assertFalse("不该说『不达标』", r.headline.contains("不达标"))
        assertFalse("不该说『很难达到目标』", r.items.any { it.detail.contains("很难达到目标") })
    }

    @Test
    fun `gentle headline still tells the truth`() {
        val r = review(2400.0, 40.0)
        assertTrue("仍需传达还有空间", r.headline.contains("空间") || r.headline.contains("调整") || r.headline.contains("明天"))
    }

    @Test
    fun `good day uses affirmative language`() {
        val t = target()
        val r = Review.daily(t, t.kcal, 140.0, 0.0, 0, false, null, 3)
        assertTrue(r.headline.isNotBlank())
        assertFalse("达标日也不该出现审判词", r.headline.contains("没达标"))
    }
}
