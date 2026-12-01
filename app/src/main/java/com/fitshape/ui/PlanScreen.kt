package com.fitshape.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fitshape.core.FatigueAdaptation
import com.fitshape.core.PlanCycle
import com.fitshape.core.Planner
import com.fitshape.core.PlainLanguage
import com.fitshape.core.WorkoutMath
import com.fitshape.data.AppViewModel
import com.fitshape.model.PlanDay
import com.fitshape.ui.theme.FsMotion
import com.fitshape.ui.theme.FsRadius
import com.fitshape.ui.theme.FsSpace
import com.fitshape.ui.theme.LocalFsPalette

/**
 * 本周/本轮计划。
 * 交互要点（按用户反馈）：
 * - 默认展开「今天该练的那一天」，而不是永远第一天；
 * - 动作信息默认极简（名称 + 组次一行），要点收起，减少文字量；
 * - 一轮练完会自动进入下一轮；当天不能练可顺延。
 */
@Composable
fun PlanScreen(vm: AppViewModel, modifier: Modifier = Modifier, onStartWorkout: (PlanDay) -> Unit) {
    val plan = vm.plan
    val profile = vm.profile
    val palette = LocalFsPalette.current
    val scheme = MaterialTheme.colorScheme

    // 默认展开：本轮下一个待练日 → 其次今天的训练日 → 最后第一天。
    // 用户反馈：第二天打开仍展开第一天是错的，应该跟着「还没练的那次」走。
    val defaultOpen = remember(plan?.generatedAt, plan?.cycleStartDate, vm.data.workouts.size) {
        val nextIdx = vm.nextPlanDay()?.index
        val todayIdx = vm.planDayForToday()?.index
        setOfNotNull(nextIdx ?: todayIdx ?: plan?.days?.firstOrNull()?.index)
    }
    var expanded by remember(plan?.generatedAt, plan?.cycleStartDate, vm.data.workouts.size) {
        mutableStateOf(defaultOpen)
    }
    var adaptState by remember { mutableStateOf(FatigueAdaptation.State.NORMAL) }
    var showSkipConfirm by remember { mutableStateOf(false) }
    var autoRenewed by remember { mutableStateOf(false) }

    // 一轮练完自动续轮（软件自己发现并更新）
    LaunchedEffect(vm.data.workouts.size, plan?.cycleStartDate) {
        if (vm.autoRenewCycleIfNeeded()) autoRenewed = true
    }

    if (plan == null || profile == null) {
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("还没有生成计划", color = scheme.onSurfaceVariant)
        }
        return
    }

    val progress = vm.planProgress()
    val nextDay = vm.nextPlanDay()
    val trainedDays = PlanCycle.completedDayIndices(plan, vm.data.workouts)

    LazyColumn(
        modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = FsSpace.page, end = FsSpace.page, top = 10.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // 标题：大标题 + 一行极简说明（去掉原来的多行文字）
        item {
            Column {
                Text("第 ${plan.cycleIndex} 轮 · 每周 ${profile.weeklyDays} 练",
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant, letterSpacing = 1.2.sp)
                Spacer(Modifier.height(6.dp))
                Text("训练计划", style = MaterialTheme.typography.headlineLarge)
                Spacer(Modifier.height(10.dp))
                if (progress != null) {
                    CycleProgressBar(
                        completed = progress.completed,
                        total = progress.total,
                        remainingHint = nextDay?.let { "下次：${it.title}" } ?: "本轮已完成",
                    )
                }
            }
        }

        if (autoRenewed) {
            item {
                FsCard(container = palette.accent.copy(alpha = 0.10f)) {
                    Text(
                        "上一轮已完成，已自动为你生成第 ${plan.cycleIndex} 轮计划。",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurface,
                    )
                }
            }
        }

        // 今天不能练 → 顺延
        item {
            val canSkip = !vm.wasSkipped() && nextDay != null
            if (canSkip) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "今天有事练不了？",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "顺延一次",
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.accent,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clickNoRipple { showSkipConfirm = true },
                    )
                }
            } else if (vm.wasSkipped()) {
                Text(
                    "今天已顺延，下次训练仍是「${nextDay?.title ?: "本轮已完成"}」，不会少练。",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.accent,
                )
            }
        }

        // 每天一张卡：默认只有标题+一行摘要，点开才看动作
        plan.days.forEach { day ->
            item {
                val open = day.index in expanded
                val done = day.index in trainedDays
                DayCard(
                    day = day,
                    open = open,
                    done = done,
                    isNext = day.index == nextDay?.index,
                    exerciseName = { id -> vm.exercise(id)?.name ?: id },
                    plain = { id -> vm.exercise(id)?.let { PlainLanguage.describe(it) } ?: "" },
                    estimateKcal = vm.estimateKcal(day),
                    onToggle = {
                        expanded = if (open) expanded - day.index else expanded + day.index
                    },
                    onStart = { onStartWorkout(day) },
                )
            }
        }

        // 状态分支（保留，但收进一张低调的卡片）
        item {
            FsCard(container = scheme.surfaceContainerHigh) {
                Column {
                    Text("今天状态", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(2.dp))
                    Text(
                        "状态不好可以降级，不用硬撑。",
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(10.dp))
                    FatigueAdaptation.State.entries.chunked(2).forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { s ->
                                Box(Modifier.weight(1f)) {
                                    Pill(s.label, adaptState == s, modifier = Modifier.fillMaxWidth()) {
                                        adaptState = s
                                    }
                                }
                            }
                            if (row.size == 1) Spacer(Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(6.dp))
                    }
                    if (adaptState != FatigueAdaptation.State.NORMAL) {
                        val usable = vm.planDayForToday() ?: nextDay
                        Spacer(Modifier.height(4.dp))
                        if (usable == null) {
                            Text("今天不是训练日，好好休息。", style = MaterialTheme.typography.bodySmall, color = palette.accent)
                        } else {
                            val adjusted = FatigueAdaptation.apply(usable, adaptState)
                            Text(adjusted.note, style = MaterialTheme.typography.bodySmall, color = palette.peach)
                            if (adjusted.exercises.isNotEmpty()) {
                                Spacer(Modifier.height(10.dp))
                                PrimaryButton("按降级方案开始", Modifier.fillMaxWidth()) { onStartWorkout(adjusted) }
                            }
                        }
                    }
                }
            }
        }

        // 计划逻辑（收起成一行，点开才看全文）
        item {
            var showLogic by remember { mutableStateOf(false) }
            FsCard(container = scheme.surfaceContainerHigh) {
                Column {
                    Row(
                        Modifier.fillMaxWidth().clickNoRipple { showLogic = !showLogic },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("为什么这样安排", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        Icon(
                            if (showLogic) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(20.dp),
                        )
                    }
                    AnimatedVisibility(showLogic) {
                        Column {
                            Spacer(Modifier.height(8.dp))
                            Text(plan.rationale, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                            Spacer(Modifier.height(12.dp))
                            GhostButton("换一批动作") { vm.regeneratePlan() }
                        }
                    }
                }
            }
        }
    }

    if (showSkipConfirm) {
        AlertDialog(
            onDismissRequest = { showSkipConfirm = false },
            title = { Text("今天顺延训练？") },
            text = { Text("不会删除任何记录，本次训练会自然成为下一次。之后照常练即可。") },
            confirmButton = {
                TextButton(onClick = { vm.skipToday(); showSkipConfirm = false }) { Text("顺延") }
            },
            dismissButton = { TextButton(onClick = { showSkipConfirm = false }) { Text("取消") } },
        )
    }
}

