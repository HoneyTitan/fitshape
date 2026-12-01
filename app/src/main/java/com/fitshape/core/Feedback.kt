package com.fitshape.core

import kotlin.math.abs
import kotlin.math.roundToInt

enum class CheckStatus { GOOD, WARN, BAD, INFO }

data class ReviewItem(val title: String, val status: CheckStatus, val detail: String)

data class DailyReview(
    val score: Int,
    val headline: String,
    val subline: String,
    val items: List<ReviewItem>,
    val tomorrow: String,
    val status: CheckStatus,
    val overKcal: Double,
    val proteinGap: Double,
)

/**
 * 每日复盘：把「吃了多少 / 练了多少 / 体重怎么走」翻译成一句结论 + 可执行建议。
 * 刻意只给 3 条以内重点，避免变成数据面板。
 */
object Review {

    fun daily(
        target: EnergyTarget,
        intakeKcal: Double,
        proteinG: Double,
        burnedKcal: Double,
        trainedMinutes: Int,
        isTrainingDay: Boolean,
        slopeKgPerWeek: Double?,
        logDays: Int,
        workoutDone: Boolean = trainedMinutes >= 15,
        conditions: List<String> = emptyList(),
    ): DailyReview {
        val budget = target.budgetWithBurn(burnedKcal)
        val items = mutableListOf<ReviewItem>()
        var score = 100.0
        val over = intakeKcal - budget
        var proteinGap = 0.0

        // 1) 热量
        val noFoodLog = intakeKcal <= 0.0
        if (noFoodLog) {
            items += ReviewItem("热量摄入", CheckStatus.WARN, "还没有记录饮食，先把吃了什么记下来，否则无法判断是否达标")
            score -= 5
        } else {
            val ratio = intakeKcal / budget
            when {
                ratio > 1.10 -> {
                    score -= 28
                    items += ReviewItem(
                        "热量摄入", CheckStatus.BAD,
                        "比预算多 ${over.roundToInt()} kcal（+${((ratio - 1) * 100).roundToInt()}%），明天我们把它匀回来就好"
                    )
                }
                ratio > 1.07 -> {
                    score -= 12
                    items += ReviewItem("热量摄入", CheckStatus.WARN, "略超预算 ${over.roundToInt()} kcal，还在容差内，明天收一点即可")
                }
                ratio >= 0.93 -> items += ReviewItem(
                    "热量摄入", CheckStatus.GOOD, "在预算内，还剩 ${(budget - intakeKcal).roundToInt()} kcal"
                )
                ratio >= 0.70 -> {
                    score -= 8
                    items += ReviewItem(
                        "热量摄入", CheckStatus.WARN,
                        "比预算低 ${(budget - intakeKcal).roundToInt()} kcal，偶尔可以，长期会掉肌肉"
                    )
                }
                else -> {
                    score -= 22
                    items += ReviewItem(
                        "热量摄入", CheckStatus.BAD,
                        "吃得过少（仅为预算的 ${(ratio * 100).roundToInt()}%），会降低代谢并增加暴食风险"
                    )
                }
            }
        }

        // 2) 蛋白质
        if (intakeKcal > 0.0) {
            proteinGap = (target.proteinG - proteinG).coerceAtLeast(0.0)
            val pr = if (target.proteinG > 0) proteinG / target.proteinG else 1.0
            when {
                pr >= 0.90 -> items += ReviewItem(
                    "蛋白质", CheckStatus.GOOD, "${proteinG.roundToInt()} / ${target.proteinG.roundToInt()} g，足够保住肌肉"
                )
                pr >= 0.75 -> {
                    score -= 6
                    items += ReviewItem(
                        "蛋白质", CheckStatus.WARN, "还差 ${proteinGap.roundToInt()} g，${ProteinAdvice.sentence(conditions)}"
                    )
                }
                else -> {
                    score -= 14
                    items += ReviewItem(
                        "蛋白质", CheckStatus.BAD, "只有 ${proteinG.roundToInt()} g，缺 ${proteinGap.roundToInt()} g，减脂期容易掉肌肉"
                    )
                }
            }
        }

        // 3) 训练
        if (workoutDone) {
            items += ReviewItem(
                "训练", CheckStatus.GOOD,
                if (trainedMinutes > 0) "完成 ${trainedMinutes} 分钟，估算消耗 ${burnedKcal.roundToInt()} kcal"
                else "完成了计划中的训练，估算消耗 ${burnedKcal.roundToInt()} kcal"
            )
        } else if (isTrainingDay) {
            score -= 20
            items += ReviewItem("训练", CheckStatus.BAD, "今天是训练日，但没有完成计划中的训练")
        } else {
            items += ReviewItem("训练", CheckStatus.INFO, "今天是安排好的休息日，散步 20 分钟就够")
        }

        // 4) 体重趋势
        val expected = target.weeklyChangeKg
        if (slopeKgPerWeek == null || logDays < 4) {
            items += ReviewItem(
                "体重趋势", CheckStatus.INFO,
                "还需要 ${(4 - logDays).coerceAtLeast(1)} 天晨起体重记录才能判断趋势"
            )
        } else {
            when (target.phase) {
                Phase.CUT -> when {
                    slopeKgPerWeek > -0.10 -> {
                        score -= 12
                        items += ReviewItem(
                            "体重趋势", CheckStatus.WARN,
                            "近 ${logDays} 天基本没掉（${fmt(slopeKgPerWeek)} kg/周），先确认是否记录漏了油和饮料"
                        )
                    }
                    slopeKgPerWeek < expected * 1.6 -> {
                        score -= 10
                        items += ReviewItem(
                            "体重趋势", CheckStatus.WARN,
                            "掉得偏快（${fmt(slopeKgPerWeek)} kg/周），建议把热量加回 150–200 kcal，优先补碳水"
                        )
                    }
                    else -> items += ReviewItem(
                        "体重趋势", CheckStatus.GOOD, "${fmt(slopeKgPerWeek)} kg/周，接近计划的 ${fmt(expected)} kg/周"
                    )
                }
                Phase.BULK -> if (slopeKgPerWeek < 0.05) {
                    score -= 10
                    items += ReviewItem("体重趋势", CheckStatus.WARN, "体重没涨，增肌期可以每天多加 100–150 kcal")
                } else if (slopeKgPerWeek > 0.6) {
                    score -= 10
                    items += ReviewItem("体重趋势", CheckStatus.WARN, "涨得偏快，脂肪比例会上升，收敛到 0.2–0.4% 体重/周")
                } else {
                    items += ReviewItem("体重趋势", CheckStatus.GOOD, "${fmt(slopeKgPerWeek)} kg/周，增肌速度合理")
                }
                else -> if (abs(slopeKgPerWeek) <= 0.35) {
                    items += ReviewItem("体重趋势", CheckStatus.GOOD, "体重稳定，符合当前阶段")
                } else {
                    score -= 6
                    items += ReviewItem("体重趋势", CheckStatus.WARN, "波动 ${fmt(slopeKgPerWeek)} kg/周，先排除水肿与称重时间差异")
                }
            }
        }

        if (noFoodLog) score = minOf(score, 60.0)
        val s = score.roundToInt().coerceIn(0, 100)
        val status = when {
            s >= 85 -> CheckStatus.GOOD
            s >= 65 -> CheckStatus.WARN
            else -> CheckStatus.BAD
        }
        // 柔性复盘：不说「没达标」，而是告诉用户「还可以怎么调整」，减少审判感
        val headline = when {
            noFoodLog -> "先把今天的饮食记下来"
            status == CheckStatus.GOOD -> "节奏很稳，继续保持"
            status == CheckStatus.WARN -> "还有一点调整空间"
            else -> "明天我们换个节奏"
        }
        val subline = buildString {
            append("预算 ${budget.roundToInt()} kcal · 摄入 ${intakeKcal.roundToInt()}")
            if (burnedKcal > 0) append(" · 运动 ${burnedKcal.roundToInt()}")
            append(" · 蛋白 ${proteinG.roundToInt()}/${target.proteinG.roundToInt()} g")
        }
        return DailyReview(
            score = s,
            headline = headline,
            subline = subline,
            items = items,
            tomorrow = tomorrowAdvice(items, target, over, proteinGap, conditions),
            status = status,
            overKcal = over.coerceAtLeast(0.0),
            proteinGap = proteinGap,
        )
    }

