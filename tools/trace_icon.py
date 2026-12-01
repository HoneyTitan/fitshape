# -*- coding: utf-8 -*-
"""Trace the outline of the dark icon shape from the uploaded PNG into an SVG path."""
import numpy as np
from PIL import Image

P = r"C:\Users\Administrator\Documents\deepseek-harness\default-workspace\scaled_1000078471.png"
im = Image.open(P).convert("RGB")
a = np.asarray(im).astype(int)
h, w = a.shape[:2]
r, g, b = a[:, :, 0], a[:, :, 1], a[:, :, 2]

# icon = anything not light background
icon = ~((r > 170) & (g > 170) & (b > 170))
ys, xs = np.nonzero(icon)
x0, x1, y0, y1 = xs.min(), xs.max(), ys.min(), ys.max()
print("icon bbox: x %d..%d y %d..%d  (%dx%d)" % (x0, x1, y0, y1, x1-x0+1, y1-y0+1))

# crop tightly, resize to modest resolution, extract contour with marching squares
crop = icon[y0:y1+1, x0:x1+1]
H, W = crop.shape
# downsample to ~200px for a smooth path
scale = 220.0 / max(H, W)
small = np.asarray(Image.fromarray((crop*255).astype('uint8')).resize(
    (int(W*scale), int(H*scale)), Image.BILINEAR)) > 127
sh, sw = small.shape

try:
    import cv2
    contours, _ = cv2.findContours(small.astype('uint8'), cv2.RETR_EXTERNAL, cv2.CHAIN_APPROX_SIMPLE)
    contours = sorted(contours, key=cv2.contourArea, reverse=True)
    print("contours:", len(contours), "areas:", [int(cv2.contourArea(c)) for c in contours[:6]])
    # map contour points into a 108x108 icon viewport, centered with padding
    allpts = np.vstack([c[:, 0, :] for c in contours if cv2.contourArea(c) > 20])
    ax0, ay0 = allpts.min(axis=0)
    ax1, ay1 = allpts.max(axis=0)
    print("contour bbox in small:", ax0, ay0, ax1, ay1)

    def to_vp(pt):
        x, y = pt
        # fit into 76x76 centered in 108 viewport
        nx = (x - ax0) / max(1, (ax1 - ax0))
        ny = (y - ay0) / max(1, (ay1 - ay0))
        return (16 + nx * 76, 16 + ny * 76)

    lines = []
    for c in contours:
        if cv2.contourArea(c) < 20:
            continue
        pts = c[:, 0, :]
        # simplify
        eps = 1.5
        ap = cv2.approxPolyDP(pts, eps, True).reshape(-1, 2)
        seg = []
        for i, pt in enumerate(ap):
            vx, vy = to_vp(pt)
            seg.append(("M" if i == 0 else "L") + "%.1f,%.1f" % (vx, vy))
        lines.append(" ".join(seg) + " Z")
    svg = ('<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 108 108">'
           '<rect width="108" height="108" fill="#F2F0E8"/>'
           + "".join('<path d="%s" fill="#232C33"/>' % p for p in lines) + "</svg>")
    open(r"tools\uploaded_icon_trace.svg", "w", encoding="utf-8").write(svg)
    print("wrote tools/uploaded_icon_trace.svg with %d paths" % len(lines))
    for p in lines:
        print(p[:300])
except ImportError:
    print("cv2 not available")
