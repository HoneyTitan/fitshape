package com.fitshape.core

import com.fitshape.model.Exercise
import com.fitshape.model.Pattern
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 动作替换：因为身体原因（关节痛、做不了某个动作）换一个练同一部位的动作。
 */
class ExerciseSwapTest {

    private fun ex(
        id: String,
        name: String,
        pattern: Pattern,
        primary: List<String>,
        equipment: List<String>,
        difficulty: Int = 2,
    ) = Exercise(
        id = id,
        name = name,
        pattern = pattern,
        primary = primary,
        equipment = equipment,
        difficulty = difficulty,
    )

    private val pool = listOf(
        ex("squat_bw", "徒手深蹲", Pattern.SQUAT, listOf("股四头肌", "臀大肌"), listOf("bodyweight")),
        ex("squat_db", "哑铃高脚杯深蹲", Pattern.SQUAT, listOf("股四头肌", "臀大肌"), listOf("dumbbell")),
        ex("lunge_bw", "徒手弓步", Pattern.LUNGE, listOf("股四头肌", "臀大肌"), listOf("bodyweight")),
        ex("bridge", "臀桥", Pattern.HINGE, listOf("臀大肌", "腘绳肌"), listOf("mat")),
        ex("leg_ext", "腿屈伸", Pattern.ISO_LEGS, listOf("股四头肌"), listOf("machine")),
        ex("push_bw", "跪姿俯卧撑", Pattern.H_PUSH, listOf("胸大肌", "肱三头肌"), listOf("bodyweight")),
        ex("push_db", "哑铃卧推", Pattern.H_PUSH, listOf("胸大肌", "肱三头肌"), listOf("dumbbell")),
        ex("row_towel", "门框毛巾下拉", Pattern.V_PULL, listOf("背阔肌", "肱二头肌"), listOf("bodyweight")),
        ex("curl", "哑铃弯举", Pattern.ISO_ARMS, listOf("肱二头肌"), listOf("dumbbell")),
    )

    @Test
    fun `suggests alternatives that train the same primary muscle`() {
        val current = pool.first { it.id == "squat_bw" }
        val alts = ExerciseSwap.alternatives(current, pool, allowed = setOf("bodyweight", "mat"))
        assertTrue("应该给出替代动作", alts.isNotEmpty())
        alts.forEach {
            assertTrue(
                "「${it.name}」必须练到同一主肌群",
                it.primary.any { m -> m in current.primary },
            )
        }
    }

    @Test
    fun `never suggests the same exercise`() {
        val current = pool.first { it.id == "squat_bw" }
        val alts = ExerciseSwap.alternatives(
            current, pool,
            allowed = setOf("bodyweight", "dumbbell", "mat", "machine", "barbell"),
        )
        assertFalse("不能把自己当替代方案", alts.any { it.id == current.id })
    }

    @Test
    fun `respects available equipment`() {
        val current = pool.first { it.id == "squat_bw" }
        val onlyBodyweight = ExerciseSwap.alternatives(current, pool, allowed = setOf("bodyweight", "mat"))
        assertFalse(
            "没有器械时不能推荐哑铃/器械动作",
            onlyBodyweight.any { it.equipment.any { e -> e !in setOf("bodyweight", "mat") } },
        )
    }

    @Test
    fun `prefers same movement pattern over merely same muscle`() {
        val current = pool.first { it.id == "squat_bw" }
        val alts = ExerciseSwap.alternatives(current, pool, allowed = setOf("bodyweight", "dumbbell", "mat"))
        assertTrue("同模式（深蹲）应排在前面", alts.first().pattern == Pattern.SQUAT)
    }

    @Test
    fun `easier option is marked when current is hard to do`() {
        val current = ex(
            "squat_barbell", "杠铃深蹲", Pattern.SQUAT,
            listOf("股四头肌", "臀大肌"), listOf("barbell"), difficulty = 3,
        )
        val alts = ExerciseSwap.alternatives(current, pool, allowed = setOf("bodyweight", "mat"))
        assertTrue("应能给出更简单版本", alts.any { it.difficulty < current.difficulty })
    }

    @Test
    fun `limit is respected`() {
        val current = pool.first { it.id == "squat_bw" }
        val alts = ExerciseSwap.alternatives(
            current, pool,
            allowed = setOf("bodyweight", "dumbbell", "mat"), limit = 2,
        )
        assertTrue("最多给 2 个", alts.size <= 2)
    }

    @Test
    fun `empty pool yields empty result`() {
        val current = pool.first()
        assertTrue(ExerciseSwap.alternatives(current, emptyList(), allowed = setOf("bodyweight")).isEmpty())
    }

    @Test
    fun `reason explains why this is a valid swap`() {
        val current = pool.first { it.id == "squat_bw" }
        val alts = ExerciseSwap.alternatives(current, pool, allowed = setOf("bodyweight", "dumbbell", "mat"))
        assertEquals("应带替换理由", true, ExerciseSwap.reasonFor(current, alts.first()).isNotBlank())
    }
}
