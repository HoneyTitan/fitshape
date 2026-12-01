package com.fitshape.core

import com.fitshape.model.Exercise
import com.fitshape.model.Pattern

/**
 * 把动作名/术语翻成人话（用户代言人意见：普通人看不懂「腘绳肌」「俯卧W字夹背」）。
 * 按动作模式 + 目标肌群给出「练哪里、怎么动」，不改动作库数据，覆盖全部动作。
 */
object PlainLanguage {

    /** 目标肌群的专业词 → 人话 */
    private val MUSCLE = mapOf(
        "quads" to "大腿前侧",
        "hamstrings" to "大腿后侧",
        "glutes" to "臀部",
        "calves" to "小腿",
        "chest" to "胸部",
        "back" to "背部",
        "lats" to "背部两侧",
        "shoulders" to "肩膀",
        "biceps" to "手臂前侧",
        "triceps" to "手臂后侧",
        "core" to "腹部核心",
        "traps" to "斜方肌（脖子两侧）",
        "full_body" to "全身",
        "cardio" to "心肺",
    )

    private fun muscleWords(primary: List<String>): String =
        primary.mapNotNull { MUSCLE[it] }.distinct().joinToString("、")

    /** 按动作模式给「怎么做」的白话提示 */
    private fun howTo(p: Pattern): String = when (p) {
        Pattern.SQUAT -> "像坐下再站起来，膝盖跟着脚尖方向"
        Pattern.HINGE -> "像弯腰把地上的东西提起来，屁股往后推"
        Pattern.LUNGE -> "一条腿向前迈一步再蹲下，两边轮着来"
        Pattern.H_PUSH -> "双手往前推，像把门推开"
        Pattern.V_PUSH -> "双手把重量往头顶上方推"
        Pattern.H_PULL -> "双手把重量往身体拉，肩胛骨往后夹"
        Pattern.V_PULL -> "把身体往上拉，或把横杆往下拉到胸前"
        Pattern.CORE -> "保持腰背平直、肚子收紧，不要塌腰"
        Pattern.ISO_ARMS -> "手肘固定，只用手臂屈伸"
        Pattern.ISO_SHOULDERS -> "手臂向两侧抬起，不要耸肩"
        Pattern.ISO_LEGS -> "固定上半身，只让腿或臀发力"
        Pattern.CARDIO -> "保持能说话、不能唱歌的强度"
        Pattern.MOBILITY -> "慢慢拉伸到有轻微牵拉感，不要弹震"
    }

    /**
     * 一句话说明：练哪里 + 怎么做。例：「练肩；双手把重量往头顶上方推」
     */
    fun describe(e: Exercise): String {
        val where = muscleWords(e.primary)
        val how = howTo(e.pattern)
        return if (where.isNotBlank()) "练$where；$how" else how
    }

    /** 简短版：只说练哪里（列表里用，省空间） */
    fun targetText(e: Exercise): String {
        val where = muscleWords(e.primary)
        return if (where.isNotBlank()) "练$where" else e.pattern.label
    }
}
