# -*- coding: utf-8 -*-
"""按实际运行的浅色主题统计色彩占比 + 检查可读性风险色。"""
import numpy as np
from PIL import Image
from pathlib import Path

PALETTE = {
    "bg(Paper)": (246, 244, 237),
    "surface(White)": (255, 255, 255),
    "surface2": (237, 234, 224),
    "onSurface(文字)": (18, 24, 21),
    "onSurfaceVariant": (91, 102, 96),
    "accent(深绿)": (14, 124, 102),
    "lime(黄绿)": (124, 155, 0),
    "peach(橙)": (196, 106, 42),
    "danger(红)": (192, 57, 43),
}


def classify(im):
    h, w, _ = im.shape
    px = im.reshape(-1, 3).astype(int)
    total = len(px)
    out = {}
    # 距离最近的调色板颜色
    names = list(PALETTE.keys())
    arr = np.array([PALETTE[n] for n in names])
    d = np.linalg.norm(px[:, None, :] - arr[None, :, :], axis=2)
    idx = d.argmin(axis=1)
    mind = d.min(axis=1)
    for i, n in enumerate(names):
        out[n] = float(((idx == i) & (mind < 60)).mean() * 100)
    out["其他(渐变/图片)"] = float((mind >= 60).mean() * 100)
    return out


for p in sorted(Path(r"org\fitness-revamp\persona-shots").glob("*_home.png"))[:3]:
    im = np.asarray(Image.open(p).convert("RGB"))
    print(f"\n--- {p.name} ---")
    stats = classify(im)
    for k, v in sorted(stats.items(), key=lambda x: -x[1]):
        if v > 0.05:
            print(f"  {k:22s} {v:5.2f}%")
    # 强调色总占比（accent + lime + peach + danger）
    accent_share = sum(stats[k] for k in ["accent(深绿)", "lime(黄绿)", "peach(橙)", "danger(红)"])
    print(f"  >>> 强调色合计 {accent_share:.2f}%  " + ("(品牌色建议 8-12%)" if accent_share < 8 else ""))
