# -*- coding: utf-8 -*-
"""Colour-coded ASCII map of the uploaded icon, to locate orange/teal accents."""
import numpy as np
from PIL import Image

P = r"C:\Users\Administrator\Documents\deepseek-harness\default-workspace\scaled_1000078471.png"
im = Image.open(P).convert("RGB")
a = np.asarray(im).astype(int)
h, w = a.shape[:2]

# classify each pixel: light bg / dark / orange / teal / other
r, g, b = a[:, :, 0], a[:, :, 1], a[:, :, 2]
bg = (r > 180) & (g > 180) & (b > 180)
orange = (r > 120) & (r > g + 40) & (g > b + 10)
teal = (b > 60) & (g > 60) & (b > r + 20) & (g > r + 10)
dark = (r < 90) & (g < 90) & (b < 90)
other = ~(bg | orange | teal | dark)

print("bg=%.1f%% dark=%.1f%% orange=%.1f%% teal=%.1f%% other=%.1f%%" % (
    100*bg.mean(), 100*dark.mean(), 100*orange.mean(), 100*teal.mean(), 100*other.mean()))

# sample exact colours in orange and teal regions
for name, mask in (("orange", orange), ("teal", teal), ("dark", dark)):
    px = a[mask]
    print("%s median RGB=%s  n=%d" % (name, np.median(px, axis=0).astype(int), len(px)))

# colour-coded ASCII: W=white bg  #=dark  O=orange  T=teal  .=other
CW, CH = 72, 54
def cls(region):
    r, g, b = region[:, :, 0], region[:, :, 1], region[:, :, 2]
    bg = (r > 180) & (g > 180) & (b > 180)
    orange = (r > 120) & (r > g + 40) & (g > b + 10)
    teal = (b > 60) & (g > 60) & (b > r + 20) & (g > r + 10)
    dark = (r < 90) & (g < 90) & (b < 90)
    out = np.full(r.shape, ' ', dtype='<U1')
    out[bg] = 'W'
    out[other_mask(region)] = '?'
    out[dark] = '#'
    out[teal] = 'T'
    out[orange] = 'O'
    return out

def other_mask(region):
    r, g, b = region[:, :, 0], region[:, :, 1], region[:, :, 2]
    return ~((r > 180) & (g > 180) & (b > 180)) & ~((r > 120) & (r > g + 40) & (g > b + 10)) & ~((b > 60) & (g > 60) & (b > r + 20) & (g > r + 10)) & ~((r < 90) & (g < 90) & (b < 90))

# resize with nearest so small colours survive
small = np.asarray(Image.fromarray(a.astype('uint8')).resize((CW, CH), Image.NEAREST)).astype(int)
grid = cls(small)
# collapse: only print rows/cols that have non-background content
rows = [y for y in range(CH) if np.any(grid[y] != 'W')]
cols = [x for x in range(CW) if np.any(grid[:, x] != 'W')]
print("content bbox cols %d..%d rows %d..%d" % (min(cols), max(cols), min(rows), max(rows)))
print("\nCOLOUR MAP (W bg, # dark, O orange, T teal, ? other):")
for y in range(min(rows)-1, max(rows)+2):
    print("%2d %s" % (y, "".join(grid[y])))
