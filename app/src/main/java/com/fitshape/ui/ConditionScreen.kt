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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.fitshape.core.DietaryGuard
import com.fitshape.data.AppViewModel
import com.fitshape.ui.theme.LocalFsPalette

/**
 * 疾病状态与忌口食物设置（需求：记录疾病、记录忌口、按疾病合理推荐饮食）。
 * 全部本地保存；明确标注非诊疗方案。
 */
@Composable
fun ConditionScreen(vm: AppViewModel, onBack: () -> Unit) {
    val palette = LocalFsPalette.current
    val scheme = MaterialTheme.colorScheme
    val hp = vm.healthProfile()
    var conditions by remember { mutableStateOf(hp.conditions.toSet()) }
    var taboos by remember { mutableStateOf(hp.tabooFoods.toSet()) }
    var customTaboo by remember { mutableStateOf("") }

    Column(Modifier.fillMaxSize().background(scheme.background).statusBarsPadding()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(48.dp).clickable { onBack() }, contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.ArrowBack, "返回", tint = scheme.onSurfaceVariant)
            }
            Column(Modifier.weight(1f)) {
                Text("疾病与忌口", style = MaterialTheme.typography.titleLarge)
                Text("记录状况，吃得更安心", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Surface(color = palette.sky.copy(alpha = 0.10f), shape = RoundedCornerShape(16.dp)) {
                    Text(
                        "这里记录的是你的健康与饮食偏好，只保存在本机。建议为一般科普，不替代医生诊疗；有疾病请遵从医嘱。",
                        modifier = Modifier.padding(12.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurface,
                    )
                }
            }

            item {
                FsCard {
                    Column {
                        Caps("我的疾病 / 状况")
                        Spacer(Modifier.height(8.dp))
                        Text("选择后会自动加入建议忌口，并在记录饮食时提醒。", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                        Spacer(Modifier.height(8.dp))
                        DietaryGuard.knownConditions().chunked(2).forEach { row ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                row.forEach { c ->
                                    Box(Modifier.weight(1f)) {
                                        Pill(c, c in conditions, modifier = Modifier.fillMaxWidth()) {
                                            conditions = if (c in conditions) conditions - c else conditions + c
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

            // 选中疾病后给出具体饮食推荐（安全：全部带医嘱提示）
            items(conditions.toList()) { c ->
                val rec = DietaryGuard.recommendationsFor(c)
                FsCard {
                    Column {
                        Caps("针对：$c")
                        Spacer(Modifier.height(6.dp))
                        Text("建议少吃：${rec.avoid.take(5).joinToString("、")}", style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.height(4.dp))
                        Text("推荐多吃：${rec.recommend.take(5).joinToString("、")}", style = MaterialTheme.typography.bodySmall, color = palette.accent)
                        Spacer(Modifier.height(6.dp))
                        Text(rec.note + "（一般建议，具体请遵医嘱）", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                    }
                }
            }

            item {
                FsCard {
                    Column {
                        Caps("我的忌口食物")
                        Spacer(Modifier.height(8.dp))
                        Text("自定义忌口关键词，例如花生、虾、奶茶。记录饮食命中时会提醒。", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = customTaboo,
                                onValueChange = { customTaboo = it },
                                label = { Text("忌口食物") },
                                modifier = Modifier.weight(1f),
                                singleLine = true,
                            )
                            Spacer(Modifier.width(8.dp))
                            PrimaryButton("添加", Modifier.heightIn(min = 48.dp)) {
                                val v = customTaboo.trim()
                                if (v.isNotEmpty()) { taboos = taboos + v; customTaboo = "" }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        if (taboos.isEmpty()) {
                            Text("还没有自定义忌口", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                        } else {
                            taboos.toList().chunked(3).forEach { row ->
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    row.forEach { t ->
                                        Surface(
                                            shape = RoundedCornerShape(16.dp),
                                            color = palette.danger.copy(alpha = 0.12f),
                                            modifier = Modifier.clickable { taboos = taboos - t },
                                        ) {
                                            Row(Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                                Text(t, style = MaterialTheme.typography.labelMedium, color = scheme.onSurface)
                                                Spacer(Modifier.width(4.dp))
                                                Icon(Icons.Rounded.Close, null, modifier = Modifier.size(14.dp), tint = scheme.onSurfaceVariant)
                                            }
                                        }
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                            }
                            Text("点标签可删除", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                        }
                    }
                }
            }

            item {
                PrimaryButton("保存", Modifier.fillMaxWidth()) {
                    vm.updateHealthProfile(conditions.toList(), taboos.toList())
                    onBack()
                }
                Spacer(Modifier.height(4.dp))
                Text("保存后，记录饮食命中忌口时会明确提醒；同一天同一忌口只提醒一次。", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
            }
        }
    }
}
