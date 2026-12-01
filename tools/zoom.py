from PIL import ImageGrab, Image
from rapidocr_onnxruntime import RapidOCR
img = ImageGrab.grab(all_screens=True)
for name,box in [("quota",(1300,160,1520,205)),("banner",(60,800,320,940))]:
    c=img.crop(box).resize(((box[2]-box[0])*3,(box[3]-box[1])*3), Image.LANCZOS)
    p=rf"C:\Users\Administrator\Documents\deepseek-harness\default-workspace\fitness-app\tools\{name}.png"
    c.save(p)
    res,_=RapidOCR()(c)
    print(name, [t for _,t,_ in (res or [])])