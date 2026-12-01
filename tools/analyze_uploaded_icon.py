# -*- coding: utf-8 -*-
"""Understand an uploaded image without vision: size, colours, and an ASCII silhouette."""
import numpy as np
from PIL import Image

P = r"C:\Users\Administrator\Documents\deepseek-harness\default-workspace\scaled_1000078471.png"
im = Image.open(P)
print("mode:", im.mode, "size:", im.size)
rgba = im.convert("RGBA")
a = np.asarray(rgba).astype(int)
h, w = a.shape[:2]
rgb = a[:, :, :3]
alpha = a[:, :, 3]
print("alpha: min=%d max=%d mean=%.1f  transparent px=%.1f%%" % (
    alpha.min(), alpha.max(), alpha.mean(), 100.0 * (alpha < 20).mean()))

# dominant colours (quantised)
q = (rgb // 32) * 32
flat = q.reshape(-1, 3)
valid = alpha.reshape(-1) > 20
flat = flat[valid]
cols, counts = np.unique(flat, axis=0, return_counts=True)
order = np.argsort(-counts)[:12]
print("dominant colour buckets (RGB quantised / share):")
for i in order:
    c = cols[i]
    print("  #%02X%02X%02X  %.1f%%" % (c[0], c[1], c[2], 100.0 * counts[i] / len(flat)))

# composite over white to see it as a launcher icon
bg = np.array([255, 255, 255])
al = (alpha / 255.0)[:, :, None]
comp = rgb * al + bg * (1 - al)

# ASCII silhouette: luminance, 64 wide
CW, CH = 64, 48
small = np.asarray(Image.fromarray(comp.astype('uint8')).resize((CW, CH))).astype(int)
lum = small.mean(axis=2)
chars = "@%#*+=-:. "  # dark -> light
print("\nASCII silhouette (dark=@ light=space), %dx%d:" % (CW, CH))
for row in lum:
    line = "".join(chars[min(len(chars)-1, int(v / 256 * len(chars)))] for v in row)
    print(line)
