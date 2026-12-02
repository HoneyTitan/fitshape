# -*- coding: utf-8 -*-
"""打印 dump 里所有文本节点及其纵坐标，便于定位。"""
import io
import re
import sys

p = sys.argv[1]
s = io.open(p, encoding="utf-8").read()
nodes = re.findall(r'text="([^"]+)"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', s)
rows = [(int(y1), int(y2), (int(x1) + int(x2)) // 2, t) for t, x1, y1, x2, y2 in nodes]
for y1, y2, cx, t in sorted(rows):
    print(f"y={y1:4d}-{y2:4d} x={cx:4d}  {t}")
