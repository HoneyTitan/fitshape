package com.fitshape.core

/**
 * 健康人文关怀建议（需求7）。
 * 内容来源：org/fitness-revamp/health-content.md（WHO / 中国居民膳食指南2022 / AASM-SRS / CDC / ACR2020 等）。
 * 每条结论先行、1–3 句可操作，带证据级别与免责标记；疾病条目强制 CONSULT_DOCTOR。
 * 全部离线打包，无网络权限。
 */

enum class HealthCategory { SPOT_SHAPING, IMMUNITY, SLEEP, INSOMNIA, DISEASE }
enum class AdviceTone { NEUTRAL, ENCOURAGING, CALM, CAUTION }
enum class EvidenceLevel { GUIDELINE, CONSENSUS, GENERAL, UNVERIFIED }
enum class DisclaimerLevel { NONE, GENERAL, CONSULT_DOCTOR }
enum class HealthSpot { LEGS, WAIST, BACK, ARMS, GLUTES, SHOULDERS }

data class HealthAdvice(
    val id: String,
    val category: HealthCategory,
    val title: String,
    val detail: String,
    val tone: AdviceTone = AdviceTone.NEUTRAL,
    val evidence: EvidenceLevel = EvidenceLevel.GENERAL,
    val source: String,
    val disclaimer: DisclaimerLevel = DisclaimerLevel.GENERAL,
    val spots: List<HealthSpot> = emptyList(),
    val sortOrder: Int = 0,
) {
    val disclaimerText: String? get() = when (disclaimer) {
        DisclaimerLevel.NONE -> null
        DisclaimerLevel.GENERAL -> "一般建议 / 估算，不替代专业诊疗。"
        DisclaimerLevel.CONSULT_DOCTOR -> "涉及疾病或特殊情况，请就医或咨询专业人士后再执行。"
    }
}

data class HealthSection(val category: HealthCategory, val title: String, val items: List<HealthAdvice>)

object HealthContent {

