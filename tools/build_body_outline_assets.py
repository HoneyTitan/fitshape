# -*- coding: utf-8 -*-
"""把人体解剖路径转成「按肌群分组的点集」，供 Compose 直接绘制。

输出 app/src/main/assets/data/body_outline_male.json / female.json
结构：{"viewBox":[724,1448], "groups":[{"slug":"chest","paths":[[[x,y],...],...]}, ...]}
坐标已归一化到 0..1（以 viewBox 宽高为基准），保留 4 位小数。

来源：react-native-body-highlighter（MIT, © 2022 ELABBASSI Hicham）
"""
import json
import re
import sys

sys.path.insert(0, r"tools")
from svgpath import parse_path

VB_W, VB_H = 724.0, 1448.0

def extract_grouped(js_path):
    text = open(js_path, encoding="utf-8", errors="ignore").read()
    # 每个 block: slug: "xxx" ... path: { left: [ ... ], right: [ ... ] }
    groups = []
    for m in re.finditer(r'slug:\s*"([^"]+)"', text):
        slug = m.group(1)
        # 取该 slug 之后到下一个 slug 之前的内容
        start = m.end()
        nxt = text.find('slug:', start)
        block = text[start: nxt if nxt > 0 else len(text)]
        ds = [s for s in re.findall(r'"([Mm][^"]{15,})"', block) if re.search(r"[0-9]", s)]
        groups.append((slug, ds))
    return groups


def build(js_path, out_path):
    groups = extract_grouped(js_path)
    out = {"viewBox": [VB_W, VB_H], "groups": []}
    total_pts = 0
    for slug, ds in groups:
        polys = []
        for d in ds:
            try:
                subs = parse_path(d)
            except Exception:
                continue
            for sub in subs:
                if len(sub) < 2:
                    continue
                pts = [[round(x / VB_W, 4), round(y / VB_H, 4)] for x, y in sub]
                polys.append(pts)
                total_pts += len(pts)
        if polys:
            out["groups"].append({"slug": slug, "paths": polys})
    with open(out_path, "w", encoding="utf-8") as f:
        json.dump(out, f, separators=(",", ":"))
    print(f"{out_path}: {len(out['groups'])} 组, {sum(len(g['paths']) for g in out['groups'])} 条子路径, {total_pts} 点")


if __name__ == "__main__":
    build(r"tools\bodyref\bodyFront.js", r"app\src\main\assets\data\body_outline_male.json")
    build(r"tools\bodyref\bodyFemaleFront.js", r"app\src\main\assets\data\body_outline_female.json")
