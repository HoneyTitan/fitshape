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


def main():
    sh("logcat", "-c")
    sh("shell", "am", "force-stop", "com.fitshape")
    sh("shell", "am", "start", "-n", "com.fitshape/.MainActivity")
    time.sleep(8)
    xml = dump()
    b = bounds(xml, "记录")
    if b:
        tap((b[0] + b[2]) // 2, (b[1] + b[3]) // 2)
        time.sleep(3)
        xml = dump()
    b = bounds(xml, "按部位调脂肪")
    if not b:
        print("no entry; texts:", re.findall(r'text="([^"]+)"', xml)[:10])
        return
    tap((b[0] + b[2]) // 2, (b[1] + b[3]) // 2)
    time.sleep(7)
    xml = dump()
    print("on 3d:", "3D 身体模型" in xml)
    sb = bounds(xml, "sl_abdomen", "content-desc")
    print("slider:", sb)
    if not sb:
        return
    x1, y1, x2, y2 = sb
    cy = (y1 + y2) // 2
    print("swipe to right")
    sh("shell", "input", "swipe", str(x1 + 10), str(cy), str(x2 - 10), str(cy), "400")
    time.sleep(2)
    xml = dump()
    vals = re.findall(r'text="(\d+)"', xml)
    print("numbers on screen:", vals[:12])
    log = subprocess.run([ADB, "logcat", "-d"], capture_output=True).stdout.decode("utf-8", "ignore")
    for line in log.splitlines():
        if "AndroidRuntime" in line or "GLSurface" in line or "libEGL" in line or "BodyRenderer" in line:
            print(line)


if __name__ == "__main__":
    main()
