package com.fitshape.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** 性别 */
@Serializable
enum class Gender(val label: String) {
    MALE("男"),
    FEMALE("女");

    companion object {
        fun from(id: String) = entries.firstOrNull { it.name == id } ?: MALE
    }
}

/** 日常活动量（不含计划训练），用于 TDEE 系数；训练消耗单独按 MET 计入 */
@Serializable
enum class ActivityLevel(val factor: Double, val label: String, val desc: String) {
    SEDENTARY(1.2, "久坐", "办公室为主，几乎不走路"),
    LIGHT(1.3, "轻度", "日常走动较多，但没有额外训练"),
    MODERATE(1.4, "中度", "工作常站立/走动，或每周 1–2 次轻运动"),
    HIGH(1.5, "高度", "体力工作，日常活动量很大"),
    ATHLETE(1.6, "极高", "重体力劳动，几乎全天在动");

    companion object {
        fun from(id: String) = entries.firstOrNull { it.name == id } ?: MODERATE
    }
}

/** 训练经验，决定组数与动作难度上限 */
@Serializable
enum class Experience(val label: String, val desc: String) {
    BEGINNER("新手", "几乎没有系统训练过"),
    INTERMEDIATE("中级", "规律训练 6 个月以上"),
    ADVANCED("高级", "规律训练 2 年以上");

    companion object {
        fun from(id: String) = entries.firstOrNull { it.name == id } ?: BEGINNER
    }
}

/** 用户想改善的部位（决定计划侧重） */
@Serializable
enum class FocusArea(val label: String) {
    LEGS("瘦腿"),
    WAIST("瘦腰"),
    BELLY("减肚子"),
    BACK("瘦背"),
    GLUTES("翘臀"),
    CHEST("胸型"),
    SHOULDERS("直角肩"),
    ARMS("手臂线条"),
    CALVES("小腿"),
    NECK("肩颈/体态"),
    FULL("全身减脂"),
    STRENGTH("提升力量"),
    ENDURANCE("提升耐力");

    companion object {
        fun from(id: String) = entries.firstOrNull { it.name == id }
    }
}

/** 可用器械。bodyweight / mat / none 视为无器械 */
@Serializable
enum class Equipment(val id: String, val label: String) {
    BODYWEIGHT("bodyweight", "徒手"),
    DUMBBELL("dumbbell", "哑铃"),
    BARBELL("barbell", "杠铃"),
    KETTLEBELL("kettlebell", "壶铃"),
    BAND("band", "弹力带"),
    PULLUP_BAR("pullup_bar", "单杠"),
    BENCH("bench", "训练凳"),
    MACHINE("machine", "固定器械"),
    CABLE("cable", "龙门架/绳索"),
    MAT("mat", "瑜伽垫"),
    TREADMILL("treadmill", "跑步机"),
    BIKE("bike", "动感单车"),
    JUMP_ROPE("jump_rope", "跳绳"),
    BOX("box", "跳箱/台阶"),
    ELLIPTICAL("elliptical", "椭圆机"),
    ROWING("rowing", "划船机"),
    STAIRS("stairs", "楼梯机"),
    SWISS_BALL("swiss_ball", "瑞士球"),
    FOAM_ROLLER("foam_roller", "泡沫轴"),
    ANKLE_BAND("ankle_band", "踝部弹力带"),
    TRX("trx", "悬挂训练带"),
    SLED("sled", "雪橇"),
    PARALLETTES("parallettes", "俯卧撑架");

    companion object {
        fun fromId(id: String) = entries.firstOrNull { it.id == id }
        val FREE_WEIGHT_IDS = setOf("bodyweight", "none", "mat")
    }
}

/**
 * 目标身材。男女分别一套，目标体脂区间与「肌肉量倾向」不同。
 * shoulder/waist/hip 是剪影绘制参数，用来直观区分目标。
 */
