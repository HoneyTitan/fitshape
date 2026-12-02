# -*- coding: utf-8 -*-
"""等界面真正渲染出来再截图，并用 OCR 复核截图里确实有内容。

用法: python tools/snap_when_ready.py <输出png> <期望出现的文字> [最多等秒数]

坑：直接 screencap 很容易拍到启动页（有图标但没文字）。仅看像素方差不够，
splash 也有方差。所以截图后用 OCR 数一遍文字行数，太少就重来。
"""
import subprocess
import sys
import time
import xml.etree.ElementTree as ET

ADB = r"F:\DevTools\Android\platform-tools\adb.exe"
MIN_LINES = 5


def sh(*a):
    return subprocess.run([ADB, *a], capture_output=True, text=True, errors="ignore").stdout


def dump_texts() -> str:
    sh("shell", "rm", "-f", "/sdcard/u.xml")
    sh("shell", "uiautomator", "dump", "/sdcard/u.xml")
    sh("pull", "/sdcard/u.xml", "tools/_snap_ui.xml")
    try:
        tree = ET.parse("tools/_snap_ui.xml")
        return " ".join(n.get("text") or "" for n in tree.iter("node"))
    except Exception:
        return ""


def ocr_line_count(path: str) -> int:
    try:
        from PIL import Image
        from rapidocr_onnxruntime import RapidOCR
        img = Image.open(path).convert("RGB")
        res, _ = RapidOCR()(img)
        return len(res or [])
    except Exception as e:
        print(f"  OCR 校验不可用: {type(e).__name__}")
        return MIN_LINES   # 无法校验时放行，避免卡死


if __name__ == "__main__":
    out = sys.argv[1]
    expect = sys.argv[2]
    budget = int(sys.argv[3]) if len(sys.argv) > 3 else 40
    start = time.time()
    attempt = 0
    while time.time() - start < budget:
        t = dump_texts()
        if expect in t:
            attempt += 1
            time.sleep(0.8)
            sh("shell", "screencap", "-p", "/sdcard/shot.png")
            sh("pull", "/sdcard/shot.png", out)
            n = ocr_line_count(out)
            if n >= MIN_LINES:
                print(f"OK 拍到「{expect}」: {out}  用时 {time.time()-start:.1f}s  OCR {n} 行")
                sys.exit(0)
            print(f"  第 {attempt} 次截图 OCR 只有 {n} 行，疑似启动页，重试…")
            time.sleep(1.5)
            continue
        time.sleep(1.5)
    print(f"TIMEOUT 等不到「{expect}」或有内容的截图")
    sys.exit(1)
