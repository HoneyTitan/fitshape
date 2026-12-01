package com.fitshape.core

import com.fitshape.model.PlanDay

/**
 * 生病/疲劳/关节痛时的训练降级建议（用户代言人意见：计划页只有一行灰字，不可操作）。
 * 纯函数，供 UI 按钮直接调用；原则是「宁可少练一次，不要硬撑」。
 */
object FatigueAdaptation {

    enum class State(val label: String) {
        NORMAL("今天状态正常"),
        TIRED("有点累 / 没睡好"),
        SICK("感冒 / 发烧 / 身体不适"),
        JOINT_PAIN("关节疼 / 旧伤不适"),
        REST("今天想休息"),
    }

    fun apply(day: PlanDay, state: State): PlanDay = when (state) {
        State.NORMAL -> day

        State.TIRED -> day.copy(
            exercises = day.exercises.map { it.copy(sets = it.sets.coerceAtMost(2), note = "今天减半，动作标准优先") },
            cardioMin = (day.cardioMin / 2).coerceIn(1, 10),
            note = "状态一般就减半练：2 组也能维持习惯，别为了完成计划硬撑。",
        )

        State.SICK -> day.copy(
            exercises = day.exercises.map { it.copy(sets = it.sets.coerceAtMost(2), note = "恢复期，轻负荷") },
            cardioMin = 0,
            cardioHint = "",
            note = "身体不适时以恢复为先：可以只做拉伸或散步，等症状消失再恢复训练。",
        )

        State.JOINT_PAIN -> day.copy(
            exercises = day.exercises.map { it.copy(sets = it.sets.coerceAtMost(2), note = "避开疼痛角度") },
            cardioMin = 0,
            cardioHint = "",
            note = "关节疼痛不要硬练：换成无痛范围的低负荷动作；持续疼痛请就医或休息。",
        )

        State.REST -> day.copy(
            exercises = emptyList(),
            cardioMin = 0,
            cardioHint = "",
            note = "今天休息。休息也是训练的一部分，明天按原计划继续就好。",
        )
    }
}
