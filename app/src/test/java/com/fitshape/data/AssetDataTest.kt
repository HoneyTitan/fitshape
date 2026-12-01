package com.fitshape.data

import com.fitshape.core.CalorieMath
import com.fitshape.core.Planner
import com.fitshape.model.ActivityLevel
import com.fitshape.model.Equipment
import com.fitshape.model.Exercise
import com.fitshape.model.Experience
import com.fitshape.model.FocusArea
import com.fitshape.model.Food
import com.fitshape.model.Gender
import com.fitshape.model.GoalBody
import com.fitshape.model.Profile
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * 用真实 assets 做回归：曾经因为 Pattern 枚举没有 @SerialName 导致动作库静默解析为空，
 * 计划生成出 0 个动作。这个测试确保数据结构与枚举映射始终一致。
 */
class AssetDataTest {

    private val json = Json { ignoreUnknownKeys = true }
    private val dataDir = File("src/main/assets/data")

    private fun exercises(): List<Exercise> {
        val obj = json.parseToJsonElement(File(dataDir, "exercises.json").readText()).jsonObject
        return obj["exercises"]!!.jsonArray.map { json.decodeFromJsonElement<Exercise>(it) }
    }

    private fun foods(): List<Food> {
        val obj = json.parseToJsonElement(File(dataDir, "foods.json").readText()).jsonObject
        return obj["foods"]!!.jsonArray.map { json.decodeFromJsonElement<Food>(it) }
    }

    @Test
    fun exercises_decode_with_all_fields() {
        val list = exercises()
        assertTrue("动作库只有 ${list.size} 条", list.size >= 80)
        assertEquals(list.size, list.map { it.id }.distinct().size)
        list.forEach { e ->
            assertTrue("${e.id} 没有主肌群", e.primary.isNotEmpty())
            assertTrue("${e.id} MET 异常 ${e.met}", e.met in 1.0..14.0)
            assertEquals("${e.id} 提示数量", 2, e.cues.size)
        }
    }

    @Test
    fun foods_decode_and_macros_are_consistent() {
        val list = foods()
        assertTrue("食物库只有 ${list.size} 条", list.size >= 80)
        list.forEach { f ->
            assertTrue("${f.id} 热量异常", f.kcal > 0)
            if (f.id == "beer") return@forEach // 酒精热量不体现在三大营养素里
            val macro = 4 * f.protein + 4 * f.carb + 9 * f.fat
            val tolerance = maxOf(12.0, f.kcal * 0.20)
            assertTrue("${f.id} 宏量与热量差太多：$macro vs ${f.kcal}", kotlin.math.abs(macro - f.kcal) <= tolerance)
        }
    }

    @Test
    fun every_pattern_has_a_bodyweight_option() {
        val list = exercises()
        val bodyweight = list.filter { Planner.isUsable(it, setOf("bodyweight")) }
        com.fitshape.model.Pattern.entries.forEach { p ->
            assertTrue("$p 没有无器械动作", bodyweight.any { it.pattern == p })
        }
    }

    @Test
    fun real_pool_produces_non_empty_plan_for_bodyweight_user() {
        val pool = exercises()
        val profile = Profile(
            gender = Gender.MALE,
            age = 28,
            heightCm = 175.0,
            startWeightKg = 78.0,
            bodyFatPct = 21.0,
            activity = ActivityLevel.LIGHT,
            experience = Experience.BEGINNER,
            weeklyDays = 3,
            goal = GoalBody.M_ATHLETIC,
            focus = listOf(FocusArea.FULL),
            equipment = listOf(Equipment.BODYWEIGHT, Equipment.MAT),
            targetWeightKg = 72.0,
            targetBodyFatPct = 14.0,
            ratePct = 0.75,
            createdAt = 123L,
        )
        val target = CalorieMath.target(profile, profile.startWeightKg)
        val plan = Planner.generate(profile, pool, target, seed = 99L)
        assertEquals(3, plan.days.size)
        plan.days.forEach { day ->
            assertTrue("${day.title} 动作数为 ${day.exercises.size}", day.exercises.size >= 3)
            day.exercises.forEach { p ->
                assertTrue("未知动作 ${p.exerciseId}", pool.any { it.id == p.exerciseId })
            }
        }
    }
}
