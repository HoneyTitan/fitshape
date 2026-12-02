# -*- coding: utf-8 -*-
"""把参考图左侧那具人体提取成 App 用的线稿资源（白色描边、透明底、可运行时染色）。

参考图：用户提供的 croquis（左=女性正面，右=女性背面）。这里只取左侧正面。
输出：app/src/main/res/drawable-nodpi/body_contour_female_figure.png
      org/fitness-revamp/design-shots/ref-female-extract.png（预览）
"""
import os

import numpy as np
from PIL import Image, ImageFilter

SRC = os.path.join(
    os.path.expanduser("~"),
    ".dsh", "attachments", "v1", "objects", "d1",
    "d17cebf522e9e88c3984930eff91f87aa1800ff540fa45864e22c1c95ae44de1",
)
# 由 ref_split.py 测得的左图范围
BOX = (70, 30, 380, 1255)
OUT_W = 560            # 导出宽度（高度等比），足够在小卡片上清晰
PAD = 0.03


def main():
    img = Image.open(SRC).convert("RGB").crop(BOX)
    arr = np.asarray(img).astype(float)
    lum = arr.mean(axis=2)

    # 线条强度：越暗越实。用软阈值保留抗锯齿，避免锯齿感
    alpha = np.clip((200.0 - lum) / (255.0 - 200.0) * 255.0, 0, 255)
    alpha = np.clip(alpha * 1.15, 0, 255)

    h, w = lum.shape
    rgba = np.zeros((h, w, 4), dtype=np.uint8)
    rgba[..., 0:3] = 255              # 白色描边，运行时用 ColorFilter 染成主题色
    rgba[..., 3] = alpha.astype(np.uint8)

    out = Image.fromarray(rgba, "RGBA")
    # 轻微膨胀让细线在小尺寸下不至于消失
    a = out.split()[3].filter(ImageFilter.MaxFilter(3))
    out.putalpha(a)

    # 裁到内容边界 + 留白
    bbox = out.split()[3].getbbox()
    out = out.crop(bbox)
    pad_x = int(out.width * PAD)
    pad_y = int(out.height * PAD)
    canvas = Image.new("RGBA", (out.width + pad_x * 2, out.height + pad_y * 2), (0, 0, 0, 0))
    canvas.paste(out, (pad_x, pad_y))

    scale = OUT_W / canvas.width
    canvas = canvas.resize((OUT_W, int(canvas.height * scale)), Image.LANCZOS)

    dst = os.path.join("app", "src", "main", "res", "drawable-nodpi", "body_contour_female_figure.png")
    canvas.save(dst)
    print("saved", dst, canvas.size)

    # 预览：深色背景上看白色线稿 + 绿色染色效果
    prev = Image.new("RGB", (canvas.width * 2 + 30, canvas.height), (251, 250, 247))
    white = Image.new("RGB", canvas.size, (20, 20, 22))
    white.paste(canvas, (0, 0), canvas)
    prev.paste(canvas, (0, 0), canvas)
    green = Image.new("RGBA", canvas.size, (14, 124, 102, 255))
    green.putalpha(canvas.split()[3])
    prev.paste(green, (canvas.width + 30, 0), green)
    prev.save(os.path.join("org", "fitness-revamp", "design-shots", "ref-female-extract.png"))
    print("preview saved")


if __name__ == "__main__":
    main()
