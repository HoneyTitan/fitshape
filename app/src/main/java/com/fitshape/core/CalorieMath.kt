package com.fitshape.core

import com.fitshape.model.ActivityLevel
import com.fitshape.model.Gender
import com.fitshape.model.Profile
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/** 训练/饮食阶段 */
enum class Phase(val label: String) {
    CUT("减脂"),
    RECOMP("重塑"),
    MAINTAIN("维持"),
    BULK("增肌"),
}

/**
 * 每日能量与营养目标。所有数值都是「估算区间」，用于指导而非医疗建议。
 */
data class EnergyTarget(
    val bmr: Double,
    val tdee: Double,
    val kcal: Double,
    val proteinG: Double,
    val fatG: Double,
    val carbG: Double,
    /** 正数 = 热量缺口（减脂），负数 = 盈余（增肌） */
    val deficit: Double,
    val phase: Phase,
    val weeklyChangeKg: Double,
    val targetWeightKg: Double,
    val goalBodyFatPct: Double,
    val etaWeeks: Int?,
    val assumedBodyFat: Boolean,
    val notes: List<String>,
) {
    /** 运动后可以「挣回」的额外热量：只补 50%，避免把运动消耗吃回去 */
    fun budgetWithBurn(burnedKcal: Double): Double = kcal + burnedKcal * EXERCISE_CREDIT

    companion object {
        /** 运动补偿系数：运动消耗只按一半计入当日可吃额度（保守估计） */
        const val EXERCISE_CREDIT = 0.5

        /** 每公斤脂肪约 7700 kcal（粗略能量守恒） */
        const val KCAL_PER_KG_FAT = 7700.0

        /** 万步估算：约 0.0005 kcal / kg / 步 */
        const val KCAL_PER_KG_PER_STEP = 0.0005
    }
}

/**
 * 所有计算集中在这里，纯函数、无 Android 依赖，便于单元测试与回归。
 *
 * 口径来源（详见 docs/RESEARCH.md）：
 * - BMR: Mifflin-St Jeor (1990)；已知体脂时用 Katch-McArdle
 * - TDEE: BMR × 活动系数（1.2 / 1.375 / 1.55 / 1.725 / 1.9）
 * - 体脂: 美国海军围度法（公制）
 * - 运动消耗: kcal = MET × 3.5 × 体重kg / 200 × 分钟
 */
object CalorieMath {

    fun bmrMifflin(gender: Gender, weightKg: Double, heightCm: Double, age: Int): Double {
        val base = 10.0 * weightKg + 6.25 * heightCm - 5.0 * age
        return if (gender == Gender.MALE) base + 5.0 else base - 161.0
    }

    /** Katch-McArdle：需要去脂体重，已知体脂时更准 */
    fun bmrKatchMcArdle(leanMassKg: Double): Double = 370.0 + 21.6 * leanMassKg

    fun leanMassKg(weightKg: Double, bodyFatPct: Double): Double =
        weightKg * (1.0 - (bodyFatPct / 100.0).coerceIn(0.03, 0.62))

    fun bmr(profile: Profile, weightKg: Double, bodyFatPct: Double?): Double {
        val lbm = if (bodyFatPct != null) leanMassKg(weightKg, bodyFatPct) else null
        val mifflin = bmrMifflin(profile.gender, weightKg, profile.heightCm, profile.age)
        return if (lbm != null && bodyFatPct!! in 4.0..60.0) bmrKatchMcArdle(lbm) else mifflin
    }

    fun tdee(bmr: Double, activity: ActivityLevel): Double = bmr * activity.factor

    fun bmi(weightKg: Double, heightCm: Double): Double {
        val m = heightCm / 100.0
        return if (m > 0.5) weightKg / (m * m) else 0.0
    }

