package com.fitshape.core

import com.fitshape.model.Equipment
import com.fitshape.model.Exercise
import com.fitshape.model.Experience
import com.fitshape.model.FocusArea
import com.fitshape.model.Pattern
import com.fitshape.model.PlanDay
import com.fitshape.model.PlannedExercise
import com.fitshape.model.Profile
import com.fitshape.model.WeeklyPlan
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.random.Random

/** 一次训练的侧重 */
enum class DayFocus(val title: String, val detail: String) {
    FULL("全身", "蹲 · 推 · 拉"),
    UPPER("上肢", "胸背肩臂"),
    LOWER("下肢", "蹲 · 髋 · 弓步"),
    PUSH("推", "胸 · 肩 · 三头"),
    PULL("拉", "背 · 二头"),
    LEGS("腿臀", "股四 · 臀 · 腘绳"),
}

/**
 * 训练计划生成器：纯规则、可解释、离线。
 *
 * 设计取舍：
 * - 不做「局部减脂」承诺：瘦腿/瘦腰/瘦背通过整体热量缺口 + 目标肌群训练实现；
 * - 器械按「必需器械全部具备」过滤（bodyweight / none / mat 视为永远可用），避免推荐做不了的动作；
 * - 同一周内同一动作最多出现 2 次，孤立动作只出现 1 次，兼顾覆盖与恢复；
 * - 组次按阶段（减脂/增肌/维持）与经验分档，新手统一 3 组、留更多余力。
 */
object Planner {

    fun splitFor(days: Int, experience: Experience): List<DayFocus> {
        val d = days.coerceIn(2, 6)
        return when (d) {
            2 -> listOf(DayFocus.FULL, DayFocus.FULL)
            3 -> if (experience == Experience.BEGINNER) {
                listOf(DayFocus.FULL, DayFocus.FULL, DayFocus.FULL)
            } else {
                listOf(DayFocus.PUSH, DayFocus.PULL, DayFocus.LEGS)
            }
            4 -> listOf(DayFocus.UPPER, DayFocus.LOWER, DayFocus.UPPER, DayFocus.LOWER)
            5 -> listOf(DayFocus.PUSH, DayFocus.PULL, DayFocus.LEGS, DayFocus.UPPER, DayFocus.LOWER)
            else -> listOf(DayFocus.PUSH, DayFocus.PULL, DayFocus.LEGS, DayFocus.PUSH, DayFocus.PULL, DayFocus.LEGS)
        }
    }

    /** 1 = 周一 … 7 = 周日 */
    fun trainingWeekdays(days: Int): Set<Int> = when (days.coerceIn(2, 6)) {
        2 -> setOf(2, 5)
        3 -> setOf(1, 3, 5)
        4 -> setOf(1, 2, 4, 5)
        5 -> setOf(1, 2, 3, 5, 6)
        else -> setOf(1, 2, 3, 4, 5, 6)
    }

    fun isTrainingWeekday(days: Int, isoWeekday: Int): Boolean = isoWeekday in trainingWeekdays(days)

