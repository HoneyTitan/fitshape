package com.fitshape.core

import com.fitshape.model.Experience
import org.junit.Assert.assertTrue
import org.junit.Test

/** 用户代言人意见：新手减脂体脂>28%时 3×14/17 次偏激进，应收敛到可完成的范围 */
class BeginnerPrescriptionTest {

    @Test
    fun `beginner with high body fat keeps moderate reps`() {
        val reps = Planner.prescription(Phase.CUT, Experience.BEGINNER, compound = true).reps
        assertTrue("新手复合动作次数应≤12，实际 $reps", reps <= 12)
    }

    @Test
    fun `experienced lifter can handle higher reps`() {
        val beginner = Planner.prescription(Phase.CUT, Experience.BEGINNER, compound = true)
        val advanced = Planner.prescription(Phase.CUT, Experience.ADVANCED, compound = true)
        assertTrue("中高级次数应≥新手", advanced.reps >= beginner.reps)
    }

    @Test
    fun `high body fat beginner does not get inflated reps`() {
        // Planner 的适配规则：只有非新手才因体脂高 +2
        val base = Planner.prescription(Phase.CUT, Experience.BEGINNER, compound = true)
        val bodyFat = 30.0
        val adapted = PlanScaler.adaptPrescription(base, Phase.CUT, Experience.BEGINNER, bodyFat)
        assertTrue("新手高体脂次数应≤12，实际 ${adapted.reps}", adapted.reps <= 12)
    }
}
