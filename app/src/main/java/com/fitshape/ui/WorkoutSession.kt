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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fitshape.core.WorkoutMath
import com.fitshape.data.AppViewModel
import com.fitshape.model.Equipment
import com.fitshape.model.PlanDay
import com.fitshape.model.WorkoutDraft
import com.fitshape.ui.theme.LocalFsPalette
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@Composable
fun WorkoutSessionScreen(vm: AppViewModel, day: PlanDay, onExit: () -> Unit) {
    val palette = LocalFsPalette.current
    val scheme = MaterialTheme.colorScheme
    var index by remember { mutableIntStateOf(0) }
    val doneMap = remember { mutableStateMapOf<String, Int>() }
    var elapsed by remember { mutableIntStateOf(0) }
    var restLeft by remember { mutableIntStateOf(0) }
    var finished by remember { mutableStateOf(false) }
    var cardioDone by remember { mutableStateOf(false) }
    var savedKcal by remember { mutableIntStateOf(0) }
    var savedMinutes by remember { mutableIntStateOf(0) }
    var askExit by remember { mutableStateOf(false) }
    var restored by remember { mutableStateOf(false) }

    // 需求3：恢复同日草稿（误点退出/系统返回后，之前完成的组数不丢）
    LaunchedEffect(Unit) {
        vm.loadDraft()?.let { d ->
            if (d.dayIndex == day.index) {
                d.doneSetsByExercise.forEach { (k, v) -> doneMap[k] = v }
                cardioDone = d.cardioDone
                elapsed = d.elapsedSec.toInt()
                restored = true
            }
        }
    }

    // 草稿自动保存：doneMap / cardioDone / elapsed 任一变化都落盘
    LaunchedEffect(doneMap.size, elapsed / 5, cardioDone) {
        if (!finished && doneMap.isNotEmpty()) {
            vm.saveDraft(
                WorkoutDraft(
                    date = vm.todayIso(),
                    dayIndex = day.index,
                    title = day.title,
                    doneSetsByExercise = doneMap.toMap(),
                    cardioDone = cardioDone,
                    elapsedSec = elapsed.toLong(),
                    startedAtEpochMs = System.currentTimeMillis(),
                    updatedAtEpochMs = System.currentTimeMillis(),
                )
            )
        }
    }

    LaunchedEffect(finished) {
        if (!finished) {
            while (true) {
                delay(1000L)
                elapsed += 1
            }
        }
    }
    LaunchedEffect(restLeft) {
        if (restLeft > 0) {
            delay(1000L)
            restLeft -= 1
        }
    }

    val totalSets = day.exercises.sumOf { it.sets } + if (day.cardioMin > 0) 1 else 0
    val doneSets = day.exercises.sumOf { doneMap[it.exerciseId] ?: 0 } + if (cardioDone) 1 else 0
    val ratio = if (totalSets > 0) doneSets.toFloat() / totalSets else 0f
    val current = day.exercises.getOrNull(index)

    fun finish(fromDraft: Boolean = false) {
        if (finished) return
        val minutes = (elapsed / 60).coerceAtLeast(1)
        val scale = if (totalSets > 0) doneSets.toFloat() / totalSets else 1f
        val estMin = WorkoutMath.estimateMinutes(day).coerceAtLeast(1)
        val timeFactor = (minutes.toFloat() / estMin).coerceIn(0.2f, 1.1f)
        val kcal = (vm.estimateKcal(day) * scale * timeFactor).roundToInt()
        vm.saveWorkout(day, minutes, kcal, doneSets, totalSets, fromDraft = fromDraft)
        savedKcal = kcal
        savedMinutes = minutes
        finished = true
    }

    // 退出处理：有进度时先询问，避免误触丢失
    fun requestExit() {
        if (doneSets > 0 && !finished) askExit = true else onExit()
    }

    // 系统返回键也走同样的保护逻辑（此 handler 在顶层之后注册，优先响应）
    androidx.activity.compose.BackHandler(enabled = !finished) { requestExit() }

    if (finished) {
        WorkoutSummary(
            vm = vm,
            day = day,
            minutes = savedMinutes,
            kcal = savedKcal,
            doneSets = doneSets,
            totalSets = totalSets,
            onExit = onExit,
        )
        return
    }

    Column(Modifier.fillMaxSize().background(scheme.background).statusBarsPadding()) {
        // 顶部
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(48.dp).clickable { requestExit() }, contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Close, "退出", tint = scheme.onSurfaceVariant)
            }
            Column(Modifier.weight(1f)) {
                Text(day.title, style = MaterialTheme.typography.titleMedium)
                Text(day.focus, style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
            }
            Text(
                String.format("%02d:%02d", elapsed / 60, elapsed % 60),
                style = MaterialTheme.typography.headlineSmall,
                color = palette.accent,
            )
        }
        LinearProgressIndicator(
            progress = { ratio },
            modifier = Modifier.fillMaxWidth().height(3.dp),
            color = palette.accent,
            trackColor = palette.track,
            gapSize = 0.dp,
            drawStopIndicator = {},
        )

        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Caps("动作 ${(index + 1).coerceAtMost(day.exercises.size)}/${day.exercises.size}")
                Spacer(Modifier.weight(1f))
                Text("$doneSets/$totalSets 组", style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
            }

            if (current != null) {
                val ex = vm.exercise(current.exerciseId)
                FsCard(padding = PaddingValues(18.dp)) {
                    Column {
                        Text(ex?.name ?: current.exerciseId, style = MaterialTheme.typography.headlineSmall)
                        if (ex != null) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                com.fitshape.core.PlainLanguage.describe(ex),
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onSurfaceVariant,
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            ex?.pattern?.let { Tag(it.label) }
                            ex?.equipment?.firstOrNull()?.let { id ->
                                Tag(Equipment.fromId(id)?.label ?: id, color = scheme.onSurfaceVariant)
                            }
                            if (ex?.unilateral == true) Tag("单侧", color = LocalFsPalette.current.peach)
                        }
                        Spacer(Modifier.height(12.dp))
                        Text(
                            "${current.sets} 组 × ${current.reps} 次",
                            style = MaterialTheme.typography.displaySmall,
                            color = palette.accent,
                        )
                        Text(
                            "组间休息 ${current.restSec} 秒 · ${current.note}",
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(12.dp))
                        ex?.cues?.forEach { cue ->
                            Text(
                                "· $cue",
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onSurface.copy(alpha = 0.85f),
                                modifier = Modifier.padding(vertical = 2.dp),
                            )
                        }
                        Spacer(Modifier.height(14.dp))
                        Divider2()
                        Spacer(Modifier.height(12.dp))
                        Text(
                            "完成情况（点数字可回退）",
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            val count = doneMap[current.exerciseId] ?: 0
                            for (s in 1..current.sets) {
                                val filled = s <= count
                                Surface(
                                    modifier = Modifier.size(46.dp).clickable {
                                        doneMap[current.exerciseId] = if (count >= s) s - 1 else s
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (filled) palette.accent else scheme.surfaceContainerHigh,
                                    border = androidx.compose.foundation.BorderStroke(
                                        1.dp,
                                        if (filled) palette.accent else scheme.outlineVariant,
                                    ),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            "$s",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = if (filled) palette.accentOn else scheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        if (restLeft > 0) {
                            Surface(
                                color = palette.lime.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text("休息中", style = MaterialTheme.typography.labelSmall, color = palette.lime)
                                        Text(
                                            "${restLeft}s",
                                            style = MaterialTheme.typography.headlineMedium,
                                            color = scheme.onSurface,
                                        )
                                    }
                                    GhostButton("跳过休息") { restLeft = 0 }
                                }
                            }
                        } else {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                PrimaryButton(
                                    text = if ((doneMap[current.exerciseId] ?: 0) >= current.sets) "已做完这一动作" else "完成一组",
                                    modifier = Modifier.weight(1f),
                                    enabled = (doneMap[current.exerciseId] ?: 0) < current.sets,
                                    icon = Icons.Rounded.PlayArrow,
                                ) {
                                    val c = (doneMap[current.exerciseId] ?: 0) + 1
                                    doneMap[current.exerciseId] = c.coerceAtMost(current.sets)
                                    restLeft = current.restSec
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            GhostButton(if (index == 0) "这是第一个动作" else "上一个") {
                                if (index > 0) index -= 1
                            }
                            Spacer(Modifier.weight(1f))
                            TexButton("下一个动作") {
                                if (index < day.exercises.size - 1) index += 1
                            }
                        }
                    }
                }
            }

            if (day.cardioMin > 0) {
                FsCard(container = scheme.surfaceContainerHigh) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Caps("收尾有氧")
                            Text("${day.cardioMin} 分钟", style = MaterialTheme.typography.titleLarge)
                            Text(day.cardioHint, style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                        }
                        Surface(
                            modifier = Modifier.size(44.dp).clickable { cardioDone = !cardioDone },
                            shape = CircleShape,
                            color = if (cardioDone) palette.accent else scheme.surfaceContainer,
                            border = androidx.compose.foundation.BorderStroke(1.dp, scheme.outlineVariant),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    if (cardioDone) "✓" else "○",
                                    color = if (cardioDone) palette.accentOn else scheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }

            InfoBanner(
                "重量选择：最后 2 次吃力但动作仍然标准。某个动作能标准做到 ${current?.reps ?: 12} 次时，下次加 2.5% 重量。",
                tone = palette.lime,
            )
        }

        Column(Modifier.padding(horizontal = 20.dp, vertical = 14.dp)) {
            PrimaryButton(
                text = if (doneSets == 0) "至少完成一组再结束" else "完成训练",
                modifier = Modifier.fillMaxWidth(),
                enabled = doneSets > 0,
            ) { finish() }
            Spacer(Modifier.height(6.dp))
            Text(
                "已完成 $doneSets / $totalSets 组，预计消耗 ${(vm.estimateKcal(day) * ratio).roundToInt()} kcal",
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.labelSmall,
                color = scheme.onSurfaceVariant,
            )
        }
    }

    // 退出确认：三选一，保护已完成的训练进度
    if (askExit) {
        AlertDialog(
            onDismissRequest = { askExit = false },
            title = { Text("要退出这次训练吗？") },
            text = { Text("你已经完成 $doneSets 组。进度已自动保存，下次进入可继续；也可以先保存这次训练或放弃。") },
            confirmButton = {
                TextButton(onClick = {
                    finish(fromDraft = true)
                    askExit = false
                }) { Text("保存并结束") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        vm.clearDraft()
                        askExit = false
                        onExit()
                    }) { Text("放弃进度", color = scheme.error) }
                    TextButton(onClick = { askExit = false }) { Text("继续训练") }
                }
            },
        )
    }
}

