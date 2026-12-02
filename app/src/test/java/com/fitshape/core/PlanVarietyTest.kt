package com.fitshape.core

import com.fitshape.model.ActivityLevel
import com.fitshape.model.Equipment
import com.fitshape.model.Exercise
import com.fitshape.model.Experience
import com.fitshape.model.Gender
import com.fitshape.model.GoalBody
import com.fitshape.model.Pattern
import com.fitshape.model.Profile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 计划多样性：同侧重的两个训练日不能练成一模一样。
 * 用户反馈：清数据后第二天还是练同样的内容。
 */
class PlanVarietyTest {

    private fun ex(id: String, pattern: Pattern, equip: String, muscle: String, diff: Int = 1) =
        Exercise(id = id, name = id, pattern = pattern, primary = listOf(muscle),
            equipment = listOf(equip), difficulty = diff)

    // 每种模式给 5 个候选，接近真实动作库（86 条）的密度；
    // 池太小时随机种子无从发挥，测不出「两天是否重复」
    private val pool: List<Exercise> = Pattern.entries
        .filter { it != Pattern.CARDIO && it != Pattern.MOBILITY }
        .flatMap { p ->
            (1..5).map { i ->
                ex("${p.id}_$i", p, if (i % 2 == 0) "mat" else "bodyweight", muscleFor(p))
            }
        }

    private fun muscleFor(p: Pattern): String = when (p) {
        Pattern.SQUAT, Pattern.LUNGE, Pattern.ISO_LEGS -> "quads"
        Pattern.HINGE -> "glutes"
        Pattern.H_PUSH -> "chest"
        Pattern.H_PULL, Pattern.V_PULL -> "back"
        Pattern.V_PUSH, Pattern.ISO_SHOULDERS -> "shoulders"
        Pattern.ISO_ARMS -> "biceps"
        else -> "core"
    }

    private fun profile(experience: Experience = Experience.BEGINNER) = Profile(
        gender = Gender.MALE,
        age = 30,
        heightCm = 175.0,
        startWeightKg = 80.0,
        bodyFatPct = 25.0,
        activity = ActivityLevel.LIGHT,
        experience = experience,
        weeklyDays = 3,
        goal = GoalBody.M_SLIM,
        equipment = listOf(Equipment.BODYWEIGHT, Equipment.MAT, Equipment.BAND),
        targetWeightKg = 72.0,
    )

    @Test
    fun `consecutive same-focus days are not identical`() {
        val p = profile()
        val t = CalorieMath.target(p, p.startWeightKg)
        val plan = Planner.generate(p, pool, t, seed = 42L, week = 4)
        assertTrue("至少要有 2 个训练日", plan.days.size >= 2)
        val a = plan.days[0].exercises.map { it.exerciseId }.toSet()
        val b = plan.days[1].exercises.map { it.exerciseId }.toSet()
        assertTrue("第 1、2 天不应完全相同", a != b)
        val overlap = a.intersect(b).size.toDouble() / a.size.coerceAtLeast(1)
        assertTrue("重复率应低于 60%，实际 ${(overlap * 100).toInt()}%", overlap < 0.6)
    }

    @Test
    fun `different seeds produce different plans`() {
        val p = profile()
        val t = CalorieMath.target(p, p.startWeightKg)
        val a = Planner.generate(p, pool, t, seed = 1L, week = 4)
        val b = Planner.generate(p, pool, t, seed = 2L, week = 4)
        val idsA = a.days.flatMap { d -> d.exercises.map { it.exerciseId } }.toSet()
        val idsB = b.days.flatMap { d -> d.exercises.map { it.exerciseId } }.toSet()
        assertTrue("换 seed 应换出一批不同动作", idsA != idsB)
    }

    @Test
    fun `adaptation week has fewer sets than build week`() {
        val p = profile()
        val t = CalorieMath.target(p, p.startWeightKg)
        val w1 = Planner.generate(p, pool, t, seed = 7L, week = 1)
        val w6 = Planner.generate(p, pool, t, seed = 7L, week = 6)
        val sets1 = w1.days.flatMap { d -> d.exercises.map { it.sets } }.average()
        val sets6 = w6.days.flatMap { d -> d.exercises.map { it.sets } }.average()
        assertTrue("适应期组数($sets1) 应少于建设期($sets6)", sets1 < sets6)
        assertTrue("第 1 周应标注适应期", w1.days.first().progressionNote.contains("适应"))
    }

    @Test
    fun `plan carries warmup cardio and stretches`() {
        val p = profile()
        val t = CalorieMath.target(p, p.startWeightKg)
        val plan = Planner.generate(p, pool, t, seed = 9L, week = 4)
        plan.days.forEach { d ->
            assertTrue("第 ${d.index + 1} 天缺少热身", d.warmup.isNotEmpty())
            assertTrue("第 ${d.index + 1} 天缺少拉伸", d.stretches.isNotEmpty())
        }
        val cardio = plan.days.mapNotNull { it.cardio }
        assertTrue("减脂期应有有氧处方", cardio.isNotEmpty())
        cardio.forEach {
            assertTrue("有氧时长应 >0", it.minutes > 0)
            assertTrue("有氧必须带速度或阻力参数", it.speedKmh > 0 || it.resistance > 0)
        }
    }

    @Test
    fun `every day explains this week volume`() {
        val p = profile()
        val t = CalorieMath.target(p, p.startWeightKg)
        val plan = Planner.generate(p, pool, t, seed = 11L, week = 2)
        plan.days.forEach {
            assertTrue("每天应说明本周量", it.progressionNote.isNotBlank())
            assertTrue("应记录本周百分比", it.weekVolumePct in 40..100)
        }
    }
}
