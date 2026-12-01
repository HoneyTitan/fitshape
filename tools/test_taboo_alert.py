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


def scroll_to(xml, needle, exact=False):
    for _ in range(8):
        b = bounds(xml, needle, exact=exact)
        if b:
            return b
        sh("shell", "input", "swipe", "720", "2800", "720", "900", "400")
        time.sleep(0.6)
        xml = dump()
    return bounds(xml, needle, exact=exact)


# 在疾病页，选痛风 + 保存
xml = dump()
b = scroll_to(xml, "痛风", exact=True)
if b:
    tap((b[0] + b[2]) // 2, (b[1] + b[3]) // 2)
    time.sleep(0.6)
xml = dump()
b = bounds(xml, "保存", exact=True)
if b:
    tap((b[0] + b[2]) // 2, (b[1] + b[3]) // 2)
    time.sleep(1.5)
print("back to profile:", texts(dump())[:3])

# 去饮食页
xml = dump()
b = bounds(xml, "饮食")
if b:
    tap((b[0] + b[2]) // 2, (b[1] + b[3]) // 2)
    time.sleep(1.5)
xml = dump()
print("food screen:", texts(xml)[:5])

# 从食物库添加：点击「从食物库添加」
b = scroll_to(xml, "从食物库添加")
if not b:
    b = scroll_to(xml, "添加", exact=True)
print("add button:", b)
if b:
    tap((b[0] + b[2]) // 2, (b[1] + b[3]) // 2)
    time.sleep(1.5)
    xml = dump()
    print("picker:", texts(xml)[:6])
    # 搜索啤酒
    fields = []
    for m in re.finditer(r'<node[^>]*class="android.widget.EditText"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', xml):
        fields.append(tuple(int(v) for v in m.groups()))
    print("fields:", fields)
    if fields:
        tap((fields[0][0] + fields[0][2]) // 2, (fields[0][1] + fields[0][3]) // 2)
        sh("shell", "input", "text", "啤酒")
        time.sleep(1.2)
        xml = dump()
        print("search results:", [t for t in texts(xml) if "啤酒" in t][:4])
        b = bounds(xml, "啤酒", exact=True)
        if b:
            tap((b[0] + b[2]) // 2, (b[1] + b[3]) // 2)
            time.sleep(1.0)
            xml = dump()
            print("after pick:", texts(xml)[:8])
            # 数量确认
            b = bounds(xml, "添加", exact=True)
            if b:
                tap((b[0] + b[2]) // 2, (b[1] + b[3]) // 2)
                time.sleep(1.5)
                xml = dump()
                print("AFTER CONFIRM (expect taboo alert):", texts(xml)[:12])
