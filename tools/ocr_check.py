# -*- coding: utf-8 -*-
"""用本地 OCR 交叉验证截图内容（防止误判/误拍）。"""
import sys

from PIL import Image
from rapidocr_onnxruntime import RapidOCR

path = sys.argv[1] if len(sys.argv) > 1 else "org/fitness-revamp/design-shots/v7_plan.png"
img = Image.open(path).convert("RGB")
res, _ = RapidOCR()(img)
lines = []
for box, text, score in res or []:
    xs = [p[0] for p in box]
    ys = [p[1] for p in box]
    lines.append((int(min(ys)), int(min(xs)), text, round(float(score), 2)))

print(f"{path}: {len(lines)} 行文字, 图片 {img.size}")
for y, x, t, s in sorted(lines)[:40]:
    print(f"  y={y:5d} x={x:5d}  {t}  ({s})")
