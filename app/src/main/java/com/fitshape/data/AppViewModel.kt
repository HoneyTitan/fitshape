package com.fitshape.data

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import kotlinx.coroutines.launch
import androidx.lifecycle.viewModelScope
import com.fitshape.core.CalorieMath
import com.fitshape.core.DailyBurn
import com.fitshape.core.DailyBurnBreakdown
import com.fitshape.core.DailyReview
import com.fitshape.core.EnergyTarget
import com.fitshape.core.PlanCycle
import com.fitshape.core.Planner
import com.fitshape.core.Review
import com.fitshape.core.WeightReconciler
import com.fitshape.core.WorkoutMath
import com.fitshape.model.AppData
import com.fitshape.model.BodyLog
import com.fitshape.model.DailyActivity
import com.fitshape.model.Exercise
import com.fitshape.model.Food
import com.fitshape.model.MealEntry
import com.fitshape.model.MealType
import com.fitshape.model.PlanDay
import com.fitshape.model.Profile
import com.fitshape.model.WorkoutDraft
import com.fitshape.model.WorkoutRecord
import com.fitshape.core.ActivityIntensity
import java.time.LocalDate
import java.util.UUID
import kotlin.math.roundToInt

data class Intake(val kcal: Double = 0.0, val protein: Double = 0.0, val carb: Double = 0.0, val fat: Double = 0.0)

class AppViewModel(app: Application) : AndroidViewModel(app) {

    private val store = Store(app)

    val exercises: List<Exercise> = Content.exercises(app)
    val foods: List<Food> = Content.foods(app)
    private val exerciseMap: Map<String, Exercise> = exercises.associateBy { it.id }

    var data by mutableStateOf(store.load())
        private set

    val profile: Profile? get() = data.profile
    val plan get() = data.plan

    /** 当前要进入的训练日（导航用，避免把 Parcelable 塞进栈） */
    var pendingWorkoutDay by mutableStateOf<PlanDay?>(null)

    // ---------- 时间与今日数据 ----------
    fun today(): LocalDate = LocalDate.now()

    fun todayIso(): String = today().toString()

    fun isoDaysAgo(days: Long): String = today().minusDays(days).toString()

    fun isoDaysAgo(days: Int): String = isoDaysAgo(days.toLong())

    /** 最近一次记录的体重（按日期取，不按列表顺序）；没有记录则用建档体重 */
    fun currentWeightKg(): Double =
        com.fitshape.core.BodyTrend.latestWeight(data.logs) ?: profile?.startWeightKg ?: 0.0

    /** 最近一次记录的体脂（按日期取）；没有记录则退回建档体脂 */
    fun currentBodyFatPct(): Double? =
        com.fitshape.core.BodyTrend.latestBodyFat(data.logs) ?: profile?.bodyFatPct

    /**
     * 建档数据 + 当前体重。
     * 用户改了体重后，起算点应跟着走，否则「已减 X kg」会一直按旧起点算。
     */
    fun effectiveProfile(): Profile? = profile?.let { p ->
        val w = currentWeightKg()
        if (w > 0) p.copy(startWeightKg = w) else p
    }

    /** 当前用能量目标（热量/蛋白/碳水/脂肪） */
    fun target(): EnergyTarget? {
        val p = effectiveProfile() ?: return null
        return CalorieMath.target(p, currentWeightKg())
    }

    fun workoutsOn(date: String): List<WorkoutRecord> = data.workouts.filter { it.date == date }

    fun mealsOn(date: String): List<MealEntry> = data.meals.filter { it.date == date }

    /** 某天摄入合计 */
    fun intake(date: String = todayIso()): Intake {
        val entries = mealsOn(date)
        return Intake(
            kcal = entries.sumOf { it.kcal },
            protein = entries.sumOf { it.protein },
            carb = entries.sumOf { it.carb },
            fat = entries.sumOf { it.fat },
        )
    }

    /** 某天训练消耗合计（kcal） */
    fun burnedOn(date: String): Int = workoutsOn(date).sumOf { it.kcal }


    // ---------- 应用内更新 ----------
    // 更新地址由发布者写进 strings.xml，普通用户不需要知道也不需要配置。
    private fun updater() = Updater(getApplication())

    var updateState by mutableStateOf<UpdateState>(UpdateState.Idle)

