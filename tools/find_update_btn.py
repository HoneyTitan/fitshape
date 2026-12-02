# -*- coding: utf-8 -*-
"""从 uiautomator dump 里找出更新相关文本及其坐标，方便点按。"""
import io
import re
import sys

p = sys.argv[1] if len(sys.argv) > 1 else "u9.xml"
s = io.open(p, encoding="utf-8").read()
nodes = re.findall(r'text="([^"]*)"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', s)
print(f"{len(nodes)} 个文本节点")
hit = [n for n in nodes if ("更新" in n[0] or "版本" in n[0] or "检查" in n[0])]
for t, x1, y1, x2, y2 in hit:
    print(f"  {t!r} 中心=({(int(x1)+int(x2))//2},{(int(y1)+int(y2))//2})")
if not hit:
    print("未找到更新相关文本；可见文本：")
    for t, *_ in nodes[-15:]:
        print("  ", t)
