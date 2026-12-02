# -*- coding: utf-8 -*-
"""等界面真正渲染出来再截图，避免拍到启动/空白页。

用法: python tools/snap_when_ready.py <输出png> <期望出现的文字> [最多等秒数]
"""
import subprocess
import sys
import time
import xml.etree.ElementTree as ET

ADB = r"F:\DevTools\Android\platform-tools\adb.exe"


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


if __name__ == "__main__":
    out = sys.argv[1]
    expect = sys.argv[2]
    budget = int(sys.argv[3]) if len(sys.argv) > 3 else 40
    start = time.time()
    while time.time() - start < budget:
        t = dump_texts()
        if expect in t:
            time.sleep(0.8)          # 等动画收敛
            sh("shell", "screencap", "-p", "/sdcard/shot.png")
            sh("pull", "/sdcard/shot.png", out)
            print(f"OK 拍到「{expect}」: {out}  用时 {time.time()-start:.1f}s")
            sys.exit(0)
        time.sleep(1.5)
    print(f"TIMEOUT 等不到「{expect}」")
    sys.exit(1)
