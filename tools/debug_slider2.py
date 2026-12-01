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


def values(xml):
    return re.findall(r'text="(\d+)"', xml)[:8]


if __name__ == "__main__":
    xml = dump()
    sb = bounds(xml, "sl_abdomen", "content-desc")
    print("slider bounds", sb, "values", values(xml))
    x1, y1, x2, y2 = sb
    cy = (y1 + y2) // 2
    for frac in (0.9, 0.1):
        tx = int(x1 + (x2 - x1) * frac)
        sh("shell", "input", "tap", str(tx), str(cy))
        time.sleep(1.5)
        xml = dump()
        print("after tap %.1f -> values %s" % (frac, values(xml)))
    sh("shell", "input", "touchscreen", "swipe", str(x1 + 20), str(cy), str(x2 - 40), str(cy), "700")
    time.sleep(1.5)
    xml = dump()
    print("after slow swipe -> values", values(xml))
    # also try with the slider node's own y center as reported by content-desc node
    print("node line:")
    m = re.search(r'<node[^>]*content-desc="sl_abdomen"[^>]*>', xml)
    print(m.group(0)[:400] if m else "none")
