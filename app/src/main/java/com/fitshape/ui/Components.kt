package com.fitshape.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.IntrinsicSize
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.platform.LocalContext
import com.fitshape.data.BodyOutlines
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import kotlin.math.hypot
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fitshape.model.Gender
import com.fitshape.model.GoalBody
import com.fitshape.ui.theme.FsRadius
import com.fitshape.ui.theme.FsSpace
import com.fitshape.ui.theme.FsMotion
import androidx.compose.ui.draw.shadow
import androidx.compose.animation.core.animateDpAsState
import com.fitshape.ui.theme.LocalFsPalette
import kotlin.math.abs
import kotlin.math.roundToInt

// ---------------- 数字格式化 ----------------
fun fmt0(v: Double): String = if (v.isNaN()) "—" else v.roundToInt().toString()
fun fmt1(v: Double): String = if (v.isNaN()) "—" else (v * 10).roundToInt().let { "${it / 10}.${abs(it % 10)}" }
fun fmt2(v: Double): String = if (v.isNaN()) "—" else (v * 100).roundToInt().let { "${it / 100}.${"%02d".format(abs(it % 100))}" }
fun signed1(v: Double): String = (if (v > 0) "+" else "") + fmt1(v)

// ---------------- 基础容器 ----------------
@Composable
fun FsCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    padding: PaddingValues = PaddingValues(20.dp),
    container: Color = MaterialTheme.colorScheme.surfaceContainer,
    accentEdge: Boolean = false,
    content: @Composable () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    // Apple 式：不用描边分隔，改用「纯白卡 + 极轻阴影 + 大圆角」，靠留白而不是线框分层
    val shape = RoundedCornerShape(FsRadius.lg)
    val elevation by animateDpAsState(
        targetValue = if (onClick != null) 1.dp else 0.5.dp,
        animationSpec = FsMotion.move(220),
        label = "cardElevation",
    )
    // 点击反馈：去掉 Material 默认涟漪（白底卡上会「闪一下白」），
    // 改成 Apple 式的轻微内缩，手感在但不刺眼。
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.985f else 1f,
        animationSpec = FsMotion.value(160),
        label = "cardPress",
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .shadow(elevation, shape, clip = false)
            .background(container, shape)
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = interaction,
                        indication = null,
                        onClick = onClick,
                    )
                } else Modifier,
            ),
    ) {
        Row(Modifier.fillMaxWidth()) {
            if (accentEdge) {
                Box(
                    Modifier
                        .width(3.dp)
                        .height(IntrinsicSize.Min)
                        .background(LocalFsPalette.current.accent),
                )
            }
            Column(Modifier.weight(1f).padding(padding)) { content() }
        }
    }
}

/**
 * 区块标题。Apple 式层级：标题本身承担层级，不加装饰性色条；
 * 上方小字（eyebrow）用弱化色，让视线先落在标题上。
 */
@Composable
fun SectionHeader(
    title: String,
    eyebrow: String? = null,
    trailing: @Composable (() -> Unit)? = null,
) {
    Column(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 10.dp)) {
        if (eyebrow != null) {
            Text(
                eyebrow.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                letterSpacing = 1.4.sp,
            )
            Spacer(Modifier.height(3.dp))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                title,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            trailing?.invoke()
        }
    }
}



@Composable
fun Caps(text: String, color: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    Text(
        text,
        style = MaterialTheme.typography.labelSmall,
        letterSpacing = 1.2.sp,
        color = color,
    )
}

@Composable
fun Pill(
    text: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val palette = LocalFsPalette.current
    Surface(
        modifier = modifier.clickable { onClick() },
        shape = RoundedCornerShape(50),
        color = if (selected) scheme.primary else Color.Transparent,
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            if (selected) scheme.primary else scheme.outline.copy(alpha = 0.6f),
        ),
    ) {
        Text(
            text,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) scheme.onPrimary else scheme.onSurfaceVariant,
        )
    }
}

