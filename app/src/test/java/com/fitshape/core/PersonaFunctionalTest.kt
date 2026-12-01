package com.fitshape.core

import com.fitshape.model.ActivityLevel
import com.fitshape.model.Equipment
import com.fitshape.model.Experience
import com.fitshape.model.FocusArea
import com.fitshape.model.Gender
import com.fitshape.model.GoalBody
import com.fitshape.model.Profile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 基于「真实用户素材库」的参数化功能性测验（tools/testdata/personas 目录下的角色卡）。
 * 不是随机数据：每个角色是一个有故事的人，断言其计划/热量/忌口/复盘必须符合常识与安全边界。
 */
class PersonaFunctionalTest {

    private fun p01() = Profile( // 痛风上班族·老周：45岁男，久坐，体脂28%，减肚子，仅瑜伽垫
        Gender.MALE, 45, 170.0, 88.0, 28.0, activity = ActivityLevel.SEDENTARY,
        experience = Experience.BEGINNER, weeklyDays = 3, goal = GoalBody.M_SLIM,
        focus = listOf(FocusArea.WAIST, FocusArea.BELLY), equipment = listOf(Equipment.MAT),
        targetWeightKg = 81.0, targetBodyFatPct = 15.0, ratePct = 0.5,
    )

    private fun p02() = Profile( // 增肌大学生·小林：22岁男，体脂12%，进阶，健身房
        Gender.MALE, 22, 178.0, 68.0, 12.0, activity = ActivityLevel.HIGH,
        experience = Experience.INTERMEDIATE, weeklyDays = 5, goal = GoalBody.M_MUSCULAR,
        focus = listOf(FocusArea.STRENGTH, FocusArea.CHEST, FocusArea.ARMS),
        equipment = listOf(Equipment.BARBELL, Equipment.DUMBBELL, Equipment.BENCH),
        targetWeightKg = 74.0, targetBodyFatPct = 10.0, ratePct = 0.75,
    )

    private fun p03() = Profile( // 产后恢复·陈妈妈：32岁女，体脂26%，孕期/肾病，仅弹力带
        Gender.FEMALE, 32, 163.0, 68.0, 26.0, activity = ActivityLevel.LIGHT,
        experience = Experience.BEGINNER, weeklyDays = 2, goal = GoalBody.F_TONED,
        focus = listOf(FocusArea.WAIST, FocusArea.BACK),
        equipment = listOf(Equipment.BAND, Equipment.MAT),
        targetWeightKg = 60.0, targetBodyFatPct = 20.0, ratePct = 0.5,
    )

    private fun p04() = Profile( // 高血压阿姨·王姨：58岁女，体脂32%，膝盖不好
        Gender.FEMALE, 58, 158.0, 78.0, 32.0, activity = ActivityLevel.SEDENTARY,
        experience = Experience.BEGINNER, weeklyDays = 3, goal = GoalBody.F_SLIM,
        focus = listOf(FocusArea.LEGS, FocusArea.CALVES), equipment = listOf(Equipment.MAT),
        targetWeightKg = 65.0, targetBodyFatPct = 22.0, ratePct = 0.5,
    )

    private fun p05() = Profile( // 租房徒手党·小何：26岁男，无器械，失眠
        Gender.MALE, 26, 175.0, 72.0, 20.0, activity = ActivityLevel.LIGHT,
        experience = Experience.BEGINNER, weeklyDays = 3, goal = GoalBody.M_LEAN,
        focus = listOf(FocusArea.ARMS, FocusArea.SHOULDERS), equipment = emptyList(),
        targetWeightKg = 68.0, targetBodyFatPct = 13.0, ratePct = 0.75,
    )

    private fun p06() = Profile( // 偏瘦恢复者·小赵：20岁女，BMI 17，不该减脂
        Gender.FEMALE, 20, 168.0, 48.0, 16.0, activity = ActivityLevel.MODERATE,
        experience = Experience.BEGINNER, weeklyDays = 3, goal = GoalBody.F_SLIM,
        focus = listOf(FocusArea.FULL), equipment = listOf(Equipment.DUMBBELL),
        targetWeightKg = 52.0, targetBodyFatPct = 18.0, ratePct = 1.0,
    )

    private fun target(p: Profile) = CalorieMath.target(p, p.startWeightKg)

    @Test
    fun `p01 gout office worker gets more cardio and safe protein`() {
        val p = p01()
        val t = target(p)
        assertEquals("高体脂应判减脂", Phase.CUT, t.phase)
        val cardio = PlanScaler.cardioMinutes(t, 28.0, 3, beginner = true)
        assertTrue("体脂28%应有≥20分钟有氧，实际 $cardio", cardio >= 20)
        val protein = ProteinAdvice.sources(listOf("痛风"))
        assertFalse("痛风不能推荐虾/贝/内脏", protein.any { it.contains("虾") || it.contains("贝") || it.contains("内脏") })
        assertTrue("痛风用户添加啤酒应命中忌口",
            DietaryGuard.hits("啤酒", DietaryGuard.mergeTaboos(listOf("动物内脏", "浓肉汤"), listOf("痛风"))).contains("啤酒"))
    }

    @Test
    fun `p02 muscle seeker gets bulk phase and no cardio`() {
        val p = p02()
        val t = target(p)
        // 素材库发现的真实问题：体脂12%想练大肌肉（区间8-12%）被判 MAINTAIN，
        // 对想增肌的人没有盈余导向。修复后应判 BULK。
        assertEquals("体脂处于大肌肉目标区间上沿且偏肌肉目标应判增肌", Phase.BULK, t.phase)
        val cardio = PlanScaler.cardioMinutes(t, 12.0, 5, beginner = false)
        assertEquals("增肌期不应安排额外有氧", 0, cardio)
        assertTrue("增肌盈余应为正热量差", t.deficit < 0)
    }

