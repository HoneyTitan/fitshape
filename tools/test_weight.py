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


def texts(xml):
    return [t for t in re.findall(r'text="([^"]+)"', xml) if t.strip()]


xml = dump()
b = bounds(xml, "修改体重")
print("button:", b)
if b:
    tap((b[0] + b[2]) // 2, (b[1] + b[3]) // 2)
    time.sleep(1.5)
    xml = dump()
    print("dialog:", texts(xml)[:12])
    # find editable fields
    fields = []
    for m in re.finditer(r'<node[^>]*class="android.widget.EditText"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', xml):
        fields.append(tuple(int(v) for v in m.groups()))
    print("edit fields:", fields)
    if fields:
        tap((fields[0][0] + fields[0][2]) // 2, (fields[0][1] + fields[0][3]) // 2)
        sh("shell", "input", "keyevent", "KEYCODE_MOVE_END")
        # clear and type 75
        for _ in range(8):
            sh("shell", "input", "keyevent", "67")
        sh("shell", "input", "text", "75.0")
        time.sleep(0.5)
        sb = bounds(dump(), "保存")
        print("save btn:", sb)
        if sb:
            tap((sb[0] + sb[2]) // 2, (sb[1] + sb[3]) // 2)
            time.sleep(2)
            xml = dump()
            print("after save:", texts(xml)[:10])