    /** 最近一次检查完成的时刻（毫秒）；用于界面上显示「刚刚检查」，让用户知道按钮真的生效了 */
    var lastUpdateCheckAt by mutableStateOf(0L)
        private set
    private var autoChecked = false

    fun appVersionName(): String = updater().currentVersionName()

    /** 发布者是否配置了更新地址；没配置就完全不显示更新入口 */
    fun updateConfigured(): Boolean = updater().isConfigured()

    /** 启动后自动检查一次（只查一次，失败静默，不打扰用户） */
    fun autoCheckUpdateOnce() {
        if (autoChecked) return
        autoChecked = true
        if (!updater().isConfigured()) return
        viewModelScope.launch {
            updateState = UpdateState.Checking
            updateState = updater().check()
            lastUpdateCheckAt = System.currentTimeMillis()
        }
    }

    fun checkUpdateNow() {
        if (!updater().isConfigured()) return
        viewModelScope.launch {
            updateState = UpdateState.Checking
            updateState = updater().check()
            lastUpdateCheckAt = System.currentTimeMillis()
        }
    }

    /**
     * 一键更新：后台下载 → 校验 → 自动拉起系统安装界面。
     * 用户只需要在最开始点一次「立即更新」，之后不用再操作 App。
     */
    fun startUpdate() {
        viewModelScope.launch {
            val target = (updateState as? UpdateState.Available)?.manifest
                ?: (updater().check() as? UpdateState.Available)?.manifest
                ?: return@launch
            updateState = UpdateState.Downloading(0L, target.sizeBytes)
            val result = updater().download(target) { got, total ->
                updateState = UpdateState.Downloading(got, total)
            }
            updateState = result
            if (result is UpdateState.ReadyToInstall) {
                updateState = UpdateState.Installing
                val ok = updater().install(result.file)
                if (!ok) {
                    updateState = UpdateState.Failed("无法打开安装程序，请检查是否允许安装未知应用")
                }
            }
        }
    }

    // ---------- 训练 ----------
    /**
     * 下一个该练的计划日（按「第几次训练」推进，而不是死绑星期几）。
     * 用户临时有事不会导致训练丢失，未完成的那次自然成为下一次。
     */
    fun nextPlanDay(): PlanDay? {
        val p = plan ?: return null
        return PlanCycle.nextDay(p, data.workouts)
    }

    /** 本轮进度（已练 X / 共 N） */
    fun planProgress(): PlanCycle.Progress? = plan?.let { PlanCycle.progress(it, data.workouts) }

    /** 本轮是否已全部完成 */
    fun isPlanCycleComplete(): Boolean = plan?.let { PlanCycle.isCycleComplete(it, data.workouts) } ?: false

    /**
     * 一轮练完后自动生成下一轮（需求：软件监测到练完就自己更新计划）。
     * 返回是否发生了自动更新，供 UI 提示用户。
     */
    fun autoRenewCycleIfNeeded(): Boolean {
        if (!isPlanCycleComplete()) return false
        val p = effectiveProfile() ?: return false
        val t = CalorieMath.target(p, currentWeightKg())
        val old = plan ?: return false
        // 固定 seed：同一档案条件下换轮时动作保持稳定，避免用户每次都要重新适应
        val seed = (p.createdAt / 1000L) * 31 + (old.cycleIndex + 1)
        val next = Planner.generate(p, exercises, t, seed, week = 1).copy(
            cycleStartDate = todayIso(),
            cycleIndex = old.cycleIndex + 1,
            skippedDates = emptyList(),
        )
        mutate { it.copy(plan = next) }
        return true
    }

    /** 今天不能练：记录顺延（不删任何训练记录，下一次仍是同一个训练日） */
    fun skipToday() {
        val p = plan ?: return
        val iso = todayIso()
        if (p.skippedDates.contains(iso)) return
        mutate { it.copy(plan = p.copy(skippedDates = p.skippedDates + iso)) }
    }

    fun wasSkipped(date: String = todayIso()): Boolean = plan?.skippedDates?.contains(date) == true

    /** 打卡日历某天的状态 */
    fun checkInStatusOf(date: String): com.fitshape.core.CheckInStatus {
        val p = profile
        val scheduled = Planner.trainingWeekdays(p?.weeklyDays ?: 3)
        val trained = data.workouts.filter { it.date == date }.isNotEmpty()
        return com.fitshape.core.CheckInCalendar.statusOf(date, todayIso(), if (trained) setOf(date) else emptySet(), scheduled)
    }

