# -*- coding: utf-8 -*-
"""身材图形三个方向的可视化预览（评估用，不是最终资源）。

方向 A：极简线性人体 —— 参考 Solar body-shape 线性图标（CC BY 4.0）
方向 B：分段肌肉剪影 —— 参考 react-native-body-highlighter（MIT）
方向 C：抽象体型符号 —— 不做人体，用肩/腰/髋比例表达

输出：org/fitness-revamp/design-shots/silhouette-options.png
"""
from PIL import Image, ImageDraw, ImageFont

SS = 4                     # 超采样倍数，保证边缘平滑
FW, FH = 190, 300          # 单个人形画布
COLS, ROWS = 4, 3
PAD_X, PAD_Y = 26, 34
LABEL_H = 46
BG = (251, 250, 247)
ACCENT = (14, 124, 102)

# 四种目标：(肩, 腰, 髋, 肌肉感 0-1, 标签)
TARGETS = [
    (0.78, 0.72, 0.74, 0.10, "清瘦"),
    (0.92, 0.76, 0.82, 0.45, "薄肌精瘦"),
    (1.02, 0.84, 0.94, 0.62, "匀称运动"),
    (1.16, 0.94, 1.00, 0.95, "大肌肉"),
]


def font(size):
    for p in (r"C:\Windows\Fonts\msyh.ttc", r"C:\Windows\Fonts\msyhbd.ttc",
              r"C:\Windows\Fonts\simhei.ttf"):
        try:
            return ImageFont.truetype(p, size)
        except Exception:
            continue
    return ImageFont.load_default()


def rrect(d, box, r, fill=None, outline=None, width=1):
    d.rounded_rectangle(box, radius=r, fill=fill, outline=outline, width=width)


# ---------------- 方向 A：极简线性 ----------------
def draw_linear(d, cx, top, sh, waist, hip, muscle, color):
    w = FW * SS
    y_head = top + 0.06 * FH * SS
    r_head = 0.052 * FH * SS
    y_sh = top + 0.19 * FH * SS
    y_waist = top + 0.40 * FH * SS
    y_hip = top + 0.49 * FH * SS
    y_knee = top + 0.73 * FH * SS
    y_ankle = top + 0.94 * FH * SS
    sh_h = w * 0.17 * sh
    wa_h = w * 0.10 * waist
    hi_h = w * 0.135 * hip
    stroke = int(w * 0.017)

    # 头
    d.ellipse([cx - r_head, y_head - r_head, cx + r_head, y_head + r_head], outline=color, width=stroke)
    # 躯干轮廓（一线联到底）
    d.line([(cx - sh_h, y_sh), (cx - wa_h, y_waist)], fill=color, width=stroke)
    d.line([(cx - wa_h, y_waist), (cx - hi_h, y_hip)], fill=color, width=stroke)
    d.line([(cx + sh_h, y_sh), (cx + wa_h, y_waist)], fill=color, width=stroke)
    d.line([(cx + wa_h, y_waist), (cx + hi_h, y_hip)], fill=color, width=stroke)
    # 肩线
    d.line([(cx - sh_h, y_sh), (cx + sh_h, y_sh)], fill=color, width=stroke)
    # 髋线
    d.line([(cx - hi_h * 0.55, y_hip), (cx + hi_h * 0.55, y_hip)], fill=color, width=stroke)
    # 手臂
    for s in (-1, 1):
        d.line([(cx + s * sh_h * 0.96, y_sh + 0.01 * FH * SS),
                (cx + s * sh_h * 1.02, y_waist - 0.02 * FH * SS)], fill=color, width=stroke)
        d.line([(cx + s * sh_h * 1.02, y_waist - 0.02 * FH * SS),
                (cx + s * sh_h * 0.92, y_hip + 0.02 * FH * SS)], fill=color, width=stroke)
    # 腿
    for s in (-1, 1):
        d.line([(cx + s * hi_h * 0.55, y_hip), (cx + s * hi_h * 0.62, y_knee)], fill=color, width=stroke)
        d.line([(cx + s * hi_h * 0.62, y_knee), (cx + s * hi_h * 0.45, y_ankle)], fill=color, width=stroke)
        d.line([(cx + s * hi_h * 0.45, y_ankle), (cx + s * hi_h * 0.78, y_ankle)], fill=color, width=stroke)


