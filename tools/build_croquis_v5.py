# -*- coding: utf-8 -*-
"""v5：恢复大腿与盆骨的分界线（腹股沟折线），只清掉真正的敏感小块。

上一版把整个盆骨区域擦掉，连带把「大腿分界」也擦了。
现在改为：
- 胸部：只删掉小面积的孤立斑块（乳头点），保留胸廓/乳房轮廓线；
- 盆骨：只在极小的中心方块（生殖器位置）清零，腹股沟折线原样保留。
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

# 乳头所在的胸部带（只在这一带按小块删除）
CHEST_BAND = (0.24, 0.38)
# 生殖器位置的中心小方块（占宽高的比例）
GENITAL_BOX = (0.500, 0.548, 0.498, 0.522)   # 收到两条大腿内侧线之间，避免盖掉分界


def ink_alpha(img):
    lum = np.asarray(img.convert("RGB")).astype(float).mean(axis=2)
    return np.clip((205.0 - lum) / (255.0 - 205.0) * 255.0, 0, 255).astype(np.uint8)


def remove_nipples(alpha):
    """删除胸部带内的小面积孤立斑块（乳头），保留轮廓线。"""
    h, w = alpha.shape
    y0, y1 = int(h * CHEST_BAND[0]), int(h * CHEST_BAND[1])
    band = np.zeros_like(alpha)
    band[y0:y1] = alpha[y0:y1]
    m = (band > 40).astype(np.uint8)
    n, lab, stats, _ = cv2.connectedComponentsWithStats(m, 8)
    out = alpha.copy()
    removed = 0
    for i in range(1, n):
        x, y, ww, hh, area = stats[i]
        # 小而圆、且不在身体最外侧（避免删掉手臂/躯干的外缘）
        if area <= 260 and ww <= 14 and hh <= 14 and 0.18 * w < x < 0.82 * w:
            out[lab == i] = 0
            removed += 1
    return out, removed


def clear_genital(alpha):
    h, w = alpha.shape
    y0, y1, x0, x1 = GENITAL_BOX
    out = alpha.copy()
    out[int(h * y0):int(h * y1), int(w * x0):int(w * x1)] = 0
    return out


def to_rgba(alpha, dilate=2):
    h, w = alpha.shape
    rgba = np.dstack([np.full((h, w), 255, np.uint8)] * 3 + [alpha])
    im = Image.fromarray(rgba, "RGBA")
    a = im.split()[3]
    for _ in range(dilate):
        a = a.filter(ImageFilter.MaxFilter(3))
    im.putalpha(a)
    return im


def trim(im, pad=0.03):
    im = im.crop(im.split()[3].getbbox())
    px, py = int(im.width * pad), int(im.height * pad)
    c = Image.new("RGBA", (im.width + px * 2, im.height + py * 2), (0, 0, 0, 0))
    c.paste(im, (px, py))
    return c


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
    big = cv2.resize(alpha, None, fx=upscale, fy=upscale, interpolation=cv2.INTER_CUBIC)

    big, removed = remove_nipples(big)
    big = clear_genital(big)

    im = trim(to_rgba(big).resize((OUT_W, int(big.shape[0] * OUT_W / big.shape[1])), Image.LANCZOS))
    out = os.path.join("app", "src", "main", "res", "drawable-nodpi", f"body_contour_{name}_figure.png")
    im.save(out)
    print(f"  {name}: {im.size}, 删除小块 {removed}")


def legs_split_rows(path):
    a = np.asarray(Image.open(path).convert("RGBA"))[..., 3]
    h, w = a.shape
    ink = a > 40
    res = []
    for frac in (0.52, 0.56, 0.60, 0.66, 0.72):
        y = int(h * frac)
        row = ink[y]
        segs, start = [], None
        for x in range(w):
            if row[x] and start is None:
                start = x
            elif not row[x] and start is not None:
                segs.append((start, x))
                start = None
        if start is not None:
            segs.append((start, w))
        inner = [s for s in segs if 0.35 < s[0] / w < 0.65]
        res.append((frac, len(segs), len(inner)))
    return res


if __name__ == "__main__":
    build(FEMALE_SRC, "female", crop_box=(70, 30, 380, 1255))
    build(MALE_SRC, "male", wipe_watermark=True)
    for name in ("female", "male"):
        p = os.path.join("app", "src", "main", "res", "drawable-nodpi", f"body_contour_{name}_figure.png")
        print(f"  {name} 大腿分界检查 {legs_split_rows(p)}")
