# -*- coding: utf-8 -*-
"""v4：只在「胸中心」和「下体中心」两个小块内清零。

关键改变：不再重画轮廓——因为这两个小块都完全落在身体内部，
不碰到外轮廓、也不碰腋下折线和大腿内侧分界，所以直接清零即可。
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

# (y0, y1, x0, x1) 全部是「身体内部」的小块，刻意避开腋下与大腿内侧
REGIONS = {
    "female": [(0.24, 0.38, 0.30, 0.70), (0.44, 0.57, 0.39, 0.61)],
    "male": [(0.26, 0.38, 0.30, 0.70), (0.46, 0.58, 0.39, 0.61)],
}


def ink_alpha(img):
    lum = np.asarray(img.convert("RGB")).astype(float).mean(axis=2)
    return np.clip((205.0 - lum) / (255.0 - 205.0) * 255.0, 0, 255).astype(np.uint8)


def to_rgba(alpha, dilate=2):
    h, w = alpha.shape
    rgba = np.dstack([np.full((h, w), 255, np.uint8), np.full((h, w), 255, np.uint8),
                      np.full((h, w), 255, np.uint8), alpha])
    im = Image.fromarray(rgba, "RGBA")
    a = im.split()[3]
    for _ in range(dilate):
        a = a.filter(ImageFilter.MaxFilter(3))
    im.putalpha(a)
    return im


def trim(im, pad=0.03):
    im = im.crop(im.split()[3].getbbox())
    px, py = int(im.width * pad), int(im.height * pad)
    canvas = Image.new("RGBA", (im.width + px * 2, im.height + py * 2), (0, 0, 0, 0))
    canvas.paste(im, (px, py))
    return canvas


def build(src, name, crop_box=None, wipe_watermark=False, upscale=2):
    img = Image.open(src)
    if crop_box:
        img = img.crop(crop_box)
    alpha = ink_alpha(img)
    if wipe_watermark:
        h, w = alpha.shape
        alpha[int(h * 0.90):, int(w * 0.72):] = 0

    ys, xs = np.where(alpha > 40)
    alpha = alpha[ys.min():ys.max() + 1, xs.min():xs.max() + 1]
    h, w = alpha.shape
    big = cv2.resize(alpha, None, fx=upscale, fy=upscale, interpolation=cv2.INTER_CUBIC)
    bh, bw = big.shape

    for (y0, y1, x0, x1) in REGIONS[name]:
        big[int(bh * y0):int(bh * y1), int(bw * x0):int(bw * x1)] = 0   # 仅清零，不动轮廓

    im = trim(to_rgba(big).resize((OUT_W, int(big.shape[0] * OUT_W / big.shape[1])), Image.LANCZOS))
    out = os.path.join("app", "src", "main", "res", "drawable-nodpi", f"body_contour_{name}_figure.png")
    im.save(out)
    print(f"  {name}: {im.size}")


if __name__ == "__main__":
    build(FEMALE_SRC, "female", crop_box=(70, 30, 380, 1255))
    build(MALE_SRC, "male", wipe_watermark=True)

    # 预览：胸部+腰部两块放大，并排
    tiles = []
    for name in ("female", "male"):
        p = os.path.join("app", "src", "main", "res", "drawable-nodpi", f"body_contour_{name}_figure.png")
        im = Image.open(p).convert("RGBA")
        w, h = im.size
        for (y0, y1) in ((0.20, 0.42), (0.44, 0.66)):
            c = im.crop((int(w * 0.02), int(h * y0), int(w * 0.98), int(h * y1)))
            bg = Image.new("RGB", c.size, (251, 250, 247))
            bg.paste(c, (0, 0), c)
            tiles.append(bg)
    H = sum(t.height for t in tiles[:2])
    W = sum(max(tiles[0].width, tiles[2].width) for _ in range(1)) + 20
    canvas = Image.new("RGB", (max(t.width for t in tiles) * 2 + 20, H), (251, 250, 247))
    canvas.paste(tiles[0], (0, 0))
    canvas.paste(tiles[2], (tiles[0].width + 20, 0))
    canvas.paste(tiles[1], (0, tiles[0].height))
    canvas.paste(tiles[3], (tiles[1].width + 20, tiles[0].height))
    canvas = canvas.resize((canvas.width * 2, canvas.height * 2), Image.LANCZOS)
    canvas.save(os.path.join("org", "fitness-revamp", "design-shots", "zoom-check.png"))
    print("zoom-check saved")