    fun checkInDatesOfMonth(year: Int, month: Int): List<String> =
        com.fitshape.core.CheckInCalendar.datesOfMonth(year, month)

    fun checkInStatsOf(year: Int, month: Int): com.fitshape.core.CheckInStats {
        val p = profile
        val dates = checkInDatesOfMonth(year, month)
        val trained = data.workouts.map { it.date }.toSet()
        return com.fitshape.core.CheckInCalendar.statsOf(
            dates = dates,
            today = todayIso(),
            trainedDates = trained,
            scheduledWeekdays = Planner.trainingWeekdays(p?.weeklyDays ?: 3),
        )
    }

    fun trainedDatesSet(): Set<String> = data.workouts.map { it.date }.toSet()

    fun planDayForToday(): PlanDay? {
        val p = profile ?: return null
        val days = Planner.trainingWeekdays(p.weeklyDays).sorted()
        val idx = days.indexOf(today().dayOfWeek.value)
        if (idx < 0) return null
        return plan?.days?.getOrNull(idx)
    }

    fun nextTrainingDay(): Pair<LocalDate, PlanDay>? {
        val p = profile ?: return null
        val days = Planner.trainingWeekdays(p.weeklyDays).sorted()
        for (offset in 0..7) {
            val d = today().plusDays(offset.toLong())
            val idx = days.indexOf(d.dayOfWeek.value)
            if (idx >= 0) {
                val day = plan?.days?.getOrNull(idx) ?: continue
                return d to day
            }
        }
        return null
    }

    fun estimateKcal(day: PlanDay): Int =
        WorkoutMath.estimateKcal(day, exerciseMap, currentWeightKg())

    fun exercise(id: String?): Exercise? = id?.let { exerciseMap[it] }

    // ---------- 复盘 ----------
    fun slopeKgPerWeek(): Pair<Double?, Int> {
        val cutoff = isoDaysAgo(21)
        val weights = data.logs
            .filter { it.date >= cutoff && it.weightKg != null && it.weightKg!! > 0 }
            .map { it.date to it.weightKg!! }
        return CalorieMath.weeklySlope(weights) to weights.size
    }

    fun reviewForToday(): DailyReview? {
        val t = target() ?: return null
        val p = profile ?: return null
        val intake = intake(todayIso())
        val burned = burnedOn(todayIso())
        val todayWorkouts = workoutsOn(todayIso())
        val trained = todayWorkouts.sumOf { it.minutes }
        val (slope, logDays) = slopeKgPerWeek()
        return Review.daily(
            target = t,
            intakeKcal = intake.kcal,
            proteinG = intake.protein,
            burnedKcal = burned.toDouble(),
            trainedMinutes = trained,
            isTrainingDay = Planner.isTrainingWeekday(p.weeklyDays, today().dayOfWeek.value),
            workoutDone = todayWorkouts.isNotEmpty(),
            conditions = data.healthProfile.conditions,
            slopeKgPerWeek = slope,
            logDays = logDays,
        )
    }

    /** 最近 7 天的摄入 / 预算 / 训练，用于记录页小柱状图 */
    fun last7Days(): List<Triple<String, Intake, Int>> = (6 downTo 0).map { d ->
        val iso = isoDaysAgo(d.toLong())
        Triple(iso, intake(iso), burnedOn(iso))
    }

    fun weightSeries(days: Int = 90): List<Pair<String, Double>> =
        data.logs.filter { it.weightKg != null && it.date >= isoDaysAgo(days.toLong()) }
            .map { it.date to it.weightKg!! }

    fun bodyFatSeries(days: Int = 90): List<Pair<String, Double>> =
        data.logs.filter { it.bodyFatPct != null && it.date >= isoDaysAgo(days.toLong()) }
            .map { it.date to it.bodyFatPct!! }

    /** 目标体重/体脂推荐：去脂体重不变，只调整脂肪 */
    fun recommendTarget(profile: Profile): Pair<Double, Double> {
        val bf = CalorieMath.resolveBodyFat(profile, profile.startWeightKg).first
        val goalBf = profile.goal.bfMin + (profile.goal.bfMax - profile.goal.bfMin) * 0.45
        val weight = CalorieMath.targetWeightForBodyFat(profile.startWeightKg, bf, goalBf)
        return (weight * 10).toInt() / 10.0 to goalBf
    }