# ---------------- 方向 B：分段肌肉剪影 ----------------
def draw_muscle(d, cx, top, sh, waist, hip, muscle, color):
    w = FW * SS
    y_head = top + 0.07 * FH * SS
    r_head = 0.050 * FH * SS
    y_sh = top + 0.185 * FH * SS
    y_chest = top + 0.30 * FH * SS
    y_waist = top + 0.415 * FH * SS
    y_hip = top + 0.485 * FH * SS
    y_knee = top + 0.73 * FH * SS
    y_ankle = top + 0.945 * FH * SS
    sh_h = w * 0.175 * sh
    wa_h = w * 0.10 * waist
    hi_h = w * 0.135 * hip

    body = color
    d.ellipse([cx - r_head, y_head - r_head, cx + r_head, y_head + r_head], fill=body)
    # 躯干
    torso = [(cx - sh_h, y_sh), (cx - wa_h, y_waist), (cx - hi_h, y_hip),
             (cx - hi_h * 0.5, y_hip + 0.02 * FH * SS), (cx + hi_h * 0.5, y_hip + 0.02 * FH * SS),
             (cx + hi_h, y_hip), (cx + wa_h, y_waist), (cx + sh_h, y_sh)]
    d.polygon(torso, fill=body)
    # 四肢（锥形：用多边形近似）
    for s in (-1, 1):
        d.polygon([(cx + s * sh_h * 0.86, y_sh), (cx + s * sh_h * 1.04, y_waist),
                   (cx + s * sh_h * 0.94, y_hip), (cx + s * sh_h * 0.80, y_sh)], fill=body)
        d.polygon([(cx + s * hi_h * 0.42, y_hip), (cx + s * hi_h * 0.78, y_hip),
                   (cx + s * hi_h * 0.66, y_knee + 0.02 * FH * SS), (cx + s * hi_h * 0.52, y_knee)], fill=body)
        d.polygon([(cx + s * hi_h * 0.52, y_knee), (cx + s * hi_h * 0.66, y_knee + 0.02 * FH * SS),
                   (cx + s * hi_h * 0.50, y_ankle), (cx + s * hi_h * 0.40, y_ankle)], fill=body)

    # 肌肉分块：只在高肌肉感时明显，低肌肉感几乎看不见
    if muscle > 0.25:
        a = int(255 * min(1.0, (muscle - 0.2) * 1.5))
        light = (255, 255, 255, a)
        ov = Image.new("RGBA", (w, FH * SS), (0, 0, 0, 0))
        od = ImageDraw.Draw(ov)
        # 胸
        od.ellipse([cx - sh_h * 0.72, y_sh + 0.02 * FH * SS, cx - sh_h * 0.10, y_chest - 0.01 * FH * SS], fill=light)
        od.ellipse([cx + sh_h * 0.10, y_sh + 0.02 * FH * SS, cx + sh_h * 0.72, y_chest - 0.01 * FH * SS], fill=light)
        # 腹（两条竖线分割）
        for k in (-1, 0, 1):
            od.rounded_rectangle(
                [cx + k * wa_h * 0.55 - wa_h * 0.20, y_chest + 0.012 * FH * SS,
                 cx + k * wa_h * 0.55 + wa_h * 0.20, y_waist - 0.005 * FH * SS],
                radius=wa_h * 0.18, fill=light)
        # 肩
        od.ellipse([cx - sh_h * 1.02, y_sh - 0.005 * FH * SS, cx - sh_h * 0.66, y_sh + 0.045 * FH * SS], fill=light)
        od.ellipse([cx + sh_h * 0.66, y_sh - 0.005 * FH * SS, cx + sh_h * 1.02, y_sh + 0.045 * FH * SS], fill=light)
        # 大腿
        od.polygon([(cx - hi_h * 0.60, y_hip + 0.02 * FH * SS), (cx - hi_h * 0.14, y_hip + 0.02 * FH * SS),
                    (cx - hi_h * 0.30, y_knee), (cx - hi_h * 0.52, y_knee)], fill=light)
        od.polygon([(cx + hi_h * 0.14, y_hip + 0.02 * FH * SS), (cx + hi_h * 0.60, y_hip + 0.02 * FH * SS),
                    (cx + hi_h * 0.52, y_knee), (cx + hi_h * 0.30, y_knee)], fill=light)
        return ov
    return None


