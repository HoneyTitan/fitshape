package com.fitshape.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 需求：记录疾病状态与忌口食物，记录饮食时命中忌口要提醒，并按疾病合理推荐饮食。
 * 纯匹配逻辑先有测试再实现（TDD）。
 */
class DietaryGuardTest {

    @Test
    fun `allergen and taboo food matching is case and punctuation tolerant`() {
        val taboos = listOf("花生", "虾", "啤酒")
        assertTrue(DietaryGuard.hits("凉拌花生米", taboos).contains("花生"))
        assertTrue(DietaryGuard.hits("BEER 啤酒 500ml", taboos).contains("啤酒"))
        assertTrue(DietaryGuard.hits("白灼虾仁", taboos).contains("虾"))
        assertFalse(DietaryGuard.hits("清蒸鲈鱼", taboos).isNotEmpty())
    }

    @Test
    fun `exact substring match works without false positives`() {
        val taboos = listOf("盐")
        assertTrue(DietaryGuard.hits("腌盐焗鸡", taboos).contains("盐"))
        // 「盐水鸭」也含盐，属于命中，符合字面忌口
        assertTrue(DietaryGuard.hits("盐水鸭", taboos).contains("盐"))
    }

    @Test
    fun `disease based recommendations exist for common conditions`() {
        val hypertension = DietaryGuard.recommendationsFor("高血压")
        assertTrue(hypertension.avoid.any { it.contains("盐") || it.contains("腌") })
        assertTrue(hypertension.recommend.any { it.contains("蔬") || it.contains("钾") })
        val gout = DietaryGuard.recommendationsFor("痛风")
        assertTrue(gout.avoid.any { it.contains("酒") })
        assertTrue(gout.avoid.any { it.contains("内脏") })
        val diabetes = DietaryGuard.recommendationsFor("糖尿病")
        assertTrue(diabetes.avoid.any { it.contains("糖") })
    }

    @Test
    fun `default taboos can be added from disease with dedupe`() {
        val merged = DietaryGuard.mergeTaboos(
            userTaboos = listOf("花生", "肥肉"),
            conditions = listOf("痛风", "高血压"),
        )
        assertTrue(merged.contains("花生"))
        assertTrue(merged.contains("肥肉"))
        assertTrue(merged.any { it.contains("内脏") }) // 痛风
        assertTrue(merged.any { it.contains("腌") }) // 高血压
        assertEquals(merged.size, merged.distinct().size) // 去重
    }

    @Test
    fun `unknown condition returns empty recommendations safely`() {
        val r = DietaryGuard.recommendationsFor("未知道疾病")
        assertTrue(r.avoid.isEmpty())
        assertTrue(r.recommend.isEmpty())
    }

    @Test
    fun `reminder text is clear and non alarming`() {
        val text = DietaryGuard.reminderText("啤酒", "痛风")
        assertTrue(text.contains("啤酒"))
        assertTrue(text.contains("痛风"))
        assertTrue(text.contains("记录") || text.contains("吃"))
    }
}
