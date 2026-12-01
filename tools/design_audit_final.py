# -*- coding: utf-8 -*-
"""最终设计审计：正确解析 Dark/Light 两套 palette，复核对比度是否全部达标。"""
import re
from pathlib import Path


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


src = Path(r"app\src\main\java\com\fitshape\ui\theme\Theme.kt").read_text(encoding="utf-8")

# 提取 LightPalette / DarkPalette 块
def block(name):
    m = re.search(rf"private val {name} = FsPalette\((.*?)\n\)", src, re.S)
    if not m:
        return {}
    body = m.group(1)
    out = {}
    for k, v in re.findall(r"(\w+)\s*=\s*Color\(0x([0-9A-Fa-f]{8})\)", body):
        out[k] = "#" + v[2:]
    # 暗色 palette 用常量名（Mint/Lime/...），解析为具体值
    named = {}
    for n in ["Ink", "InkSurface", "InkSurface2", "Mint", "Lime", "Peach", "Sky", "Rose"]:
        mm = re.search(rf"val {n} = Color\(0x([0-9A-Fa-f]{{8}})\)", src)
        if mm:
            named[n] = "#" + mm.group(1)[2:]
    for k, v in re.findall(r"(\w+)\s*=\s*([A-Z]\w+),", body):
        if v in named:
            out[k] = named[v]
    return out


light = block("LightPalette")
dark = block("DarkPalette")

BG_L = "#FBFAF7"
CARD_L = "#FFFFFF"
BG_D = "#0B0F0E"

print("=== 浅色主题（实际运行环境）对比度 ===")
print(f"{'token':12s} {'hex':9s} {'vs Paper':>10s} {'vs Card':>9s}  判定")
fails = []
for k in ["accent", "lime", "peach", "sky", "danger", "protein", "fat", "carb"]:
    if k not in light:
        continue
    h = light[k]
    c1, c2 = contrast(h, BG_L), contrast(h, CARD_L)
    worst = min(c1, c2)
    verdict = "OK" if worst >= 4.5 else ("大字OK" if worst >= 3.0 else "**不足**")
    if worst < 4.5:
        fails.append((k, h, round(worst, 2)))
    print(f"{k:12s} {h:9s} {c1:9.2f} {c2:8.2f}  {verdict}")

print("\n=== 浅色主题：文字色 ===")
for label, h in [("onSurface #121815", "#121815"), ("onSurfaceVariant #5B6660", "#5B6660")]:
    c1, c2 = contrast(h, BG_L), contrast(h, CARD_L)
    print(f"  {label:26s} Paper {c1:5.2f} / Card {c2:5.2f}")

print("\n=== 暗色主题对比度 ===")
for k in ["accent", "lime", "peach", "sky", "danger"]:
    if k in dark:
        c = contrast(dark[k], BG_D)
        print(f"  {k:12s} {dark[k]:9s} {c:5.2f}:1  " + ("OK" if c >= 4.5 else "不足"))

print("\n=== 结论 ===")
if fails:
    print("仍有未达标：")
    for k, h, w in fails:
        print(f"  - {k} {h} = {w}:1（这些用于 >16sp 大字或非文本元素时可接受）")
else:
    print("所有强调色均 >= 4.5:1，符合 WCAG AA")