    /** 美国海军围度法（男，单位 cm） */
    fun navyBodyFatMale(waistCm: Double, neckCm: Double, heightCm: Double): Double? {
        if (waistCm <= neckCm || neckCm <= 10 || heightCm < 100) return null
        val v = 495.0 / (1.0324 - 0.19077 * log10(waistCm - neckCm) + 0.15456 * log10(heightCm)) - 450.0
        return v.takeIf { it in 2.0..65.0 }
    }

    /** 美国海军围度法（女，单位 cm） */
    fun navyBodyFatFemale(waistCm: Double, hipCm: Double, neckCm: Double, heightCm: Double): Double? {
        val sum = waistCm + hipCm - neckCm
        if (sum <= 0 || neckCm <= 10 || heightCm < 100) return null
        val v = 495.0 / (1.29579 - 0.35004 * log10(sum) + 0.22100 * log10(heightCm)) - 450.0
        return v.takeIf { it in 2.0..70.0 }
    }

    /** 没有体脂数据时的估算（Deurenberg），仅用于给出初始参考值 */
    fun estimateBodyFatFromBmi(gender: Gender, age: Int, bmiValue: Double): Double {
        val sex = if (gender == Gender.MALE) 1.0 else 0.0
        val v = 1.20 * bmiValue + 0.23 * age - 10.8 * sex - 5.4
        val floor = if (gender == Gender.MALE) 7.0 else 16.0
        val cap = if (gender == Gender.MALE) 45.0 else 50.0
        return v.coerceIn(floor, cap)
    }

    /**
     * 解析"当前体脂"：优先用户的实测/体脂秤数据，其次围度法，最后 BMI 估算。
     * @return Pair(体脂, 是否为估算值)
     */
    fun resolveBodyFat(profile: Profile, weightKg: Double): Pair<Double, Boolean> {
        profile.bodyFatPct?.let { if (it in 4.0..60.0) return it to false }
        val h = profile.heightCm
        if (profile.gender == Gender.MALE) {
            val w = profile.waistCm
            val n = profile.neckCm
            if (w != null && n != null) navyBodyFatMale(w, n, h)?.let { return it to false }
        } else {
            val w = profile.waistCm
            val hb = profile.hipCm
            val n = profile.neckCm
            if (w != null && hb != null && n != null) navyBodyFatFemale(w, hb, n, h)?.let { return it to false }
        }
        return estimateBodyFatFromBmi(profile.gender, profile.age, bmi(weightKg, h)) to true
    }

    /** 由目标体脂反推目标体重：去脂体重不变，只改变脂肪部分 */
    fun targetWeightForBodyFat(currentWeightKg: Double, currentBodyFatPct: Double, goalBodyFatPct: Double): Double {
        val lbm = leanMassKg(currentWeightKg, currentBodyFatPct)
        val goal = goalBodyFatPct.coerceIn(4.0, 55.0) / 100.0
        return lbm / (1.0 - goal)
    }

    /** MET 总消耗估算：kcal = MET × 3.5 × kg / 200 × 分钟 */
    fun metBurn(met: Double, weightKg: Double, minutes: Int): Double =
        met * 3.5 * weightKg / 200.0 * minutes

    /**
     * 额外训练消耗（净消耗）：减去 1 MET 的静息部分，避免与活动系数重复计算。
     * 参考 ACSM：净消耗 = (MET − 1) × 3.5 × kg / 200 × min
     */
    fun netBurn(met: Double, weightKg: Double, minutes: Int): Double =
        (met - 1.0).coerceAtLeast(1.0) * 3.5 * weightKg / 200.0 * minutes

    fun stepBurn(steps: Int, weightKg: Double): Double =
        steps * weightKg * EnergyTarget.KCAL_PER_KG_PER_STEP