    fun generate(
        profile: Profile,
        pool: List<Exercise>,
        target: EnergyTarget,
        seed: Long = System.currentTimeMillis(),
        /** 本轮第几周（1 起）。用来算适应期/减量周，不是摆设 */
        week: Int = 1,
    ): WeeklyPlan {
        val rnd = Random(seed)
        val bmi = Progression.bmiOf(profile.heightCm, profile.startWeightKg)
        val prog = Progression.of(week, profile.experience, bmi)
        val allowed = profile.equipment.map { it.id }.toSet() + Equipment.FREE_WEIGHT_IDS
        val focuses = splitFor(profile.weeklyDays, profile.experience)
        val focusMuscles = focusMuscles(profile)
        val used = HashMap<String, Int>()
        val daysIds = mutableListOf<Set<String>>()
        val letters = "ABCDEF"

        val days = focuses.mapIndexed { i, focus ->
            val sameKindBefore = focuses.take(i).count { it == focus }
            val title = when (focus) {
                DayFocus.FULL -> "全身 ${letters[sameKindBefore % letters.length]}"
                DayFocus.UPPER -> if (sameKindBefore == 0) "上肢 A" else "上肢 B"
                DayFocus.LOWER -> if (sameKindBefore == 0) "下肢 A" else "下肢 B"
                DayFocus.PUSH -> if (sameKindBefore == 0) "推 A" else "推 B"
                DayFocus.PULL -> if (sameKindBefore == 0) "拉 A" else "拉 B"
                DayFocus.LEGS -> if (sameKindBefore == 0) "腿臀 A" else "腿臀 B"
            }
            val prevIds = daysIds.getOrNull(i - 1) ?: emptySet()
            val day = buildDay(
                index = i, title = title, focus = focus, profile = profile, pool = pool,
                allowed = allowed, focusMuscles = focusMuscles, target = target,
                used = used, rnd = rnd, prog = prog,
                variant = sameKindBefore, yesterdayIds = prevIds,
            )
            daysIds += day.exercises.map { it.exerciseId }.toSet()
            day
        }

        val rationale = buildString {
            append("每周 ${profile.weeklyDays} 天：")
            append(focuses.joinToString("、") { it.title })
            append("。")
            append(
                when (profile.experience) {
                    Experience.BEGINNER -> "按新手安排，动作少、组数低，先建立动作习惯。"
                    Experience.INTERMEDIATE -> "按有基础的强度安排，兼顾训练量与恢复。"
                    Experience.ADVANCED -> "按进阶强度安排，组数动作都更足。"
                },
            )
            if (prog.volumePct < 100) {
                append("本周是${prog.phase.label}（${prog.volumePct}% 量）：")
                append(prog.note)
            } else {
                append(prog.note)
            }
            if (target.phase == Phase.CUT) append("有氧按坡度/配速给，消耗会随时长与体重变化。")
        }

        return WeeklyPlan(
            days = days,
            rationale = rationale,
            generatedAt = System.currentTimeMillis(),
            phaseNote = phaseNote(target.phase),
        )
    }

    private fun phaseNote(phase: Phase): String = when (phase) {
        Phase.CUT -> "减脂期：蛋白质优先，训练日不要空腹硬练。"
        Phase.BULK -> "增肌期：每周体重上涨 0.2–0.4% 即可，涨太快多半是脂肪。"
        Phase.RECOMP -> "重塑期：体重可能不动，用围度与照片判断效果。"
        Phase.MAINTAIN -> "维持期：保持规律比加大强度更重要。"
    }

