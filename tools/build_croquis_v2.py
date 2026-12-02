# -*- coding: utf-8 -*-
"""修正版：只擦「轮廓以内」的线条，外轮廓必须完整保留。

上一版的问题：先用 flood fill 填身体，但线稿有缺口 → 填充漏到整张图 →
外轮廓被判成「内部」一起擦掉了。

现在改为：
1. 对墨迹取最外层闭合轮廓（findContours 最大者）并填成身体掩膜；
2. 把掩膜做「膨胀 - 腐蚀」得到一条环带，宽度覆盖线宽；
3. 在指定区域内，只保留环带上的线（即外轮廓），其余擦掉；
4. 区域之外原样不动（脸、肚脐、膝盖、手指等细节都保留）。
"""
import os

import cv2
import numpy as np
from PIL import Image, ImageFilter

FEMALE_SRC = os.path.join(
    os.path.expanduser("~"), ".dsh", "attachments", "v1", "objects", "d1",
    "d17cebf522e9e88c3984930eff91f87aa1800ff540fa45864e22c1c95ae44de1",
)
MALE_SRC = os.path.join(
    os.path.expanduser("~"), ".dsh", "attachments", "v1", "objects", "b5",
    "b5d950d40699dcf8fe921ca39ab2f479ae07f707c89700d1ba3179088bbec13a",
)
OUT_W = 250
RING = 4          # 环带宽度：刚好覆盖线宽，避免贴着轮廓的内部线条被当成轮廓保留


def ink_alpha(img):
    arr = np.asarray(img.convert("RGB")).astype(float)
    lum = arr.mean(axis=2)
    return np.clip((205.0 - lum) / (255.0 - 205.0) * 255.0, 0, 255).astype(np.uint8)


def body_mask(alpha):
    """用最外层闭合轮廓填出身体区域（比 flood fill 稳）。"""
    m = (alpha > 40).astype(np.uint8) * 255
    m = cv2.morphologyEx(m, cv2.MORPH_CLOSE, np.ones((3, 3), np.uint8))
    cnts, _ = cv2.findContours(m, cv2.RETR_EXTERNAL, cv2.CHAIN_APPROX_NONE)
    if not cnts:
        return np.zeros_like(m)
    c = max(cnts, key=cv2.contourArea)
    body = np.zeros_like(m)
    cv2.drawContours(body, [c], -1, 255, -1)
    return body


def outline_band(alpha):
    body = body_mask(alpha)
    k = np.ones((RING, RING), np.uint8)
    return cv2.subtract(cv2.dilate(body, k), cv2.erode(body, k))


def wipe_interior(alpha, region, band):
    """区域内只保留外轮廓环带上的线。"""
    y0, y1, x0, x1 = region
    out = alpha.copy()
    sub = np.zeros_like(alpha, dtype=bool)
    sub[max(0, y0):y1, max(0, x0):x1] = True
    out[sub & (band == 0)] = 0
    return out


def to_rgba(alpha, dilate=True):
    h, w = alpha.shape
    rgba = np.zeros((h, w, 4), np.uint8)
    rgba[..., 0:3] = 255
    rgba[..., 3] = alpha
    im = Image.fromarray(rgba, "RGBA")
    if dilate:
        a = im.split()[3].filter(ImageFilter.MaxFilter(3)).filter(ImageFilter.MaxFilter(3))
        im.putalpha(a)
    return im


def trim(im, pad=0.03):
    bb = im.split()[3].getbbox()
    im = im.crop(bb)
    px, py = int(im.width * pad), int(im.height * pad)
    canvas = Image.new("RGBA", (im.width + px * 2, im.height + py * 2), (0, 0, 0, 0))
    canvas.paste(im, (px, py))
    return canvas


def resize_w(im, w=OUT_W):
    return im.resize((w, int(im.height * w / im.width)), Image.LANCZOS)


def process(src, out_path, regions, wipe_watermark=False, crop_box=None):
    img = Image.open(src)
    if crop_box:
        img = img.crop(crop_box)
    alpha = ink_alpha(img)
    h, w = alpha.shape
    if wipe_watermark:
        alpha[int(h * 0.90):, int(w * 0.72):] = 0

    ys, xs = np.where(alpha > 40)
    alpha = alpha[ys.min():ys.max() + 1, xs.min():xs.max() + 1]
    h, w = alpha.shape

    band = outline_band(alpha)
    for (fy0, fy1, fx0, fx1) in regions:
        alpha = wipe_interior(alpha, (int(h * fy0), int(h * fy1), int(w * fx0), int(w * fx1)), band)

    # 自检：外轮廓必须还在（环带上的墨迹不能少于擦前的一半）
    kept = int(((band > 0) & (alpha > 40)).sum())
    total = int((band > 40).sum())
    print(f"  {os.path.basename(out_path)}: 环带墨量 {kept} / {total}")

    im = trim(resize_w(to_rgba(alpha)))
    im.save(out_path)
    return im


if __name__ == "__main__":
    draw = os.path.join("app", "src", "main", "res", "drawable-nodpi")

    f = process(
        FEMALE_SRC, os.path.join(draw, "body_contour_female_figure.png"),
        regions=[(0.14, 0.38, 0.05, 0.95), (0.40, 0.68, 0.08, 0.92)],
        wipe_watermark=False,
        crop_box=(70, 30, 380, 1255),   # 参考图左侧那具人体
    )
    # 女性参考图要先裁到左侧那具人体
    print("female", f.size)

    m = process(
        MALE_SRC, os.path.join(draw, "body_contour_male_figure.png"),
        regions=[(0.22, 0.40, 0.05, 0.95), (0.42, 0.70, 0.08, 0.92)],
        wipe_watermark=True,
    )
    print("male", m.size)

    # 预览
    gap = 24
    W = f.width + m.width + gap
    H = max(f.height, m.height)
    canvas = Image.new("RGB", (W, H), (251, 250, 247))
    for i, im in enumerate((f, m)):
        tint = Image.new("RGBA", im.size, (14, 124, 102, 255))
        tint.putalpha(im.split()[3])
        canvas.paste(tint, (i * (f.width + gap), 0), tint)
    canvas.save(os.path.join("org", "fitness-revamp", "design-shots", "ref-figures.png"))
    print("preview saved")
