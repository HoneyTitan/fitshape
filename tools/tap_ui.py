import re
import subprocess
import sys
import time

ADB = r"F:\DevTools\Android\platform-tools\adb.exe"
LOCAL = r"C:\Users\Administrator\Documents\deepseek-harness\default-workspace\fitness-app\ui_now.xml"


def sh(*a, cap=False):
    r = subprocess.run([ADB, *a], capture_output=True)
    return r.stdout if cap else r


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


if __name__ == "__main__":
    needle = sys.argv[1]
    attr = sys.argv[2] if len(sys.argv) > 2 else "text"
    xml = dump()
    b = bounds(xml, needle, attr)
    print("bounds:", b)
    if b:
        sh("shell", "input", "tap", str((b[0] + b[2]) // 2), str((b[1] + b[3]) // 2))
        time.sleep(6)
        xml = dump()
        ts = [t for t in re.findall(r'text="([^"]+)"', xml) if t.strip()]
        print("after:", ts[:14])