@Composable
private fun TexButton(text: String, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.clickable { onClick() },
    ) {
        Text(
            text,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun WorkoutSummary(
    vm: AppViewModel,
    day: PlanDay,
    minutes: Int,
    kcal: Int,
    doneSets: Int,
    totalSets: Int,
    onExit: () -> Unit,
) {
    val palette = LocalFsPalette.current
    var undone by remember { mutableStateOf(false) }
    val todayTotal = vm.burnedOn(vm.todayIso())
    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(24.dp).verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.weight(0.6f))
        Caps("训练完成")
        Spacer(Modifier.height(10.dp))
        Text(day.title, style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(26.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text("$kcal", style = MaterialTheme.typography.displayLarge, color = palette.accent)
            Text(" kcal", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 10.dp))
        }
        Spacer(Modifier.height(4.dp))
        Text(
            "本次额外消耗（MET 估算）",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            "计划预计值与结算不同，是因为按「实际完成组数 × 实际用时」折算；只练了几组但还是记了一笔，完整练完会更接近预计值。",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, shape = RoundedCornerShape(16.dp)) {
            Text(
                "今日训练累计 $todayTotal kcal（含之前已完成的内容，不会被覆盖）",
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        Spacer(Modifier.height(22.dp))
        FsCard {
            Row(Modifier.fillMaxWidth()) {
                StatTile("时长", "$minutes", "分钟", Modifier.weight(1f))
                StatTile("完成组数", "$doneSets/$totalSets", "", Modifier.weight(1f))
                StatTile("动作", "${day.exercises.size}", "个", Modifier.weight(1f))
            }
        }
        Spacer(Modifier.height(14.dp))
        InfoBanner("已写入今日复盘。训练后 30 分钟内补 20–25 g 蛋白，剩下的热量额度留给正餐。", tone = palette.lime)
        Spacer(Modifier.height(8.dp))
        if (!undone) {
            TextButton(onClick = {
                if (vm.undoLastWorkout()) undone = true
            }) { Text("刚才是误点完成？撤销这次记录", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        } else {
            Text("已撤销，本次训练记录已移除", style = MaterialTheme.typography.labelSmall, color = palette.peach)
        }
        Spacer(Modifier.weight(1f))
        PrimaryButton("返回首页", Modifier.fillMaxWidth(), onClick = onExit)
        Spacer(Modifier.height(10.dp))
    }
}
