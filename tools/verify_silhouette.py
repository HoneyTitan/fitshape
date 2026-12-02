# -*- coding: utf-8 -*-
"""量化验证身材剪影（浅色主题：白卡 + 深色图形）。"""
import numpy as np
from PIL import Image

img = np.asarray(Image.open(r"org\fitness-revamp\design-shots\v5_silhouette.png").convert("RGB")).astype(int)

# 三张卡 y=863..1333；图形在标签(1250)之上
CARDS = {"清瘦": (145, 500), "薄肌精瘦": (544, 899), "匀称运动": (943, 1298)}
TOP, BOTTOM = 880, 1235
WHITE = np.array([255, 255, 255])


def widths_of(x0, x1):
    crop = img[TOP:BOTTOM, x0:x1]
    d = np.abs(crop - WHITE).sum(axis=2)
    mask = d > 45                      # 非纯白 = 图形
    out = []
    for r in range(mask.shape[0]):
        cols = np.where(mask[r])[0]
        out.append(int(cols.max() - cols.min() + 1) if len(cols) > 0 else 0)
    return np.array(out), mask


for name, (x0, x1) in CARDS.items():
    w, mask = widths_of(x0, x1)
    nz = w[w > 0]
    if len(nz) < 20:
        print(f"{name}: 未识别到图形（有效行 {len(nz)}）")
        continue

    def at(pct):
        i = int(len(w) * pct)
        seg = w[max(0, i - 5):i + 6]
        return int(seg.max()) if len(seg) else 0

    shoulder, waist, hip = at(0.20), at(0.40), at(0.48)
    print(
        f"{name}: 肩={shoulder} 腰={waist} 髋={hip} | 肩/腰={shoulder / max(waist, 1):.2f} "
        f"髋/腰={hip / max(waist, 1):.2f} | 最高宽 {int(nz.max())} 有效行 {len(nz)}/{len(w)}"
    )
