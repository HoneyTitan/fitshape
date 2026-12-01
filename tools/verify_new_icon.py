# -*- coding: utf-8 -*-
"""Verify the generated launcher foreground retains the dumbbell + orange accent."""
import numpy as np
from PIL import Image

P = r"C:\Users\Administrator\Documents\deepseek-harness\default-workspace\fitness-app\app\src\main\res\drawable-nodpi\ic_launcher_foreground.png"
a = np.asarray(Image.open(P).convert("RGBA")).astype(int)
h, w = a.shape[:2]
alpha = a[:, :, 3]
fg = alpha > 128
rgb = a[:, :, :3][fg]
r, g, b = rgb[:, 0], rgb[:, 1], rgb[:, 2]
dark = (r < 110) & (g < 110) & (b < 110)
orange = (r > 150) & (r > g + 55) & (g > b + 25)
print("canvas %dx%d, foreground %d px (%.1f%%)" % (w, h, fg.sum(), 100*fg.mean()))
print("dark(dumbbell)=%.1f%%  orange(accent)=%.1f%%" % (
    100*dark.mean(), 100*orange.mean()))
ys, xs = np.nonzero(fg)
print("bbox x=%d..%d y=%d..%d -> centred at (%.0f,%.0f)" % (
    xs.min(), xs.max(), ys.min(), ys.max(), (xs.min()+xs.max())/2, (ys.min()+ys.max())/2))
# orange should be near the centre (handle) and on the weight inner edges
oys, oxs = np.nonzero((alpha > 128) & ((a[:,:,0] > 150) & (a[:,:,0] > a[:,:,1]+55) & (a[:,:,1] > a[:,:,2]+25)))
print("orange bbox x=%d..%d y=%d..%d" % (oxs.min(), oxs.max(), oys.min(), oys.max()))
