import re
import subprocess
import sys
import time

ADB = r"F:\DevTools\Android\platform-tools\adb.exe"
LOCAL = r"C:\Users\Administrator\Documents\deepseek-harness\default-workspace\fitness-app\ui_now.xml"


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


if __name__ == "__main__":
    needle = sys.argv[1]
    xml = dump()
    # scroll until found
    b = bounds(xml, needle)
    for _ in range(6):
        if b:
            break
        sh("shell", "input", "swipe", "720", "2800", "720", "900", "400")
        time.sleep(0.8)
        xml = dump()
        b = bounds(xml, needle)
    print("bounds:", b)
    if b:
        tap((b[0] + b[2]) // 2, (b[1] + b[3]) // 2)
        time.sleep(2.5)
        xml = dump()
        ts = [t for t in re.findall(r'text="([^"]+)"', xml) if t.strip()]
        print("after tap:", ts[:20])
