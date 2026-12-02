# -*- coding: utf-8 -*-
# 从用户提供的 croquis 参考图提取线稿：检测左右两图、抽出线条、保存透明底。
import os

import numpy as np
from PIL import Image

SRC = os.path.join(
    os.path.expanduser("~"),
    ".dsh", "attachments", "v1", "objects", "d1",
    "d17cebf522e9e88c3984930eff91f87aa1800ff540fa45864e22c1c95ae44de1",
)

img = Image.open(SRC).convert("RGB")
print("size", img.size)
arr = np.asarray(img).astype(int)

lum = arr.mean(axis=2)
ink = lum < 150
print("ink 像素占比 %.2f%%" % (ink.mean() * 100))

col = ink.sum(axis=0)
gaps = []
run = None
for x, v in enumerate(col):
    if v < 3:
        if run is None:
            run = x
    else:
        if run is not None and x - run > 20:
            gaps.append((run, x))
        run = None
print("空列区间:", gaps[:8])

rows = np.where(ink.any(axis=1))[0]
print("行范围", int(rows.min()), int(rows.max()))

os.makedirs(os.path.join("tools", "bodyref"), exist_ok=True)
alpha = np.where(ink, 255, 0).astype(np.uint8)
rgba = np.zeros((arr.shape[0], arr.shape[1], 4), dtype=np.uint8)
rgba[..., 3] = alpha
out = os.path.join("tools", "bodyref", "ref_lines.png")
Image.fromarray(rgba, "RGBA").save(out)
print("saved", out)

mid = (gaps[len(gaps) // 2][0] + gaps[len(gaps) // 2][1]) // 2 if gaps else arr.shape[1] // 2
print("两图切分列约", mid)
