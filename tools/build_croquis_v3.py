# -*- coding: utf-8 -*-
"""确定版：胸部/下体区域「全清空 → 用轮廓重画」，其余区域原样保留。

这样保证两件事：
- 外轮廓一定连续（它是重新画上去的）
- 敏感区域内部一根线都不剩（先整块清零）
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
LINE = 2          # 重画轮廓的线宽（裁剪坐标系下的像素）


def ink_alpha(img):
    arr = np.asarray(img.convert("RGB")).astype(float)
    lum = arr.mean(axis=2)
    return np.clip((205.0 - lum) / (255.0 - 205.0) * 255.0, 0, 255).astype(np.uint8)


def body_and_contour(alpha):
    m = (alpha > 40).astype(np.uint8) * 255
    m = cv2.morphologyEx(m, cv2.MORPH_CLOSE, np.ones((3, 3), np.uint8))
    cnts, _ = cv2.findContours(m, cv2.RETR_EXTERNAL, cv2.CHAIN_APPROX_NONE)
    c = max(cnts, key=cv2.contourArea)
    body = np.zeros_like(m)
    cv2.drawContours(body, [c], -1, 255, -1)
    return body, c


def wipe_and_redraw(alpha, regions):
    """区域内清空，再沿轮廓重画。"""
    body, contour = body_and_contour(alpha)
    out = alpha.copy()
    mask = np.zeros_like(alpha, dtype=bool)
    for (y0, y1, x0, x1) in regions:
        mask[y0:y1, x0:x1] = True

    out[mask] = 0                                   # 整块清空
    redraw = np.zeros_like(alpha)
    cv2.drawContours(redraw, [contour], -1, 255, LINE, lineType=cv2.LINE_AA)
    out[mask] = np.maximum(out[mask], redraw[mask])  # 只把轮廓画回来
    return out, body, contour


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


def process(src, out_path, regions, crop_box=None, wipe_watermark=False, upscale=2):
    img = Image.open(src)
    if crop_box:
        img = img.crop(crop_box)
    alpha = ink_alpha(img)
    if wipe_watermark:
        h, w = alpha.shape
        alpha[int(h * 0.90):, int(w * 0.72):] = 0

    ys, xs = np.where(alpha > 40)
    alpha = alpha[ys.min():ys.max() + 1, xs.min():xs.max() + 1]

    # 放大后再处理，重画的线更细腻
    big = cv2.resize(alpha, None, fx=upscale, fy=upscale, interpolation=cv2.INTER_CUBIC)
    h, w = big.shape
    regs = [(int(h * a), int(h * b), int(w * c), int(w * d)) for (a, b, c, d) in regions]
    out, body, contour = wipe_and_redraw(big, regs)

    interior = cv2.erode(body, np.ones((11, 11), np.uint8))
    left = int(((out > 40) & (interior > 0) & _region_mask(h, w, regs)).sum())
    print(f"  {os.path.basename(out_path)}: 敏感区内部残余墨量 {left}（应为 0）")

    im = trim(resize_w(to_rgba(out)))
    im.save(out_path)
    return im


def _region_mask(h, w, regs):
    m = np.zeros((h, w), bool)
    for (y0, y1, x0, x1) in regs:
        m[y0:y1, x0:x1] = True
    return m


if __name__ == "__main__":
    draw = os.path.join("app", "src", "main", "res", "drawable-nodpi")
    f = process(
        FEMALE_SRC, os.path.join(draw, "body_contour_female_figure.png"),
        regions=[(0.10, 0.52, 0.03, 0.97), (0.44, 0.74, 0.05, 0.95)],
        crop_box=(70, 30, 380, 1255),
    )
    m = process(
        MALE_SRC, os.path.join(draw, "body_contour_male_figure.png"),
        regions=[(0.18, 0.46, 0.03, 0.97), (0.42, 0.72, 0.05, 0.95)],
        wipe_watermark=True,
    )
    print("female", f.size, "male", m.size)

    gap = 24
    W, H = f.width + m.width + gap, max(f.height, m.height)
    canvas = Image.new("RGB", (W, H), (251, 250, 247))
    for i, im in enumerate((f, m)):
        tint = Image.new("RGBA", im.size, (14, 124, 102, 255))
        tint.putalpha(im.split()[3])
        canvas.paste(tint, (i * (f.width + gap), 0), tint)
    canvas.save(os.path.join("org", "fitness-revamp", "design-shots", "ref-figures.png"))
    print("preview saved")