    private val spotShaping = listOf(
        HealthAdvice(
            id = "A0", category = HealthCategory.SPOT_SHAPING,
            title = "局部减脂不成立，但「整体瘦 + 局部练」真的有效",
            detail = "身体不会只减你盯着的那个部位——脂肪是全身调动消耗的。制造整体热量缺口让体脂下降，再针对目标肌群做力量训练，那个部位会变得更紧实、线条更明显。",
            tone = AdviceTone.CALM, evidence = EvidenceLevel.CONSENSUS,
            source = "运动科学共识（机构立场声明未验证）", sortOrder = 0,
        ),
        HealthAdvice(
            id = "A1", category = HealthCategory.SPOT_SHAPING,
            title = "腿想更纤细：全身减脂 + 练大腿小腿",
            detail = "吃：每餐一掌心蛋白、多吃蔬菜，少碰含糖饮料和重盐零食。做：深蹲、箭步蹲、靠墙静蹲、提踵，每周 2–3 次，配合快走或骑车。别信「只瘦腿的动作」，围度下降来自整体体脂下降。",
            evidence = EvidenceLevel.GUIDELINE, source = "WHO、中国居民膳食指南2022、运动科学共识",
            spots = listOf(HealthSpot.LEGS), sortOrder = 1,
        ),
        HealthAdvice(
            id = "A2", category = HealthCategory.SPOT_SHAPING,
            title = "腰围想变小：热量缺口是第一位的",
            detail = "吃：主食换一部分全谷物，控制添加糖与酒精。做：平板支撑、死虫、俄罗斯转体练核心，再加每周 150 分钟以上中等强度有氧。腰围变化主要看整体脂肪减少，核心训练让腹部更紧实。",
            evidence = EvidenceLevel.GUIDELINE, source = "WHO、中国居民膳食指南2022",
            spots = listOf(HealthSpot.WAIST), sortOrder = 2,
        ),
        HealthAdvice(
            id = "A3", category = HealthCategory.SPOT_SHAPING,
            title = "背部线条：多练背，体态也会更好",
            detail = "吃：足量蛋白 + 蔬菜，少油少糖。做：划船、俯身飞鸟、引体向上（可用弹力带辅助）、面拉，每周 2 次以上。背变薄靠减脂，背变挺靠肌肉——两者一起做最有效。",
            evidence = EvidenceLevel.GUIDELINE, source = "WHO、中国居民膳食指南2022",
            spots = listOf(HealthSpot.BACK), sortOrder = 3,
        ),
        HealthAdvice(
            id = "A4", category = HealthCategory.SPOT_SHAPING,
            title = "手臂告别松垮：练肱三头肌 + 全身减脂",
            detail = "吃：每餐有优质蛋白，少吃甜点和含糖饮料。做：臂屈伸、跪姿俯卧撑、哑铃弯举、绳索下压，每周 2–3 次。局部减脂做不到，但肱三头肌练起来后手臂线条会明显紧致。",
            evidence = EvidenceLevel.GUIDELINE, source = "WHO、中国居民膳食指南2022",
            spots = listOf(HealthSpot.ARMS), sortOrder = 4,
        ),
        HealthAdvice(
            id = "A5", category = HealthCategory.SPOT_SHAPING,
            title = "臀部：与其「瘦」，不如练出紧致翘度",
            detail = "吃：保证蛋白和钙（奶 300–500 g/天），少吃高糖零食。做：臀桥、臀推、深蹲、侧卧抬腿、蚌式开合，每周 2–3 次。臀部脂肪不能局部减，但臀肌训练能显著改善形态。",
            evidence = EvidenceLevel.GUIDELINE, source = "WHO、中国居民膳食指南2022",
            spots = listOf(HealthSpot.GLUTES), sortOrder = 5,
        ),
        HealthAdvice(
            id = "A6", category = HealthCategory.SPOT_SHAPING,
            title = "肩部更好看：练三角肌 + 改善圆肩",
            detail = "吃：清淡均衡，少盐少糖，避免重油外卖。做：侧平举、前平举、俯身飞鸟、肩推，配合胸椎伸展改善圆肩，每周 2 次。肩宽厚多是体态和脂肪问题，训练 + 减脂一起改善。",
            evidence = EvidenceLevel.GUIDELINE, source = "WHO、中国居民膳食指南2022",
            spots = listOf(HealthSpot.SHOULDERS), sortOrder = 6,
        ),
    )

    private val immunity = listOf(
        HealthAdvice(id = "B0", category = HealthCategory.IMMUNITY, title = "免疫力没有「神药」，靠的是日常四件事",
            detail = "均衡饮食、规律运动、睡够、保持健康体重，再加上不吸烟、不过量饮酒，比任何单一补品都可靠。长期习惯才是关键。",
            evidence = EvidenceLevel.GUIDELINE, source = "CDC"),
        HealthAdvice(id = "B1", category = HealthCategory.IMMUNITY, title = "吃出抵抗力：多样、天然、少加工",
            detail = "多吃蔬菜水果、全谷物、优质蛋白（鱼/蛋/豆/奶）和健康脂肪，少吃高度加工食品、饱和脂肪、盐和添加糖。不必大量进补维矿——过量反而可能有害，想补请先问医生。",
            evidence = EvidenceLevel.GUIDELINE, source = "CDC、中国居民膳食指南2022"),
        HealthAdvice(id = "B2", category = HealthCategory.IMMUNITY, title = "睡够是免疫力的底座",
            detail = "成人每晚规律睡眠至少 7 小时（AASM/SRS），尽量固定作息。长期睡不够会削弱抵抗力，也让减脂更困难。",
            evidence = EvidenceLevel.GUIDELINE, source = "AASM/SRS、CDC"),
        HealthAdvice(id = "B3", category = HealthCategory.IMMUNITY, title = "规律运动，但别过度",
            detail = "每周 150–300 分钟中等强度有氧 + 每周 2 次以上力量训练（WHO），有助于免疫与代谢健康。循序渐进，突然的高强度过量训练反而可能短期降低抵抗力。",
            tone = AdviceTone.ENCOURAGING, evidence = EvidenceLevel.GUIDELINE, source = "WHO、CDC"),
    )

