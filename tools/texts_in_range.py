# -*- coding: utf-8 -*-
"""列出指定纵坐标范围内的文本节点（排查 UI 文案是否渲染）。"""
import io
import re
import sys

p = sys.argv[1]
lo, hi = int(sys.argv[2]), int(sys.argv[3])
s = io.open(p, encoding="utf-8").read()
nodes = re.findall(r'text="([^"]+)"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', s)
found = 0
for t, x1, y1, x2, y2 in nodes:
    if lo <= int(y1) <= hi:
        print(f"y={y1:5s} x={ (int(x1)+int(x2))//2 :5d}  {t}")
        found += 1
print(f"共 {found} 条（区间 {lo}-{hi}）")