@Composable
fun Tag(text: String, color: Color = LocalFsPalette.current.accent, filled: Boolean = false) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (filled) color.copy(alpha = 0.16f) else Color.Transparent,
        border = androidx.compose.foundation.BorderStroke(1.dp, color.copy(alpha = 0.5f)),
    ) {
        Text(
            text,
            Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            style = MaterialTheme.typography.labelSmall,
            color = color,
        )
    }
}

@Composable
fun PrimaryButton(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        modifier = modifier.height(52.dp),
        enabled = enabled,
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
        ),
    ) {
        if (icon != null) {
            Icon(icon, null, Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
fun GhostButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    TextButton(onClick = onClick, modifier = modifier) {
        Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun InfoBanner(text: String, tone: Color = LocalFsPalette.current.peach) {
    Surface(
        color = tone.copy(alpha = 0.12f),
        shape = RoundedCornerShape(16.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, tone.copy(alpha = 0.3f)),
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.Top) {
            Box(
                Modifier.padding(top = 5.dp).size(6.dp)
                    .background(tone, CircleShape)
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
            )
        }
    }
}

// ---------------- 输入 ----------------
@Composable
fun NumberField(
    label: String,
    value: String,
    unit: String,
    modifier: Modifier = Modifier,
    onChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = { s -> onChange(s.filter { it.isDigit() || it == '.' }) },
        modifier = modifier,
        label = { Text(label) },
        suffix = { Text(unit, color = MaterialTheme.colorScheme.onSurfaceVariant) },
        singleLine = true,
        shape = RoundedCornerShape(16.dp),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
    )
}

@Composable
fun Stepper(
    label: String,
    value: Int,
    unit: String,
    range: IntRange,
    modifier: Modifier = Modifier,
    onChange: (Int) -> Unit,
) {
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            StepButton("−") { if (value > range.first) onChange(value - 1) }
            Text(
                "$value $unit",
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.titleLarge,
            )
            StepButton("+") { if (value < range.last) onChange(value + 1) }
        }
    }
}

