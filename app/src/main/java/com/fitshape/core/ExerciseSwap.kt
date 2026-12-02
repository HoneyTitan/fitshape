package com.fitshape.core

import com.fitshape.model.Exercise
import com.fitshape.model.Pattern

/**
 * 动作替换。
 *
 * 用户在计划里看到某个动作做不到（膝痛、肩伤、没器械、就是太吃力）时，
 * 需要能换一个**练同一部位**的动作，而不是被迫跳过这一天。
 *
 * 排序依据（越靠前越合适）：
 * 1. 同动作模式 + 共同主肌群（最接近的替代）
 * 2. 同动作模式
 * 3. 至少共同主肌群
 * 4. 更简单的版本优先（用户换动作通常是因为吃力/疼痛）
 */
object ExerciseSwap {

    fun alternatives(
        current: Exercise,
        pool: List<Exercise>,
        allowed: Set<String>,
        limit: Int = 3,
    ): List<Exercise> {
        if (limit <= 0) return emptyList()
        val usable = pool.filter { e ->
            e.id != current.id && e.pattern != Pattern.CARDIO && e.pattern != Pattern.MOBILITY &&
                e.equipment.all { it in allowed || it == "bodyweight" || it == "none" }
        }
        val scored = usable.map { e ->
            val samePattern = e.pattern == current.pattern
            val shared = e.primary.count { it in current.primary }
            val easier = e.difficulty < current.difficulty
            val score = when {
                samePattern && shared > 0 -> 100 + shared * 10
                samePattern -> 70
                shared > 0 -> 50 + shared * 5
                else -> 0
            } + if (easier) 20 else if (e.difficulty > current.difficulty) -45 else 0
            e to score
        }.filter { it.second > 0 }

        return scored
            // 明确更难的排在最后（换动作通常是「做不动」，不是「想加难度」）
            .sortedWith(
                compareBy<Pair<Exercise, Int>> { if (it.first.difficulty > current.difficulty) 1 else 0 }
                    .thenByDescending { it.second }
                    .thenBy { it.first.id },
            )
            .take(limit)
            .map { it.first }
    }

    private val muscleLabels = mapOf(
        "quads" to "大腿前侧", "hamstrings" to "大腿后侧", "glutes" to "臀部", "calves" to "小腿",
        "chest" to "胸部", "back" to "背部", "lats" to "背阔肌", "shoulders" to "肩部",
        "biceps" to "肱二头肌", "triceps" to "肱三头肌", "forearms" to "前臂", "core" to "核心",
        "full_body" to "全身", "cardio" to "心肺",
    )

    fun muscleLabel(id: String): String = muscleLabels[id] ?: id

    /** 给用户一句话解释为什么这个替换是合理的 */
    fun reasonFor(current: Exercise, alt: Exercise): String {
        val shared = alt.primary.filter { it in current.primary }
        val samePattern = alt.pattern == current.pattern
        val easier = alt.difficulty < current.difficulty
        return buildString {
            when {
                samePattern && shared.isNotEmpty() ->
                    append("同为${current.pattern.label}动作，都练${shared.joinToString("、") { muscleLabel(it) }}")
                samePattern -> append("同为${current.pattern.label}动作")
                shared.isNotEmpty() -> append("都能练到${shared.joinToString("、") { muscleLabel(it) }}")
                else -> append("练同一部位")
            }
            if (easier) append("，难度更低")
            if (alt.equipment.all { it == "bodyweight" || it == "none" }) append("，不需要器械")
        }
    }
}
