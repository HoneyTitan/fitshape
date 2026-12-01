package com.fitshape.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fitshape.core.CheckInCalendar
import com.fitshape.core.CheckInStatus
import com.fitshape.data.AppViewModel
import com.fitshape.ui.theme.FsRadius
import com.fitshape.ui.theme.FsSpace
import com.fitshape.ui.theme.LocalFsPalette
import java.time.LocalDate
import java.time.YearMonth

/**
 * 健身打卡日历：一眼看到「哪天练了、哪天漏了、哪天休息」。
 * 交互：可翻月；今天有描边；已练为实心；漏练为空心点；休息为浅灰。
 */
@Composable
fun CheckInCalendarCard(vm: AppViewModel) {
    val scheme = MaterialTheme.colorScheme
    val palette = LocalFsPalette.current
    val today = LocalDate.parse(vm.todayIso())
    var year by remember { mutableIntStateOf(today.year) }
    var month by remember { mutableIntStateOf(today.monthValue) }

    val dates = vm.checkInDatesOfMonth(year, month)
    val stats = vm.checkInStatsOf(year, month)
    val trained = vm.trainedDatesSet()
    val scheduledWeekdays = com.fitshape.core.Planner.trainingWeekdays(vm.profile?.weeklyDays ?: 3)
    val ym = YearMonth.of(year, month)
    // 首日前面的空位（周一为一周开始）
    val leading = ym.atDay(1).dayOfWeek.value - 1

    FsCard {
        Column {
            // 头部：月份切换
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("训练打卡", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        "${year}年${month}月 · 练了 ${stats.trained} 次",
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
                Box(
                    Modifier.size(40.dp).clickNoRipple {
                        val prev = ym.minusMonths(1)
                        year = prev.year; month = prev.monthValue
                    },
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.ChevronLeft, "上个月", tint = scheme.onSurfaceVariant) }
                Box(
                    Modifier.size(40.dp).clickNoRipple {
                        val next = ym.plusMonths(1)
                        year = next.year; month = next.monthValue
                    },
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.ChevronRight, "下个月", tint = scheme.onSurfaceVariant) }
            }

            Spacer(Modifier.height(12.dp))
            // 星期表头
            Row(Modifier.fillMaxWidth()) {
                listOf("一", "二", "三", "四", "五", "六", "日").forEach { d ->
                    Text(
                        d,
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    )
                }
            }
            Spacer(Modifier.height(6.dp))

            // 日期网格
            val cells = leading + dates.size
            val rows = (cells + 6) / 7
            for (r in 0 until rows) {
                Row(Modifier.fillMaxWidth()) {
                    for (c in 0 until 7) {
                        val idx = r * 7 + c - leading
                        Box(Modifier.weight(1f).aspectRatio(1f), contentAlignment = Alignment.Center) {
                            if (idx in dates.indices) {
                                val date = dates[idx]
                                val status = CheckInCalendar.statusOf(
                                    date, vm.todayIso(),
                                    if (date in trained) setOf(date) else emptySet(),
                                    scheduledWeekdays,
                                )
                                DayDot(
                                    day = idx + 1,
                                    status = status,
                                    isScheduled = LocalDate.parse(date).dayOfWeek.value in scheduledWeekdays,
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            // 图例
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                LegendDot("已练", palette.accent, filled = true)
                LegendDot("漏练", palette.danger, filled = false)
                LegendDot("计划日", scheme.onSurfaceVariant, filled = false, ring = true)
                LegendDot("休息", palette.track, filled = true)
            }
            if (stats.scheduledDays > 0) {
                Spacer(Modifier.height(10.dp))
                Text(
                    "本月计划 ${stats.scheduledDays} 次，完成 ${stats.trained} 次" +
                        if (stats.missed > 0) "，漏了 ${stats.missed} 次" else "，一次没漏",
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun DayDot(day: Int, status: CheckInStatus, isScheduled: Boolean) {
    val scheme = MaterialTheme.colorScheme
    val palette = LocalFsPalette.current
    when (status) {
        CheckInStatus.TRAINED -> Box(
            Modifier.size(32.dp).background(palette.accent, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text("$day", style = MaterialTheme.typography.labelMedium, color = palette.accentOn, fontWeight = FontWeight.SemiBold)
        }
        CheckInStatus.MISSED -> Box(
            Modifier.size(32.dp)
                .background(palette.danger.copy(alpha = 0.10f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text("$day", style = MaterialTheme.typography.labelMedium, color = palette.danger)
        }
        CheckInStatus.TODAY -> Box(
            Modifier.size(32.dp).background(scheme.surfaceContainerHigh, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text("$day", style = MaterialTheme.typography.labelMedium, color = scheme.onSurface, fontWeight = FontWeight.Bold)
        }
        CheckInStatus.REST -> Text(
            "$day",
            style = MaterialTheme.typography.labelMedium,
            color = if (isScheduled) scheme.onSurfaceVariant else scheme.onSurfaceVariant.copy(alpha = 0.45f),
        )
        CheckInStatus.FUTURE -> Text(
            "$day",
            style = MaterialTheme.typography.labelMedium,
            color = scheme.onSurfaceVariant.copy(alpha = 0.35f),
        )
    }
}

@Composable
private fun LegendDot(label: String, color: androidx.compose.ui.graphics.Color, filled: Boolean, ring: Boolean = false) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(9.dp).background(color.copy(alpha = if (filled) 1f else 0.25f), CircleShape),
        )
        Spacer(Modifier.width(5.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
