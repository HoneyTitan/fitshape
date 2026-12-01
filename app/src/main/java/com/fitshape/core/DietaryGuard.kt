package com.fitshape.core

/**
 * 饮食风控（需求：疾病忌口记录 + 误食提醒 + 按疾病推荐饮食）。
 * 纯函数、无 Android 依赖，便于单测；所有内容为一般科普，不构成诊疗方案。
 */
object DietaryGuard {

    data class Recommendation(val avoid: List<String>, val recommend: List<String>, val note: String = "")

    /** 疾病 → 忌口/推荐（与 HealthContent 的疾病条目同源，这里给出可执行的食物关键词） */
    private val CONDITION_RULES = mapOf(
        "高血压" to Recommendation(
            avoid = listOf("腌", "咸菜", "腊", "火腿", "方便面", "薯片", "重盐", "盐焗"),
            recommend = listOf("蔬果", "全谷物", "钾", "低脂奶", "蒸煮"),
            note = "少盐是第一要务；具体限额请遵医嘱。",
        ),
        "糖尿病" to Recommendation(
            avoid = listOf("含糖饮料", "奶茶", "蛋糕", "甜点", "糖果", "精制主食过量"),
            recommend = listOf("全谷物", "蔬菜", "优质蛋白", "定时定量"),
            note = "控糖不等于断碳，重在均衡与规律；血糖目标请遵医嘱。",
        ),
        "痛风" to Recommendation(
            avoid = listOf("啤酒", "白酒", "动物内脏", "贝类", "浓肉汤", "过量红肉", "含糖饮料"),
            recommend = listOf("足量饮水", "低脂奶", "蔬菜"),
            note = "少酒少糖少内脏，多喝水；急性发作请就医。",
        ),
        "高血脂" to Recommendation(
            avoid = listOf("油炸", "肥肉", "奶油", "动物油", "过量蛋黄"),
            recommend = listOf("燕麦", "豆类", "蔬菜", "深海鱼", "坚果"),
            note = "少吃坏脂肪，多吃膳食纤维；药物与复查请遵医嘱。",
        ),
        "肾病" to Recommendation(
            avoid = listOf("高蛋白", "杨桃", "浓汤", "加工肉", "高钾食物（未遵医嘱时）"),
            recommend = listOf("优质低蛋白", "蔬菜", "充足热量"),
            note = "蛋白质与电解质需个体化，请遵从肾内科饮食处方。",
        ),
        "胃病" to Recommendation(
            avoid = listOf("过辣", "过酸", "过烫", "酒精", "空腹咖啡", "油炸"),
            recommend = listOf("清淡易消化", "定时定量", "细嚼慢咽"),
            note = "训练避开饭后立即进行；持续不适请就医。",
        ),
        "孕期" to Recommendation(
            avoid = listOf("酒精", "生食", "未灭菌乳", "高汞鱼类", "过量咖啡因"),
            recommend = listOf("叶酸", "铁", "钙", "低汞鱼", "蔬果全谷"),
            note = "无安全饮酒量；咖啡因每日 <200 mg，产检与营养补充遵医嘱。",
        ),
    )

    fun knownConditions(): List<String> = CONDITION_RULES.keys.toList().sorted()

    /** 按疾病取推荐；未知疾病返回空（安全兜底） */
    fun recommendationsFor(condition: String): Recommendation =
        CONDITION_RULES[condition.trim()] ?: Recommendation(emptyList(), emptyList())

    /** 命中哪些忌口词（大小写/空白无关；短语按子串匹配） */
    fun hits(foodName: String, taboos: List<String>): List<String> {
        val name = foodName.trim().lowercase()
        return taboos.map { it.trim() }.filter { it.isNotEmpty() && name.contains(it.lowercase()) }.distinct()
    }

    /**
     * 用户自填忌口 + 疾病默认忌口合并去重。
     * 疾病默认词取 recommendations.avoid，但过滤掉「精制主食过量」这类不可直接匹配的短语，
     * 保留可匹配的关键词（如「腌」「盐焗」「啤酒」「动物内脏」）。
     */
    fun mergeTaboos(userTaboos: List<String>, conditions: List<String>): List<String> {
        val out = userTaboos.map { it.trim() }.filter { it.isNotEmpty() }.toMutableList()
        conditions.forEach { c ->
            recommendationsFor(c).avoid.forEach { word ->
                val key = when {
                    word.contains("过量") -> word.removeSuffix("过量")
                    else -> word
                }
                if (key.isNotBlank() && !out.any { it.equals(key, ignoreCase = true) }) out += key
            }
        }
        return out.distinct()
    }

    /** 提醒文案：明确但不可怕 */
    fun reminderText(hit: String, condition: String): String {
        val why = if (condition.isNotBlank()) "你记录的「$condition」需要注意" else "这是你标记的忌口"
        return "$why：$hit。仍然要记录吗？你可以改份量、换一样，或取消本次记录。"
    }
}