/** 本轮进度条：练了几次 / 共几次，带过渡 */
@Composable
private fun CycleProgressBar(completed: Int, total: Int, remainingHint: String) {
    val scheme = MaterialTheme.colorScheme
    val palette = LocalFsPalette.current
    val ratio by animateFloatAsState(
        targetValue = if (total > 0) completed.toFloat() / total else 0f,
        animationSpec = FsMotion.value(),
        label = "cycleProgress",
    )
    Column {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "$completed",
                style = MaterialTheme.typography.headlineMedium,
                color = palette.accent,
            )
            Text(
                " / $total 次",
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp),
            )
            Spacer(Modifier.weight(1f))
            Text(remainingHint, style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(8.dp))
        Box(
            Modifier.fillMaxWidth().height(6.dp)
                .background(palette.track, RoundedCornerShape(FsRadius.pill)),
        ) {
            Box(
                Modifier.fillMaxWidth(ratio.coerceIn(0f, 1f)).height(6.dp)
                    .background(palette.accent, RoundedCornerShape(FsRadius.pill)),
            )
        }
    }
}

/** 单日卡片：标题 + 一行摘要；展开后每个动作只占两行（名称/组次），要点收起 */
@Composable
private fun DayCard(
    day: PlanDay,
    open: Boolean,
    done: Boolean,
    isNext: Boolean,
    exerciseName: (String) -> String,
    plain: (String) -> String,
    estimateKcal: Int,
    onToggle: () -> Unit,
    onStart: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val palette = LocalFsPalette.current
    FsCard(
        padding = PaddingValues(0.dp),
        onClick = onToggle,
        accentEdge = isNext && !done,
    ) {
        Column(Modifier.padding(FsSpace.md)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (done) {
                    Icon(Icons.Rounded.CheckCircle, null, tint = palette.accent, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(10.dp))
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        day.title,
                        style = MaterialTheme.typography.titleLarge,
                        color = if (done) scheme.onSurfaceVariant else scheme.onSurface,
                    )
                    Text(
                        // 摘要只留最关键的三项
                        "${day.exercises.size} 个动作 · ${WorkoutMath.estimateMinutes(day)} 分钟 · 约 $estimateKcal kcal",
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
                Icon(
                    if (open) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    null, tint = scheme.onSurfaceVariant,
                )
            }

            AnimatedVisibility(open) {
                Column {
                    Spacer(Modifier.height(14.dp))
                    day.exercises.forEach { p ->
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    exerciseName(p.exerciseId),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = scheme.onSurface,
                                )
                            }
                            Text(
                                "${p.sets} × ${p.reps}",
                                style = MaterialTheme.typography.labelLarge,
                                color = scheme.onSurfaceVariant,
                            )
                        }
                    }
                    if (day.cardioMin > 0) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "+ 有氧 ${day.cardioMin} 分钟",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.lime,
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    PrimaryButton(
                        if (done) "再练一次" else "开始这次训练",
                        Modifier.fillMaxWidth(),
                        icon = Icons.Rounded.PlayArrow,
                    ) { onStart() }
                }
            }
        }
    }
}
