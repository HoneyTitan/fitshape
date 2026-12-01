# -*- coding: utf-8 -*-
"""改进前后对比：强调色占比 + 对比度复核。"""
import numpy as np
from PIL import Image
from pathlib import Path

PALETTE = {
    "bg": (246, 244, 237),
    "surface": (255, 255, 255),
    "surface2": (237, 234, 224),
    "text": (18, 24, 21),
    "muted": (91, 102, 96),
    "accent": (14, 124, 102),
    "lime_new": (95, 120, 0),
    "peach_new": (168, 88, 32),
    "danger": (192, 57, 43),
}


def classify(im):
    px = im.reshape(-1, 3).astype(int)
    names = list(PALETTE.keys())
    arr = np.array([PALETTE[n] for n in names])
    d = np.linalg.norm(px[:, None, :] - arr[None, :, :], axis=2)
    idx = d.argmin(axis=1)
    mind = d.min(axis=1)
    out = {}
    for i, n in enumerate(names):
        out[n] = float(((idx == i) & (mind < 60)).mean() * 100)
    return out


print(f"{'截图':38s} {'强调色合计':>10s} {'accent':>8s} {'lime':>7s} {'peach':>7s}")
for p in sorted(Path(r"org\fitness-revamp\design-shots").glob("*.png")):
    im = np.asarray(Image.open(p).convert("RGB"))
    s = classify(im)
    acc = s["accent"] + s["lime_new"] + s["peach_new"] + s["danger"]
    print(f"{p.name:38s} {acc:9.2f}% {s['accent']:7.2f}% {s['lime_new']:6.2f}% {s['peach_new']:6.2f}%")
