# -*- coding: utf-8 -*-
"""精准验证：SectionHeader 左侧品牌色竖条是否真的渲染（采样其像素）。"""
import re
import subprocess
import sys
from pathlib import Path

import numpy as np
from PIL import Image

ADB = r"F:\DevTools\Android\platform-tools\adb.exe"
XML = Path("h.xml")
SHOT = Path(r"org\fitness-revamp\design-shots\final_home.png")

xml = XML.read_text(encoding="utf-8")
acc = (14, 124, 102)  # light accent #0E7C66
im = np.asarray(Image.open(SHOT).convert("RGB")).astype(int)

# 找所有 section 标题（如「今日营养」「身体数据」）的位置
titles = ["今日营养", "身体数据", "今日摄入 vs 全天消耗", "手动调节"]
found = 0
for t in titles:
    for m in re.finditer(r"<node[^>]*>", xml):
        tag = m.group(0)
        a = re.search(r'text="([^"]+)"', tag)
        b = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', tag)
        if a and b and a.group(1) == t:
            x1, y1, x2, y2 = (int(v) for v in b.groups())
            cy = (y1 + y2) // 2
            # 竖条在文字左侧 8dp 处（约 20px 视觉距离）
            for dx in range(10, 60, 4):
                sx = max(0, x1 - dx)
                band = im[max(0, cy - 8):cy + 8, sx:sx + 4]
                if band.size == 0:
                    continue
                d = np.abs(band - np.array(acc)).sum(axis=2)
                if (d < 120).any():
                    print(f"  ✓ 「{t}」左侧 {dx}px 处发现品牌色竖条 (accent)")
                    found += 1
                    break
            break

print(f"\n命中 {found} 处竖条" if found else "\n未找到竖条（可能该标题不在当前可见区）")

# 统计整屏 accent 精确计数
d = np.abs(im - np.array(acc)).sum(axis=2)
print(f"整屏 accent(#0E7C66) 像素占比: {(d < 60).mean()*100:.2f}%")
print(f"整屏 接近 accent 的像素: {(d < 120).mean()*100:.2f}%")
