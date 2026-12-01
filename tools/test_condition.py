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


def bounds(xml, needle, attr="text", exact=False):
    for m in re.finditer(r"<node[^>]*>", xml):
        tag = m.group(0)
        a = re.search(r'%s="([^"]*)"' % attr, tag)
        b = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', tag)
        if a and b and ((a.group(1) == needle) if exact else (needle in a.group(1))):
            return tuple(int(v) for v in b.groups())
    return None


def tap(x, y):
    sh("shell", "input", "tap", str(x), str(y))


def texts(xml):
    return [t for t in re.findall(r'text="([^"]+)"', xml) if t.strip()]


# 已在疾病页
xml = dump()
b = bounds(xml, "痛风")
if b:
    tap((b[0] + b[2]) // 2, (b[1] + b[3]) // 2)
    time.sleep(0.6)
    xml = dump()
    print("after select 痛风:", [t for t in texts(xml) if "忌海鲜" in t or "少酒" in t or "针对" in t][:4])
# 保存
xml = dump()
b = bounds(xml, "保存", exact=True)
if b:
    tap((b[0] + b[2]) // 2, (b[1] + b[3]) // 2)
    time.sleep(1.5)
    xml = dump()
    print("after save:", texts(xml)[:6])
    print("condition entry:", [t for t in texts(xml) if "已记录" in t][:2])
