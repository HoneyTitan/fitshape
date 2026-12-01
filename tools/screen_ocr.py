import sys

from PIL import ImageGrab
from rapidocr_onnxruntime import RapidOCR

out = sys.argv[1] if len(sys.argv) > 1 else r"C:\Users\Administrator\Documents\deepseek-harness\default-workspace\fitness-app\tools\screen.png"
box = None
if len(sys.argv) == 6:
    box = tuple(int(v) for v in sys.argv[2:6])

img = ImageGrab.grab(bbox=box, all_screens=True)
img.save(out)
engine = RapidOCR()
result, _ = engine(img)
if not result:
    print("NO TEXT")
else:
    for box_pts, text, score in result:
        xs = [p[0] for p in box_pts]
        ys = [p[1] for p in box_pts]
        print(f"[{int(min(xs))},{int(min(ys))},{int(max(xs))},{int(max(ys))}] {text} ({score:.2f})")
