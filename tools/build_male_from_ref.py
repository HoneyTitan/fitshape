# -*- coding: utf-8 -*-
# 处理男性参考图：裁掉水印 → 去掉乳头/下体细节（只留外轮廓）→ 加粗 → 主题色线稿。
import os
import sys

import cv2
import numpy as np
from PIL import Image, ImageFilter

sys.path.insert(0, os.path.join("tools"))
from build_croquis_assets import strip_interior, to_rgba, trim, resize_w

SRC = os.path.join(
    os.path.expanduser("~"),
    ".dsh", "attachments", "v1", "objects", "b5",
    "b5d950d40699dcf8fe921ca39ab2f479ae07f707c89700d1ba3179088bbec13a",
)
OUT_W = 250

img = Image.open(SRC).convert("RGB")
arr = np.asarray(img).astype(float)
lum = arr.mean(axis=2)
alpha = np.clip((205.0 - lum) / (255.0 - 205.0) * 255.0, 0, 255).astype(np.uint8)

# 1) 去掉右下角「AI 生成」水印
h, w = alpha.shape
alpha[int(h * 0.90):, int(w * 0.72):] = 0

# 2) 裁到内容边界
ys, xs = np.where(alpha > 40)
y0, y1, x0, x1 = ys.min(), ys.max(), xs.min(), xs.max()
alpha = alpha[y0:y1 + 1, x0:x1 + 1]
h, w = alpha.shape
print("crop", w, "x", h)

# 3) 去掉敏感细节：胸部（乳头/胸肌弧线）与下体（V 形线）
alpha = strip_interior(alpha, (int(h * 0.25), int(h * 0.38), int(w * 0.08), int(w * 0.92)))
alpha = strip_interior(alpha, (int(h * 0.47), int(h * 0.62), int(w * 0.15), int(w * 0.85)))

# 4) 出图
im = trim(resize_w(to_rgba(alpha), OUT_W))
dst = os.path.join("app", "src", "main", "res", "drawable-nodpi", "body_contour_male_figure.png")
im.save(dst)
print("saved", dst, im.size)

# 预览（绿色染色）
prev = Image.new("RGB", (im.width, im.height), (251, 250, 247))
tint = Image.new("RGBA", im.size, (14, 124, 102, 255))
tint.putalpha(im.split()[3])
prev.paste(tint, (0, 0), tint)
prev.save(os.path.join("org", "fitness-revamp", "design-shots", "ref-male-extract.png"))
print("preview saved")