@Serializable
enum class GoalBody(
    val gender: Gender,
    val key: String,
    val label: String,
    val tagline: String,
    val bfMin: Double,
    val bfMax: Double,
    val muscleBias: Int,
    val shoulder: Float,
    val waist: Float,
    val hip: Float,
    val description: String,
) {
    M_SLIM(
        Gender.MALE, "male_slim", "清瘦", "肩腰平直，围度小",
        8.0, 11.0, 1, 0.94f, 0.96f, 0.92f,
        "体脂低、肌肉量也低。以力量训练保住线条 + 适度有氧，不建议大幅增肌。"
    ),
    M_LEAN(
        Gender.MALE, "male_lean", "薄肌精瘦", "看得见的腹肌，不显壮",
        10.0, 13.0, 2, 1.04f, 0.9f, 0.94f,
        "体脂 10–13%，肩背有轮廓但围度克制。中等重量、中高次数，控制总热量。"
    ),
    M_ATHLETIC(
        Gender.MALE, "male_athletic", "匀称运动", "穿衣显瘦，脱衣有肉",
        13.0, 17.0, 3, 1.16f, 0.88f, 0.96f,
        "最可持续的男性目标。复合动作 + 每周 2 次有氧，体脂 13–17%。"
    ),
    M_MUSCULAR(
        Gender.MALE, "male_muscular", "大肌肉", "宽肩厚背，围度优先",
        8.0, 12.0, 5, 1.3f, 0.86f, 1.02f,
        "先以增肌为主，体脂允许阶段性上浮。大重量复合动作 + 充足蛋白与热量盈余。"
    ),
    F_SLIM(
        Gender.FEMALE, "female_slim", "纤细", "四肢细，整体轻盈",
        17.0, 20.0, 1, 0.94f, 0.9f, 0.98f,
        "体重与围度都偏小。以轻负荷塑形 + 有氧为主，避免过度节食掉肌肉。"
    ),
    F_TONED(
        Gender.FEMALE, "female_toned", "薄肌紧致", "马甲线，肩背薄",
        18.0, 21.0, 2, 1.0f, 0.82f, 1.04f,
        "追求紧致而非围度。全身力量 + 核心与背部专项，体脂 18–21%。"
    ),
    F_ATHLETIC(
        Gender.FEMALE, "female_athletic", "运动匀称", "有训练痕迹，不干瘦",
        20.0, 23.0, 3, 1.08f, 0.84f, 1.08f,
        "力量与有氧平衡，臀腿有线条。可承受更高训练容量。"
    ),
    F_CURVY(
        Gender.FEMALE, "female_curvy", "曲线", "腰臀比明显",
        22.0, 26.0, 3, 0.98f, 0.78f, 1.22f,
        "重点在臀腿与腰腹比例。臀推/硬拉为主，腰围通过整体减脂改善。"
    );

    companion object {
        fun forGender(g: Gender) = entries.filter { it.gender == g }
        fun fromKey(key: String) = entries.firstOrNull { it.key == key }
    }
}

/** 动作模式 */
@Serializable
enum class Pattern(val id: String, val label: String) {
    @SerialName("squat") SQUAT("squat", "蹲"),
    @SerialName("hinge") HINGE("hinge", "髋伸"),
    @SerialName("lunge") LUNGE("lunge", "弓步"),
    @SerialName("horizontal_push") H_PUSH("horizontal_push", "水平推"),
    @SerialName("vertical_push") V_PUSH("vertical_push", "垂直推"),
    @SerialName("horizontal_pull") H_PULL("horizontal_pull", "水平拉"),
    @SerialName("vertical_pull") V_PULL("vertical_pull", "垂直拉"),
    @SerialName("core") CORE("core", "核心"),
    @SerialName("isolation_arms") ISO_ARMS("isolation_arms", "手臂孤立"),
    @SerialName("isolation_shoulders") ISO_SHOULDERS("isolation_shoulders", "肩孤立"),
    @SerialName("isolation_legs") ISO_LEGS("isolation_legs", "腿臀孤立"),
    @SerialName("cardio") CARDIO("cardio", "有氧"),
    @SerialName("mobility") MOBILITY("mobility", "灵活");

