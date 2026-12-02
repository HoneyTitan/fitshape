# -*- coding: utf-8 -*-
# 分析男性参考图：墨迹范围、水印位置、可用于定位敏感区域的坐标。
import os

import numpy as np
from PIL import Image

SRC = os.path.join(
    os.path.expanduser("~"),
    ".dsh", "attachments", "v1", "objects", "b5",
    "b5d950d40699dcf8fe921ca39ab2f479ae07f707c89700d1ba3179088bbec13a",
)

img = Image.open(SRC).convert("RGB")
print("size", img.size)
arr = np.asarray(img).astype(int)
lum = arr.mean(axis=2)
ink = lum < 160
print("ink %.2f%%" % (ink.mean() * 100))

rows = np.where(ink.any(axis=1))[0]
cols = np.where(ink.any(axis=0))[0]
print("content bbox rows", int(rows.min()), int(rows.max()), "cols", int(cols.min()), int(cols.max()))

h, w = ink.shape
# 右下角水印：看该区域墨量
wm = ink[int(h * 0.90):, int(w * 0.75):]
print("右下角墨量占比 %.2f%%" % (wm.mean() * 100))

# 按行统计墨量，找出乳头/下体所在的行区间（局部小簇）
rowsum = ink.sum(axis=1)
for frac in (0.28, 0.30, 0.32, 0.34, 0.50, 0.54, 0.58):
    y = int(h * frac)
    band = ink[max(0, y - 15):y + 15, int(w * 0.15):int(w * 0.85)]
    print(f"  y={frac:.2f}: 中央墨量 {int(band.sum())}")
