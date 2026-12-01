import re
import subprocess
import time

ADB = r"F:\DevTools\Android\platform-tools\adb.exe"
LOCAL = r"C:\Users\Administrator\Documents\deepseek-harness\default-workspace\fitness-app\ui_now.xml"


def sh(*a):
    return subprocess.run([ADB, *a], capture_output=True)


def dump():
    sh("shell", "uiautomator", "dump", "/sdcard/u.xml")
    sh("pull", "/sdcard/u.xml", LOCAL)
    return open(LOCAL, encoding="utf-8", errors="ignore").read()


def bounds(xml, needle, exact=False):
    for m in re.finditer(r"<node[^>]*>", xml):
        tag = m.group(0)
        a = re.search(r'text="([^"]+)"', tag)
        b = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', tag)
        if a and b and ((a.group(1) == needle) if exact else (needle in a.group(1))):
            return tuple(int(v) for v in b.groups())
    return None


def tap(x, y):
    sh("shell", "input", "tap", str(x), str(y))


def texts(xml):
    return [t for t in re.findall(r'text="([^"]+)"', xml) if t.strip()]


xml = dump()
# 当前在 picker；点「饮品」分类
b = bounds(xml, "饮品", exact=True)
print("饮品 chip:", b)
if b:
    tap((b[0] + b[2]) // 2, (b[1] + b[3]) // 2)
    time.sleep(1.2)
    xml = dump()
    print("after category:", texts(xml)[:12])
    b = bounds(xml, "啤酒", exact=True)
    if not b:
        for _ in range(4):
            sh("shell", "input", "swipe", "720", "2000", "720", "1400", "300")
            time.sleep(0.5)
            xml = dump()
            b = bounds(xml, "啤酒", exact=True)
            if b:
                break
    print("啤酒 row:", b)
    if b:
        tap((b[0] + b[2]) // 2, (b[1] + b[3]) // 2)
        time.sleep(1.0)
        xml = dump()
        print("after tap 啤酒:", texts(xml)[:8])
        b = bounds(xml, "添加", exact=True)
        if b:
            tap((b[0] + b[2]) // 2, (b[1] + b[3]) // 2)
            time.sleep(1.5)
            xml = dump()
            print("FINAL (expect taboo alert):", texts(xml)[:14])