    private fun buildDay(
        index: Int,
        title: String,
        focus: DayFocus,
        profile: Profile,
        pool: List<Exercise>,
        allowed: Set<String>,
        focusMuscles: Set<String>,
        target: EnergyTarget,
        used: MutableMap<String, Int>,
        rnd: Random,
        prog: Progression.Plan,
        /** 同一侧重在同周出现第几次（用于换动作，避免两天一模一样） */
        variant: Int = 0,
        /** 上一个训练日已用过的动作，尽量避开 */
        yesterdayIds: Set<String> = emptySet(),
    ): PlanDay {
        val level = when (profile.experience) {
            Experience.BEGINNER -> 1
            Experience.INTERMEDIATE -> 2
            Experience.ADVANCED -> 3
        }
        val maxExercises = when (profile.experience) {
            Experience.BEGINNER -> 5
            Experience.INTERMEDIATE -> 6
            Experience.ADVANCED -> 7
        }
        val base = slotsFor(focus).toMutableList()
        extraPatternFor(profile, focus)?.let { if (base.size < maxExercises + 1) base.add(it) }
        // 同侧重的第 2 天把槽位顺序轮转，并优先换动作，避免「两天练得一模一样」
        val shift = if (base.isEmpty()) 0 else variant % base.size
        val slots = (base.drop(shift) + base.take(shift)).toMutableList()

        val chosen = LinkedHashMap<String, PlannedExercise>()
        val dayIds = mutableSetOf<String>()
        for (pattern in slots) {
            if (chosen.size >= maxExercises) break
            val ex = (if (yesterdayIds.isEmpty()) null else
                pick(pool.filter { it.id !in yesterdayIds }, pattern, allowed, level, focusMuscles, used, dayIds, rnd))
                ?: pick(pool, pattern, allowed, level, focusMuscles, used, dayIds, rnd)
                ?: continue
            val p = prescription(target.phase, profile.experience, ex.pattern.isCompound)
            // 需求2 + 代言人意见：体脂高者适当加次数，但新手保持可完成的次数
            val bodyFat = CalorieMath.resolveBodyFat(profile, profile.startWeightKg).first
            val adapted = PlanScaler.adaptPrescription(p, target.phase, profile.experience, bodyFat)
            // 适应期/减量周按比例减组，但不少于 2 组（低于 2 组没有训练意义）
            val scaledSets = (adapted.sets * prog.volumePct / 100.0).roundToInt().coerceAtLeast(2)
            chosen[ex.id] = PlannedExercise(
                exerciseId = ex.id,
                sets = scaledSets,
                reps = adapted.reps,
                restSec = adapted.restSec,
                note = if (prog.volumePct < 100) "${adapted.note}（本周 ${prog.volumePct}% 量）" else adapted.note,
            )
            used[ex.id] = (used[ex.id] ?: 0) + 1
            dayIds += ex.id
        }

        // 需求2：有氧按体脂/身高体重差异分级（高体脂更多有氧），不是固定值
        val bodyFat = CalorieMath.resolveBodyFat(profile, profile.startWeightKg).first
        val rawCardio = PlanScaler.cardioMinutes(target, bodyFat, profile.weeklyDays, profile.experience == Experience.BEGINNER)
            .let { if (target.phase == Phase.BULK) 0 else it } // 增肌期不给额外有氧
        val cardioMin = (rawCardio * prog.volumePct / 100.0).toInt().let { if (rawCardio > 0) it.coerceAtLeast(8) else 0 }
        val bmi = Progression.bmiOf(profile.heightCm, profile.startWeightKg)
        val cardio = if (cardioMin > 0) CardioMath.forProfile(
            phase = target.phase,
            experience = profile.experience,
            bmi = bmi,
            minutes = cardioMin,
            focusFull = FocusArea.FULL in profile.focus,
        ) else null
        return PlanDay(
            index = index,
            title = title,
            focus = "${focus.title} · ${focus.detail}",
            warmupMin = 5,
            exercises = chosen.values.toList(),
            cardioMin = cardioMin,
            cardioHint = cardio?.let { CardioMath.describe(it) } ?: "",
            note = dayNote(profile, focus, cardioMin),
            warmup = Warmup.forFocus(focus),
            stretches = CoolDown.forFocus(focus),
            cardio = cardio,
            weekVolumePct = prog.volumePct,
            progressionNote = prog.note,
        )
    }

    private fun dayNote(profile: Profile, focus: DayFocus, cardioMin: Int): String {
        val parts = mutableListOf<String>()
        if (FocusArea.GLUTES in profile.focus && focus in setOf(DayFocus.LOWER, DayFocus.LEGS, DayFocus.FULL)) {
            parts += "今天臀部优先：先做髋主导动作，最后再补孤立"
        }
        if (FocusArea.WAIST in profile.focus && focus in setOf(DayFocus.UPPER, DayFocus.PUSH, DayFocus.PULL)) {
            parts += "核心放在训练末尾，避免先疲劳影响大动作"
        }
        if (FocusArea.LEGS in profile.focus) {
            parts += "想瘦腿：总热量缺口比「练腿」更关键，避免大重量高频练腿"
        }
        if (cardioMin > 0) parts += "有氧接在力量训练后，别放在力量训练前"
        if (parts.isEmpty()) parts += "每个动作第一组用一半重量做热身组"
        return parts.joinToString("｜")
    }

