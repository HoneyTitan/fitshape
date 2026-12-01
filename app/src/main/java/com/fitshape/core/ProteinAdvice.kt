package com.fitshape.core

/**
 * 按疾病给出安全的蛋白来源建议（用户代言人指出的安全隐患：痛风忌海鲜、肾病限蛋白）。
 * 纯函数，供每日复盘文案使用；不构成诊疗方案。
 */
object ProteinAdvice {

    /** 返回 2–3 个安全蛋白来源短语，可直接拼进复盘文案 */
    fun sources(conditions: List<String>): List<String> {
        if (conditions.isEmpty()) return listOf("鸡胸", "鸡蛋", "无糖希腊酸奶")
        val out = mutableListOf<String>()
        if ("痛风" in conditions) {
            out += "鸡蛋"
            out += "低脂奶"
            out += "鸡胸（适量）"
        } else if ("肾病" in conditions) {
            out += "优质蛋白（按医嘱适量）"
            out += "鸡蛋"
        } else {
            out += "鸡胸"
            out += "鸡蛋"
            if ("高血脂" in conditions || "高血压" in conditions) out += "鱼/豆制品"
            else out += "无糖希腊酸奶"
        }
        // 高血压/肾病避开加工肉；这里列出的本身都不含腊味/火腿
        return out.distinct()
    }

    /** 复盘用的一句完整建议 */
    fun sentence(conditions: List<String>): String = "晚餐补一份${sources(conditions).joinToString(" / ")}"
}
