# -*- coding: utf-8 -*-
"""成品图上再清一遍胸部小斑点（降采样会把乳头线断成小碎块，需要在最终尺寸上处理）。"""
import os

import cv2
import numpy as np
from PIL import Image

DRAW = os.path.join("app", "src", "main", "res", "drawable-nodpi")
BAND = (0.22, 0.40)


def clean(path):
    im = Image.open(path).convert("RGBA")
    a = np.asarray(im)[..., 3].copy()
    h, w = a.shape
    band = np.zeros_like(a)
    y0, y1 = int(h * BAND[0]), int(h * BAND[1])
    band[y0:y1] = a[y0:y1]
    m = (band > 30).astype(np.uint8)
    n, lab, stats, _ = cv2.connectedComponentsWithStats(m, 8)
    removed = 0
    for i in range(1, n):
        x, y, ww, hh, area = stats[i]
        if area <= 120 and ww <= 10 and hh <= 10 and 0.20 * w < x < 0.80 * w:
            a[lab == i] = 0
            removed += 1
    rgba = np.dstack([np.full((h, w), 255, np.uint8)] * 3 + [a])
    Image.fromarray(rgba, "RGBA").save(path)

    # 复检
    a2 = np.asarray(Image.open(path).convert("RGBA"))[..., 3]
    band2 = np.zeros_like(a2)
    band2[y0:y1] = a2[y0:y1]
    n2, _, st2, _ = cv2.connectedComponentsWithStats((band2 > 30).astype(np.uint8), 8)
    left = sum(1 for i in range(1, n2)
               if st2[i][4] <= 120 and st2[i][2] <= 10 and st2[i][3] <= 10
               and 0.20 * w < st2[i][0] < 0.80 * w)
    print(f"  {os.path.basename(path)}: 清除 {removed} 个, 剩余小斑块 {left}")


if __name__ == "__main__":
    for name in ("female", "male"):
        clean(os.path.join(DRAW, f"body_contour_{name}_figure.png"))
