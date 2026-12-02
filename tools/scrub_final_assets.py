# -*- coding: utf-8 -*-
"""在最终资源上再擦一遍内部线（按实测区间），并沿轮廓重画外轮廓。

为什么需要这一遍：前面的处理在放大后的坐标系里做，裁剪/缩放后百分比会漂移，
导致「实测内部线所在区间」和「擦除区间」对不上。这里直接在成品图上按成品坐标处理，
擦完立刻复测，保证结果可验证。
"""
import os

import cv2
import numpy as np
from PIL import Image, ImageFilter

# 实测到的内部线高度区间（占成品高度），以及要擦除的横向范围
SCRUB = {
    "female": [(0.24, 0.62, 0.02, 0.98)],
    "male": [(0.12, 0.62, 0.02, 0.98)],
}
LINE = 2


def scrub(path, regions):
    im = Image.open(path).convert("RGBA")
    a = np.asarray(im)[..., 3].copy()
    m = (a > 40).astype(np.uint8) * 255
    cnts, _ = cv2.findContours(m, cv2.RETR_EXTERNAL, cv2.CHAIN_APPROX_NONE)
    c = max(cnts, key=cv2.contourArea)
    body = np.zeros_like(m)
    cv2.drawContours(body, [c], -1, 255, -1)

    h, w = a.shape
    mask = np.zeros_like(a, dtype=bool)
    for (y0, y1, x0, x1) in regions:
        mask[int(h * y0):int(h * y1), int(w * x0):int(w * x1)] = True

    a[mask] = 0
    redraw = np.zeros_like(a)
    cv2.drawContours(redraw, [c], -1, 255, LINE, lineType=cv2.LINE_AA)
    a[mask] = np.maximum(a[mask], redraw[mask])

    # 轻微加粗，保证小尺寸可见
    out = np.dstack([np.full_like(a, 255), np.full_like(a, 255), np.full_like(a, 255), a])
    img = Image.fromarray(out, "RGBA")
    img.putalpha(img.split()[3].filter(ImageFilter.MaxFilter(3)))

    # 复测：区域内「离轮廓 >10px」的墨量
    m2 = (np.asarray(img)[..., 3] > 40).astype(np.uint8) * 255
    inner = cv2.erode(body, np.ones((21, 21), np.uint8))
    left = int(((m2 > 0) & (inner > 0) & mask).sum())
    img.save(path)
    print(f"  {os.path.basename(path)}: 擦后区域内内部墨量 {left}（应为 0），尺寸 {img.size}")
    return left


if __name__ == "__main__":
    draw = os.path.join("app", "src", "main", "res", "drawable-nodpi")
    total = 0
    for name, regs in SCRUB.items():
        total += scrub(os.path.join(draw, f"body_contour_{name}_figure.png"), regs)
    print("合计残余", total)
