# -*- coding: utf-8 -*-
"""为浅色主题的 lime 找满足 WCAG AA (>=4.5:1) 且保持黄绿色相的替代值。"""
import colorsys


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


BG = "#F6F4ED"  # Paper
CARD = "#FFFFFF"

print("候选 lime（保持 hue≈76 黄绿，加深到 AA）:")
cands = ["#7C9B00", "#6B8700", "#5F7800", "#556B00", "#4C6000", "#435500", "#3D4F00"]
for c in cands:
    r, g, b = hex_to_rgb(c)
    hh, s, v = colorsys.rgb_to_hsv(r / 255, g / 255, b / 255)
    print(f"  {c}  hue={round(hh*360):3d} sat={round(s*100):3d} val={round(v*100):3d}"
          f"  vs Paper {contrast(c, BG):4.2f}:1  vs White {contrast(c, CARD):4.2f}:1")

print("\n候选 peach（当前 #C46A2A 只有 3.51，需 >=4.5 用于正文）:")
for c in ["#C46A2A", "#B25F22", "#A85820", "#9C521C", "#8F4A18"]:
    print(f"  {c}  vs Paper {contrast(c, BG):4.2f}:1  vs White {contrast(c, CARD):4.2f}:1")

print("\n暗色主题 outline 若需作文本（当前 #3A4A45 仅 2.06）:")
for c in ["#3A4A45", "#5A6B64", "#6B7C75", "#7A8B84"]:
    print(f"  {c}  vs Ink #0B0F0E {contrast(c, '#0B0F0E'):4.2f}:1")