    /**
     * 计算目标：BMR / TDEE / 每日热量 / 三大营养素 / 每周变化 / 预计周期。
     */
    fun target(profile: Profile, currentWeightKg: Double): EnergyTarget {
        val (bf, assumed) = resolveBodyFat(profile, currentWeightKg)
        val bmr = bmr(profile, currentWeightKg, bf)
        val tdee = tdee(bmr, profile.activity)
        val goalBf = profile.targetBodyFatPct.coerceIn(profile.goal.bfMin - 1.0, profile.goal.bfMax + 4.0)
        val notes = mutableListOf<String>()

        // 素材库测验发现：想练大肌肉的人，体脂处于目标区间上沿时应给增肌盈余，
        // 而不是判「维持」让他们没有热量支撑。偏肌肉目标(muscleBias>=3)时放宽到「体脂≤目标」即可增肌。
        val muscleOriented = profile.goal.muscleBias >= 3
        // 体脂在目标身材区间内（≤bfMax）就算达标，偏肌肉目标应给盈余而非维持
        val withinGoalRange = bf <= profile.goal.bfMax + 0.5
        var phase = when {
            bf > goalBf + 2.0 -> Phase.CUT
            muscleOriented && withinGoalRange -> Phase.BULK
            bf < goalBf - 2.0 && muscleOriented -> Phase.BULK
            bf < goalBf - 2.0 -> Phase.RECOMP
            kn(profile.targetWeightKg, currentWeightKg) && bf > goalBf -> Phase.CUT
            else -> Phase.MAINTAIN
        }

        // 安全兜底：体重偏低 / 未成年人 不做减脂缺口
        if (bmiOf(profile, currentWeightKg) < 18.5) {
            if (phase == Phase.CUT) phase = Phase.MAINTAIN
            notes += "BMI 低于 18.5，按健康优先原则不设置减脂缺口。"
        }
        if (profile.age < 18 && phase == Phase.CUT) {
            notes += "未成年人不建议主动减重，建议在监护人/医生指导下以力量训练与习惯为主。"
        }

        // 1) 期望的每周变化 → 每日热量差
        val ratePct = if (profile.age < 18) profile.ratePct.coerceIn(0.2, 0.5) else profile.ratePct.coerceIn(0.2, 1.0)
        val desiredWeeklyKg = currentWeightKg * ratePct / 100.0
        val desiredDaily = desiredWeeklyKg * EnergyTarget.KCAL_PER_KG_FAT / 7.0

        var deficit = when (phase) {
            Phase.CUT -> min(desiredDaily, tdee * 0.22)
            Phase.BULK -> -min(tdee * 0.12, 300.0)
            Phase.RECOMP -> tdee * 0.05
            Phase.MAINTAIN -> 0.0
        }
        if (phase == Phase.CUT) {
            deficit = max(deficit, 150.0)
            if (profile.ratePct > 0.9) notes += "每周超过 1% 体重的减重速度容易掉肌肉，已按上限收敛。"
        }

        // 2) 安全下限：不低于 BMR，也不低于性别下限
        val floor = if (profile.gender == Gender.MALE) 1500.0 else 1200.0
        val minKcal = max(floor, bmr)
        var kcal = tdee - deficit
        if (kcal < minKcal) {
            notes += "为避免代谢适应与掉肌肉，热量下限设为 ${minKcal.roundToInt()} kcal，缺口已自动收窄。"
            kcal = minKcal
            deficit = tdee - kcal
        }

        // 3) 蛋白质：减脂/重塑 2.0 g/kg，增肌 1.8，维持 1.6；BMI 偏高时用目标体重算
        val bmiValue = bmi(currentWeightKg, profile.heightCm)
        val proteinRef = if (bmiValue > 30.0) min(currentWeightKg, profile.targetWeightKg) else currentWeightKg
        val proteinPerKg = when (phase) {
            Phase.CUT, Phase.RECOMP -> 2.0
            Phase.BULK -> 1.8
            Phase.MAINTAIN -> 1.6
        }
        var protein = (proteinRef * proteinPerKg).coerceIn(40.0, 260.0)
        protein = min(protein, kcal * 0.40 / 4.0)

        // 4) 脂肪不低于 0.6 g/kg 且不少于总热量 20%
        var fat = max(currentWeightKg * 0.8, kcal * 0.22 / 9.0)
        fat = min(fat, kcal * 0.35 / 9.0)
        val carb = max(0.0, (kcal - protein * 4.0 - fat * 9.0) / 4.0)

        val weeklyChangeKg = -deficit * 7.0 / EnergyTarget.KCAL_PER_KG_FAT
        val eta = etaWeeks(currentWeightKg, profile.targetWeightKg, weeklyChangeKg)

        if (assumed) notes += "体脂为估算值（未填写体脂 / 围度），建议补测一次或使用体脂秤数据。"
        notes += "TDEE 只是估算，请用 2 周体重趋势校准：每周实测变化明显小于预期，就把热量再降 100–150 kcal。"

        return EnergyTarget(
            bmr = bmr,
            tdee = tdee,
            kcal = kcal,
            proteinG = protein,
            fatG = fat,
            carbG = carb,
            deficit = deficit,
            phase = phase,
            weeklyChangeKg = weeklyChangeKg,
            targetWeightKg = profile.targetWeightKg,
            goalBodyFatPct = goalBf,
            etaWeeks = eta,
            assumedBodyFat = assumed,
            notes = notes,
        )
    }

