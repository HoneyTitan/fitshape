# -*- coding: utf-8 -*-
"""Analyse the rendered icon PNG numerically: coverage, colour mix, quadrant balance."""
from pathlib import Path
import numpy as np
from PIL import Image

p = Path(r"tools/icon_preview.png")
im = np.asarray(Image.open(p).convert("RGB")).astype(int)
h, w = im.shape[:2]
# background is #0B0F0E (11,15,14)
bg = np.array([11, 15, 14])
fg = np.abs(im - bg).sum(axis=2) > 40
ys, xs = np.nonzero(fg)
print("image %dx%d  foreground=%d (%.1f%%)" % (w, h, fg.sum(), 100.0 * fg.mean()))
if len(xs) == 0:
    print("EMPTY ICON")
    raise SystemExit(1)
print("bbox x=%d..%d (%.0f%%..%.0f%%) y=%d..%d (%.0f%%..%.0f%%)" % (
    xs.min(), xs.max(), 100.0*xs.min()/w, 100.0*xs.max()/w,
    ys.min(), ys.max(), 100.0*ys.min()/h, 100.0*ys.max()/h))
qh, qw = h // 2, w // 2
print("quadrants UL=%.3f UR=%.3f LL=%.3f LR=%.3f" % (
    fg[:qh, :qw].mean(), fg[:qh, qw:].mean(), fg[qh:, :qw].mean(), fg[qh:, qw:].mean()))
# colour of foreground
px = im[fg]
# classify: lime #D8FF6A=(216,255,106), teal #34D0A8=(52,208,168), pale #F2FFB8=(242,255,184)
d_lime = np.abs(px - np.array([216,255,106])).sum(axis=1)
d_teal = np.abs(px - np.array([52,208,168])).sum(axis=1)
d_pale = np.abs(px - np.array([242,255,184])).sum(axis=1)
lab = np.argmin(np.stack([d_lime, d_teal, d_pale], axis=1), axis=1)
print("lime=%.2f teal=%.2f pale=%.2f (of foreground)" % (
    (lab==0).mean(), (lab==1).mean(), (lab==2).mean()))
# row silhouette: a flexed arm should be wide at upper (biceps+fist), narrow at bottom (forearm->elbow)
print("row widths every 10%% height:")
for i in range(0, 10):
    y0, y1 = int(h*i/10), int(h*(i+1)/10)
    print("  y=%3d-%3d width=%4d" % (y0, y1, int(fg[y0:y1].sum(axis=1).max())))