    private val sleep = listOf(
        HealthAdvice(id = "C1", category = HealthCategory.SLEEP, title = "成人每晚至少 7 小时，规律比「几点睡」更重要",
            detail = "AASM/SRS 建议成人每晚规律睡眠 ≥7 小时；常见建议区间 7–9 小时（一般建议）。固定入睡与起床时间、周末也不大幅补觉，比纠结具体钟点更有用。",
            evidence = EvidenceLevel.GUIDELINE, source = "AASM/SRS"),
        HealthAdvice(id = "C2", category = HealthCategory.SLEEP, title = "可参考窗口：22:00–23:30 入睡，6:30–7:30 起床",
            detail = "这是便于贴合工作和日光的一般建议窗口（未验证存在统一机构硬性标准），核心是把波动控制在 1 小时内并睡够 7 小时。夜班或作息特殊者按自身固定节奏安排即可。",
            evidence = EvidenceLevel.UNVERIFIED, source = "一般睡眠卫生建议（非机构硬性标准）"),
    )

    private val insomnia = listOf(
        HealthAdvice(id = "D1", category = HealthCategory.INSOMNIA, title = "失眠首选认知行为疗法（CBT-I），不是安眠药",
            detail = "床只用来睡觉（不在床上刷手机/办公）；躺约 20 分钟仍清醒就起床，困了再回床；每天固定时间起床，无论前一晚睡了多久。坚持数周通常有效，是国际指南推荐的一线方案。",
            tone = AdviceTone.CALM, evidence = EvidenceLevel.GUIDELINE, source = "AASM 慢性失眠行为治疗临床实践指南"),
        HealthAdvice(id = "D2", category = HealthCategory.INSOMNIA, title = "给大脑一个「要睡了」的信号",
            detail = "睡前一小时远离屏幕、降低光线与噪音，避免咖啡因和酒精；卧室保持凉爽、昏暗、安静。白天晒太阳、规律运动有助于晚上入睡，但睡前避免剧烈运动。",
            tone = AdviceTone.CALM, evidence = EvidenceLevel.GENERAL, source = "AASM / 一般睡眠卫生建议"),
        HealthAdvice(id = "D3", category = HealthCategory.INSOMNIA, title = "这些情况别硬扛，去找医生",
            detail = "如果失眠持续数周并影响白天状态，或伴有明显打鼾/呼吸暂停、情绪低落、心悸等，请及时就医评估。不要自行长期服用安眠药或助眠保健品。",
            tone = AdviceTone.CAUTION, evidence = EvidenceLevel.GUIDELINE, source = "AASM",
            disclaimer = DisclaimerLevel.CONSULT_DOCTOR),
    )

