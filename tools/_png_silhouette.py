# -*- coding: utf-8 -*-
"""BodySilhouette 改用 PNG drawable + ColorFilter 染色（所见即所得）。"""

import io

p = r"app\src\main\java\com\fitshape\ui\Components.kt"
s = io.open(p, encoding="utf-8").read()

start = s.find("// ---------------- 身材剪影（男/女纯轮廓线） ----------------")
if start < 0:
    start = s.find("// ---------------- 身材剪影")
assert start > 0
end = s.find("\n@Composable", start + 10)
if end < 0:
    end = s.find("\nprivate fun", start + 10)
assert end > start

block = '''// ---------------- 身材剪影（男/女纯轮廓线） ----------------
/**
 * 人体轮廓：只画一圈闭合剪影线，不带胸肌腹肌等内部细节。
 * 图形是预渲染的白色描边 PNG（来源见 docs/THIRD-PARTY.md），运行时用 ColorFilter 染色，
 * 这样「验证过的图」与「用户看到的图」完全一致，不依赖小尺寸下的路径缩放。
 */
@Composable
fun BodySilhouette(
    goal: GoalBody,
    modifier: Modifier = Modifier,
    color: Color = LocalFsPalette.current.accent,
    showGround: Boolean = true,
) {
    val res = if (goal.gender == Gender.MALE) {
        com.fitshape.R.drawable.body_contour_male
    } else {
        com.fitshape.R.drawable.body_contour_female
    }
    // 目标之间用浓度与极轻微横向拉伸区分，轮廓本身不再承载「肌肉量」
    val alpha = (0.66f + goal.muscleBias * 0.06f).coerceIn(0.66f, 1f)
    val stretch = (0.97f + (goal.shoulder - 1f) * 0.14f).coerceIn(0.96f, 1.04f)

    Box(modifier, contentAlignment = Alignment.Center) {
        androidx.compose.foundation.Image(
            painter = androidx.compose.ui.res.painterResource(res),
            contentDescription = null,
            colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(color.copy(alpha = alpha)),
            contentScale = androidx.compose.ui.layout.ContentScale.Fit,
            modifier = Modifier.fillMaxSize().graphicsLayer {
                scaleX = stretch
                alpha = 1f
            },
        )
    }
}
'''

s = s[:start] + block + s[end:]
io.open(p, "w", encoding="utf-8").write(s)
print("patched to PNG; brace balance:", s.count("{") - s.count("}"))
