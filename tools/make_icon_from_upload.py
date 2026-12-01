# -*- coding: utf-8 -*-
"""Turn the uploaded dumbbell PNG into a transparent adaptive-icon foreground.

Only the dark dumbbell and the orange accent are kept; the light-grey background
(and any faint gradient) becomes transparent.
"""
import os
import numpy as np
from PIL import Image

SRC = r"C:\Users\Administrator\Documents\deepseek-harness\default-workspace\scaled_1000078471.png"
OUT = r"C:\Users\Administrator\Documents\deepseek-harness\default-workspace\fitness-app\app\src\main\res\drawable-nodpi\ic_launcher_foreground.png"

im = Image.open(SRC).convert("RGB")
a = np.asarray(im).astype(float)
r, g, b = a[:, :, 0], a[:, :, 1], a[:, :, 2]
lum = 0.299 * r + 0.587 * g + 0.114 * b

# Foreground = dark charcoal (lum < 110) OR saturated orange (r high, g mid, b low).
dark = lum < 110
orange = (r > 150) & (r > g + 55) & (g > b + 25)
fg = dark | orange
print("fg pixels: dark=%d orange=%d total=%d (%.1f%%)" % (
    int(dark.sum()), int(orange.sum()), int(fg.sum()), 100.0 * fg.mean()))

ys, xs = np.nonzero(fg)
x0, x1, y0, y1 = xs.min(), xs.max(), ys.min(), ys.max()
print("content bbox: x %d..%d y %d..%d (%dx%d)" % (x0, x1, y0, y1, x1-x0+1, y1-y0+1))

# hard alpha with a small antialias border from the original luminance
alpha = np.where(fg, np.clip((205.0 - lum) / 30.0, 0.25, 1.0) * 255, 0).astype(np.uint8)
rgba = np.dstack([a.astype(np.uint8), alpha])
out = Image.fromarray(rgba, "RGBA").crop((x0, y0, x1 + 1, y1 + 1))

# Fit into adaptive-icon foreground canvas: 432px, content ~80% of width, centred.
S = 432
cw, ch = out.size
scale = min((S * 0.80) / cw, (S * 0.80) / ch)
nw, nh = int(cw * scale), int(ch * scale)
out = out.resize((nw, nh), Image.LANCZOS)
canvas = Image.new("RGBA", (S, S), (0, 0, 0, 0))
canvas.paste(out, ((S - nw) // 2, (S - nh) // 2))

os.makedirs(os.path.dirname(OUT), exist_ok=True)
canvas.save(OUT)
arr = np.asarray(canvas)
print("saved %s -> %dx%d, content=%dx%d, opaque px=%d (%.1f%%)" % (
    OUT, S, S, nw, nh, int((arr[:, :, 3] > 128).sum()), 100.0 * (arr[:, :, 3] > 128).mean()))
kept = arr[arr[:, :, 3] > 128][:, :3]
print("kept median RGB:", np.median(kept, axis=0).astype(int))
