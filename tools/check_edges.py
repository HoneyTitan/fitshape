# -*- coding: utf-8 -*-
"""Inspect what sits near the edges of the source image (watermark/text detection)."""
import numpy as np
from PIL import Image

P = r"C:\Users\Administrator\Documents\deepseek-harness\default-workspace\scaled_1000078471.png"
a = np.asarray(Image.open(P).convert("RGB")).astype(int)
h, w = a.shape[:2]
r, g, b = a[:, :, 0], a[:, :, 1], a[:, :, 2]
dark = (r < 170) & (g < 170) & (b < 170)

# row/column profiles of dark pixels
colsum = dark.sum(axis=0)
rowsum = dark.sum(axis=1)
print("image", w, h)
print("last 15 columns dark counts:", colsum[-15:].tolist())
print("last 15 rows dark counts:", rowsum[-15:].tolist())
# where in the bottom-right quadrant are dark pixels?
br = dark[int(h*0.85):, int(w*0.85):]
print("bottom-right 15%% dark px:", int(br.sum()))
ys, xs = np.nonzero(br)
if len(xs):
    print("  br bbox local x=%d..%d y=%d..%d" % (xs.min(), xs.max(), ys.min(), ys.max()))
    print("  br median colour:", np.median(a[int(h*0.85):, int(w*0.85):][br], axis=0).astype(int))
# whole-image dark bbox excluding bottom-right corner
mask = dark.copy()
mask[int(h*0.85):, int(w*0.85):] = False
ys, xs = np.nonzero(mask)
print("dark bbox excluding corner: x=%d..%d y=%d..%d" % (xs.min(), xs.max(), ys.min(), ys.max()))
