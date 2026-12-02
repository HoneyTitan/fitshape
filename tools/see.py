# -*- coding: utf-8 -*-
"""用智谱 GLM-4.6V-Flash（免费视觉模型）看图并回答问题。

这是给主模型补「眼睛」的桥：主模型是纯文本的，靠这个脚本把图片变成可读的描述。

key 优先从 DSH 凭据库读（~/.dsh/.credentials.yaml 的 llm-pi-ai/glm-4.6v-flash），
读不到再退回桌面明文文件——所以那个文件可以随时删掉。

用法:
  python tools/see.py <图片>                 # 默认做设计评审
  python tools/see.py <图片> --q "你的问题"
  python tools/see.py a.png b.png --q "对比这两张"

注意：免费模型高峰会 429 限流，脚本已内置退避重试与模型降级（4.6V → 4V）。
"""
import base64
import io
import os
import re
import sys
import time

import requests
from PIL import Image

# 按顺序降级：4.6V 最新但最挤，4V 更稳
MODELS = ["glm-4.6v-flash", "glm-4v-flash"]
ENDPOINT = "https://open.bigmodel.cn/api/paas/v4/chat/completions"
FALLBACK_KEY_FILE = r"C:\Users\Administrator\Desktop\GLM-V4.6-Flash.txt"


def load_key() -> str:
    cred = os.path.join(os.path.expanduser("~"), ".dsh", ".credentials.yaml")
    if os.path.exists(cred):
        text = io.open(cred, encoding="utf-8").read()
        m = re.search(
            r"llm-pi-ai/glm-4\.6v-flash:\s*\n\s*kind:\s*api-key\s*\n\s*key:\s*(\S+)", text
        )
        if m:
            return m.group(1).strip()
    if os.path.exists(FALLBACK_KEY_FILE):
        return io.open(FALLBACK_KEY_FILE, encoding="utf-8-sig").read().strip().splitlines()[0].strip()
    raise SystemExit("找不到 API key：凭据库与桌面文件都没有")


def encode(path: str, max_w: int = 900) -> str:
    im = Image.open(path).convert("RGB")
    w, h = im.size
    if w > max_w:
        im = im.resize((max_w, int(h * max_w / w)), Image.LANCZOS)
    buf = io.BytesIO()
    im.save(buf, format="JPEG", quality=82)
    return base64.b64encode(buf.getvalue()).decode()


def ask(paths, question: str, retries: int = 14) -> str:
    key = load_key()
    content = [
        {"type": "image_url", "image_url": {"url": "data:image/jpeg;base64," + encode(p)}}
        for p in paths
    ]
    content.append({"type": "text", "text": question})

    last_status = None
    for attempt in range(retries):
        model = MODELS[min(attempt // 4, len(MODELS) - 1)]
        payload = {
            "model": model,
            "messages": [{"role": "user", "content": content}],
            "max_tokens": 4096,
        }
        try:
            r = requests.post(
                ENDPOINT,
                headers={"Authorization": "Bearer " + key, "Content-Type": "application/json"},
                json=payload,
                timeout=120,
            )
        except requests.exceptions.RequestException as e:
            sys.stderr.write(f"[net retry {attempt + 1}] {type(e).__name__}\n")
            time.sleep(min(3 + attempt * 2, 12))
            continue

        if r.status_code == 200:
            msg = r.json()["choices"][0]["message"]
            text = (msg.get("content") or "").strip() or (msg.get("reasoning_content") or "").strip()
            if text:
                sys.stderr.write(f"[model {model}]\n")
                return text
            last_status = 200
            time.sleep(2)
            continue

        last_status = r.status_code
        sys.stderr.write(f"[http {r.status_code} on {model}] retry {attempt + 1}\n")
        time.sleep(min(3 + attempt * 2, 12))

    raise SystemExit(f"调用失败（最后状态 {last_status}）。免费模型限流时稍后再试。")


if __name__ == "__main__":
    args = sys.argv[1:]
    q = "用中文像设计评审一样看这张图：层级、对齐、间距、字号对比，指出最该改的地方。不要客套。"
    paths = []
    i = 0
    while i < len(args):
        if args[i] == "--q":
            q = args[i + 1]
            i += 2
        else:
            paths.append(args[i])
            i += 1
    if not paths:
        raise SystemExit("用法: python tools/see.py <图片> [--q 问题]")
    print(ask(paths, q))