    val isCompound: Boolean
        get() = this in setOf(SQUAT, HINGE, LUNGE, H_PUSH, V_PUSH, H_PULL, V_PULL)

    companion object {
        fun fromId(id: String) = entries.firstOrNull { it.id == id } ?: MOBILITY
    }
}

/** 动作库条目（来自 assets/data/exercises.json） */
@Serializable
data class Exercise(
    val id: String,
    val name: String,
    val nameEn: String = "",
    val pattern: Pattern,
    val primary: List<String> = emptyList(),
    val secondary: List<String> = emptyList(),
    val equipment: List<String> = emptyList(),
    val difficulty: Int = 1,
    val met: Double = 4.0,
    val unilateral: Boolean = false,
    val cues: List<String> = emptyList(),
    val homeAlt: String? = null,
)

/** 食物库条目（来自 assets/data/foods.json） */
@Serializable
data class Food(
    val id: String,
    val name: String,
    val category: String = "",
    val per: Double = 100.0,
    val unit: String = "g",
    val kcal: Double,
    val protein: Double = 0.0,
    val carb: Double = 0.0,
    val fat: Double = 0.0,
    val fiber: Double = 0.0,
    val sodiumMg: Double = 0.0,
    val servingLabel: String = "",
    val servingGrams: Double = 100.0,
)

@Serializable
enum class MealType(val label: String) {
    BREAKFAST("早餐"),
    LUNCH("午餐"),
    DINNER("晚餐"),
    SNACK("加餐");

    companion object {
        fun from(id: String) = entries.firstOrNull { it.name == id } ?: SNACK
    }
}

@Serializable
data class MealEntry(
    val id: String,
    val date: String,
    val foodId: String,
    val name: String,
    val meal: MealType,
    val grams: Double,
    val kcal: Double,
    val protein: Double,
    val carb: Double,
    val fat: Double,
)

@Serializable
data class BodyLog(
    val date: String,
    val weightKg: Double?,
    val bodyFatPct: Double?,
    val waistCm: Double? = null,
    val note: String = "",
    val source: String = "manual", // manual / scale / onboarding
)

/** 进行中的训练草稿（误点退出也能恢复，避免“练了一半的记录没了”） */
@Serializable
data class WorkoutDraft(
    val date: String,
    val dayIndex: Int,
    val title: String,
    val doneSetsByExercise: Map<String, Int> = emptyMap(),
    val cardioDone: Boolean = false,
    val elapsedSec: Long = 0L,
    val startedAtEpochMs: Long = 0L,
    val updatedAtEpochMs: Long = 0L,
)

/** 用户的健康档案：疾病状态 + 忌口食物（本地保存，不涉及诊疗） */
@Serializable
data class HealthProfile(
    val conditions: List<String> = emptyList(),   // 疾病/身体状况
    val tabooFoods: List<String> = emptyList(),   // 忌口食物关键词
    val note: String = "",
)

/** 某日的日常活动（用于把摄入与“日常生活消耗”对比，而不只对比训练） */
@Serializable
data class DailyActivity(
    val date: String,
    val sleepH: Double = 8.0,
    val workStudyH: Double = 8.0,
    val choresH: Double = 1.5,
    val leisureH: Double = 3.0,
    val steps: Int = 0,
    val source: String = "estimate", // estimate / user_input
)

@Serializable
data class PlannedExercise(
    val exerciseId: String,
    val sets: Int,
    val reps: Int,
    val restSec: Int,
    val note: String = "",
)

@Serializable
data class PlanDay(
    val index: Int,
    val title: String,
    val focus: String,
    val warmupMin: Int = 5,
    val exercises: List<PlannedExercise> = emptyList(),
    val cardioMin: Int = 0,
    val cardioHint: String = "",
    val note: String = "",
    /** 练前热身（动态活动） */
    val warmup: List<com.fitshape.core.Movement> = emptyList(),
    /** 练后拉伸（静态保持） */
    val stretches: List<com.fitshape.core.Movement> = emptyList(),
    /** 有氧处方：含坡度/配速/阻力，可据此算消耗 */
    val cardio: com.fitshape.core.CardioBlock? = null,
    /** 本周训练量百分比（适应期 <100，减量周更低） */
    val weekVolumePct: Int = 100,
    /** 本周处在适应期/建设期/减量周的说明 */
    val progressionNote: String = "",
)

