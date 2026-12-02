package com.fitshape.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import com.fitshape.model.Experience

/**
 * 适应期与渐进。
 *
 * 用户反馈要点：
 * - 「我选了每周降 1%，但不能一上来就这么猛，得先有适应期」
 * - 「经常健身的人，你给的强度反而低」
 * - 「大体重要循序渐进」
 */
class ProgressionTest {

    @Test
    fun `beginner starts clearly below full volume`() {
        val week1 = Progression.of(week = 1, experience = Experience.BEGINNER, bmi = 24.0)
        assertTrue("新手第一周不该满量", week1.volumePct <= 60)
        assertEquals(Progression.Phase.ADAPTATION, week1.phase)
    }

    @Test
    fun `beginner needs longer adaptation than advanced`() {
        val b = Progression.of(week = 2, experience = Experience.BEGINNER, bmi = 24.0)
        val a = Progression.of(week = 2, experience = Experience.ADVANCED, bmi = 24.0)
        assertEquals("新手第 2 周仍在适应", Progression.Phase.ADAPTATION, b.phase)
        assertTrue("老手恢复更快，第 2 周已进入建设期", a.phase == Progression.Phase.BUILD)
        assertTrue("老手同周强度应高于新手", a.volumePct > b.volumePct)
    }

    @Test
    fun `volume ramps up week by week during adaptation`() {
        val w1 = Progression.of(1, Experience.BEGINNER, 24.0).volumePct
        val w2 = Progression.of(2, Experience.BEGINNER, 24.0).volumePct
        val w3 = Progression.of(3, Experience.BEGINNER, 24.0).volumePct
        assertTrue("应当逐周递增：$w1 → $w2 → $w3", w1 < w2 && w2 < w3)
    }

    @Test
    fun `obese beginner gets extra adaptation week`() {
        val normal = Progression.adaptationWeeks(Experience.BEGINNER, bmi = 24.0)
        val obese = Progression.adaptationWeeks(Experience.BEGINNER, bmi = 32.0)
        assertTrue("BMI≥30 应多给一周适应（关节与心肺负荷）", obese > normal)
    }

    @Test
    fun `every fourth build week is a deload`() {
        // 新手适应 3 周 → 建设期从第 4 周开始，第 4 个建设周 = 第 7 周
        assertEquals(Progression.Phase.BUILD, Progression.of(6, Experience.BEGINNER, 24.0).phase)
        val w7 = Progression.of(7, Experience.BEGINNER, 24.0)
        assertEquals(Progression.Phase.DELOAD, w7.phase)
        assertTrue("减量周强度应明显低于建设周", w7.volumePct <= 70)
        // 减量后回到建设
        assertEquals(Progression.Phase.BUILD, Progression.of(8, Experience.BEGINNER, 24.0).phase)
        // 老手适应 1 周 → 第 5 周是减量
        assertEquals(Progression.Phase.DELOAD, Progression.of(5, Experience.ADVANCED, 24.0).phase)
    }

    @Test
    fun `advanced reaches full volume fastest`() {
        val adv = Progression.of(3, Experience.ADVANCED, 24.0)
        assertEquals(100, adv.volumePct)
        val beg = Progression.of(3, Experience.BEGINNER, 24.0)
        assertTrue("第 3 周老手满量、新手还没满量", beg.volumePct < adv.volumePct)
    }

    @Test
    fun `progression never exceeds 100 or below 40`() {
        for (week in 1..24) {
            for (exp in Experience.entries) {
                val p = Progression.of(week, exp, 28.0)
                assertTrue("week=$week exp=$exp 得到 ${p.volumePct}", p.volumePct in 40..100)
            }
        }
    }

    @Test
    fun `note explains why volume is reduced`() {
        val p = Progression.of(1, Experience.BEGINNER, 31.0)
        assertTrue("首周应说明是适应期", p.note.contains("适应"))
    }

    @Test
    fun `weeks since cycle start is computed correctly`() {
        assertEquals(1, Progression.weekIndexFor(startDate = "2026-12-01", today = "2026-12-01"))
        assertEquals(1, Progression.weekIndexFor("2026-12-01", "2026-12-07"))
        assertEquals(2, Progression.weekIndexFor("2026-12-01", "2026-12-08"))
        assertEquals(3, Progression.weekIndexFor("2026-12-01", "2026-12-15"))
    }
}