@Composable
fun StepButton(symbol: String, onClick: () -> Unit) {
    Surface(
        modifier = Modifier.size(48.dp).clickable { onClick() },
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(symbol, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

// ---------------- 能量环 ----------------
@Composable
fun EnergyRing(
    consumed: Double,
    budget: Double,
    burned: Double,
    modifier: Modifier = Modifier,
    size: androidx.compose.ui.unit.Dp = 208.dp,
) {
    val palette = LocalFsPalette.current
    val scheme = MaterialTheme.colorScheme
    val targetProgress = if (budget > 0) (consumed / budget).coerceIn(0.0, 1.0) else 0.0
    // 数值变化带过渡，避免每次记录后环瞬间跳变
    val progress by animateFloatAsState(
        targetValue = targetProgress.toFloat(),
        animationSpec = androidx.compose.animation.core.tween(durationMillis = 450),
        label = "energyProgress",
    )
    val over = consumed > budget * 1.02
    val arcColor = if (over) palette.danger else palette.accent
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        // 品牌色柔光底：让强调色成为一个大面积的视觉锚点，而不是零散点缀
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(
                color = arcColor.copy(alpha = 0.07f),
                radius = this.size.minDimension / 2 - 2.dp.toPx(),
            )
        }
        Canvas(Modifier.fillMaxSize()) {
            val stroke = this.size.minDimension * 0.075f
            val inset = stroke / 2 + 2.dp.toPx()
            drawArc(
                color = palette.track,
                startAngle = 135f,
                sweepAngle = 270f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = Size(this.size.width - inset * 2, this.size.height - inset * 2),
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
            if (progress > 0f) {
                drawArc(
                    color = arcColor,
                    startAngle = 135f,
                    sweepAngle = 270f * progress.toFloat(),
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = Size(this.size.width - inset * 2, this.size.height - inset * 2),
                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                )
            }
            if (burned > 0) {
                val earned = (burned * 0.5 / budget.coerceAtLeast(1.0)).coerceIn(0.0, 1.0)
                drawArc(
                    color = palette.lime.copy(alpha = 0.55f),
                    startAngle = 135f,
                    sweepAngle = 270f * earned.toFloat(),
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = Size(this.size.width - inset * 2, this.size.height - inset * 2),
                    style = Stroke(width = stroke * 0.4f, cap = StrokeCap.Round),
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Caps("今日摄入")
            Text(
                fmt0(consumed),
                style = MaterialTheme.typography.displayMedium,
                color = scheme.onSurface,
            )
            Text(
                "预算 ${fmt0(budget)} kcal",
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(10.dp))
            val left = budget - consumed
            Tag(
                if (left >= 0) "还可以吃 ${fmt0(left)} kcal" else "超出 ${fmt0(-left)} kcal",
                color = if (left >= 0) palette.accent else palette.danger,
                filled = true,
            )
        }
    }
}

@Composable
fun MiniRing(progress: Float, label: String, value: String, color: Color) {
    Box(Modifier.size(64.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = size.minDimension * 0.1f
            drawArc(
                color = color.copy(alpha = 0.16f), startAngle = -90f, sweepAngle = 360f, useCenter = false,
                style = Stroke(stroke),
            )
            drawArc(
                color = color, startAngle = -90f, sweepAngle = 360f * progress.coerceIn(0f, 1f),
                useCenter = false, style = Stroke(stroke, cap = StrokeCap.Round),
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun MacroBar(label: String, current: Double, goal: Double, color: Color) {
    val raw = if (goal > 0) (current / goal).coerceIn(0.0, 1.0).toFloat() else 0f
    // 营养素条也做过渡，记录饮食时能看到增长而不是闪变
    val p by animateFloatAsState(
        targetValue = raw,
        animationSpec = androidx.compose.animation.core.tween(durationMillis = 380),
        label = "macroProgress",
    )
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                "${fmt0(current)} / ${fmt0(goal)} g",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        Spacer(Modifier.height(6.dp))
        Box(
            Modifier.fillMaxWidth().height(6.dp)
                .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(3.dp))
        ) {
            Box(
                Modifier.fillMaxWidth(p).fillMaxHeight()
                    .background(color, RoundedCornerShape(3.dp))
            )
        }
    }
}

// ---------------- 身材剪影（真实人体轮廓线） ----------------
/**
 * 只描边、不填充的人体轮廓。
 * 几何来自 MIT 许可的解剖路径，按肌群分块——肌肉量越高，画出的肌群分界越多、线越重，
 * 于是同一套解剖下能表达「清瘦 → 大肌肉」的递进，而不是四个一模一样的图形。
 */
@Composable
fun BodySilhouette(
    goal: GoalBody,
    modifier: Modifier = Modifier,
    color: Color = LocalFsPalette.current.accent,
    showGround: Boolean = true,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val outline = remember(goal.gender) {
        if (goal.gender == Gender.MALE) BodyOutlines.male(context) else BodyOutlines.female(context)
    }
    val groups = remember(outline, goal.muscleBias) {
        BodyOutlines.visibleGroups(outline, goal.muscleBias)
    }
    // 预先把矢量路径建一次，避免每帧重建上万个点
    val cached = remember(outline, groups) {
        groups.map { g ->
            g.paths.map { flat ->
                Path().apply {
                    var i = 0
                    while (i + 1 < flat.size) {
                        val x = flat[i]
                        val y = flat[i + 1]
                        if (i == 0) moveTo(x, y) else lineTo(x, y)
                        i += 2
                    }
                }
            }
        }
    }
    val vbW = outline.viewBox.getOrElse(0) { 724f }
    val vbH = outline.viewBox.getOrElse(1) { 1448f }
    // 肌肉量 → 线条浓度；肩宽 → 轻微横向拉伸，保留解剖不变形
    val alpha = (0.42f + goal.muscleBias * 0.125f).coerceIn(0.42f, 1f)
    val stretch = (0.95f + (goal.shoulder - 1f) * 0.30f).coerceIn(0.94f, 1.10f)
    // 肌肉量也影响线宽：越壮线条越重，四条并排时才看得出递进
    val weightScale = (0.72f + goal.muscleBias * 0.09f).coerceIn(0.72f, 1.18f)

    Canvas(modifier) {
        if (cached.isEmpty() || vbW <= 0f || vbH <= 0f) return@Canvas
        val base = minOf(size.width / vbW, size.height / vbH)
        val dx = (size.width - vbW * base * stretch) / 2f
        val dy = (size.height - vbH * base) / 2f
        val strokeW = (size.minDimension * 0.0075f * weightScale).coerceAtLeast(1.0.dp.toPx())

        if (showGround) {
            drawLine(
                color = color.copy(alpha = color.alpha * 0.20f),
                start = Offset(size.width * 0.24f, size.height * 0.985f),
                end = Offset(size.width * 0.76f, size.height * 0.985f),
                strokeWidth = strokeW,
                cap = StrokeCap.Round,
            )
        }
        withTransform({
            translate(dx, dy)
            scale(base * stretch, base, pivot = Offset.Zero)
        }) {
            val style = Stroke(width = strokeW / base, cap = StrokeCap.Round, join = StrokeJoin.Round)
            cached.forEach { subs ->
                subs.forEach { path -> drawPath(path, color = color.copy(alpha = alpha), style = style) }
            }
        }
    }
}

@Composable
fun LineChart(
    points: List<Pair<String, Double>>,
    modifier: Modifier = Modifier,
    color: Color = LocalFsPalette.current.accent,
    target: Double? = null,
    targetLabel: String? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val palette = LocalFsPalette.current
    Box(modifier) {
        if (points.size < 2) {
            Text(
                "至少记录 2 次才能看到趋势",
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.Center),
            )
            return@Box
        }
        Canvas(Modifier.fillMaxSize()) {
            val pad = 18.dp.toPx()
            val values = points.map { it.second }
            var minV = values.minOrNull() ?: 0.0
            var maxV = values.maxOrNull() ?: 1.0
            if (target != null) {
                minV = minOf(minV, target)
                maxV = maxOf(maxV, target)
            }
            if (maxV - minV < 1.0) {
                minV -= 0.8
                maxV += 0.8
            }
            val range = (maxV - minV).toFloat()
            fun x(i: Int) = pad + (w() - pad * 2) * (i.toFloat() / (points.size - 1).coerceAtLeast(1))
            fun y(v: Double) = pad + (h() - pad * 2) * (1f - ((v - minV).toFloat() / range))

            // 网格
            for (i in 0..3) {
                val gy = pad + (h() - pad * 2) * i / 3f
                drawLine(palette.track, Offset(pad, gy), Offset(w() - pad, gy), strokeWidth = 1.dp.toPx())
            }
            if (target != null) {
                val ty = y(target)
                drawLine(
                    palette.lime.copy(alpha = 0.8f), Offset(pad, ty), Offset(w() - pad, ty),
                    strokeWidth = 1.5.dp.toPx(),
                    pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(12f, 10f)),
                )
            }
            val path = Path()
            points.forEachIndexed { i, p ->
                val px = x(i)
                val py = y(p.second)
                if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
            }
            drawPath(path, color, style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round))
            // 面积
            val area = Path().apply {
                moveTo(x(0), h() - pad)
                points.forEachIndexed { i, p -> lineTo(x(i), y(p.second)) }
                lineTo(x(points.size - 1), h() - pad)
                close()
            }
            drawPath(area, color.copy(alpha = 0.10f))
            points.forEachIndexed { i, p ->
                drawCircle(color, radius = 3.dp.toPx(), center = Offset(x(i), y(p.second)))
            }
            drawCircle(
                color, radius = 5.dp.toPx(),
                center = Offset(x(points.size - 1), y(points.last().second)),
            )
        }
        if (targetLabel != null) {
            Text(
                targetLabel,
                style = MaterialTheme.typography.labelSmall,
                color = palette.lime,
                modifier = Modifier.align(Alignment.TopEnd).padding(4.dp),
            )
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.w() = size.width
private fun androidx.compose.ui.graphics.drawscope.DrawScope.h() = size.height

@Composable
fun WeekBars(
    values: List<Pair<String, Double>>,
    goals: List<Double>,
    modifier: Modifier = Modifier,
    color: Color = LocalFsPalette.current.accent,
    overColor: Color = LocalFsPalette.current.danger,
) {
    val palette = LocalFsPalette.current
    Canvas(modifier) {
        val n = values.size.coerceAtLeast(1)
        val gap = size.width * 0.02f
        val barW = (size.width - gap * (n - 1)) / n
        val maxV = maxOf(values.maxOfOrNull { it.second } ?: 1.0, goals.maxOrNull() ?: 1.0) * 1.15
        values.forEachIndexed { i, pair ->
            val goal = goals.getOrElse(i) { 0.0 }
            val gx = i * (barW + gap)
            val gh = (goal / maxV * size.height * 0.92f).toFloat()
            drawLine(
                palette.track, Offset(gx + barW / 2, size.height),
                Offset(gx + barW / 2, size.height - gh),
                strokeWidth = barW, cap = StrokeCap.Round,
            )
            val vh = (pair.second / maxV * size.height * 0.92f).toFloat()
            val over = goal > 0 && pair.second > goal * 1.08
            drawLine(
                if (over) overColor else color, Offset(gx + barW / 2, size.height),
                Offset(gx + barW / 2, size.height - vh),
                strokeWidth = barW * 0.55f, cap = StrokeCap.Round,
            )
        }
    }
}

@Composable
fun StatTile(
    label: String,
    value: String,
    unit: String,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.onSurface,
) {
    Column(modifier) {
        Caps(label)
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(value, style = MaterialTheme.typography.headlineSmall, color = tint)
            if (unit.isNotEmpty()) {
                Text(
                    " $unit",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 3.dp),
                )
            }
        }
    }
}

@Composable
fun Divider2() {
    Box(
        Modifier.fillMaxWidth().height(1.dp)
            .background(MaterialTheme.colorScheme.outlineVariant)
    )
}

@Composable
fun ProgressDots(count: Int, index: Int, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(count) { i ->
            Box(
                Modifier
                    .height(4.dp)
                    .width(if (i == index) 26.dp else 10.dp)
                    .background(
                        if (i <= index) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                        RoundedCornerShape(2.dp),
                    )
            )
        }
    }
}

@Composable
fun KeyValueRow(key: String, value: String, valueColor: Color = MaterialTheme.colorScheme.onSurface) {
    Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(key, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyMedium, color = valueColor, fontWeight = FontWeight.SemiBold)
    }
}

/**
 * 底部标签栏（Apple 式）：细发丝分隔线 + 无填充指示器，
 * 选中用「实心图标 + 品牌色」，未选用「描边图标 + 灰」，靠形状而不是色块表达选中。
 */
@Composable
fun FsTabBar(
    items: List<TabSpec>,
    selected: Int,
    onSelect: (Int) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val palette = LocalFsPalette.current
    Column(Modifier.fillMaxWidth().background(scheme.surface)) {
        Box(Modifier.fillMaxWidth().height(0.5.dp).background(scheme.outlineVariant))
        Row(
            Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items.forEachIndexed { i, item ->
                val on = i == selected
                Column(
                    Modifier
                        .weight(1f)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) { onSelect(i) }
                        .padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        if (on) item.filled else item.outlined,
                        item.label,
                        tint = if (on) palette.accent else scheme.onSurfaceVariant.copy(alpha = 0.75f),
                        modifier = Modifier.size(23.dp),
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        item.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (on) palette.accent else scheme.onSurfaceVariant.copy(alpha = 0.75f),
                        fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                    )
                }
            }
        }
    }
}

data class TabSpec(
    val label: String,
    val filled: androidx.compose.ui.graphics.vector.ImageVector,
    val outlined: androidx.compose.ui.graphics.vector.ImageVector,
)
/**
 * 无涟漪点击：用于浅色卡片/文字链接。
 * Material 默认涟漪在纯白背景上会「闪一下白」，观感很廉价；Apple 系用轻微透明度变化代替。
 */
fun Modifier.clickNoRipple(onClick: () -> Unit): Modifier = this.composed {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val alpha by animateFloatAsState(
        targetValue = if (pressed) 0.55f else 1f,
        animationSpec = FsMotion.value(140),
        label = "pressAlpha",
    )
    this
        .graphicsLayer { this.alpha = alpha }
        .clickable(interactionSource = interaction, indication = null, onClick = onClick)
}