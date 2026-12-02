package com.fitshape.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WarmupCoolDownTest {

    @Test
    fun `every focus has warmup and cooldown`() {
        for (f in DayFocus.entries) {
            val w = Warmup.forFocus(f)
            val c = CoolDown.forFocus(f)
            assertTrue("$f 热身不能为空", w.isNotEmpty())
            assertTrue("$f 拉伸不能为空", c.isNotEmpty())
        }
    }

    @Test
    fun `warmup lasts about five minutes`() {
        for (f in DayFocus.entries) {
            val total = Warmup.forFocus(f).sumOf { it.seconds }
            assertTrue("$f 热身总时长 ${total}s 应在 240–420s", total in 240..420)
        }
    }

    @Test
    fun `cooldown lasts about five minutes`() {
        for (f in DayFocus.entries) {
            val total = CoolDown.forFocus(f).sumOf { it.seconds }
            assertTrue("$f 拉伸总时长 ${total}s 应在 240–420s", total in 240..420)
        }
    }

    @Test
    fun `lower body warmup differs from upper body`() {
        val lower = Warmup.forFocus(DayFocus.LOWER).map { it.name }
        val upper = Warmup.forFocus(DayFocus.UPPER).map { it.name }
        assertNotEquals("下肢与上肢热身不应完全相同", lower, upper)
    }

    @Test
    fun `every movement explains how to do it`() {
        for (f in DayFocus.entries) {
            (Warmup.forFocus(f) + CoolDown.forFocus(f)).forEach {
                assertTrue("「${it.name}」缺少做法说明", it.howTo.length >= 8)
            }
        }
    }

    @Test
    fun `warmup is dynamic not static hold`() {
        // 练前应为动态活动，静态保持留给练后
        val w = Warmup.forFocus(DayFocus.FULL)
        assertTrue("热身里应出现动作性描述", w.any { it.isDynamic })
    }
}
