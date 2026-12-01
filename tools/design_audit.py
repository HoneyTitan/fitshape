# -*- coding: utf-8 -*-
"""设计审计：用可计算的证据评估当前配色。
- WCAG 对比度（文字/背景 >= 4.5，大字 >= 3.0）
- 色相/饱和度（检查是否踩紫色禁令、荧光绿是否被滥用为主色）
- 60/30/10 色彩分布（从真实截图统计）
"""
import colorsys
import re
from pathlib import Path

THEME = Path(r"app\src\main\java\com\fitshape\ui\theme\Theme.kt")
src = THEME.read_text(encoding="utf-8")


def hex_to_rgb(h):
    h = h.lstrip("#")
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4))


def rel_lum(rgb):
    def f(c):
        c = c / 255.0
        return c / 12.92 if c <= 0.03928 else ((c + 0.055) / 1.055) ** 2.4
    r, g, b = (f(x) for x in rgb)
    return 0.2126 * r + 0.7152 * g + 0.0722 * b


def contrast(a, b):
    la, lb = rel_lum(hex_to_rgb(a)), rel_lum(hex_to_rgb(b))
    hi, lo = max(la, lb), min(la, lb)
    return (hi + 0.05) / (lo + 0.05)


def hsv(h):
    r, g, b = (x / 255 for x in hex_to_rgb(h))
    hh, s, v = colorsys.rgb_to_hsv(r, g, b)
    return round(hh * 360), round(s * 100), round(v * 100)


# 解析 Dark / Light 两套 palette
print("=== 色相/饱和度（检查紫色禁令 hue 260-300 且 sat>10）===")
for name in ["Ink", "InkSurface", "InkSurface2", "Mint", "Lime", "Peach", "Sky", "Rose",
             "Paper", "PaperSurface", "PaperSurface2"]:
    m = re.search(rf'val {name} = Color\((0x[0-9A-Fa-f]{{8}})\)', src)
    if m:
        hx = "#" + m.group(1)[4:]
        hue, sat, val = hsv(hx)
        flag = ""
        if 260 <= hue <= 300 and sat > 10:
            flag = "  <-- 紫色禁令命中!"
        print(f"  {name:14s} {hx}  hue={hue:3d} sat={sat:3d} val={val:3d}{flag}")

print("\n=== 暗色主题：文字/表面 vs 背景 Ink #0B0F0E 对比度 (需 >=4.5) ===")
bg = "#0B0F0E"
cands = {
    "onBackground #EDF3EF": "#EDF3EF",
    "onSurfaceVariant #A9B8B2": "#A9B8B2",
    "accent(Mint) #34D0A8": "#34D0A8",
    "lime #D8FF6A": "#D8FF6A",
    "peach #FFB27A": "#FFB27A",
    "sky #8EC5FF": "#8EC5FF",
    "danger(Rose) #FF8080": "#FF8080",
    "outline #3A4A45": "#3A4A45",
}
for label, h in cands.items():
    cr = contrast(h, bg)
    mark = "OK" if cr >= 4.5 else ("大字OK" if cr >= 3.0 else "不足")
    print(f"  {label:28s} {cr:5.2f}:1  {mark}")

print("\n=== 浅色主题：文字 vs 背景 Paper #F6F4ED 对比度 ===")
bg2 = "#F6F4ED"
for label, h in {
    "onSurface #121815": "#121815",
    "onSurfaceVariant #5B6660": "#5B6660",
    "accent #0E7C66": "#0E7C66",
    "lime #7C9B00": "#7C9B00",
    "peach #C46A2A": "#C46A2A",
    "danger #C0392B": "#C0392B",
}.items():
    cr = contrast(h, bg2)
    mark = "OK" if cr >= 4.5 else ("大字OK" if cr >= 3.0 else "不足")
    print(f"  {label:28s} {cr:5.2f}:1  {mark}")

print("\n=== 强调色饱和度过高检查（荧光绿/薄荷是否被当作主 CTA 与进度色）===")
for name, h in [("Mint(primary)", "#34D0A8"), ("Lime(secondary)", "#D8FF6A")]:
    hue, sat, val = hsv(h)
    print(f"  {name:18s} {h}  sat={sat}%  val={val}%  " + ("<-- 高饱和，仅应做峰值反馈" if sat > 70 else ""))

print("\n=== 60/30/10 检查（从真实截图统计主色占比）===")
import numpy as np
from PIL import Image
shots = list(Path(r"org\fitness-revamp\persona-shots").glob("*_home.png"))
if not shots:
    shots = list(Path(r"docs\screenshots").glob("*.png"))[:5]
for p in shots[:4]:
    im = np.asarray(Image.open(p).convert("RGB")).astype(int)
    # 分类：近黑底 / 白色文字 / 薄荷绿 / 青柠
    def share(target, tol=40):
        d = np.abs(im - np.array(target)).sum(axis=2)
        return float((d < tol).mean() * 100)
    dark = float((im.sum(axis=2) < 90).mean() * 100)
    mint = share((52, 208, 168))
    lime = share((216, 255, 106))
    light = float((im.sum(axis=2) > 600).mean() * 100)
    print(f"  {p.name}: 深底={dark:.1f}% 亮色(文字/卡)={light:.1f}% mint={mint:.2f}% lime={lime:.2f}%")