@Serializable
data class WeeklyPlan(
    val days: List<PlanDay> = emptyList(),
    val rationale: String = "",
    val generatedAt: Long = 0L,
    val phaseNote: String = "",
    /** 本轮开始日期（ISO）。计划按「第几次训练」推进，而不是死绑星期几 */
    val cycleStartDate: String = "",
    /** 用户标记「今天不能练」的日期，用于顺延说明 */
    val skippedDates: List<String> = emptyList(),
    /** 这是第几轮计划（1 = 首轮） */
    val cycleIndex: Int = 1,
)

@Serializable
data class WorkoutRecord(
    val id: String,
    val date: String,
    val dayIndex: Int,
    val title: String,
    val minutes: Int,
    val kcal: Int,
    val doneSets: Int,
    val totalSets: Int,
    val source: String = "manual", // manual / recovered_draft
)

@Serializable
data class Profile(
    val gender: Gender,
    val age: Int,
    val heightCm: Double,
    val startWeightKg: Double,
    val bodyFatPct: Double? = null,
    val neckCm: Double? = null,
    val waistCm: Double? = null,
    val hipCm: Double? = null,
    val activity: ActivityLevel = ActivityLevel.MODERATE,
    val experience: Experience = Experience.BEGINNER,
    val weeklyDays: Int = 3,
    val goal: GoalBody = GoalBody.M_ATHLETIC,
    val focus: List<FocusArea> = emptyList(),
    val equipment: List<Equipment> = emptyList(),
    val targetWeightKg: Double = 0.0,
    val targetBodyFatPct: Double = 15.0,
    val ratePct: Double = 0.75,
    val createdAt: Long = 0L,
) {
    val hasBodyFat: Boolean get() = bodyFatPct != null && bodyFatPct in 4.0..60.0
}

/** 本地持久化的全部数据 */
@Serializable
data class AppData(
    val version: Int = 2,
    val profile: Profile? = null,
    val plan: WeeklyPlan? = null,
    val meals: List<MealEntry> = emptyList(),
    val logs: List<BodyLog> = emptyList(),
    val workouts: List<WorkoutRecord> = emptyList(),
    val waterMl: Int = 0,
    /** 进行中的训练草稿（同日一份） */
    val draft: WorkoutDraft? = null,
    /** 每日日常活动估算/记录 */
    val dailyActivity: List<DailyActivity> = emptyList(),
    /** 可撤销的最近训练 id（当日，最多 3 笔） */
    val undoableWorkoutIds: List<String> = emptyList(),
    /** 疾病与忌口档案 */
    val healthProfile: HealthProfile = HealthProfile(),
    /** 已提醒过的忌口（日期+关键词），避免同日重复骚扰：格式 "2026-12-01|啤酒" */
    val tabooReminded: List<String> = emptyList(),
    /** 用户自定义的更新清单地址；空则回退到内置 strings.xml 配置 */
    val updateManifestUrl: String = "",
    /** 我的菜谱：用户自定义过的食物，可重复使用，只增删由用户决定 */
    val savedMeals: List<SavedMeal> = emptyList(),
)

/**
 * 我的菜谱条目。
 * 用户反馈：自定义餐饮每次都要重新输参数，所以允许「保存下来一直用」。
 */
@Serializable
data class SavedMeal(
    val id: String,
    val name: String,
    /** 一份的重量（g）；按份记录时可为 0 */
    val grams: Double = 0.0,
    val kcal: Double,
    val protein: Double = 0.0,
    val carb: Double = 0.0,
    val fat: Double = 0.0,
    val createdAt: Long = 0L,
    /** 用过几次，列表按常用排序 */
    val usedCount: Int = 0,
)
