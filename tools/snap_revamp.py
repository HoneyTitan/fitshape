"""Capture final screenshots of all key screens after the revamp."""
import os
import re
import subprocess
import time

ADB = r"F:\DevTools\Android\platform-tools\adb.exe"
LOCAL = r"C:\Users\Administrator\Documents\deepseek-harness\default-workspace\fitness-app\ui_now.xml"
DOCS = r"C:\Users\Administrator\Documents\deepseek-harness\default-workspace\fitness-app\docs\screenshots"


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


def scroll_to(xml, needle, tries=8):
    b = bounds(xml, needle)
    for _ in range(tries):
        if b:
            return b
        sh("shell", "input", "swipe", "720", "2800", "720", "900", "400")
        time.sleep(0.7)
        xml = dump()
        b = bounds(xml, needle)
    return b


xml = dump()
# 1) Home top with daily burn card scrolled into view
b = scroll_to(xml, "今日摄入 vs 全天消耗")
if b:
    snap("16-daily-burn")
# 2) Health entry + screen
xml = dump()
b = scroll_to(xml, "健康建议")
if b:
    tap((b[0] + b[2]) // 2, (b[1] + b[3]) // 2)
    time.sleep(2)
    snap("17-health-advice")
    sh("shell", "input", "keyevent", "4")
    time.sleep(1.5)
# 3) Profile with weight linkage
xml = dump()
b = bounds(xml, "我的")
if b:
    tap((b[0] + b[2]) // 2, (b[1] + b[3]) // 2)
    time.sleep(2)
    snap("18-profile-weight")
print("done")
