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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fitshape.core.AdviceTone
import com.fitshape.core.DisclaimerLevel
import com.fitshape.core.HealthAdvice
import com.fitshape.core.HealthCategory
import com.fitshape.core.HealthContent
import com.fitshape.core.HealthSpot
import com.fitshape.ui.theme.LocalFsPalette

/**
 * 健康人文关怀建议页（需求7）。
 * 从首页 / 我的页入口进入；分类浏览 + 部位筛选；疾病条目强制显示就医免责。
 */
@Composable
fun HealthAdviceScreen(onBack: () -> Unit, initialSpot: HealthSpot? = null) {
    val palette = LocalFsPalette.current
    val scheme = MaterialTheme.colorScheme
    var selectedSpot by remember { mutableStateOf(initialSpot) }

    Column(Modifier.fillMaxSize().background(scheme.background).statusBarsPadding()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(48.dp).clickable { onBack() }, contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.ArrowBack, "返回", tint = scheme.onSurfaceVariant)
            }
            Column(Modifier.weight(1f)) {
                Text("健康建议", style = MaterialTheme.typography.titleLarge)
                Text("既要有效，也要安全、有温度", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
            }
            Icon(Icons.Rounded.Favorite, null, tint = palette.danger, modifier = Modifier.size(22.dp))
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                FsCard(container = scheme.surfaceContainerHigh) {
                    Text(
                        "这里的内容来自 WHO、中国居民膳食指南、睡眠与风湿病学会等公开指南，均为一般性建议和估算，不能替代医生诊疗。有任何疾病或特殊情况，请以专业意见为准。",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
            }

            if (selectedSpot != null) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Tag("已筛选：${spotLabel(selectedSpot!!)}", color = palette.accent, filled = true)
                        Spacer(Modifier.width(8.dp))
                        TextButtonSmall("查看全部") { selectedSpot = null }
                    }
                }
            }

            HealthContent.sections.forEach { section ->
                val items = if (section.category == HealthCategory.SPOT_SHAPING && selectedSpot != null) {
                    HealthContent.bySpot(selectedSpot!!)
                } else section.items
                if (items.isEmpty()) return@forEach

                item {
                    Column {
                        Caps(section.title)
                        if (section.category == HealthCategory.SPOT_SHAPING) {
                            Spacer(Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                HealthSpot.entries.forEach { s ->
                                    Pill(spotLabel(s), selectedSpot == s, modifier = Modifier) { selectedSpot = s }
                                }
                            }
                        }
                    }
                }
                items(items, key = { it.id }) { advice ->
                    AdviceCard(advice)
                }
            }

            item {
                Text(
                    "内容依据：WHO 身体活动指南、中国居民膳食指南（2022）、AASM/SRS 睡眠建议、CDC、ACR2020 等。具体睡眠钟点为一般建议，未验证存在统一机构标准。",
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant.copy(alpha = 0.7f),
                )
            }
        }
    }
}

@Composable
private fun AdviceCard(a: HealthAdvice) {
    val scheme = MaterialTheme.colorScheme
    val palette = LocalFsPalette.current
    val accent = when (a.tone) {
        AdviceTone.CAUTION -> palette.danger
        AdviceTone.CALM -> palette.sky
        AdviceTone.ENCOURAGING -> palette.lime
        AdviceTone.NEUTRAL -> palette.accent
    }
    FsCard {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.dp).background(accent, RoundedCornerShape(4.dp)))
                Spacer(Modifier.width(8.dp))
                Text(a.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(8.dp))
            Text(a.detail, style = MaterialTheme.typography.bodySmall, color = scheme.onSurface.copy(alpha = 0.9f))
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Tag("依据：${a.source}", color = scheme.onSurfaceVariant)
                Tag(a.evidence.name, color = scheme.onSurfaceVariant)
            }
            a.disclaimerText?.let { d ->
                Spacer(Modifier.height(8.dp))
                val caution = a.disclaimer == DisclaimerLevel.CONSULT_DOCTOR
                Surface(
                    color = if (caution) palette.danger.copy(alpha = 0.12f) else scheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text(d, modifier = Modifier.padding(10.dp), style = MaterialTheme.typography.labelSmall,
                        color = if (caution) palette.danger else scheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun TextButtonSmall(text: String, onClick: () -> Unit) {
    Text(text, modifier = Modifier.clickable { onClick() }, style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary)
}

private fun spotLabel(s: HealthSpot) = when (s) {
    HealthSpot.LEGS -> "腿"
    HealthSpot.WAIST -> "腰腹"
    HealthSpot.BACK -> "背"
    HealthSpot.ARMS -> "手臂"
    HealthSpot.GLUTES -> "臀"
    HealthSpot.SHOULDERS -> "肩"
}