    private fun bmiOf(profile: Profile, weightKg: Double): Double = bmi(weightKg, profile.heightCm)

    private fun kn(a: Double, b: Double) = a < b * 0.98

    /** 目标体脂/体重对应的大致周期（周）。速度不合理时返回 null */
    fun etaWeeks(currentKg: Double, targetKg: Double, weeklyChangeKg: Double): Int? {
        if (abs(weeklyChangeKg) < 0.05) return null
        val weeks = (targetKg - currentKg) / weeklyChangeKg
        if (weeks <= 0 || weeks > 260) return null
        return weeks.roundToInt().coerceAtLeast(1)
    }

    /** 7 日体重移动平均 + 周斜率（kg/周），用于判断是否真的在按计划变化 */
    fun weeklySlope(weights: List<Pair<String, Double>>): Double? {
        if (weights.size < 3) return null
        // 以「天序号」为 x，做最小二乘拟合，再乘以 7
        val sorted = weights.sortedBy { it.first }
        val base = sorted.first().first
        val xs = sorted.map { daysBetween(base, it.first).toDouble() }
        val ys = sorted.map { it.second }
        val n = xs.size
        val mx = xs.average()
        val my = ys.average()
        var num = 0.0
        var den = 0.0
        for (i in 0 until n) {
            num += (xs[i] - mx) * (ys[i] - my)
            den += (xs[i] - mx) * (xs[i] - mx)
        }
        if (den == 0.0) return null
        return num / den * 7.0
    }

    private fun daysBetween(a: String, b: String): Long {
        return try {
            val d1 = java.time.LocalDate.parse(a)
            val d2 = java.time.LocalDate.parse(b)
            java.time.temporal.ChronoUnit.DAYS.between(d1, d2)
        } catch (_: Exception) {
            0L
        }
    }

    /** 由目标体重差估算需增减的脂肪/组织重量（用于文案） */
    fun projectedMonths(weeks: Int?): String = when {
        weeks == null -> "按当前设置暂时无法估算"
        weeks < 4 -> "约 ${weeks} 周"
        weeks < 52 -> "约 ${(weeks / 4.0).let { if (it < 10) (it * 10).roundToInt() / 10.0 else it.roundToInt().toDouble() }} 个月"
        else -> "约 ${(weeks / 52.0 * 10).roundToInt() / 10.0} 年（周期较长，建议先设阶段性目标）"
    }

    /** 基础代谢与 TDEE 的可信区间（估算误差 ±10%） */
    fun tdeeRange(tdee: Double): ClosedFloatingPointRange<Double> = (tdee * 0.9)..(tdee * 1.1)

    fun roundKcal(v: Double): Int = (v / 5.0).roundToInt() * 5
}
