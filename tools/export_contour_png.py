# -*- coding: utf-8 -*-
"""把人体验证过的 JSON 轮廓导出为 PNG drawable（白色描边、透明底、运行时染色）。

为什么用 PNG 而不是在 Compose 里现画：
在 74x112dp 的小尺寸下，路径缩放/线宽补偿很容易出偏差，而且我无法目视验证。
导出 PNG 可以保证「我验证过的图 == 用户看到的图」，颜色靠 ColorFilter 染。

输出：app/src/main/res/drawable-nodpi/body_contour_male.png / _female.png
"""
import json
import io

from PIL import Image, ImageDraw

SCALE = 1          # viewBox 已经够大（724x1448）
OUT_W, OUT_H = 724, 1448
STROKE = 7         # 描边粗细（像素，导出后按控件缩放）


def render(json_path, out_path):
    d = json.load(io.open(json_path, encoding="utf-8"))
    img = Image.new("RGBA", (OUT_W, OUT_H), (0, 0, 0, 0))
    dr = ImageDraw.Draw(img)
    for poly in d["contours"]:
        pts = [(q[0] * OUT_W, q[1] * OUT_H) for q in poly]
        if len(pts) < 3:
            continue
        dr.line(pts + [pts[0]], fill=(255, 255, 255, 255), width=STROKE, joint="curve")
    img.save(out_path)
    ink = sum(1 for p in img.getdata() if p[3] > 0)
    print(f"{out_path}: {OUT_W}x{OUT_H}, 描边像素 {ink}")


if __name__ == "__main__":
    render(r"app\src\main\assets\data\body_contour_male.json",
           r"app\src\main\res\drawable-nodpi\body_contour_male.png")
    render(r"app\src\main\assets\data\body_contour_female.json",
           r"app\src\main\res\drawable-nodpi\body_contour_female.png")
