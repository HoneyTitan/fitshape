package com.fitshape.core

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 蛋白推荐不能与用户疾病冲突（用户代言人指出的安全隐患） */
class ProteinAdviceTest {

    @Test
    fun `gout patient is not advised shrimp or organ meat`() {
        val advice = ProteinAdvice.sources(listOf("痛风"))
        assertFalse(advice.any { it.contains("虾") || it.contains("贝") || it.contains("内脏") })
        assertTrue(advice.any { it.contains("低脂奶") || it.contains("蛋") || it.contains("鸡胸") })
    }

    @Test
    fun `kidney disease gets moderated protein advice`() {
        val advice = ProteinAdvice.sources(listOf("肾病"))
        assertTrue(advice.any { it.contains("医嘱") || it.contains("适量") })
    }

    @Test
    fun `hypertension advice avoids cured meat`() {
        val advice = ProteinAdvice.sources(listOf("高血压"))
        assertFalse(advice.any { it.contains("腊") || it.contains("火腿") })
    }

    @Test
    fun `default advice is sensible`() {
        val advice = ProteinAdvice.sources(emptyList())
        assertTrue(advice.isNotEmpty())
        assertTrue(advice.any { it.contains("鸡胸") || it.contains("蛋") || it.contains("酸奶") })
    }
}
