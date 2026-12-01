package com.fitshape.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.fitshape.core.CalorieMath
import com.fitshape.core.EnergyTarget
import com.fitshape.core.Phase
import com.fitshape.data.AppViewModel
import com.fitshape.ui.theme.LocalFsPalette
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun ProgressScreen(vm: AppViewModel, modifier: Modifier = Modifier) {
    val profile = vm.profile ?: return
    val target = vm.target() ?: return
    val palette = LocalFsPalette.current
    val weights = vm.weightSeries(90)
    val bodyFats = vm.bodyFatSeries(90)
    val current = vm.currentWeightKg()
    val start = profile.startWeightKg
    val delta = current - start
    var range by remember { mutableIntStateOf(30) }
    var w by remember { mutableStateOf("") }
    var bf by remember { mutableStateOf("") }
    var waist by remember { mutableStateOf("") }

    val weekIntakes = vm.last7Days()
    val budget = target.kcal

    LazyColumn(
        modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Caps("DATA · 趋势比单日数字重要")
            Text("记录", style = MaterialTheme.typography.headlineLarge)
        }

        // 打卡日历放在最上面：一眼看到哪天练了、哪天没练
        item { CheckInCalendarCard(vm) }

        item {
            FsCard {
                Column {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Column(Modifier.weight(1f)) {
                            Caps("当前体重")
                            Row(verticalAlignment = Alignment.Bottom) {
                                Text(fmt1(current), style = MaterialTheme.typography.displaySmall)
                                Text(" kg", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 6.dp))
                            }
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                "初始 ${fmt1(start)} kg",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                signed1(delta) + " kg",
                                style = MaterialTheme.typography.titleMedium,
                                color = if (abs(delta) < 0.05) MaterialTheme.colorScheme.onSurfaceVariant else if (delta < 0) palette.accent else palette.peach,
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Pill("30 天", range == 30) { range = 30 }
                        Pill("90 天", range == 90) { range = 90 }
                    }
                    Spacer(Modifier.height(10.dp))
                    val filtered = weights.filter { it.first >= vm.isoDaysAgo(range.toLong()) }
                    LineChart(
                        points = filtered,
                        modifier = Modifier.fillMaxWidth().height(150.dp),
                        target = target.targetWeightKg,
                        targetLabel = "目标 ${fmt1(target.targetWeightKg)} kg",
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "目标是体重推算值，实际以体脂与围度为准。",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    )
                }
            }
        }


        item {
            FsCard(padding = PaddingValues(16.dp)) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("体脂率", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.weight(1f))
                        vm.currentBodyFatPct()?.let {
                            Tag("${fmt1(it)}%", color = palette.accent, filled = true)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    LineChart(
                        points = bodyFats,
                        modifier = Modifier.fillMaxWidth().height(110.dp),
                        color = palette.lime,
                        target = target.goalBodyFatPct,
                        targetLabel = "目标 ${fmt1(target.goalBodyFatPct)}%",
                    )
                }
            }
        }

        item {
            FsCard {
                Column {
                    SectionHeader("记录今天")
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        NumberField("体重", w, "kg", Modifier.weight(1f)) { w = it }
                        NumberField("体脂", bf, "%", Modifier.weight(1f)) { bf = it }
                        NumberField("腰围", waist, "cm", Modifier.weight(1f)) { waist = it }
                    }
                    Spacer(Modifier.height(10.dp))
                    PrimaryButton("保存", Modifier.fillMaxWidth()) {
                        vm.logBody(
                            weightKg = w.toDoubleOrNull()?.takeIf { it in 25.0..300.0 },
                            bodyFatPct = bf.toDoubleOrNull()?.takeIf { it in 3.0..65.0 },
                            waistCm = waist.toDoubleOrNull()?.takeIf { it in 40.0..200.0 },
                        )
                        w = ""; bf = ""; waist = ""
                    }
                }
            }
        }

        item {
            FsCard {
                Column {
                    SectionHeader("目标进度")
                    Spacer(Modifier.height(6.dp))
                    val done = goalProgress(start, current, target.targetWeightKg)
                    Box(
                        Modifier.fillMaxWidth().height(10.dp)
                            .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(5.dp))
                    ) {
                        Box(
                            Modifier.fillMaxWidth(done).fillMaxHeight()
                                .background(palette.accent, RoundedCornerShape(5.dp))
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${fmt1(start)} kg", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("${(done * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall, color = palette.accent)
                        Text("${fmt1(target.targetWeightKg)} kg", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.height(12.dp))
                    KeyValueRow("当前阶段", phaseLabel(target.phase) + " · 每周 " + signed1(target.weeklyChangeKg) + " kg")
                    KeyValueRow("预计周期", etaText(target))
                    KeyValueRow("BMI", fmt1(CalorieMath.bmi(current, profile.heightCm)))
                    if (profile.waistCm != null && profile.hipCm != null && profile.hipCm > 0) {
                        KeyValueRow("腰臀比", fmt2(profile.waistCm / profile.hipCm))
                    }
                }
            }
        }

        item {
            FsCard(padding = PaddingValues(16.dp)) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("近 7 天摄入", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.weight(1f))
                        Text(
                            "虚线为预算 ${fmt0(budget)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    WeekBars(
                        values = weekIntakes.map { it.first.takeLast(2) to it.second.kcal },
                        goals = weekIntakes.map { budget },
                        modifier = Modifier.fillMaxWidth().height(110.dp),
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        weekIntakes.forEach { Text(it.first.takeLast(2), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                }
            }
        }

        item {
            FsCard {
                Column {
                    SectionHeader("身体记录")
                    val logs = vm.data.logs.sortedByDescending { it.date }.take(6)
                    if (logs.isEmpty()) {
                        Text("还没有记录", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    logs.forEach { log ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                log.date.takeLast(5),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.width(48.dp),
                            )
                            Text(
                                log.weightKg?.let { "${fmt1(it)} kg" } ?: "—",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.width(80.dp),
                            )
                            Text(
                                log.bodyFatPct?.let { "${fmt1(it)}%" } ?: "",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.accent,
                            )
                            Spacer(Modifier.weight(1f))
                            if (log.note.isNotBlank()) {
                                Tag(log.note, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun goalProgress(start: Double, current: Double, target: Double): Float {
    if (abs(start - target) < 0.1) return if (abs(current - target) < 0.2) 1f else 0f
    val p = (start - current) / (start - target)
    return p.coerceIn(0.0, 1.0).toFloat()
}

private fun etaText(target: EnergyTarget): String {
    val weeks = target.etaWeeks ?: return "按当前设置无需调整体重"
    val lo = (weeks * 0.85).toInt().coerceAtLeast(1)
    val hi = (weeks * 1.25).toInt().coerceAtLeast(lo + 1)
    return "$lo–$hi 周（估算区间，需每 2 周校准）"
}