    // ---------- 变更 ----------
    private fun mutate(block: (AppData) -> AppData) {
        val next = block(data)
        data = next
        store.save(next)
    }

    fun completeOnboarding(profile: Profile) {
        val targetWeight = if (profile.targetWeightKg > 0) profile.targetWeightKg else recommendTarget(profile).first
        val base = profile.copy(targetWeightKg = targetWeight)
        val bf = CalorieMath.resolveBodyFat(base, base.startWeightKg).first
        val withTarget = base.copy(bodyFatPct = base.bodyFatPct ?: bf)
        val initialLog = BodyLog(
            date = todayIso(),
            weightKg = withTarget.startWeightKg,
            bodyFatPct = withTarget.bodyFatPct ?: bf,
            waistCm = withTarget.waistCm,
            note = "初始记录",
        )
        val energy = CalorieMath.target(withTarget, withTarget.startWeightKg)
        val plan = Planner.generate(withTarget, exercises, energy, withTarget.createdAt, week = 1)
            .copy(cycleStartDate = todayIso(), cycleIndex = 1)
        mutate {
            it.copy(
                profile = withTarget,
                plan = plan,
                logs = listOf(initialLog) + it.logs.filter { l -> l.date != initialLog.date },
            )
        }
    }

    fun regeneratePlan() {
        val p = effectiveProfile() ?: return
        val t = CalorieMath.target(p, currentWeightKg())
        // 固定 seed：同条件重新生成动作稳定，不随毫秒变化
        val seed = p.createdAt / 1000L * 17
        val plan = Planner.generate(p, exercises, t, seed, week = 1).copy(
            cycleStartDate = todayIso(),
            cycleIndex = (this.plan?.cycleIndex ?: 0) + 1,
        )
        mutate { it.copy(plan = plan) }
    }

    fun updateProfile(profile: Profile) {
        mutate { it.copy(profile = profile) }
        regeneratePlan()
    }

    fun addMeal(food: Food, grams: Double, meal: MealType, date: String = todayIso()) {
        if (grams <= 0) return
        val ratio = grams / if (food.per > 0) food.per else 100.0
        val entry = MealEntry(
            id = UUID.randomUUID().toString(),
            date = date,
            foodId = food.id,
            name = food.name,
            meal = meal,
            grams = grams,
            kcal = food.kcal * ratio,
            protein = food.protein * ratio,
            carb = food.carb * ratio,
            fat = food.fat * ratio,
        )
        mutate { it.copy(meals = it.meals + entry) }
    }

    fun addCustomMeal(name: String, kcal: Double, protein: Double, carb: Double, fat: Double, meal: MealType) {
        if (kcal <= 0 && protein <= 0 && carb <= 0 && fat <= 0) return
        val entry = MealEntry(
            id = UUID.randomUUID().toString(),
            date = todayIso(),
            foodId = "custom",
            name = name.ifBlank { "自定义食物" },
            meal = meal,
            grams = 0.0,
            kcal = kcal,
            protein = protein,
            carb = carb,
            fat = fat,
        )
        mutate { it.copy(meals = it.meals + entry) }
    }

    fun deleteMeal(id: String) = mutate { d -> d.copy(meals = d.meals.filterNot { it.id == id }) }

    // ---------- 我的菜谱（自定义食物持久化） ----------
    fun savedMeals(): List<com.fitshape.model.SavedMeal> =
        data.savedMeals.sortedWith(compareByDescending<com.fitshape.model.SavedMeal> { it.usedCount }.thenByDescending { it.createdAt })

    /** 保存自定义食物到菜谱（同名同参数不重复添加） */
    fun saveToMenu(name: String, grams: Double, kcal: Double, protein: Double, carb: Double, fat: Double) {
        val n = name.trim()
        if (n.isBlank() || (kcal <= 0 && protein <= 0 && carb <= 0 && fat <= 0)) return
        val exists = data.savedMeals.any {
            it.name == n && kotlin.math.abs(it.kcal - kcal) < 0.5 && kotlin.math.abs(it.grams - grams) < 0.5
        }
        if (exists) return
        val item = com.fitshape.model.SavedMeal(
            id = UUID.randomUUID().toString(),
            name = n,
            grams = grams,
            kcal = kcal,
            protein = protein,
            carb = carb,
            fat = fat,
            createdAt = System.currentTimeMillis(),
        )
        mutate { it.copy(savedMeals = it.savedMeals + item) }
    }

