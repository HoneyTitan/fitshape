"""Final screenshots after xray removal: neutral, tamed fat, segmental report."""
import os
import re
import subprocess
import time

ADB = r"F:\DevTools\Android\platform-tools\adb.exe"
LOCAL = r"C:\Users\Administrator\Documents\deepseek-harness\default-workspace\fitness-app\ui_now.xml"
DOCS = r"C:\Users\Administrator\Documents\deepseek-harness\default-workspace\fitness-app\docs\screenshots"
KEYS = ["abdomen", "arm_fat", "thigh_fat", "glute", "chest_muscle", "arm_muscle", "leg_muscle"]


def sh(*a):
    return subprocess.run([ADB, *a], capture_output=True)


def dump():
    sh("shell", "uiautomator", "dump", "/sdcard/u.xml")
    sh("pull", "/sdcard/u.xml", LOCAL)
    return open(LOCAL, encoding="utf-8", errors="ignore").read()


def bounds(xml, needle, attr="text"):
    for m in re.finditer(r"<node[^>]*>", xml):
        tag = m.group(0)
        a = re.search(r'%s="([^"]*)"' % attr, tag)
        b = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', tag)
        if a and b and needle in a.group(1):
            return tuple(int(v) for v in b.groups())
    return None


def tap(x, y):
    sh("shell", "input", "tap", str(x), str(y))


def snap(name):
    os.makedirs(DOCS, exist_ok=True)
    sh("shell", "screencap", "-p", "/sdcard/s.png")
    sh("pull", "/sdcard/s.png", os.path.join(DOCS, name + ".png"))
    print("saved", name)


def set_slider(xml, key, frac):
    b = bounds(xml, "sl_%s" % key, "content-desc")
    if not b:
        print("  missing slider", key)
        return
    x1, y1, x2, y2 = b
    tap(int(x1 + 12 + (x2 - x1 - 24) * frac), (y1 + y2) // 2)


if __name__ == "__main__":
    # 复位所有滑杆到 50 再拍基线（用 keyevent BACK 重进页面也能复位，但这里直接点轨道中央）
    xml = dump()
    assert "3D 身体模型" in xml, "not on 3D screen"
    assert "xray_toggle" not in xml, "xray toggle still present!"
    print("no xray toggle confirmed")
    for k in KEYS:
        set_slider(xml, k, 0.5)
        time.sleep(0.3)
    time.sleep(1.5)
    xml = dump()
    print("neutral values:", re.findall(r'text="(\d+)"', xml)[:8])
    snap("13-3d-body")

    # 逐个设置，每次重新 dump 以拿到最新 bounds
    for key, frac in (("abdomen", 0.95), ("thigh_fat", 0.88), ("chest_muscle", 0.85)):
        xml = dump()
        set_slider(xml, key, frac)
        time.sleep(0.8)
    time.sleep(2.0)
    xml = dump()
    print("fat values:", re.findall(r'text="(\d+)"', xml)[:8])
    snap("13-3d-body-fat")

    b = bounds(xml, "生成节段分析报告")
    for _ in range(5):
        if b:
            break
        sh("shell", "input", "swipe", "720", "2850", "720", "2150", "320")
        time.sleep(1.0)
        xml = dump()
        b = bounds(xml, "生成节段分析报告")
    if b:
        tap((b[0] + b[2]) // 2, (b[1] + b[3]) // 2)
        time.sleep(3)
        snap("14-segment-report")
        print("report on screen:", "节段分析" in dump())