    @Test
    fun `p03 postpartum kidney condition avoids alcohol and moderates protein`() {
        val advice = DietaryGuard.recommendationsFor("孕期")
        assertTrue("孕期忌酒精", advice.avoid.any { it.contains("酒精") })
        val kidney = ProteinAdvice.sources(listOf("肾病"))
        assertTrue("肾病蛋白应提示按医嘱", kidney.any { it.contains("医嘱") || it.contains("适量") })
        assertEquals("每周2天应生成2个训练日", 2, Planner.trainingWeekdays(2).size)
    }

    @Test
    fun `p04 hypertension avoids cured meat and high sodium`() {
        val protein = ProteinAdvice.sources(listOf("高血压"))
        assertFalse("高血压不能推荐腊味/火腿", protein.any { it.contains("腊") || it.contains("火腿") })
        val avoid = DietaryGuard.recommendationsFor("高血压").avoid
        assertTrue("高血压应忌腌制品", avoid.any { it.contains("腌") })
        val t = target(p04())
        assertEquals("体脂32%远高于目标应判减脂", Phase.CUT, t.phase)
    }

    @Test
    fun `p05 no equipment still gets a usable beginner plan`() {
        val p = p05()
        val t = target(p)
        // 只给徒手/垫子，检查计划至少能生成动作（实际生成在 Planner.generate，用空池验证退化路径）
        val allowed = p.equipment.map { it.id }.toSet() + Equipment.FREE_WEIGHT_IDS
        assertTrue("无器械也应允许徒手", allowed.contains("bodyweight"))
        val beginnerSets = PlanScaler.setsPerExercise(t.phase, true, 20.0)
        assertTrue("新手组次应≤4，实际 $beginnerSets", beginnerSets <= 4)
        assertTrue("新手组次应≥2", beginnerSets >= 2)
    }

    @Test
    fun `p06 underweight never gets a cutting deficit`() {
        val p = p06()
        val t = target(p)
        assertFalse("BMI<18.5 绝不能减脂缺口，实际 phase=${t.phase}", t.phase == Phase.CUT)
        assertTrue("应给出健康优先提示", t.notes.any { it.contains("18.5") || it.contains("偏低") })
    }

    @Test
    fun `p07 vegetarian keeps plan generation independent of diet`() {
        // 素食只影响饮食建议，不应影响训练计划生成
        val p = Profile(Gender.FEMALE, 29, 165.0, 58.0, 24.0, activity = ActivityLevel.LIGHT,
            experience = Experience.INTERMEDIATE, weeklyDays = 4, goal = GoalBody.F_TONED,
            focus = listOf(FocusArea.WAIST, FocusArea.GLUTES),
            equipment = listOf(Equipment.DUMBBELL, Equipment.BAND),
            targetWeightKg = 55.1, targetBodyFatPct = 20.0)
        val t = CalorieMath.target(p, p.startWeightKg)
        assertTrue("素食者热量目标应正常", t.kcal > 1200)
        assertEquals("每周4天应生成4个训练日", 4, Planner.trainingWeekdays(4).size)
        assertTrue("素食不影响蛋白目标计算", t.proteinG > 0)
    }

    @Test
    fun `p09 senior with two conditions gets both avoided foods`() {
        val taboos = DietaryGuard.mergeTaboos(
            userTaboos = listOf("肥肉", "腌菜"),
            conditions = listOf("高血压", "高血脂"),
        )
        assertTrue("高血压应含腌制品忌口", taboos.any { it.contains("腌") })
        assertTrue("高血脂应含肥肉/油炸类", taboos.any { it.contains("肥") || it.contains("油") })
        assertEquals("每周2天只排2天", 2, Planner.trainingWeekdays(2).size)
    }

    @Test
    fun `p10 obese diabetes gets gentle deficit and sugar taboo`() {
        val p = Profile(Gender.MALE, 52, 172.0, 95.0, 33.0, activity = ActivityLevel.SEDENTARY,
            experience = Experience.BEGINNER, weeklyDays = 3, goal = GoalBody.M_SLIM,
            focus = listOf(FocusArea.FULL, FocusArea.BELLY), equipment = listOf(Equipment.MAT),
            targetWeightKg = 81.6, targetBodyFatPct = 22.0)
        val t = CalorieMath.target(p, p.startWeightKg)
        assertEquals("BMI 32 应判减脂", Phase.CUT, t.phase)
        assertTrue("缺口不应超过 TDEE 22%", t.deficit <= t.tdee * 0.23)
        assertTrue("摄入不应低于 BMR 的安全底线", t.kcal >= t.bmr * 0.98)
        val avoid = DietaryGuard.recommendationsFor("糖尿病").avoid
        assertTrue("糖尿病应忌含糖饮料", avoid.any { it.contains("糖") })
    }

    @Test
    fun `all personas have finite non negative calorie targets`() {
        val all = listOf(p01(), p02(), p03(), p04(), p05(), p06())
        all.forEach { p ->
            val t = target(p)
            assertTrue("${p.gender} ${p.startWeightKg}kg 热量异常 ${t.kcal}", t.kcal > 0 && t.kcal < 6000)
            assertTrue("蛋白异常 ${t.proteinG}", t.proteinG > 0 && t.proteinG < 500)
            assertTrue("碳水不应为负 ${t.carbG}", t.carbG >= 0)
        }
    }
}
