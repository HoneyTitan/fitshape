# -*- coding: utf-8 -*-
"""把 MIT 许可的人体解剖 SVG（react-native-body-highlighter）渲染成「有肌肉的轮廓线」。

原理：原库的路径是按肌群分块的（chest/abs/deltoids/quadriceps/…），
每块单独描边、不填充，就能得到带肌群分界的人体线稿——正是「有肌肉力量感但不填充」。

只读取本地已下载文件，不联网。
"""
import re
import sys

from PIL import Image, ImageDraw

sys.path.insert(0, r"tools")
from svgpath import parse_path as svg_parse

SS = 3
VB_W, VB_H = 724.0, 1448.0
NUM = re.compile(r"[-+]?(?:\d*\.\d+|\d+)(?:[eE][-+]?\d+)?")


def extract_paths(js_path):
    """从 JS 里抽出所有 SVG path 字符串。"""
    text = open(js_path, encoding="utf-8", errors="ignore").read()
    out = []
    for m in re.finditer(r'"([Mm][^"]{20,})"', text):
        s = m.group(1)
        if re.search(r"[0-9]", s):
            out.append(s)
    return out


def parse_path(d):
    """解析 SVG path，返回折线点列表的列表（每条子路径一组）。只做折线逼近。"""
    tokens = re.findall(r"[MmLlHhVvCcSsQqTtAaZz]|" + NUM.pattern, d)
    i = 0
    cur = (0.0, 0.0)
    start = (0.0, 0.0)
    prev_ctrl = None
    prev_cmd = ""
    subpaths, pts = [], []

    def num():
        nonlocal i
        v = float(tokens[i]); i += 1
        return v

    def bezier3(p0, p1, p2, p3, n=18):
        out = []
        for k in range(1, n + 1):
            t = k / n
            mt = 1 - t
            x = mt**3*p0[0] + 3*mt*mt*t*p1[0] + 3*mt*t*t*p2[0] + t**3*p3[0]
            y = mt**3*p0[1] + 3*mt*mt*t*p1[1] + 3*mt*t*t*p2[1] + t**3*p3[1]
            out.append((x, y))
        return out

    def bezier2(p0, p1, p2, n=14):
        out = []
        for k in range(1, n + 1):
            t = k / n
            mt = 1 - t
            out.append((mt*mt*p0[0] + 2*mt*t*p1[0] + t*t*p2[0],
                        mt*mt*p0[1] + 2*mt*t*p1[1] + t*t*p2[1]))
        return out

    while i < len(tokens):
        tok = tokens[i]
        if re.match(r"[A-Za-z]", tok):
            cmd = tok
            i += 1
        else:
            # 隐式重复上一个命令
            cmd = prev_cmd if prev_cmd else "M"

        rel = cmd.islower()
        C = cmd.upper()

        if C == "Z":
            if pts:
                pts.append(start)
                subpaths.append(pts)
                pts = []
            cur = start
            prev_ctrl = None
            prev_cmd = cmd
            continue

        if C == "M":
            x, y = num(), num()
            if rel:
                x, y = cur[0] + x, cur[1] + y
            if pts:
                subpaths.append(pts)
            pts = [(x, y)]
            cur = start = (x, y)
        elif C == "L":
            x, y = num(), num()
            if rel:
                x, y = cur[0] + x, cur[1] + y
            pts.append((x, y)); cur = (x, y)
        elif C == "H":
            x = num()
            x = cur[0] + x if rel else x
            pts.append((x, cur[1])); cur = (x, cur[1])
        elif C == "V":
            y = num()
            y = cur[1] + y if rel else y
            pts.append((cur[0], y)); cur = (cur[0], y)
        elif C == "C":
            x1, y1, x2, y2, x, y = (num() for _ in range(6))
            if rel:
                x1, y1 = cur[0] + x1, cur[1] + y1
                x2, y2 = cur[0] + x2, cur[1] + y2
                x, y = cur[0] + x, cur[1] + y
            pts += bezier3(cur, (x1, y1), (x2, y2), (x, y))
            prev_ctrl = (x2, y2); cur = (x, y)
        elif C == "S":
            x2, y2, x, y = (num() for _ in range(4))
            if rel:
                x2, y2 = cur[0] + x2, cur[1] + y2
                x, y = cur[0] + x, cur[1] + y
            if prev_ctrl and prev_cmd.upper() in ("C", "S"):
                x1, y1 = 2*cur[0] - prev_ctrl[0], 2*cur[1] - prev_ctrl[1]
            else:
                x1, y1 = cur
            pts += bezier3(cur, (x1, y1), (x2, y2), (x, y))
            prev_ctrl = (x2, y2); cur = (x, y)
        elif C == "Q":
            x1, y1, x, y = (num() for _ in range(4))
            if rel:
                x1, y1 = cur[0] + x1, cur[1] + y1
                x, y = cur[0] + x, cur[1] + y
            pts += bezier2(cur, (x1, y1), (x, y))
            prev_ctrl = (x1, y1); cur = (x, y)
        elif C == "T":
            x, y = num(), num()
            if rel:
                x, y = cur[0] + x, cur[1] + y
            if prev_ctrl and prev_cmd.upper() in ("Q", "T"):
                x1, y1 = 2*cur[0] - prev_ctrl[0], 2*cur[1] - prev_ctrl[1]
            else:
                x1, y1 = cur
            pts += bezier2(cur, (x1, y1), (x, y))
            prev_ctrl = (x1, y1); cur = (x, y)
        elif C == "A":
            # 圆弧简化为直线（本图集基本不用 A）
            for _ in range(5):
                num()
            x, y = num(), num()
            if rel:
                x, y = cur[0] + x, cur[1] + y
            pts.append((x, y)); cur = (x, y)
        else:
            i += 1
            continue

        prev_cmd = cmd

    if pts:
        subpaths.append(pts)
    return subpaths


def render(js_file, out_png, color=(14, 124, 102), width_units=3.2, pad=16):
    paths = extract_paths(js_file)
    W = int((VB_W + pad * 2) * SS)
    H = int((VB_H + pad * 2) * SS)
    img = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    scale = (VB_W + pad * 2) / VB_W * SS * (VB_W / (VB_W + pad * 2))
    sx = W / (VB_W + pad * 2)
    sy = H / (VB_H + pad * 2)
    total = 0
    skipped = 0
    for p in paths:
        try:
            subs = svg_parse(p)
        except Exception:
            skipped += 1
            continue
        for sub in subs:
            if len(sub) < 2:
                continue
            pts = [((x + pad) * sx, (y + pad) * sy) for x, y in sub]
            d.line(pts, fill=color + (255,), width=max(2, int(width_units * SS)), joint="curve")
            total += 1
    img.resize((W // SS, H // SS), Image.LANCZOS).save(out_png)
    print(f"{out_png}: {len(paths)} 条路径, {total} 段子路径, 跳过 {skipped}, {W//SS}x{H//SS}")


if __name__ == "__main__":
    base = r"org\fitness-revamp\design-shots"
    render(r"tools\bodyref\bodyFront.js", rf"{base}\body-line-male.png")
    render(r"tools\bodyref\bodyFemaleFront.js", rf"{base}\body-line-female.png", color=(196, 106, 42))
