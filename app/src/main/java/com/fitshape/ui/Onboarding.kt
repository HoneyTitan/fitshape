package com.fitshape.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fitshape.core.CalorieMath
import com.fitshape.core.EnergyTarget
import com.fitshape.core.Phase
import com.fitshape.data.AppViewModel
import com.fitshape.model.ActivityLevel
import com.fitshape.model.Equipment
import com.fitshape.model.Experience
import com.fitshape.model.FocusArea
import com.fitshape.model.Gender
import com.fitshape.model.GoalBody
import com.fitshape.model.Profile
import com.fitshape.ui.theme.LocalFsPalette
import kotlin.math.abs

private const val STEP_COUNT = 6

@Composable
fun OnboardingScreen(vm: AppViewModel) {
    var step by remember { mutableIntStateOf(0) }
    var gender by remember { mutableStateOf(Gender.MALE) }
    var ageText by remember { mutableStateOf("24") }
    var heightText by remember { mutableStateOf("172") }
    var weightText by remember { mutableStateOf("70") }
    var bfText by remember { mutableStateOf("") }
    var neckText by remember { mutableStateOf("") }
    var waistText by remember { mutableStateOf("") }
    var hipText by remember { mutableStateOf("") }
    var showGirth by remember { mutableStateOf(false) }
    var goal by remember { mutableStateOf(GoalBody.M_ATHLETIC) }
    var focus by remember { mutableStateOf(setOf(FocusArea.FULL)) }
    var activity by remember { mutableStateOf(ActivityLevel.MODERATE) }
    var experience by remember { mutableStateOf(Experience.BEGINNER) }
    var days by remember { mutableIntStateOf(3) }
    var equipment by remember { mutableStateOf(setOf(Equipment.BODYWEIGHT, Equipment.MAT)) }
    var rate by remember { mutableStateOf(0.75) }
    var accepted by remember { mutableStateOf(false) }

    val height = heightText.toDoubleOrNull()
    val weight = weightText.toDoubleOrNull()
    val age = ageText.toIntOrNull()
    val heightOk = height != null && height in 120.0..220.0
    val weightOk = weight != null && weight in 30.0..250.0
    val ageOk = age != null && age in 14..80
    val bmi = if (heightOk && weightOk) CalorieMath.bmi(weight!!, height!!) else null
    val navyBf = remember(neckText, waistText, hipText, heightText, gender) {
        if (!heightOk) null else {
            val n = neckText.toDoubleOrNull()
            val w = waistText.toDoubleOrNull()
            val hp = hipText.toDoubleOrNull()
            if (gender == Gender.MALE) {
                if (n != null && w != null) CalorieMath.navyBodyFatMale(w, n, height!!) else null
            } else {
                if (n != null && w != null && hp != null) CalorieMath.navyBodyFatFemale(w, hp, n, height!!) else null
            }
        }
    }
    val bfInput = bfText.toDoubleOrNull()?.takeIf { it in 4.0..60.0 }
    val resolvedBf = bfInput ?: navyBf ?: bmi?.let { CalorieMath.estimateBodyFatFromBmi(gender, age ?: 25, it) }

    fun buildProfile(targetWeight: Double, targetBf: Double): Profile? {
        if (!heightOk || !weightOk || !ageOk) return null
        return Profile(
            gender = gender,
            age = age!!,
            heightCm = height!!,
            startWeightKg = weight!!,
            bodyFatPct = bfInput ?: navyBf,
            neckCm = neckText.toDoubleOrNull(),
            waistCm = waistText.toDoubleOrNull(),
            hipCm = hipText.toDoubleOrNull(),
            activity = activity,
            experience = experience,
            weeklyDays = days,
            goal = goal,
            focus = focus.toList(),
            equipment = equipment.toList(),
            targetWeightKg = targetWeight,
            targetBodyFatPct = targetBf,
            ratePct = rate,
            createdAt = System.currentTimeMillis(),
        )
    }

    val previewProfile = if (heightOk && weightOk && ageOk && resolvedBf != null) {
        val base = buildProfile(0.0, 0.0)
        base?.let { vm.recommendTarget(it) }?.let { (tw, tb) -> buildProfile(tw, tb) }
    } else null
    val preview: EnergyTarget? = previewProfile?.let {
        runCatching { CalorieMath.target(it, it.startWeightKg) }.getOrNull()
    }

    fun next() {
        step = (step + 1).coerceAtMost(STEP_COUNT - 1)
    }

    fun back() {
        if (step == 0) return
        step -= 1
    }

    val scroll = rememberScrollState()
    LaunchedEffect(step) { scroll.scrollTo(0) }

    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).imePadding()
    ) {
        // 顶部
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (step > 0) {
                Box(
                    Modifier.size(48.dp).clickable { back() },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.ArrowBack, "返回", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                Spacer(Modifier.size(38.dp))
            }
            Spacer(Modifier.width(8.dp))
            ProgressDots(STEP_COUNT, step, Modifier.weight(1f))
            Text(
                "${step + 1}/$STEP_COUNT",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Column(
            Modifier.weight(1f).verticalScroll(scroll).padding(horizontal = 20.dp)
        ) {
            when (step) {
                0 -> WelcomeStep()
                1 -> BasicsStep(
                    gender = gender, onGender = { g ->
                        gender = g
                        goal = GoalBody.forGender(g).first()
                        focus = if (g == Gender.FEMALE) setOf(FocusArea.LEGS) else setOf(FocusArea.FULL)
                    },
                    ageText = ageText, heightText = heightText, weightText = weightText, bfText = bfText,
                    onAge = { ageText = it }, onHeight = { heightText = it }, onWeight = { weightText = it },
                    onBf = { bfText = it },
                    showGirth = showGirth, onToggleGirth = { showGirth = !showGirth },
                    neckText = neckText, waistText = waistText, hipText = hipText,
                    onNeck = { neckText = it }, onWaist = { waistText = it }, onHip = { hipText = it },
                    bmi = bmi, bodyFat = resolvedBf, bodyFatEstimated = bfInput == null && navyBf == null,
                )
                2 -> GoalStep(gender, goal) { goal = it }
                3 -> FocusStep(focus) { f -> focus = if (f in focus) focus - f else focus + f }
                4 -> ConditionStep(
                    activity = activity, onActivity = { activity = it },
                    experience = experience, onExperience = { experience = it },
                    days = days, onDays = { days = it },
                    equipment = equipment,
                    onEquipment = { e ->
                        equipment = if (e == Equipment.BODYWEIGHT) {
                            setOf(Equipment.BODYWEIGHT, Equipment.MAT)
                        } else if (e in equipment) equipment - e else equipment + e
                    },
                )
                5 -> TargetStep(
                    profile = previewProfile, preview = preview, goal = goal,
                    rate = rate, onRate = { rate = it },
                    accepted = accepted, onAccepted = { accepted = it },
                )
            }
            Spacer(Modifier.height(24.dp))
        }

        // 底部按钮
        Column(Modifier.padding(20.dp)) {
            val enabled = when (step) {
                0 -> true
                1 -> heightOk && weightOk && ageOk
                2 -> true
                3 -> true
                4 -> true
                5 -> accepted && preview != null
                else -> true
            }
            PrimaryButton(
                text = if (step == 0) "开始设定" else if (step == STEP_COUNT - 1) "生成我的计划" else "继续",
                modifier = Modifier.fillMaxWidth(),
                enabled = enabled,
            ) {
                if (step == STEP_COUNT - 1) {
                    previewProfile?.let { vm.completeOnboarding(it) }
                } else if (step == 0) {
                    next()
                } else {
                    next()
                }
            }
            if (step == 1 && !(heightOk && weightOk && ageOk)) {
                Text(
                    "请填写 14–80 岁、120–220 cm、30–250 kg 之间的合理数值",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(top = 8.dp).fillMaxWidth(),
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun WelcomeStep() {
    val palette = LocalFsPalette.current
    Column {
        Spacer(Modifier.height(12.dp))
        Caps("FITSHAPE · 塑形计划")
        Spacer(Modifier.height(14.dp))
        Text(
            "先记录\n现在的你",
            style = MaterialTheme.typography.displaySmall,
            color = MaterialTheme.colorScheme.onSurface,
            lineHeight = 44.sp,
        )
        Spacer(Modifier.height(12.dp))
        Text(
            "选一个想成为的样子，剩下的每天只做一件事：按今天的计划吃完、练完、睡前称一次。",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(28.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            listOf(GoalBody.M_LEAN, GoalBody.M_ATHLETIC, GoalBody.M_MUSCULAR).forEachIndexed { i, g ->
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                    BodySilhouette(
                        goal = g,
                        modifier = Modifier.height(150.dp).fillMaxWidth(),
                        color = if (i == 1) palette.accent else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                        showGround = false,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(g.label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Spacer(Modifier.height(26.dp))
        FsCard(container = MaterialTheme.colorScheme.surfaceContainer) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                listOf(
                    "① 用 BMR / TDEE 算出你每天该吃多少" to "已知体脂会用 Katch-McArdle，更接近真实",
                    "② 按现有器械生成每周训练" to "没有器械也能练，动作会自动替换",
                    "③ 每天复盘一次" to "没达标会说清差在哪、明天怎么补",
                ).forEach { (title, sub) ->
                    Column {
                        Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                        Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Text(
            "本应用提供的是基于公开公式的估算与训练建议，不构成医疗建议。孕期、心血管疾病、进食障碍史或 BMI<18.5 的人群请先咨询医生。",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
            lineHeight = 16.sp,
        )
    }
}

@Composable
private fun BasicsStep(
    gender: Gender,
    onGender: (Gender) -> Unit,
    ageText: String,
    heightText: String,
    weightText: String,
    bfText: String,
    onAge: (String) -> Unit,
    onHeight: (String) -> Unit,
    onWeight: (String) -> Unit,
    onBf: (String) -> Unit,
    showGirth: Boolean,
    onToggleGirth: () -> Unit,
    neckText: String,
    waistText: String,
    hipText: String,
    onNeck: (String) -> Unit,
    onWaist: (String) -> Unit,
    onHip: (String) -> Unit,
    bmi: Double?,
    bodyFat: Double?,
    bodyFatEstimated: Boolean,
) {
    Column {
        Text("你的基础数据", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(4.dp))
        Text(
            "这些只存在手机本地，用来计算热量与目标。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Gender.entries.forEach { g ->
                val selected = gender == g
                val palette = LocalFsPalette.current
                Surface(
                    modifier = Modifier.weight(1f).height(132.dp).clickable { onGender(g) },
                    shape = RoundedCornerShape(24.dp),
                    color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceContainer,
                    border = androidx.compose.foundation.BorderStroke(
                        1.5.dp,
                        if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                    ),
                ) {
                    Column(Modifier.padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        BodySilhouette(
                            goal = if (g == Gender.MALE) GoalBody.M_ATHLETIC else GoalBody.F_ATHLETIC,
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            color = if (selected) palette.accent else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                            showGround = false,
                        )
                        Text(
                            g.label,
                            style = MaterialTheme.typography.titleMedium,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            NumberField("年龄", ageText, "岁", Modifier.weight(1f)) { onAge(it) }
            NumberField("身高", heightText, "cm", Modifier.weight(1f)) { onHeight(it) }
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            NumberField("体重", weightText, "kg", Modifier.weight(1f)) { onWeight(it) }
            NumberField("体脂率（可留空）", bfText, "%", Modifier.weight(1f)) { onBf(it) }
        }
        Spacer(Modifier.height(16.dp))
        if (bmi != null) {
            FsCard(padding = PaddingValues(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StatTile("BMI", fmt1(bmi), "", Modifier.weight(1f))
                    StatTile(
                        "体脂" + if (bodyFatEstimated) "（估算）" else "",
                        bodyFat?.let { fmt1(it) } ?: "—", "%", Modifier.weight(1f),
                        tint = LocalFsPalette.current.accent,
                    )
                }
                if (bmi < 18.5) {
                    Spacer(Modifier.height(10.dp))
                    InfoBanner("体重偏低：本应用不会为你设置减脂缺口，会优先建议增重与力量训练。")
                }
                if (bmi >= 35) {
                    Spacer(Modifier.height(10.dp))
                    InfoBanner("BMI 偏高，建议先做一次体检；训练计划会避免高冲击跳跃动作。")
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(
            Modifier.fillMaxWidth().clickable { onToggleGirth() },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.size(18.dp).background(
                    if (showGirth) MaterialTheme.colorScheme.primary else Color.Transparent,
                    RoundedCornerShape(5.dp),
                ).then(
                    if (!showGirth) Modifier.background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(5.dp)) else Modifier
                ),
                contentAlignment = Alignment.Center,
            ) {
                if (showGirth) Icon(Icons.Rounded.Check, null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(14.dp))
            }
            Spacer(Modifier.width(10.dp))
            Text("用围度估算体脂（比 BMI 估算更准）", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
        }
        AnimatedVisibility(showGirth) {
            Column {
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    NumberField("颈围", neckText, "cm", Modifier.weight(1f)) { onNeck(it) }
                    NumberField("腰围", waistText, "cm", Modifier.weight(1f)) { onWaist(it) }
                    if (gender == Gender.FEMALE) {
                        NumberField("臀围", hipText, "cm", Modifier.weight(1f)) { onHip(it) }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "晨起空腹、呼气末测量；男性腰围平脐，女性腰围取最细处，颈围在喉结下方。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun GoalStep(gender: Gender, selected: GoalBody, onSelect: (GoalBody) -> Unit) {
    val palette = LocalFsPalette.current
    Column {
        Text("想成为什么样子", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(4.dp))
        Text(
            if (gender == Gender.MALE) "男性目标 · 体脂区间参考健康健身人群" else "女性目标 · 体脂区间参考健康健身人群",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(18.dp))
        val goals = GoalBody.forGender(gender)
        goals.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { g ->
                    val isSel = g == selected
                    Surface(
                        modifier = Modifier.weight(1f).clickable { onSelect(g) },
                        shape = RoundedCornerShape(24.dp),
                        color = if (isSel) MaterialTheme.colorScheme.primary.copy(alpha = 0.10f) else MaterialTheme.colorScheme.surfaceContainer,
                        border = androidx.compose.foundation.BorderStroke(
                            if (isSel) 1.5.dp else 1.dp,
                            if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                        ),
                    ) {
                        Column(Modifier.padding(14.dp)) {
                            BodySilhouette(
                                goal = g,
                                modifier = Modifier.height(132.dp).fillMaxWidth(),
                                color = if (isSel) palette.accent else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                                showGround = false,
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(g.label, style = MaterialTheme.typography.titleMedium)
                            Text(g.tagline, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(6.dp))
                            Tag("体脂 ${fmt0(g.bfMin)}–${fmt0(g.bfMax)}%", color = if (isSel) palette.accent else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
            Spacer(Modifier.height(12.dp))
        }
        Spacer(Modifier.height(6.dp))
        InfoBanner("目标只是方向：App 不会承诺「几周练成」，而是按每周 0.5–1% 体重的安全速度推进，并每 2 周用实测体重校准。")
    }
}

@Composable
private fun FocusStep(selected: Set<FocusArea>, onToggle: (FocusArea) -> Unit) {
    Column {
        Text("最想改善哪里", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(4.dp))
        Text(
            "可多选。它会改变训练动作的侧重与有氧安排。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(18.dp))
        val rows = FocusArea.entries.chunked(2)
        rows.forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { f ->
                    val sel = f in selected
                    Surface(
                        modifier = Modifier.weight(1f).height(56.dp).clickable { onToggle(f) },
                        shape = RoundedCornerShape(16.dp),
                        color = if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer,
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                        ),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                f.label,
                                style = MaterialTheme.typography.titleSmall,
                                color = if (sel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
        }
        Spacer(Modifier.height(10.dp))
        InfoBanner("局部减脂（只瘦腿、只瘦腰）在生理上不成立：脂肪是全身一起掉的。这里的侧重只影响训练动作分配，真正决定围度的是整体热量缺口。")
    }
}

@Composable
private fun ConditionStep(
    activity: ActivityLevel,
    onActivity: (ActivityLevel) -> Unit,
    experience: Experience,
    onExperience: (Experience) -> Unit,
    days: Int,
    onDays: (Int) -> Unit,
    equipment: Set<Equipment>,
    onEquipment: (Equipment) -> Unit,
) {
    Column {
        Text("训练条件", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(4.dp))
        Text(
            "决定计划能不能执行——只安排你真正做得到的动作。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(20.dp))
        Caps("每周训练天数")
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            (2..6).forEach { d ->
                Pill("$d 天", days == d) { onDays(d) }
            }
        }
        Spacer(Modifier.height(20.dp))
        Caps("训练经验")
        Spacer(Modifier.height(8.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Experience.entries.forEach { e ->
                SelectRow(
                    title = e.label,
                    subtitle = e.desc,
                    selected = experience == e,
                ) { onExperience(e) }
            }
        }
        Spacer(Modifier.height(20.dp))
        Caps("日常活动量（不含计划训练）")
        Spacer(Modifier.height(8.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ActivityLevel.entries.forEach { a ->
                SelectRow(
                    title = a.label,
                    subtitle = a.desc,
                    selected = activity == a,
                ) { onActivity(a) }
            }
        }
        Spacer(Modifier.height(20.dp))
        Caps("可用器械")
        Spacer(Modifier.height(8.dp))
        val rows = Equipment.entries.chunked(3)
        rows.forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { e ->
                    Box(Modifier.weight(1f)) {
                        Pill(
                            e.label,
                            e in equipment,
                            modifier = Modifier.fillMaxWidth(),
                        ) { onEquipment(e) }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
        Spacer(Modifier.height(6.dp))
        Text(
            "「徒手」默认包含在内；只有弹力带和一条单杠，也能覆盖背部和手臂。",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SelectRow(title: String, subtitle: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth().clickable { onClick() },
        shape = RoundedCornerShape(16.dp),
        color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.10f) else MaterialTheme.colorScheme.surfaceContainer,
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
        ),
    ) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                )
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (selected) {
                Icon(Icons.Rounded.Check, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun TargetStep(
    profile: Profile?,
    preview: EnergyTarget?,
    goal: GoalBody,
    rate: Double,
    onRate: (Double) -> Unit,
    accepted: Boolean,
    onAccepted: (Boolean) -> Unit,
) {
    val palette = LocalFsPalette.current
    Column {
        Text("确认目标", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(4.dp))
        Text(
            "先按推荐值开始，之后每 2 周用实测体重校准。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(18.dp))
        if (profile == null || preview == null) {
            InfoBanner("请先补全基础数据。")
            return@Column
        }
        FsCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BodySilhouette(
                    goal = goal,
                    modifier = Modifier.height(118.dp).width(78.dp),
                    color = palette.accent,
                    showGround = false,
                )
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Caps(goal.label)
                    Text(
                        "${fmt1(profile.startWeightKg)} → ${fmt1(profile.targetWeightKg)} kg",
                        style = MaterialTheme.typography.headlineSmall,
                    )
                    Text(
                        "体脂 ${fmt1(preview.goalBodyFatPct)}% · 目标体重按去脂体重不变推算",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Divider2()
            Spacer(Modifier.height(8.dp))
            KeyValueRow("基础代谢 BMR", "${fmt0(preview.bmr)} kcal")
            KeyValueRow("每日总消耗 TDEE", "${fmt0(preview.tdee)} kcal")
            KeyValueRow("每日目标摄入", "${fmt0(preview.kcal)} kcal", palette.accent)
            KeyValueRow(
                "三大营养素",
                "蛋白 ${fmt0(preview.proteinG)} / 碳水 ${fmt0(preview.carbG)} / 脂肪 ${fmt0(preview.fatG)} g",
            )
            KeyValueRow(
                "预计周期",
                preview.etaWeeks?.let { w ->
                    val lo = (w * 0.85).toInt().coerceAtLeast(1)
                    val hi = (w * 1.25).toInt().coerceAtLeast(lo + 1)
                    "$lo–$hi 周（按每周 ${fmt1(abs(preview.weeklyChangeKg))} kg）"
                } ?: "维持/重塑，无需减重",
                palette.lime,
            )
        }
        Spacer(Modifier.height(18.dp))
        Caps("减重 / 增重速度")
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(0.5 to "温和", 0.75 to "标准", 1.0 to "激进").forEach { (v, label) ->
                Pill("$label ${fmt1(v)}%/周", rate == v) { onRate(v) }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            "超过每周 1% 体重的速度容易掉肌肉，App 会自动收敛到安全上限。",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(18.dp))
        if (preview.assumedBodyFat) {
            InfoBanner("体脂为估算值（未填体脂/围度）。用 2 周体重趋势校准，比一次估算更可靠。")
            Spacer(Modifier.height(12.dp))
        }
        if (preview.notes.isNotEmpty()) {
            FsCard(padding = PaddingValues(14.dp), container = MaterialTheme.colorScheme.surfaceContainerHigh) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    preview.notes.forEach { note ->
                        Text(
                            "· $note",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
        Row(
            Modifier.fillMaxWidth().clickable { onAccepted(!accepted) },
            verticalAlignment = Alignment.Top,
        ) {
            Checkbox(checked = accepted, onCheckedChange = { onAccepted(it) })
            Text(
                "我理解这是基于公开公式的估算，不构成医疗建议；如有孕期、心血管疾病、进食障碍史，我会先咨询医生。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 12.dp),
            )
        }
    }
}

