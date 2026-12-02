import base64
import io
import json
import os
import sys

import requests
from PIL import Image

KEY_FILE = r"C:\Users\Administrator\Desktop\GLM-V4.6-Flash.txt"
key = open(KEY_FILE, encoding="utf-8-sig").read().strip().splitlines()[0].strip()

img_path = sys.argv[1] if len(sys.argv) > 1 else r"org\fitness-revamp\design-shots\v5_silhouette.png"
question = sys.argv[2] if len(sys.argv) > 2 else (
    "这是一张手机 App 的截图。请仔细看并回答：\n"
    "1) 图中的身材剪影是什么样子？四肢是粗细均匀的棍子还是有粗细变化？\n"
    "2) 头、肩、腰、髋、腿的比例是否自然？有没有明显怪异的地方？\n"
    "3) 三个剪影之间你能看出区别吗？\n"
    "请用中文，直接描述你看到的，不要客套。"
)

im = Image.open(img_path).convert("RGB")
w, h = im.size
if w > 900:
    im = im.resize((900, int(h * 900 / w)), Image.LANCZOS)
buf = io.BytesIO()
im.save(buf, format="JPEG", quality=82)
b64 = base64.b64encode(buf.getvalue()).decode()

payload = {
    "model": "glm-4.6v-flash",
    "messages": [{
        "role": "user",
        "content": [
            {"type": "image_url", "image_url": {"url": "data:image/jpeg;base64," + b64}},
            {"type": "text", "text": question},
        ],
    }],
    "max_tokens": 800,
}

import time
r = None
for attempt in range(6):
    r = requests.post(
        "https://open.bigmodel.cn/api/paas/v4/chat/completions",
        headers={"Authorization": "Bearer " + key, "Content-Type": "application/json"},
        json=payload,
        timeout=120,
    )
    print(f"attempt {attempt+1}: HTTP {r.status_code}")
    if r.status_code == 200:
        break
    time.sleep(3 + attempt * 4)
data = r.json()
if r.status_code != 200:
    print(json.dumps(data, ensure_ascii=False)[:600])
    sys.exit(1)
msg = data["choices"][0]["message"]
print("usage:", data.get("usage"))
print("--- 视觉模型看到的 ---")
print(msg.get("content"))
