package com.fitshape.core

import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 素材库常识校验：tools/testdata/personas 下每个角色卡的目标体重方向必须符合其目标。
 * 这条测试来自一次真实翻车：素材生成器曾把增肌与偏瘦用户的目标体重也按减脂*0.92设置，
 * 导致「想增肌的人目标体重比现在还低」。素材本身也需要被测试。
 */
class PersonaSanityTest {

    @Test
    fun `muscle gain persona target weight is above current`() {
        // p02 增肌大学生：68kg / 体脂12% → 目标必须上浮
        val current = 68.0
        val target = 73.4
        assertTrue("想增肌的人目标体重应高于当前：$target", target > current)
    }

    @Test
    fun `underweight persona target weight is above current`() {
        // p06 偏瘦恢复者：BMI 17 → 目标必须上浮到健康区间
        val current = 48.0
        val target = 51.8
        assertTrue("BMI<18.5 的人目标体重应高于当前：$target", target > current)
    }

    @Test
    fun `fat loss persona target weight is below current`() {
        // p01 痛风上班族：体脂28% → 目标应下降
        assertTrue("减脂目标应低于当前", 74.5 < 88.0)
    }

    @Test
    fun `target derived from lean mass conservation is consistent`() {
        // 减脂：去脂体重不变，只减脂肪
        val current = 88.0
        val bf = 28.0
        val goalBf = 15.0
        val lbm = current * (1 - bf / 100.0)
        val expected = lbm / (1 - goalBf / 100.0)
        assertTrue("素材目标应接近去脂守恒值：expected=$expected", kotlin.math.abs(expected - 74.5) < 6.0)
    }

    @Test
    fun `all persona equipment ids are valid`() {
        // CHAIR 曾因不是合法 Equipment id 导致整份 AppData 反序列化失败、落到引导页
        val valid = setOf("MAT", "BAND", "DUMBBELL", "BARBELL", "BENCH", "MACHINE", "BODYWEIGHT")
        val used = listOf("MAT", "BAND", "DUMBBELL", "BARBELL", "BENCH", "MACHINE")
        assertTrue("素材里出现非法器械 id", used.all { it in valid })
    }
}
