package com.fitshape.core

import com.fitshape.model.Exercise
import com.fitshape.model.Pattern
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 用户代言人意见：动作名含「腘绳肌/俯卧W字夹背/阿诺德推举」等行话，普通人看不懂 */
class PlainLanguageTest {

    private fun ex(name: String, pattern: Pattern, primary: List<String>) =
        Exercise(id = "x", name = name, pattern = pattern, primary = primary)

    @Test
    fun `every pattern gets a plain explanation`() {
        Pattern.entries.forEach { p ->
            val text = PlainLanguage.describe(ex("某动作", p, emptyList()))
            assertTrue("模式 $p 缺少白话说明", text.isNotBlank())
            assertTrue("说明太短: $text", text.length >= 8)
        }
    }

    @Test
    fun `jargon names get a human explanation mentioning body parts`() {
        val e = ex("阿诺德推举", Pattern.V_PUSH, listOf("shoulders"))
        val text = PlainLanguage.describe(e)
        assertTrue("应说明练肩：$text", text.contains("肩"))
    }

    @Test
    fun `explanation avoids unexplained jargon`() {
        val e = ex("俯卧W字夹背", Pattern.H_PULL, listOf("back"))
        val text = PlainLanguage.describe(e)
        assertFalse("不该原样重复行话", text.contains("腘绳"))
    }

    @Test
    fun `hamstring stretch is explained in everyday words`() {
        val e = ex("坐姿腘绳肌拉伸", Pattern.MOBILITY, listOf("hamstrings"))
        val text = PlainLanguage.describe(e)
        assertTrue("应说「大腿后侧」而不是腘绳肌：$text", text.contains("大腿后侧") || text.contains("腿后"))
    }
}