    private fun cardioMinutes(phase: Phase, focus: DayFocus, profile: Profile): Int {
        val base = when (phase) {
            Phase.CUT -> if (profile.experience == Experience.BEGINNER) 15 else 20
            Phase.RECOMP -> 12
            Phase.MAINTAIN -> 10
            Phase.BULK -> 0
        }
        val bonus = if (FocusArea.FULL in profile.focus || FocusArea.WAIST in profile.focus) 5 else 0
        return (base + bonus).coerceAtMost(30)
    }

    private fun slotsFor(focus: DayFocus): List<Pattern> = when (focus) {
        DayFocus.FULL -> listOf(
            Pattern.SQUAT, Pattern.H_PUSH, Pattern.H_PULL, Pattern.HINGE, Pattern.V_PUSH, Pattern.CORE
        )
        DayFocus.UPPER -> listOf(
            Pattern.H_PUSH, Pattern.V_PULL, Pattern.V_PUSH, Pattern.H_PULL,
            Pattern.ISO_SHOULDERS, Pattern.ISO_ARMS, Pattern.CORE
        )
        DayFocus.LOWER -> listOf(Pattern.SQUAT, Pattern.HINGE, Pattern.LUNGE, Pattern.ISO_LEGS, Pattern.CORE)
        DayFocus.PUSH -> listOf(Pattern.H_PUSH, Pattern.V_PUSH, Pattern.ISO_SHOULDERS, Pattern.ISO_ARMS, Pattern.CORE)
        DayFocus.PULL -> listOf(Pattern.V_PULL, Pattern.H_PULL, Pattern.ISO_ARMS, Pattern.H_PULL, Pattern.CORE)
        DayFocus.LEGS -> listOf(Pattern.SQUAT, Pattern.HINGE, Pattern.LUNGE, Pattern.ISO_LEGS, Pattern.CORE)
    }

    /** 重点部位决定额外加哪个孤立动作 */
    private fun extraPatternFor(profile: Profile, focus: DayFocus): Pattern? {
        val f = profile.focus
        return when {
            (FocusArea.GLUTES in f) && focus in setOf(DayFocus.LOWER, DayFocus.LEGS, DayFocus.FULL) -> Pattern.ISO_LEGS
            FocusArea.SHOULDERS in f && focus in setOf(DayFocus.UPPER, DayFocus.PUSH) -> Pattern.ISO_SHOULDERS
            FocusArea.BELLY in f && focus == DayFocus.FULL -> Pattern.CORE
            (FocusArea.CALVES in f || FocusArea.LEGS in f) && focus in setOf(DayFocus.LOWER, DayFocus.LEGS) -> Pattern.ISO_LEGS
            FocusArea.ARMS in f && focus in setOf(DayFocus.UPPER, DayFocus.PULL) -> Pattern.ISO_ARMS
            FocusArea.BACK in f && focus in setOf(DayFocus.UPPER, DayFocus.PULL) -> Pattern.V_PULL
            FocusArea.CHEST in f && focus in setOf(DayFocus.UPPER, DayFocus.PUSH) -> Pattern.H_PUSH
            FocusArea.NECK in f && focus in setOf(DayFocus.UPPER, DayFocus.PULL) -> Pattern.V_PULL
            FocusArea.WAIST in f && focus == DayFocus.FULL -> Pattern.CORE
            else -> null
        }
    }

