# -*- coding: utf-8 -*-
"""把用户给的图做成 App 启动图标（自适应图标：黑底 + 白色线稿）。

- 去掉右下角「豆包 AI 生成」水印（背景是纯色，直接填背景色）
- 提取白色线条作为前景 alpha，缩放后放入自适应图标安全区（约 66%）
- 顺带输出 512x512 商店图标与预览图
"""
import os

import numpy as np
from PIL import Image, ImageDraw

SRC = os.path.join(
    os.path.expanduser("~"),
    ".dsh", "attachments", "v1", "objects", "5f",
    "5f6b143b2505d7f0879f2b331ea8bfb9b88d2dfdcf5b75f6a66ea186e06df53e",
)
ICON_BG = (11, 11, 12)          # 与图里近黑底色一致
FG_SIZE = 432                   # 自适应图标前景：108dp @ xxxhdpi
SAFE = 0.62                     # 安全区占比（避开圆形/圆角裁切）


def load_and_clean():
    img = Image.open(SRC).convert("RGB")
    w, h = img.size
    arr = np.asarray(img).copy()
    lum = arr.mean(axis=2)
    # 估算背景色（取四角中位数）
    corners = np.concatenate([
        lum[:40, :40].ravel(), lum[:40, -40:].ravel(),
        lum[-40:, :40].ravel(),
    ])
    bg = float(np.median(corners))
    # 水印区域：右下角灰字，直接填成背景色
    y0, y1 = int(h * 0.88), h
    x0, x1 = int(w * 0.68), w
    arr[y0:y1, x0:x1] = ICON_BG
    lum = arr.mean(axis=2)
    return img, arr, lum, bg


def art_alpha(lum, bg):
    """白线 → alpha；背景 → 0"""
    a = np.clip((lum - bg - 8) / (245.0 - bg), 0, 1)
    return (a * 255).astype(np.uint8)


def build_foreground():
    img, arr, lum, bg = load_and_clean()
    alpha = art_alpha(lum, bg)
    h, w = alpha.shape

    # 裁到线条范围
    ys, xs = np.where(alpha > 30)
    y0, y1, x0, x1 = ys.min(), ys.max() + 1, xs.min(), xs.max() + 1
    alpha = alpha[y0:y1, x0:x1]
    art_w, art_h = alpha.shape[1], alpha.shape[0]

    # 放进 432 画布，内容占 SAFE
    target = int(FG_SIZE * SAFE)
    scale = min(target / art_w, target / art_h)
    nw, nh = max(1, int(art_w * scale)), max(1, int(art_h * scale))
    art = Image.fromarray(alpha, "L").resize((nw, nh), Image.LANCZOS)

    fg = Image.new("RGBA", (FG_SIZE, FG_SIZE), (255, 255, 255, 0))
    white = Image.new("RGBA", (nw, nh), (255, 255, 255, 255))
    white.putalpha(art)
    fg.paste(white, ((FG_SIZE - nw) // 2, (FG_SIZE - nh) // 2), white)
    return fg


def build_preview(fg, out_png, shape="squircle", size=512):
    """模拟启动器效果：黑底 + 圆角裁切"""
    canvas = Image.new("RGB", (size, size), ICON_BG)
    art = fg.resize((size, size), Image.LANCZOS)
    canvas.paste(art, (0, 0), art)
    mask = Image.new("L", (size, size), 0)
    d = ImageDraw.Draw(mask)
    r = int(size * (0.22 if shape == "squircle" else 0.5))
    d.rounded_rectangle([0, 0, size - 1, size - 1], radius=r, fill=255)
    out = Image.new("RGB", (size, size), (245, 245, 245))
    out.paste(canvas, (0, 0), mask)
    out.save(out_png)
    return out


if __name__ == "__main__":
    draw_dir = os.path.join("app", "src", "main", "res", "drawable-nodpi")
    fg = build_foreground()
    fg.save(os.path.join(draw_dir, "ic_launcher_foreground.png"))

    # 商店图标 512（整块黑底铺满）
    store = Image.new("RGB", (512, 512), ICON_BG)
    a = fg.resize((512, 512), Image.LANCZOS)
    store.paste(a, (0, 0), a)
    store.save(os.path.join("org", "fitness-revamp", "design-shots", "icon-512.png"))

    prev = build_preview(fg, os.path.join("org", "fitness-revamp", "design-shots", "icon-preview.png"))
    print("foreground:", fg.size, "-> drawable-nodpi/ic_launcher_foreground.png")
    print("preview / store icon saved")
