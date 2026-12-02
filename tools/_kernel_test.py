# -*- coding: utf-8 -*-
"""试验：多大的形态学核能把各部位连成整体。"""
import sys

import cv2
import numpy as np

sys.path.insert(0, "tools")
import build_body_contour as B

for name, js in (("male", r"tools\bodyref\bodyFront.js"),
                 ("female", r"tools\bodyref\bodyFemaleFront.js")):
    mask = B.filled_mask(js)
    print(f"--- {name}: 前景像素 {int((mask > 0).sum())}")
    for k in (5, 11, 21, 31, 41):
        kern = np.ones((k, k), np.uint8)
        closed = cv2.morphologyEx(mask, cv2.MORPH_CLOSE, kern)
        cnts, _ = cv2.findContours(closed, cv2.RETR_EXTERNAL, cv2.CHAIN_APPROX_NONE)
        big = [c for c in cnts if cv2.contourArea(c) > 0.004 * B.W * B.H]
        if not big:
            print(f"  k={k:2d}: 无大轮廓")
            continue
        big.sort(key=lambda c: -cv2.contourArea(c))
        x, y, w, h = cv2.boundingRect(big[0])
        print(f"  k={k:2d}: 大轮廓 {len(big)} 个, 最大 bbox=({x},{y},{w},{h}) 覆盖宽高比={w/B.W:.2f}x{h/B.H:.2f}")