    private fun focusMuscles(profile: Profile): Set<String> {
        val m = mutableSetOf<String>()
        when (profile.goal) {
            com.fitshape.model.GoalBody.M_MUSCULAR -> m += listOf("chest", "back", "lats", "shoulders")
            com.fitshape.model.GoalBody.M_ATHLETIC -> m += listOf("chest", "lats", "shoulders", "quads")
            com.fitshape.model.GoalBody.F_CURVY -> m += listOf("glutes", "hamstrings")
            com.fitshape.model.GoalBody.F_TONED -> m += listOf("glutes", "core", "back")
            else -> {}
        }
        profile.focus.forEach { f ->
            when (f) {
                FocusArea.LEGS -> m += listOf("quads", "hamstrings", "calves", "glutes")
                FocusArea.WAIST, FocusArea.BELLY -> m += listOf("core", "full_body")
                FocusArea.BACK -> m += listOf("back", "lats")
                FocusArea.GLUTES -> m += listOf("glutes", "hamstrings")
                FocusArea.CHEST -> m += listOf("chest", "shoulders")
                FocusArea.SHOULDERS -> m += "shoulders"
                FocusArea.ARMS -> m += listOf("biceps", "triceps")
                FocusArea.CALVES -> m += "calves"
                FocusArea.NECK -> m += listOf("traps", "shoulders", "back")
                FocusArea.FULL, FocusArea.STRENGTH, FocusArea.ENDURANCE -> m += listOf("full_body", "cardio")
            }
        }
        return m
    }

    private fun requiredEquipment(e: Exercise): Set<String> =
        e.equipment.filterNot { it in Equipment.FREE_WEIGHT_IDS }.toSet()

    fun isUsable(e: Exercise, allowed: Set<String>): Boolean {
        val req = requiredEquipment(e)
        return req.isEmpty() || req.all { it in allowed }
    }

    private fun pick(
        pool: List<Exercise>,
        pattern: Pattern,
        allowed: Set<String>,
        level: Int,
        focusMuscles: Set<String>,
        used: Map<String, Int>,
        dayIds: Set<String>,
        rnd: Random,
    ): Exercise? {
        val cands = pool.filter {
            it.pattern == pattern && isUsable(it, allowed) && it.difficulty <= level + 1 && it.id !in dayIds
        }
        if (cands.isEmpty()) return null
        val maxUses = if (pattern.isCompound) 2 else 1
        val fresh = cands.filter { (used[it.id] ?: 0) < maxUses }
        val finalPool = if (fresh.isNotEmpty()) fresh else cands.sortedBy { used[it.id] ?: 0 }.take(3)
        val scored = finalPool.map { e ->
            var s = 0.0
            if (e.primary.any { it in focusMuscles }) s += 3.0
            if (e.secondary.any { it in focusMuscles }) s += 1.0
            if (e.pattern.isCompound) s += 1.0
            s -= abs(e.difficulty - level) * 0.6
            s += rnd.nextDouble() * 0.8
            e to s
        }.sortedByDescending { it.second }
        return scored.first().first
    }

    data class Prescription(val sets: Int, val reps: Int, val restSec: Int, val note: String)

    fun prescription(phase: Phase, experience: Experience, compound: Boolean): Prescription {
        val beginner = experience == Experience.BEGINNER
        val advanced = experience == Experience.ADVANCED
        return when (phase) {
            Phase.CUT -> if (compound) {
                Prescription(if (beginner) 3 else 4, if (beginner) 12 else 15, 60, "留 2 次余力")
            } else {
                Prescription(3, 15, 45, "力竭前 1–2 次停下")
            }
            Phase.BULK -> if (compound) {
                Prescription(if (advanced) 5 else 4, if (beginner) 10 else 8, if (advanced) 150 else 120, "留 1–2 次余力")
            } else {
                Prescription(3, 12, 75, "力竭前 1 次停下")
            }
            Phase.RECOMP, Phase.MAINTAIN -> if (compound) {
                Prescription(if (beginner) 3 else 4, 10, 90, "留 2 次余力")
            } else {
                Prescription(3, 12, 60, "动作放慢，2 秒下放")
            }
        }
    }
}
