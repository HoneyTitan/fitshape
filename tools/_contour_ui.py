# -*- coding: utf-8 -*-
"""BodySilhouette 改成「男/女纯人体轮廓线」（无肌群细节）。"""

import io

p = r"app\src\main\java\com\fitshape\ui\Components.kt"
s = io.open(p, encoding="utf-8").read()

start = s.find("// ---------------- 身材剪影（真实人体轮廓线） ----------------")
if start < 0:
    start = s.find("// ---------------- 身材剪影")
assert start > 0
end = s.find("\n@Composable", start + 10)
if end < 0:
    end = s.find("\nprivate fun", start + 10)
assert end > start

block = '''// ---------------- 身材剪影（男/女纯轮廓线） ----------------
/**
 * 人体轮廓：只画一圈闭合剪影线，不带胸肌腹肌之类的内部细节。
 * 几何来自 MIT 许可的解剖路径（填实后取最外层轮廓），男女各一套。
 * 目标体型之间不再用「肌肉分块」区分——那是刻意的：轮廓只负责表达「人」，
 * 差异交给目标名、体脂区间与描述文字。
 */
@Composable
fun BodySilhouette(
    goal: GoalBody,
    modifier: Modifier = Modifier,
    color: Color = LocalFsPalette.current.accent,
    showGround: Boolean = true,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val contour = remember(goal.gender) {
        if (goal.gender == Gender.MALE) BodyContours.male(context) else BodyContours.female(context)
    }
    val paths = remember(contour) {
        contour.contours.map { flat ->
            Path().apply {
                var i = 0
                while (i + 1 < flat.size) {
                    val x = flat[i]
                    val y = flat[i + 1]
                    if (i == 0) moveTo(x, y) else lineTo(x, y)
                    i += 2
                }
                close()
            }
        }
    }
    val vbW = contour.viewBox.getOrElse(0) { 724f }
    val vbH = contour.viewBox.getOrElse(1) { 1448f }
    // 肩宽做极轻微横向拉伸，让四个目标之间不至于完全一致
    val stretch = (0.96f + (goal.shoulder - 1f) * 0.18f).coerceIn(0.95f, 1.05f)
    val alpha = (0.62f + goal.muscleBias * 0.07f).coerceIn(0.62f, 1f)

    Canvas(modifier) {
        if (paths.isEmpty() || vbW <= 0f || vbH <= 0f) return@Canvas
        val base = minOf(size.width / vbW, size.height / vbH)
        val dx = (size.width - vbW * base * stretch) / 2f
        val dy = (size.height - vbH * base) / 2f
        val strokeW = (size.minDimension * 0.010f).coerceAtLeast(1.2.dp.toPx())

        if (showGround) {
            drawLine(
                color = color.copy(alpha = color.alpha * 0.18f),
                start = Offset(size.width * 0.26f, size.height * 0.985f),
                end = Offset(size.width * 0.74f, size.height * 0.985f),
                strokeWidth = strokeW * 0.8f,
                cap = StrokeCap.Round,
            )
        }
        withTransform({
            translate(dx, dy)
            scale(base * stretch, base, pivot = Offset.Zero)
        }) {
            val style = Stroke(width = strokeW / base, cap = StrokeCap.Round, join = StrokeJoin.Round)
            paths.forEach { drawPath(it, color = color.copy(alpha = alpha), style = style) }
        }
    }
}
'''

s = s[:start] + block + s[end:]

if "import com.fitshape.data.BodyContours" not in s:
    s = s.replace("import com.fitshape.data.BodyOutlines", "import com.fitshape.data.BodyContours")
if "import com.fitshape.data.BodyContours" not in s:
    s = s.replace("import androidx.compose.ui.Alignment", "import com.fitshape.data.BodyContours\nimport androidx.compose.ui.Alignment", 1)

io.open(p, "w", encoding="utf-8").write(s)
print("patched; brace balance:", s.count("{") - s.count("}"))