# ---------------- 方向 C：抽象体型符号 ----------------
def draw_abstract(d, cx, top, sh, waist, hip, muscle, color):
    w = FW * SS
    y_sh = top + 0.16 * FH * SS
    y_waist = top + 0.46 * FH * SS
    y_hip = top + 0.62 * FH * SS
    y_bottom = top + 0.92 * FH * SS
    sh_h = w * 0.20 * sh
    wa_h = w * 0.11 * waist
    hi_h = w * 0.17 * hip
    r_head = 0.055 * FH * SS
    y_head = top + 0.075 * FH * SS

    d.ellipse([cx - r_head, y_head - r_head, cx + r_head, y_head + r_head], fill=color)
    # 三段：肩块 / 腰块 / 髋块，圆角梯形近似
    d.polygon([(cx - sh_h, y_sh), (cx + sh_h, y_sh),
               (cx + wa_h, y_waist), (cx - wa_h, y_waist)], fill=color)
    d.polygon([(cx - wa_h, y_waist), (cx + wa_h, y_waist),
               (cx + hi_h, y_hip), (cx - hi_h, y_hip)], fill=color)
    # 腿部：两条等宽柱，宽度随髋与肌肉
    leg_w = w * 0.048 * (0.9 + muscle * 0.35)
    gap = w * 0.012
    for s in (-1, 1):
        x0 = cx + s * gap if s > 0 else cx - gap - leg_w
        d.rounded_rectangle([x0, y_hip, x0 + leg_w, y_bottom], radius=leg_w * 0.45, fill=color)


def main():
    cw = FW * SS
    ch = FH * SS
    W = COLS * (cw + PAD_X * SS) + PAD_X * SS
    rows_h = ROWS * (ch + LABEL_H * SS + PAD_Y * SS)
    canvas = Image.new("RGB", (W, rows_h + PAD_Y * SS), BG)
    d0 = ImageDraw.Draw(canvas)

    row_titles = [
        ("A · 极简线性人体", "轮廓线 + 不填充；层级最轻，最不容易画丑"),
        ("B · 分段肌肉剪影", "填充剪影 + 肌群分块；肌肉量差异一眼可见"),
        ("C · 抽象体型符号", "不做人体；用肩/腰/髋比例，最不易出错"),
    ]

    for r in range(ROWS):
        title, sub = row_titles[r]
        ty = PAD_Y * SS + r * (ch + LABEL_H * SS + PAD_Y * SS)
        d0.text((PAD_X * SS, ty - 4 * SS), title, font=font(13 * SS), fill=(28, 28, 30))
        d0.text((PAD_X * SS + 190 * SS, ty), sub, font=font(9 * SS), fill=(110, 110, 115))

        for c, (sh, waist, hip, muscle, label) in enumerate(TARGETS):
            ox = PAD_X * SS + c * (cw + PAD_X * SS)
            oy = ty + LABEL_H * SS
            cx = ox + cw // 2
            top = oy

            tile = Image.new("RGBA", (cw, ch), (0, 0, 0, 0))
            d = ImageDraw.Draw(tile)
            if r == 0:
                draw_linear(d, cx - ox, top - oy, sh, waist, hip, muscle, ACCENT)
            elif r == 1:
                overlay = draw_muscle(d, cx - ox, top - oy, sh, waist, hip, muscle, ACCENT)
                if overlay is not None:
                    tile = Image.alpha_composite(tile, overlay)
            else:
                draw_abstract(d, cx - ox, top - oy, sh, waist, hip, muscle, ACCENT)

            canvas.paste(tile, (ox, oy), tile)
            d0.text((ox + cw // 2 - 20 * SS, oy + ch - 2 * SS), label,
                    font=font(10 * SS), fill=(80, 80, 85))

    canvas = canvas.resize((W // SS, rows_h // SS + PAD_Y), Image.LANCZOS)
    out = r"org\fitness-revamp\design-shots\silhouette-options.png"
    canvas.save(out)
    print("saved", out, canvas.size)


if __name__ == "__main__":
    main()