    private val disease = listOf(
        HealthAdvice(id = "E1", category = HealthCategory.DISEASE, title = "高血压：少盐是第一要务",
            detail = "忌口：咸菜、腌制品、加工肉、重口味外卖与高钠零食（WHO 建议钠 <2 g/天，约盐 <5 g）。推荐：蒸煮炖、蔬果全谷、适量优质蛋白；中等强度有氧 + 力量训练，避免憋气用力过猛。降压药遵医嘱。",
            tone = AdviceTone.CAUTION, evidence = EvidenceLevel.GUIDELINE, source = "WHO、中国居民膳食指南2022",
            disclaimer = DisclaimerLevel.CONSULT_DOCTOR),
        HealthAdvice(id = "E2", category = HealthCategory.DISEASE, title = "糖尿病：控糖不等于断碳，重在均衡规律",
            detail = "忌口：含糖饮料、甜点、精制主食过量。推荐：全谷物 + 蔬菜 + 优质蛋白搭配，定时定量；规律有氧与抗阻训练有助血糖管理。具体碳水目标与药物请遵医嘱。",
            tone = AdviceTone.CAUTION, evidence = EvidenceLevel.GUIDELINE, source = "WHO、中国居民膳食指南2022",
            disclaimer = DisclaimerLevel.CONSULT_DOCTOR),
        HealthAdvice(id = "E3", category = HealthCategory.DISEASE, title = "痛风：少酒少糖少内脏，多喝水",
            detail = "忌口：酒精（尤其啤酒）、含糖饮料、动物内脏、部分海鲜、过量红肉。推荐：足量饮水、低脂奶、蔬菜；减脂速度别太快，剧烈运动和脱水可能诱发发作。急性发作请就医。",
            tone = AdviceTone.CAUTION, evidence = EvidenceLevel.GUIDELINE, source = "ACR2020",
            disclaimer = DisclaimerLevel.CONSULT_DOCTOR),
        HealthAdvice(id = "E4", category = HealthCategory.DISEASE, title = "高血脂：少吃坏脂肪，多吃膳食纤维",
            detail = "忌口：油炸食品、肥肉、奶油糕点、过量蛋黄。推荐：燕麦、豆类、蔬菜、深海鱼、坚果；规律有氧有助改善血脂。药物与复查请遵医嘱。",
            tone = AdviceTone.CAUTION, evidence = EvidenceLevel.GENERAL, source = "WHO、中国居民膳食指南2022",
            disclaimer = DisclaimerLevel.CONSULT_DOCTOR),
        HealthAdvice(id = "E5", category = HealthCategory.DISEASE, title = "肾病：蛋白质与电解质要个体化",
            detail = "忌口与推荐需按肾功能分期个体化，不要自行高蛋白饮食或乱补钾、磷。训练强度以不疲劳为宜，定期复查并遵从肾内科医生的饮食处方。",
            tone = AdviceTone.CAUTION, evidence = EvidenceLevel.GENERAL, source = "一般建议（个体化）",
            disclaimer = DisclaimerLevel.CONSULT_DOCTOR),
        HealthAdvice(id = "E6", category = HealthCategory.DISEASE, title = "胃病：规律温和，避免刺激",
            detail = "忌口：过辣、过酸、过烫、酒精、空腹咖啡与熬夜。推荐：定时定量、细嚼慢咽、清淡易消化；训练避开饭后立即进行。持续不适请就医，别自行长期服药。",
            tone = AdviceTone.CAUTION, evidence = EvidenceLevel.GENERAL, source = "一般建议",
            disclaimer = DisclaimerLevel.CONSULT_DOCTOR),
        HealthAdvice(id = "E7", category = HealthCategory.DISEASE, title = "孕期：安全第一，无安全饮酒量",
            detail = "没有任何饮酒量被证明对孕期绝对安全，建议完全避免；咖啡因每日 <200 mg（ACOG/EPA-FDA）。运动以低冲击、中等强度为主，避免仰卧过久与碰撞风险，产检与营养补充遵医嘱。",
            tone = AdviceTone.CAUTION, evidence = EvidenceLevel.GUIDELINE, source = "ACOG、EPA-FDA",
            disclaimer = DisclaimerLevel.CONSULT_DOCTOR),
    )

    val sections: List<HealthSection> = listOf(
        HealthSection(HealthCategory.SPOT_SHAPING, "想瘦某个部位？", spotShaping),
        HealthSection(HealthCategory.IMMUNITY, "提高免疫力", immunity),
        HealthSection(HealthCategory.SLEEP, "什么时间睡更好", sleep),
        HealthSection(HealthCategory.INSOMNIA, "夜间失眠怎么办", insomnia),
        HealthSection(HealthCategory.DISEASE, "疾病 / 状况忌口", disease),
    )

    fun bySpot(spot: HealthSpot): List<HealthAdvice> =
        spotShaping.filter { it.spots.contains(spot) || it.id == "A0" }
}
