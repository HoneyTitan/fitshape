# -*- coding: utf-8 -*-
"""从解剖路径提取「纯人体轮廓」：先填实，再取外轮廓，只保留一圈线。

这样得到的是男/女的身体剪影线（含双腿之间、手臂与躯干的空隙），
没有胸肌腹肌之类的内部分块——适合做健身 App 的目标身材配图。

输出：
  app/src/main/assets/data/body_contour_male.json / female.json
  org/fitness-revamp/design-shots/body-contour-preview.png（预览）
"""
import json
import sys

import cv2
import numpy as np
from PIL import Image, ImageDraw

sys.path.insert(0, r"tools")
from svgpath import parse_path

VB_W, VB_H = 724, 1448
SCALE = 2                      # 先生成大图再提轮廓，边缘更准
W, H = VB_W * SCALE, VB_H * SCALE


def load_paths(js_path):
    import re
    text = open(js_path, encoding="utf-8", errors="ignore").read()
    ds = []
    for m in re.finditer(r'"([Mm][^"]{15,})"', text):
        d = m.group(1)
        if re.search(r"[0-9]", d):
            ds.append(d)
    return ds


def filled_mask(js_path):
    img = Image.new("L", (W, H), 0)
    d = ImageDraw.Draw(img)
    for dstr in load_paths(js_path):
        try:
            subs = parse_path(dstr)
        except Exception:
            continue
        for sub in subs:
            if len(sub) < 3:
                continue
            pts = [(x * SCALE, y * SCALE) for x, y in sub]
            d.polygon(pts, fill=255)
    return np.array(img)


def extract_contours(mask):
    """先连通各部位，再只取最外层轮廓——得到「身体剪影」的一圈线。"""
    kernel = np.ones((31, 31), np.uint8)
    closed = cv2.morphologyEx(mask, cv2.MORPH_CLOSE, kernel)
    closed = cv2.morphologyEx(closed, cv2.MORPH_OPEN, np.ones((3, 3), np.uint8))
    cnts, _ = cv2.findContours(closed, cv2.RETR_EXTERNAL, cv2.CHAIN_APPROX_NONE)
    min_area = 0.004 * W * H
    polys = []
    for c in cnts:
        if cv2.contourArea(c) < min_area:
            continue
        approx = cv2.approxPolyDP(c, 0.8, True)   # 0.8px 容差，保留曲线
        polys.append(approx.reshape(-1, 2))
    polys.sort(key=lambda p: -cv2.contourArea(p.reshape(-1, 1, 2)))
    # 左右半身会各画一遍几乎相同的轮廓：按外接框重合度去重，保留大的
    def bbox(p):
        xs, ys = p[:, 0], p[:, 1]
        return xs.min(), ys.min(), xs.max(), ys.max()

    def iou(a, b):
        ax1, ay1, ax2, ay2 = a
        bx1, by1, bx2, by2 = b
        ix1, iy1 = max(ax1, bx1), max(ay1, by1)
        ix2, iy2 = min(ax2, bx2), min(ay2, by2)
        if ix2 <= ix1 or iy2 <= iy1:
            return 0.0
        inter = (ix2 - ix1) * (iy2 - iy1)
        ua = (ax2 - ax1) * (ay2 - ay1) + (bx2 - bx1) * (by2 - by1) - inter
        return inter / ua if ua > 0 else 0.0

    kept, kept_boxes = [], []
    for p in polys:
        bb = bbox(p)
        if any(iou(bb, kb) > 0.82 for kb in kept_boxes):
            continue
        kept.append(p)
        kept_boxes.append(bb)
    return kept[:1]


def to_normalized(polys):
    out = []
    for p in polys:
        pts = [[round(float(x) / W, 4), round(float(y) / H, 4)] for x, y in p]
        out.append(pts)
    return out


def preview(js_path, out_png, color=(14, 124, 102)):
    mask = filled_mask(js_path)
    polys = extract_contours(mask)
    img = Image.new("RGB", (W, H), (251, 250, 247))
    d = ImageDraw.Draw(img)
    for p in polys:
        seq = [tuple(int(v) for v in pt) for pt in p] + [tuple(int(v) for v in p[0])]
        d.line(seq, fill=color, width=int(3.2 * SCALE), joint="curve")
    img.resize((W // SCALE, H // SCALE), Image.LANCZOS).save(out_png)
    return polys


if __name__ == "__main__":
    results = {}
    for gender, js in (("male", r"tools\bodyref\bodyFront.js"),
                       ("female", r"tools\bodyref\bodyFemaleFront.js")):
        polys = preview(js, rf"org\fitness-revamp\design-shots\body-contour-{gender}.png",
                        color=(14, 124, 102) if gender == "male" else (196, 106, 42))
        norm = to_normalized(polys)
        data = {"viewBox": [VB_W, VB_H], "contours": norm}
        path = rf"app\src\main\assets\data\body_contour_{gender}.json"
        with open(path, "w", encoding="utf-8") as f:
            json.dump(data, f, separators=(",", ":"))
        results[gender] = (len(norm), sum(len(p) for p in norm))
        print(f"{gender}: {len(norm)} 条轮廓线, {sum(len(p) for p in norm)} 点 -> {path}")

    # 男女并排预览
    a = Image.open(r"org\fitness-revamp\design-shots\body-contour-male.png")
    b = Image.open(r"org\fitness-revamp\design-shots\body-contour-female.png")
    sheet = Image.new("RGB", (a.width + b.width, max(a.height, b.height)), (251, 250, 247))
    sheet.paste(a, (0, 0))
    sheet.paste(b, (a.width, 0))
    sheet.save(r"org\fitness-revamp\design-shots\body-contour-preview.png")
    print("preview -> body-contour-preview.png")
