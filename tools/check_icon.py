# -*- coding: utf-8 -*-
"""Render the adaptive-icon foreground vector to PNG (via cairosvg if present)
and report simple shape statistics, so the icon can be checked without eyes."""
import re
from pathlib import Path

SRC = Path(r"app/src/main/res/drawable/ic_launcher_foreground.xml")
OUT = Path(r"tools/icon_preview.png")
s = SRC.read_text(encoding="utf-8")

paths = re.findall(r'android:pathData="([^"]+)"', s)
fills = re.findall(r'android:fillColor="(#[0-9A-Fa-f]{6})"', s)
strokes = re.findall(r'android:strokeColor="(#[0-9A-Fa-f]{6})"', s)
print("paths=%d fills=%d strokes=%d" % (len(paths), len(fills), len(strokes)))
print("fill colors:", fills)
print("stroke colors:", strokes)
print("flexed-arm comment:", "弯曲手臂" in s)

# Build a minimal SVG from the vector paths for preview
body = []
for m in re.finditer(r"<path\b[^>]*/>", s, re.S):
    tag = m.group(0)
    d = re.search(r'android:pathData="([^"]+)"', tag)
    fill = re.search(r'android:fillColor="(#[0-9A-Fa-f]{6})"', tag)
    stroke = re.search(r'android:strokeColor="(#[0-9A-Fa-f]{6})"', tag)
    sw = re.search(r'android:strokeWidth="([\d.]+)"', tag)
    if not d:
        continue
    style = ""
    if stroke:
        style = 'fill="none" stroke="%s" stroke-width="%s" stroke-linecap="round"' % (
            stroke.group(1), sw.group(1) if sw else "2")
    elif fill:
        style = 'fill="%s"' % fill.group(1)
    body.append('<path d="%s" %s/>' % (d.group(1), style))

svg = ('<svg xmlns="http://www.w3.org/2000/svg" width="432" height="432" '
       'viewBox="0 0 108 108"><rect width="108" height="108" fill="#0B0F0E"/>'
       + "".join(body) + "</svg>")
Path(r"tools/icon_preview.svg").write_text(svg, encoding="utf-8")

try:
    import cairosvg
    cairosvg.svg2png(bytestring=svg.encode("utf-8"), write_to=str(OUT), output_width=432, output_height=432)
    from PIL import Image
    import numpy as np
    im = np.asarray(Image.open(OUT).convert("RGB"))
    bg = np.array([11, 15, 14])
    fg = np.abs(im.astype(int) - bg).sum(axis=2) > 30
    ys, xs = np.nonzero(fg)
    print("rendered OK: foreground px=%d (%.1f%%), bbox x=%d..%d y=%d..%d" % (
        int(fg.sum()), 100.0 * fg.mean(), xs.min(), xs.max(), ys.min(), ys.max()))
    # quadrant coverage: a flexed arm should occupy upper-left (biceps),
    # upper-right (fist), and lower area (elbow/forearm)
    h, w = fg.shape
    print("quadrant coverage UL=%.3f UR=%.3f LL=%.3f LR=%.3f" % (
        fg[:h//2, :w//2].mean(), fg[:h//2, w//2:].mean(),
        fg[h//2:, :w//2].mean(), fg[h//2:, w//2:].mean()))
except ImportError:
    print("cairosvg not installed; SVG written to tools/icon_preview.svg for manual viewing")