    fun deleteSavedMeal(id: String) = mutate { d -> d.copy(savedMeals = d.savedMeals.filterNot { it.id == id }) }

    /** 把菜谱条目加进今天某一餐，并累加使用次数 */
    fun addSavedMealToMeal(id: String, meal: MealType) {
        val item = data.savedMeals.firstOrNull { it.id == id } ?: return
        val entry = MealEntry(
            id = UUID.randomUUID().toString(),
            date = todayIso(),
            foodId = "saved",
            name = item.name,
            meal = meal,
            grams = item.grams,
            kcal = item.kcal,
            protein = item.protein,
            carb = item.carb,
            fat = item.fat,
        )
        mutate { d ->
            d.copy(
                meals = d.meals + entry,
                savedMeals = d.savedMeals.map { if (it.id == id) it.copy(usedCount = it.usedCount + 1) else it },
            )
        }
    }

    /** 最近一次体重变化幅度，供 UI 提示「目标已联动」 */
    var lastWeightReconciled by mutableStateOf<Pair<Double, Double>?>(null)
        private set

    fun logBody(weightKg: Double?, bodyFatPct: Double?, waistCm: Double? = null) {
        if (weightKg == null && bodyFatPct == null && waistCm == null) return
        val date = todayIso()
        val existing = data.logs.firstOrNull { it.date == date }
        val merged = BodyLog(
            date = date,
            weightKg = weightKg ?: existing?.weightKg,
            bodyFatPct = bodyFatPct ?: existing?.bodyFatPct,
            waistCm = waistCm ?: existing?.waistCm,
            note = existing?.note ?: "",
            source = "manual",
        )
        mutate { d ->
            d.copy(logs = (d.logs.filterNot { it.date == date } + merged).sortedBy { it.date })
        }
        // 需求5：体重/体脂变化后按去脂体重守恒重算目标，写回档案（不重排计划，避免用户困惑）
        val p = profile
        val newW = merged.weightKg
        val newBf = merged.bodyFatPct
        if (p != null && newW != null && p.targetWeightKg > 0 && newW > 0) {
            val bf = newBf ?: CalorieMath.resolveBodyFat(p, newW).first
            val (tw, tb) = WeightReconciler.reconcile(p, newW, bf)
            mutate { d ->
                d.copy(profile = d.profile?.copy(targetWeightKg = tw, targetBodyFatPct = tb))
            }
            lastWeightReconciled = tw to tb
        }
    }

    fun saveWorkout(day: PlanDay, minutes: Int, kcal: Int, doneSets: Int, totalSets: Int, fromDraft: Boolean = false) {
        val record = WorkoutRecord(
            id = UUID.randomUUID().toString(),
            date = todayIso(),
            dayIndex = day.index,
            title = day.title,
            minutes = minutes,
            kcal = kcal,
            doneSets = doneSets,
            totalSets = totalSets,
            source = if (fromDraft) "recovered_draft" else "manual",
        )
        mutate {
            it.copy(
                workouts = it.workouts + record,
                draft = null,
                // 撤销栈只保留当日最近 3 笔
                undoableWorkoutIds = (it.undoableWorkoutIds + record.id).takeLast(3),
            )
        }
    }

    /** 误点「完成训练」后可撤销本次记录（需求3） */
    fun undoLastWorkout(): Boolean {
        val id = data.undoableWorkoutIds.lastOrNull() ?: return false
        mutate {
            it.copy(
                workouts = it.workouts.filterNot { w -> w.id == id },
                undoableWorkoutIds = it.undoableWorkoutIds.filterNot { it == id },
            )
        }
        return true
    }

    // ---------- 训练草稿（需求3：误点退出也不丢失） ----------
    fun saveDraft(draft: WorkoutDraft) = mutate { it.copy(draft = draft) }

    fun loadDraft(): WorkoutDraft? = data.draft?.takeIf { it.date == todayIso() }

    fun clearDraft() = mutate { it.copy(draft = null) }

    // ---------- 日常活动消耗（需求3） ----------
    fun activityOn(date: String): DailyActivity =
        data.dailyActivity.firstOrNull { it.date == date } ?: DailyActivity(date = date)

    fun setDailyActivity(activity: DailyActivity) = mutate { d ->
        d.copy(dailyActivity = d.dailyActivity.filterNot { it.date == activity.date } + activity)
    }

