from PIL import ImageGrab
from rapidocr_onnxruntime import RapidOCR
img = ImageGrab.grab(bbox=(360,120,1560,920), all_screens=True); img.save(r"C:\Users\Administrator\Documents\deepseek-harness\default-workspace\fitness-app\tools\client.png")
res,_=RapidOCR()(img); lines=[]
for box,text,score in res or []:
    xs=[p[0] for p in box]; ys=[p[1] for p in box]
    lines.append(f"[{int(min(xs))+360},{int(min(ys))+120},{int(max(xs))+360},{int(max(ys))+120}] {text} ({score:.2f})")
open(r"C:\Users\Administrator\Documents\deepseek-harness\default-workspace\fitness-app\tools\ocr_client.txt","w",encoding="utf-8").write("\n".join(lines)); print(len(lines))