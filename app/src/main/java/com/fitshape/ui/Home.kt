package com.fitshape.ui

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Scale
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.fitshape.core.CheckStatus
import com.fitshape.core.DailyReview
import com.fitshape.core.EnergyTarget
import com.fitshape.core.Phase
import com.fitshape.core.WorkoutMath
import com.fitshape.data.AppViewModel
import com.fitshape.data.Intake
import com.fitshape.model.PlanDay
import com.fitshape.ui.theme.LocalFsPalette
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

@Composable
fun HomeScreen(
    vm: AppViewModel,
    modifier: Modifier = Modifier,
    onStartWorkout: (PlanDay) -> Unit,
    onNavigate: (Int) -> Unit,
    onOpenHealth: () -> Unit = {},
) {
    val data = vm.data
    val profile = data.profile ?: return
    val target = vm.target() ?: return
    val today = vm.today()
    val intake = vm.intake(vm.todayIso())
    val burned = vm.burnedOn(vm.todayIso()).toDouble()
    val review = vm.reviewForToday()
    val planDay = vm.planDayForToday()
    val weight = vm.currentWeightKg()
    val bf = vm.currentBodyFatPct()
    val dayNo = ChronoUnit.DAYS.between(
        java.time.Instant.ofEpochMilli(profile.createdAt).atZone(ZoneId.systemDefault()).toLocalDate(),
        today,
    ) + 1
    var showWeight by remember { mutableStateOf(false) }

    if (showWeight) WeightDialog(vm) { showWeight = false }

    LazyColumn(
        modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 26.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        dayLabel(today) + " · 第 $dayNo 天",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        letterSpacing = 1.2.sp,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text("今日", style = MaterialTheme.typography.headlineLarge)
                }
                // 体重入口合并「距离目标」：省掉一张独立卡片
                Surface(
                    shape = RoundedCornerShape(com.fitshape.ui.theme.FsRadius.sm),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.clickNoRipple { showWeight = true },
                ) {
                    Column(
                        Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.End,
                    ) {
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                fmt1(weight),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                " kg",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(bottom = 2.dp),
                            )
                        }
                        Text(
                            "距目标 ${signed1(weight - target.targetWeightKg)} kg" + (bf?.let { " · ${fmt1(it)}%" } ?: ""),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        item {
            FsCard(padding = PaddingValues(18.dp)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    EnergyRing(
                        consumed = intake.kcal,
                        budget = target.budgetWithBurn(burned),
                        burned = burned,
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        StatTile("目标摄入", fmt0(target.kcal), "kcal", tint = MaterialTheme.colorScheme.onSurface)
                        StatTile("运动挣回", fmt0(burned * EnergyTarget.EXERCISE_CREDIT), "kcal", tint = LocalFsPalette.current.lime)
                        StatTile(
                            "剩余",
                            fmt0(target.budgetWithBurn(burned) - intake.kcal),
                            "kcal",
                            tint = if (intake.kcal > target.budgetWithBurn(burned)) LocalFsPalette.current.danger else LocalFsPalette.current.accent,
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        if (target.deficit >= 0) {
                            "计划缺口 ${fmt0(target.deficit)} kcal = TDEE ${fmt0(target.tdee)} − 目标摄入 ${fmt0(target.kcal)}（这是每天的目标，不是今天已完成的缺口）"
                        } else {
                            "计划盈余 ${fmt0(-target.deficit)} kcal = 目标摄入 ${fmt0(target.kcal)} − TDEE ${fmt0(target.tdee)}；增肌期允许小幅盈余"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        item { MacroCard(intake = intake, target = target) }

        item {
            // 按「第几次训练」推进：今天已练完就提示下一次，而不是死绑星期几
            val next = vm.nextPlanDay()
            val trainedToday = vm.workoutsOn(vm.todayIso()).isNotEmpty()
            if (planDay != null && !trainedToday) {
                TrainingCard(
                    day = planDay,
                    minutes = WorkoutMath.estimateMinutes(planDay),
                    kcal = vm.estimateKcal(planDay),
                    sets = WorkoutMath.estimateSets(planDay),
                    done = false,
                    onStart = { onStartWorkout(planDay) },
                )
            } else if (next != null) {
                TrainingCard(
                    day = next,
                    minutes = WorkoutMath.estimateMinutes(next),
                    kcal = vm.estimateKcal(next),
                    sets = WorkoutMath.estimateSets(next),
                    done = trainedToday,
                    onStart = { onStartWorkout(next) },
                )
            } else {
                RestCard(
                    next = vm.nextTrainingDay(),
                    onOpenPlan = { onNavigate(1) },
                )
            }
        }

        if (review != null) {
            item { ReviewCard(review) }
        }


        item { DailyBurnCard(vm = vm) }

        item {
            FsCard(onClick = onOpenHealth) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(44.dp).background(LocalFsPalette.current.danger.copy(alpha = 0.12f), RoundedCornerShape(16.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        androidx.compose.material3.Icon(Icons.Rounded.Favorite, null, tint = LocalFsPalette.current.danger, modifier = Modifier.size(22.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("健康建议", style = MaterialTheme.typography.titleMedium)
                        Text("塑形饮食 · 免疫力 · 睡眠 · 忌口", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    androidx.compose.material3.Icon(Icons.Rounded.ChevronRight, null, tint = LocalFsPalette.current.accent)
                }
            }
        }

        item {
            Text(
                "估算基于 Mifflin-St Jeor / Katch-McArdle 与 MET  Compendium，存在 ±10–15% 误差；用 2 周实测趋势校准比单日数字更可靠。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                lineHeight = 15.sp,
            )
        }
    }
}

@Composable
private fun MacroCard(intake: Intake, target: EnergyTarget) {
    val palette = LocalFsPalette.current
    FsCard {
        Column {
            SectionHeader("今日营养")
            Spacer(Modifier.height(10.dp))
            MacroBar("蛋白质", intake.protein, target.proteinG, palette.protein)
            Spacer(Modifier.height(10.dp))
            MacroBar("碳水", intake.carb, target.carbG, palette.carb)
            Spacer(Modifier.height(10.dp))
            MacroBar("脂肪", intake.fat, target.fatG, palette.fat)
            val gap = target.proteinG - intake.protein
            if (gap > 5) {
                Spacer(Modifier.height(12.dp))
                Text(
                    "还差 ${fmt0(gap)} g 蛋白 ≈ 100 g 鸡胸 + 1 杯无糖酸奶",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.peach,
                )
            }
        }
    }
}

@Composable
private fun TrainingCard(day: PlanDay, minutes: Int, kcal: Int, sets: Int, done: Boolean, onStart: () -> Unit) {
    val palette = LocalFsPalette.current
    FsCard(accentEdge = !done) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Caps(if (done) "今日已完成" else "今日训练")
                    Spacer(Modifier.height(4.dp))
                    Text(day.title, style = MaterialTheme.typography.headlineSmall)
                    Text(day.focus, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Box(
                    Modifier.width(52.dp).height(52.dp)
                        .background(palette.accent.copy(alpha = 0.14f), RoundedCornerShape(16.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("${day.exercises.size}", style = MaterialTheme.typography.headlineSmall, color = palette.accent)
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Tag("约 $minutes 分钟")
                Tag("消耗约 $kcal kcal")
                Tag("$sets 组")
                if (day.cardioMin > 0) Tag("有氧 ${day.cardioMin}′", color = palette.lime)
            }
            if (day.note.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                Text(
                    day.note,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(14.dp))
            PrimaryButton(
                text = if (done) "再练一次" else "开始训练",
                modifier = Modifier.fillMaxWidth(),
                icon = Icons.Rounded.PlayArrow,
                onClick = onStart,
            )
        }
    }
}

@Composable
private fun RestCard(next: Pair<LocalDate, PlanDay>?, onOpenPlan: () -> Unit) {
    FsCard {
        Column {
            Caps("今日休息")
            Spacer(Modifier.height(4.dp))
            Text("休息也是计划的一部分", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(6.dp))
            if (next != null) {
                Text(
                    "下次训练：${dayLabel(next.first)} · ${next.second.title}（${next.second.exercises.size} 个动作）",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Text("本周计划已完成，可以散步或做 10 分钟拉伸。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(8.dp))
            Text("建议：轻松走 6000–8000 步，蛋白质吃够，睡眠 7 小时以上。", style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(6.dp))
            GhostButton("查看本周计划") { onOpenPlan() }
        }
    }
}

@Composable
private fun ReviewCard(review: DailyReview) {
    val palette = LocalFsPalette.current
    FsCard {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                MiniRing(
                    progress = review.score / 100f,
                    label = "分",
                    value = "${review.score}",
                    color = statusColor(review.status),
                )
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(review.headline, style = MaterialTheme.typography.titleLarge)
                    Text(
                        review.subline,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            review.items.forEach { item ->
                Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.Top) {
                    Box(
                        Modifier.padding(top = 6.dp).width(6.dp).height(6.dp)
                            .background(statusColor(item.status), RoundedCornerShape(3.dp))
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            item.title,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            item.detail,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Surface(color = palette.accent.copy(alpha = 0.10f), shape = RoundedCornerShape(16.dp)) {
                Text(
                    "明天：${review.tomorrow}",
                    modifier = Modifier.padding(12.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

@Composable
private fun DailyBurnCard(vm: AppViewModel) {
    val palette = LocalFsPalette.current
    val intake = vm.intake(vm.todayIso()).kcal
    val breakdown = vm.dailyBurnBreakdown()
    val exercise = vm.burnedOn(vm.todayIso()).toDouble()
    val cmp = com.fitshape.core.DailyBurn.compare(intake, breakdown.totalKcal, exercise)
    val total = (breakdown.totalKcal + exercise).toInt()
    var open by remember { mutableStateOf(false) }
    FsCard(accentEdge = true) {
        Column {
            // 折叠态只留一行结论，展开才看细分——首页信息量降一半
            Row(
                Modifier.fillMaxWidth().clickNoRipple { open = !open },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("摄入 vs 全天消耗", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "已摄入 ${fmt0(intake)} · 全天 ${fmt0(total.toDouble())} kcal",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                androidx.compose.material3.Icon(
                    if (open) androidx.compose.material.icons.Icons.Rounded.ExpandLess
                    else androidx.compose.material.icons.Icons.Rounded.ExpandMore,
                    null, tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            androidx.compose.animation.AnimatedVisibility(visible = open) {
            Column {
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth()) {
                StatTile("已摄入", fmt0(intake), "kcal", Modifier.weight(1f))
                StatTile("日常活动", fmt0(breakdown.totalKcal), "kcal", Modifier.weight(1f), tint = palette.sky)
                StatTile("运动额外", fmt0(exercise), "kcal", Modifier.weight(1f), tint = palette.lime)
            }
            Spacer(Modifier.height(10.dp))
            // 全天消耗条形对比：摄入 vs 总消耗
            val maxOf = maxOf(intake, total.toDouble(), 1.0)
            Text("摄入 ${fmt0(intake)} / 全天消耗 ${fmt0(total.toDouble())} kcal", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(4.dp))
            Box(Modifier.fillMaxWidth().height(10.dp).background(MaterialTheme.colorScheme.surfaceContainerHigh, RoundedCornerShape(6.dp))) {
                Box(Modifier.fillMaxWidth((intake / maxOf).toFloat().coerceIn(0f, 1f)).height(10.dp).background(palette.accent, RoundedCornerShape(6.dp)))
            }
            Spacer(Modifier.height(4.dp))
            Box(Modifier.fillMaxWidth().height(10.dp).background(MaterialTheme.colorScheme.surfaceContainerHigh, RoundedCornerShape(6.dp))) {
                Box(Modifier.fillMaxWidth((total / maxOf).toFloat().coerceIn(0f, 1f)).height(10.dp).background(palette.sky, RoundedCornerShape(6.dp)))
            }
            Spacer(Modifier.height(10.dp))
            Text(
                when {
                    intake <= 0.0 -> "还没有记录今天的饮食，暂时不算缺口。先把吃的东西记下来，才能和全天消耗比较。"
                    cmp.status == com.fitshape.core.BurnStatus.DEFICIT ->
                        "照目前记录，摄入比全天消耗少 ${fmt0(cmp.deficitIncludingExercise)} kcal（含运动）。这只是当天记录的结果，不是成绩；日常不运动也在消耗，别只看运动那一栏。"
                    cmp.status == com.fitshape.core.BurnStatus.SURPLUS ->
                        "今天摄入超出全天消耗 ${fmt0(-cmp.deficitIncludingExercise)} kcal。可增加日常走动或稍减摄入，不必极端节食。"
                    else -> "摄入与全天消耗基本持平，保持规律即可。"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "全天消耗细分：睡眠 ${fmt0(breakdown.sleepKcal)} · 工作学习 ${fmt0(breakdown.workStudyKcal)} · 家务走动 ${fmt0(breakdown.choresWalkKcal)} · 娱乐 ${fmt0(breakdown.leisureKcal)} · 静息 ${fmt0(breakdown.restKcal)} kcal（MET 估算，误差 ±10–15%）",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
            )
            }
            }
        }
    }
}



@Composable
fun WeightDialog(vm: AppViewModel, onDismiss: () -> Unit) {
    var w by remember { mutableStateOf("") }
    var b by remember { mutableStateOf("") }
    var waist by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("记录身体数据") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "固定在晨起、空腹、同一台秤上测量，趋势才有意义。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                NumberField("体重", w, "kg", Modifier.fillMaxWidth()) { w = it }
                NumberField("体脂率", b, "%", Modifier.fillMaxWidth()) { b = it }
                NumberField("腰围（可选）", waist, "cm", Modifier.fillMaxWidth()) { waist = it }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                vm.logBody(
                    weightKg = w.toDoubleOrNull()?.takeIf { it in 25.0..300.0 },
                    bodyFatPct = b.toDoubleOrNull()?.takeIf { it in 3.0..65.0 },
                    waistCm = waist.toDoubleOrNull()?.takeIf { it in 40.0..200.0 },
                )
                onDismiss()
            }) { Text("保存") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}

@Composable
fun statusColor(status: CheckStatus): Color = when (status) {
    CheckStatus.GOOD -> LocalFsPalette.current.accent
    CheckStatus.WARN -> LocalFsPalette.current.peach
    CheckStatus.BAD -> LocalFsPalette.current.danger
    CheckStatus.INFO -> MaterialTheme.colorScheme.onSurfaceVariant
}

fun dayLabel(d: LocalDate): String {
    val w = "一二三四五六日"[d.dayOfWeek.value - 1]
    return "${d.monthValue}月${d.dayOfMonth}日 周$w"
}

fun phaseLabel(phase: Phase): String = when (phase) {
    Phase.CUT -> "减脂"
    Phase.RECOMP -> "重塑"
    Phase.MAINTAIN -> "维持"
    Phase.BULK -> "增肌"
}