    private fun tomorrowAdvice(
        items: List<ReviewItem>,
        target: EnergyTarget,
        overKcal: Double,
        proteinGap: Double,
        conditions: List<String> = emptyList(),
    ): String {
        val bad = items.firstOrNull { it.status == CheckStatus.BAD }
        val warn = items.firstOrNull { it.status == CheckStatus.WARN }
        val underEating = bad?.title == "热量摄入" && overKcal <= 0.0
        val noFood = items.any { it.title == "热量摄入" && it.detail.startsWith("还没有记录饮食") }
        return when {
            noFood -> "明天从早餐开始就把食物记下来：主食一拳头、蛋白一掌心、蔬菜两拳头，别凭感觉估。" 
            underEating ->
                "今天吃得太少：明天把三餐补齐，早餐加 2 个鸡蛋 + 1 份主食，午晚餐各一掌心蛋白，别用饿来换进度。"
            bad?.title == "热量摄入" && overKcal > 0 ->
                "明天把晚餐主食减 1/3（约 ${(overKcal / 2).roundToInt().coerceIn(80, 250)} kcal），或多走 ${(overKcal / 40).roundToInt().coerceIn(2000, 6000)} 步。"
            bad?.title == "蛋白质" || warn?.title == "蛋白质" ->
                "明天早餐加 ${ProteinAdvice.sources(conditions).joinToString("、")}，约 +${proteinGap.roundToInt()} g 蛋白。"
            bad?.title == "训练" ->
                "明天补一次 25–30 分钟全身训练：深蹲 / 俯卧撑 / 划船各 3 组，组间休息 60 秒。"
            warn?.title == "体重趋势" ->
                "连续 5 天固定在晨起、空腹、同一台秤上称重；趋势仍平就把每日热量再降 100 kcal 或每天多走 2000 步。"
            else ->
                "保持现在的节奏，训练后 30 分钟内补 20–25 g 蛋白；明天按 ${target.kcal.roundToInt()} kcal 预算吃。"
        }
    }

    private fun fmt(v: Double): String {
        val r = (v * 100).roundToInt() / 100.0
        return if (r > 0) "+$r" else "$r"
    }
}
