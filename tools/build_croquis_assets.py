# -*- coding: utf-8 -*-
# 1) 从参考图提取女性线稿并去掉胸部/下部的敏感细节（只保留外轮廓）
# 2) 用同一张线稿做按身高分段的比例变换，生成男性版本（肩宽、腰直、髋窄）
import os

import cv2
import numpy as np
from PIL import Image, ImageFilter

SRC = os.path.join(
    os.path.expanduser("~"),
    ".dsh", "attachments", "v1", "objects", "d1",
    "d17cebf522e9e88c3984930eff91f87aa1800ff540fa45864e22c1c95ae44de1",
)
BOX = (70, 30, 380, 1255)      # 左侧那具人体
OUT_W = 250   # 贴近实际显示尺寸（约 84dp @2x），避免降采样把细线吃掉


def load_alpha():
    img = Image.open(SRC).convert("RGB").crop(BOX)
    arr = np.asarray(img).astype(float)
    lum = arr.mean(axis=2)
    alpha = np.clip((205.0 - lum) / (255.0 - 205.0) * 255.0, 0, 255)
    return alpha.astype(np.uint8)


def body_mask(alpha):
    """把人体内部填实，用来判断「外轮廓」与「内部细节」。"""
    mask = (alpha > 40).astype(np.uint8) * 255
    # 闭合轮廓后填充
    closed = cv2.morphologyEx(mask, cv2.MORPH_CLOSE, np.ones((5, 5), np.uint8))
    h, w = closed.shape
    ff = closed.copy()
    m2 = np.zeros((h + 2, w + 2), np.uint8)
    cv2.floodFill(ff, m2, (0, 0), 255)
    filled = closed | cv2.bitwise_not(ff)
    return filled


def strip_interior(alpha, region, keep_px=9):
    """在指定矩形区域内，只保留靠近外轮廓的线，抹掉内部细节线。"""
    y0, y1, x0, x1 = region
    h, w = alpha.shape
    filled = body_mask(alpha)
    # 距边界 keep_px 以内的环带
    er = cv2.erode(filled, np.ones((keep_px * 2 + 1, keep_px * 2 + 1), np.uint8))
    band = cv2.subtract(filled, er)          # 靠近外边界的带
    keep = (band > 0) | (filled == 0)
    out = alpha.copy()
    sub = np.zeros_like(alpha, dtype=bool)
    sub[y0:y1, x0:x1] = True
    out[sub & ~keep] = 0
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


def clean_female(alpha):
    h, w = alpha.shape
    # 胸部：去掉乳头与乳房弧线，只留两侧外轮廓
    alpha = strip_interior(alpha, (int(h * 0.17), int(h * 0.36), int(w * 0.10), int(w * 0.90)))
    # 盆骨/下部：去掉阴部线条，保留髋与腿外轮廓
    alpha = strip_interior(alpha, (int(h * 0.43), int(h * 0.58), int(w * 0.18), int(w * 0.82)))
    return alpha


def male_warp(im):
    """按身高分段做横向缩放：肩宽、腰直、髋窄。"""
    src = np.asarray(im).astype(np.uint8)
    h, w = src.shape[:2]
    # y 比例 → 横向缩放系数
    knots = [(0.00, 0.96), (0.09, 1.00), (0.18, 1.10), (0.26, 1.12),
             (0.38, 1.10), (0.47, 0.90), (0.60, 0.93), (0.78, 0.97), (1.00, 1.00)]
    ys = np.array([k[0] for k in knots])
    ss = np.array([k[1] for k in knots])
    max_s = float(ss.max())
    ow = int(np.ceil(w * max_s))
    out = np.zeros((h, ow, 4), np.uint8)
    for y in range(h):
        f = y / max(1, h - 1)
        s = float(np.interp(f, ys, ss))
        nw = max(1, int(round(w * s)))
        row = Image.fromarray(src[y:y + 1]).resize((nw, 1), Image.LANCZOS)
        r = np.asarray(row)
        ox = (ow - nw) // 2
        out[y:y + 1, ox:ox + nw] = r
    return Image.fromarray(out, "RGBA")


def save_prev(fem, mal, path):
    gap = 24
    W = fem.width + mal.width + gap
    H = max(fem.height, mal.height)
    canvas = Image.new("RGB", (W, H), (251, 250, 247))
    for i, im in enumerate((fem, mal)):
        tint = Image.new("RGBA", im.size, (14, 124, 102, 255))
        tint.putalpha(im.split()[3])
        canvas.paste(tint, (i * (fem.width + gap), 0), tint)
    canvas.save(path)


if __name__ == "__main__":
    alpha = load_alpha()
    female = trim(resize_w(to_rgba(clean_female(alpha))))
    male = trim(resize_w(male_warp(female)))

    draw_dir = os.path.join("app", "src", "main", "res", "drawable-nodpi")
    female.save(os.path.join(draw_dir, "body_contour_female_figure.png"))
    male.save(os.path.join(draw_dir, "body_contour_male_figure.png"))
    print("female", female.size, "male", male.size)

    save_prev(female, male, os.path.join("org", "fitness-revamp", "design-shots", "ref-figures.png"))
    print("preview saved")