    /** 当日日常活动消耗拆分（睡眠/工作学习/家务/娱乐/静息） */
    fun dailyBurnBreakdown(date: String = todayIso()): DailyBurnBreakdown {
        val a = activityOn(date)
        val w = currentWeightKg().takeIf { it > 0 } ?: profile?.startWeightKg ?: 70.0
        val intensity = when (profile?.activity) {
            com.fitshape.model.ActivityLevel.SEDENTARY -> ActivityIntensity.SEDENTARY
            com.fitshape.model.ActivityLevel.LIGHT -> ActivityIntensity.SEDENTARY
            com.fitshape.model.ActivityLevel.MODERATE -> ActivityIntensity.MODERATE
            else -> ActivityIntensity.ACTIVE
        }
        return DailyBurn.breakdown(w, a.sleepH, a.workStudyH, a.choresH, a.leisureH, intensity)
    }

    /** 当日总消耗 = 日常活动总消耗 + 训练净消耗（两者口径不同，不重复计算） */
    fun totalBurnOn(date: String = todayIso()): Int =
        dailyBurnBreakdown(date).totalKcal.roundToInt() + burnedOn(date)

    // ---------- 疾病 / 忌口档案（需求：记录疾病、忌口、误食提醒） ----------
    fun healthProfile(): com.fitshape.model.HealthProfile = data.healthProfile

    fun updateHealthProfile(conditions: List<String>, tabooFoods: List<String>, note: String = "") {
        mutate { it.copy(healthProfile = com.fitshape.model.HealthProfile(conditions, tabooFoods, note)) }
    }

    /** 有效忌口词 = 用户自填 + 疾病默认（合并去重） */
    fun effectiveTaboos(): List<String> = com.fitshape.core.DietaryGuard.mergeTaboos(
        userTaboos = data.healthProfile.tabooFoods,
        conditions = data.healthProfile.conditions,
    )

    /** 食物名命中哪些忌口词 */
    fun checkTaboo(foodName: String): List<String> =
        com.fitshape.core.DietaryGuard.hits(foodName, effectiveTaboos())

    private fun tabooKey(hit: String) = "${todayIso()}|$hit"

    fun wasRemindedToday(hit: String): Boolean = data.tabooReminded.contains(tabooKey(hit))

    /** 记录已提醒，避免同一天同一忌口词反复骚扰 */
    fun markTabooReminded(hit: String) = mutate { d ->
        d.copy(tabooReminded = (d.tabooReminded + tabooKey(hit)).distinct().takeLast(60))
    }

    fun addWater(ml: Int) = mutate { it.copy(waterMl = (it.waterMl + ml).coerceAtLeast(0)) }

    fun clearTodayMeals() = mutate { d -> d.copy(meals = d.meals.filterNot { it.date == todayIso() }) }

    fun resetAll() {
        store.reset()
        data = AppData()
    }

    fun storagePath(): String = store.exportPath()

    /** 当前是第几周、处在适应期还是建设期 */
    fun progressionNow(): com.fitshape.core.Progression.Plan {
        val p = profile ?: return com.fitshape.core.Progression.of(1, com.fitshape.model.Experience.BEGINNER, 22.0)
        val week = com.fitshape.core.Progression.weekIndexFor(plan?.cycleStartDate ?: "", todayIso())
        val bmi = com.fitshape.core.Progression.bmiOf(p.heightCm, currentWeightKg())
        return com.fitshape.core.Progression.of(week, p.experience, bmi)
    }
    /** 换一个练同一部位的动作 */
    fun swapExercise(dayIndex: Int, fromId: String, toId: String) {
        val p = plan ?: return
        val days = p.days.map { d ->
            if (d.index != dayIndex) d
            else d.copy(exercises = d.exercises.map { pe ->
                if (pe.exerciseId == fromId) pe.copy(exerciseId = toId) else pe
            })
        }
        mutate { it.copy(plan = p.copy(days = days)) }
    }
    /** 给某个动作找替换候选 */
    fun swapCandidates(fromId: String): List<com.fitshape.model.Exercise> {
        val current = exercise(fromId) ?: return emptyList()
        val allowed = (profile?.equipment?.map { it.id }?.toSet() ?: emptySet()) + com.fitshape.model.Equipment.FREE_WEIGHT_IDS
        return com.fitshape.core.ExerciseSwap.alternatives(current, exercises, allowed, limit = 4)
    }
}
