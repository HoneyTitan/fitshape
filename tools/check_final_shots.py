"""Numeric sanity check on the final screenshots after xray removal."""
import numpy as np
from PIL import Image

ROOT = r"C:\Users\Administrator\Documents\deepseek-harness\default-workspace\fitness-app\docs\screenshots"
BG = np.array([0.965, 0.957, 0.929])
Y0, Y1 = 430, 1980


def load(name):
    return np.asarray(Image.open(ROOT + "\\" + name).convert("RGB")).astype(np.float32) / 255.0


def stats(img, tag):
    sub = img[Y0:Y1]
    m = np.abs(sub - BG).sum(axis=2) > 0.16
    px = sub[m]
    ys, xs = np.nonzero(m)
    print("%-12s px=%6d bbox x=%d..%d y=%d..%d meanRGB=%s" % (
        tag, int(m.sum()), xs.min(), xs.max(), ys.min() + Y0, ys.max() + Y0,
        np.round(px.mean(axis=0), 3)))
    return m


a = load("13-3d-body.png")
c = load("13-3d-body-fat.png")
ma = stats(a, "neutral")
mc = stats(c, "fat-max")
print("fat changed px:", int((np.abs(a - c).sum(axis=2) > 0.06).sum()))
for y in (1000, 1150, 1300, 1450):
    print("  y=%d width neutral=%d fat=%d" % (y, int(ma[y - Y0].sum()), int(mc[y - Y0].sum())))
