import sys
from PIL import ImageGrab
from rapidocr_onnxruntime import RapidOCR
img = ImageGrab.grab(all_screens=True)
img.save(r"C:\Users\Administrator\Documents\deepseek-harness\default-workspace\fitness-app\tools\screen1.png")
res,_ = RapidOCR()(img)
lines=[]
for box,text,score in res or []:
    xs=[p[0] for p in box]; ys=[p[1] for p in box]
    lines.append(f"[{int(min(xs))},{int(min(ys))},{int(max(xs))},{int(max(ys))}] {text} ({score:.2f})")
open(r"C:\Users\Administrator\Documents\deepseek-harness\default-workspace\fitness-app\tools\ocr1.txt","w",encoding="utf-8").write("\n".join(lines))
print(len(lines))