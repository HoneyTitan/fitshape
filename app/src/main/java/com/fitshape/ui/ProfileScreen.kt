package com.fitshape.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.fitshape.core.Planner
import com.fitshape.data.AppViewModel
import com.fitshape.model.ActivityLevel
import com.fitshape.model.Equipment
import com.fitshape.model.Experience
import com.fitshape.model.FocusArea
import com.fitshape.model.GoalBody
import com.fitshape.ui.theme.LocalFsPalette

@Composable
fun ProfileScreen(
    vm: AppViewModel,
    modifier: Modifier = Modifier,
    onRestart: () -> Unit,
    onOpenHealth: () -> Unit = {},
    onOpenCondition: () -> Unit = {},
) {
    val profile = vm.profile ?: return
    val target = vm.target()
    val palette = LocalFsPalette.current
    var goal by remember(profile) { mutableStateOf(profile.goal) }
    var focus by remember(profile) { mutableStateOf(profile.focus.toSet()) }
    var equipment by remember(profile) { mutableStateOf(profile.equipment.toSet()) }
    var days by remember(profile) { mutableIntStateOf(profile.weeklyDays) }
    var activity by remember(profile) { mutableStateOf(profile.activity) }
    var experience by remember(profile) { mutableStateOf(profile.experience) }
    var rate by remember(profile) { mutableStateOf(profile.ratePct) }
    var confirmReset by remember { mutableStateOf(false) }
    var saved by remember { mutableStateOf(false) }
    var showWeight by remember { mutableStateOf(false) }
    if (showWeight) WeightDialog(vm) { showWeight = false }

    val dirty = goal != profile.goal || focus != profile.focus.toSet() || equipment != profile.equipment.toSet() ||
        days != profile.weeklyDays || activity != profile.activity || experience != profile.experience ||
        kotlin.math.abs(rate - profile.ratePct) > 0.001

    LazyColumn(
        modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Caps("个人资料 · 数据只存本机")
            Text("我的", style = MaterialTheme.typography.headlineLarge)
        }

        item {
            FsCard {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        BodySilhouette(
                            goal = goal,
                            modifier = Modifier.height(160.dp).width(96.dp),
                            color = palette.accent,
                            showGround = false,
                        )
                        Spacer(Modifier.width(16.dp))
                        Column(Modifier.weight(1f)) {
                            Caps("目标 · ${goal.label}")
                            Spacer(Modifier.height(6.dp))
                            // 三行网格：当前 → 目标，数字右对齐成列，不再堆成一团小灰字
                            GoalRow(
                                "体重",
                                "${fmt1(vm.currentWeightKg())} → ${fmt1(profile.targetWeightKg)} kg",
                                strong = true,
                            )
                            GoalRow(
                                "体脂",
                                "${fmt1(vm.currentBodyFatPct() ?: profile.startBodyFatPct())}% → ${fmt1(profile.targetBodyFatPct)}%",
                            )
                            if (target != null) {
                                GoalRow(
                                    "每日",
                                    "${fmt0(target.kcal)} kcal · 蛋白 ${fmt0(target.proteinG)} g",
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        goal.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    // 起始记录只留一行：日期与身高；「去脂体重守恒」说明只出现在这里一次
                    if (profile.createdAt > 0) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "起始 ${fmt1(profile.startWeightKg)} kg · ${profile.heightCm.toInt()} cm · " +
                                java.time.Instant.ofEpochMilli(profile.createdAt)
                                    .atZone(java.time.ZoneId.systemDefault()).toLocalDate() +
                                " ｜ 改体重按去脂体重守恒更新目标",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                        )
                    }
                }
            }
        }

        // 当前/目标数字已在顶部目标块按「当前 → 目标」成列显示，
        // 这里只保留修改入口，避免同一组数字出现两遍
        item {
            FsCard(padding = PaddingValues(16.dp)) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("记录今天的数据", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "晨起空腹称重最准；体脂可留空，用围度估算",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        GhostButton("记录") { showWeight = true }
                    }
                }
            }
        }

        item {
            FsCard {
                Column {
                    SectionHeader("目标身材")
                    Spacer(Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(GoalBody.forGender(profile.gender)) { g ->
                            val sel = g == goal
                            Surface(
                                modifier = Modifier.width(104.dp).clickable { goal = g },
                                shape = RoundedCornerShape(16.dp),
                                color = if (sel) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = androidx.compose.foundation.BorderStroke(
                                    if (sel) 1.5.dp else 1.dp,
                                    if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                ),
                            ) {
                                Column(Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                    BodySilhouette(
                                        goal = g,
                                        modifier = Modifier.height(84.dp).fillMaxWidth(),
                                        color = if (sel) palette.accent else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                        showGround = false,
                                    )
                                    Text(g.label, style = MaterialTheme.typography.labelMedium)
                                    Text(
                                        "体脂 ${fmt0(g.bfMin)}–${fmt0(g.bfMax)}%",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            FsCard {
                Column {
                    SectionHeader("计划条件")
                    Spacer(Modifier.height(4.dp))
                    Caps("每周训练天数")
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        (2..6).forEach { d -> Pill("$d 天", days == d) { days = d } }
                    }
                    Spacer(Modifier.height(12.dp))
                    Caps("每周降/增重速度")
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(0.5, 0.75, 1.0).forEach { r ->
                            Pill("${fmt1(r)}%/周", rate == r) { rate = r }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Caps("日常活动量")
                    Spacer(Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(ActivityLevel.entries) { a -> Pill(a.label, activity == a) { activity = a } }
                    }
                    Spacer(Modifier.height(12.dp))
                    Caps("训练经验")
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Experience.entries.forEach { e -> Pill(e.label, experience == e) { experience = e } }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "训练日：" + Planner.trainingWeekdays(days).sorted().joinToString("、") { "周" + "一二三四五六日"[it - 1] },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        item {
            FsCard {
                Column {
                    SectionHeader("重点部位")
                    Spacer(Modifier.height(8.dp))
                    FocusArea.entries.chunked(2).forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { f ->
                                Box(Modifier.weight(1f)) {
                                    Pill(
                                        f.label,
                                        f in focus,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        focus = if (f in focus) focus - f else focus + f
                                    }
                                }
                            }
                            if (row.size == 1) Spacer(Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                }
            }
        }

        item {
            FsCard {
                Column {
                    SectionHeader("可用器械")
                    Spacer(Modifier.height(8.dp))
                    Equipment.entries.chunked(3).forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { e ->
                                Box(Modifier.weight(1f)) {
                                    Pill(
                                        e.label,
                                        e in equipment,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        equipment = if (e in equipment) equipment - e else equipment + e
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                    Text(
                        "改动后会按新条件重新生成动作，训练记录与饮食记录不会丢。",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        item {
            if (dirty) {
                PrimaryButton(
                    if (saved) "已保存" else "保存并重新生成计划",
                    Modifier.fillMaxWidth(),
                ) {
                    val draft = profile.copy(
                        goal = goal,
                        focus = focus.toList(),
                        equipment = equipment.toList(),
                        weeklyDays = days,
                        activity = activity,
                        experience = experience,
                        ratePct = rate,
                    )
                    val (tw, tb) = vm.recommendTarget(draft)
                    vm.updateProfile(draft.copy(targetWeightKg = tw, targetBodyFatPct = tb))
                    saved = true
                }
            }
        }

        item {
            FsCard(onClick = onOpenHealth) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Caps("人文关怀")
                        Text("健康建议", style = MaterialTheme.typography.titleMedium)
                        Text("瘦哪里吃什么·免疫力·睡眠·疾病忌口", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    androidx.compose.material3.Icon(
                        androidx.compose.material.icons.Icons.Rounded.ChevronRight,
                        null,
                        tint = palette.accent,
                    )
                }
            }
        }

        item {
            FsCard(onClick = onOpenCondition) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Caps("饮食安全")
                        Text("疾病与忌口", style = MaterialTheme.typography.titleMedium)
                        Text(
                            if (vm.healthProfile().conditions.isEmpty() && vm.healthProfile().tabooFoods.isEmpty())
                                "记录疾病状态与忌口食物，误食时提醒"
                            else
                                "已记录 ${vm.healthProfile().conditions.size} 项状况 · ${vm.effectiveTaboos().size} 个忌口词",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    androidx.compose.material3.Icon(
                        androidx.compose.material.icons.Icons.Rounded.ChevronRight,
                        null,
                        tint = palette.accent,
                    )
                }
            }
        }


        // 更新卡片：只有发布者配置了更新地址才出现，普通用户不需要理解任何技术细节
        if (vm.updateConfigured()) {
            item {
                FsCard(padding = PaddingValues(18.dp)) {
                    Column {
                        val st = vm.updateState
                        when (st) {
                            is com.fitshape.data.UpdateState.Available -> {
                                Text("发现新版本 ${st.manifest.versionName}", style = MaterialTheme.typography.headlineSmall)
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    buildString {
                                        append("当前 ${vm.appVersionName()}")
                                        val size = com.fitshape.core.UpdateManifest.sizeText(st.manifest.sizeBytes)
                                        if (size.isNotBlank()) append(" · 新版本 $size")
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (st.manifest.changelog.isNotBlank()) {
                                    Spacer(Modifier.height(10.dp))
                                    Text(
                                        st.manifest.changelog,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                                Spacer(Modifier.height(14.dp))
                                PrimaryButton("立即更新", Modifier.fillMaxWidth()) { vm.startUpdate() }
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    "点击后会后台下载，完成后自动弹出安装。",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            is com.fitshape.data.UpdateState.Downloading -> {
                                val pct = if (st.total > 0) (st.received * 100 / st.total).toInt() else 0
                                Text("正在更新…", style = MaterialTheme.typography.headlineSmall)
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    if (st.total > 0) "已下载 $pct%" else "正在下载",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Spacer(Modifier.height(10.dp))
                                Box(
                                    Modifier.fillMaxWidth().height(6.dp)
                                        .background(palette.track, RoundedCornerShape(com.fitshape.ui.theme.FsRadius.pill)),
                                ) {
                                    Box(
                                        Modifier.fillMaxWidth((pct / 100f).coerceIn(0f, 1f)).height(6.dp)
                                            .background(palette.accent, RoundedCornerShape(com.fitshape.ui.theme.FsRadius.pill)),
                                    )
                                }
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    "下载完成后会自动打开安装界面，不用一直等在这里。",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            is com.fitshape.data.UpdateState.Installing -> {
                                Text("正在打开安装程序…", style = MaterialTheme.typography.headlineSmall)
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    "如果没看到安装界面，请检查系统是否允许安装未知应用。",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            is com.fitshape.data.UpdateState.Failed -> {
                                Text("更新没完成", style = MaterialTheme.typography.titleMedium)
                                Spacer(Modifier.height(4.dp))
                                Text(st.message, style = MaterialTheme.typography.bodySmall, color = palette.danger)
                                Spacer(Modifier.height(12.dp))
                                PrimaryButton("重试", Modifier.fillMaxWidth()) { vm.startUpdate() }
                            }
                            is com.fitshape.data.UpdateState.Checking -> {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = palette.accent,
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text("正在检查更新…", style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            "当前 ${vm.appVersionName()}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                            else -> {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text("已是新版本", style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            buildString {
                                                append("当前 ${vm.appVersionName()}")
                                                val at = vm.lastUpdateCheckAt
                                                if (at > 0) {
                                                    val min = ((System.currentTimeMillis() - at) / 60000).coerceAtLeast(0)
                                                    append(" · ")
                                                    append(if (min <= 0) "刚刚检查过" else "上次检查 ${min} 分钟前")
                                                }
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    GhostButton("检查更新") { vm.checkUpdateNow() }
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            FsCard(padding = PaddingValues(16.dp)) {
                Column {
                    SectionHeader("数据与免责声明")
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "所有数据只保存在本机：${vm.storagePath()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "BMR / TDEE 使用 Mifflin-St Jeor（已知体脂时 Katch-McArdle），运动消耗基于 MET 公式；均为估算，误差约 ±10–15%。" +
                            "本应用不提供医疗诊断，孕期、心血管疾病、进食障碍史或 BMI<18.5 请先咨询医生。" +
                            "局部减脂不成立，任何计划都不能只减某一个部位。",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Start,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "人体轮廓几何来自 react-native-body-highlighter（MIT，© 2022 ELABBASSI Hicham），" +
                            "仅取路径数据并改为描边绘制。",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    )
                    Spacer(Modifier.height(12.dp))
                    GhostButton("清空全部数据并重新开始") { confirmReset = true }
                }
            }
        }

        item {
            Text(
                "健身计划 ${vm.appVersionName()} · 动作库 ${vm.exercises.size} 条 · 食物库 ${vm.foods.size} 条",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
            )
        }
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("清空全部数据？") },
            text = { Text("档案、计划、饮食与体重记录都会被删除，且无法恢复。") },
            confirmButton = {
                TextButton(onClick = {
                    vm.resetAll()
                    confirmReset = false
                    onRestart()
                }) { Text("删除", color = palette.danger) }
            },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("取消") } },
        )
    }
}

private fun com.fitshape.model.Profile.startBodyFatPct(): Double =
    this.bodyFatPct ?: com.fitshape.core.CalorieMath.resolveBodyFat(this, this.startWeightKg).first

/** 目标块的表格行：标签定宽，数值右对齐，保证三行成列 */
@Composable
private fun GoalRow(label: String, value: String, strong: Boolean = false) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 2.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(34.dp),
        )
        Text(
            value,
            style = if (strong) MaterialTheme.typography.titleLarge else MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}