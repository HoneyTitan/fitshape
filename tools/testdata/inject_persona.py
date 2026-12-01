# -*- coding: utf-8 -*-
"""把角色素材注入模拟器 App，验证真实界面呈现并截图。"""
import json
import subprocess
import sys
import time
from pathlib import Path

ADB = r"F:\DevTools\Android\platform-tools\adb.exe"
PERSONAS = Path(r"tools\testdata\personas")
SHOTS = Path(r"org\fitness-revamp\persona-shots")
STATE_REMOTE = "/data/data/com.fitshape/files/fitshape_state.json"
XML_LOCAL = Path(r"tools\testdata\_ui.xml")


def sh(*a, capture=False):
    r = subprocess.run([ADB, *a], capture_output=capture)
    return r.stdout.decode("utf-8", "ignore") if capture else r


def dump(retries=4):
    """dump 界面并返回 XML。

    坑：uiautomator dump 在界面动画/首帧未稳时会失败，且**不会覆盖旧文件**，
    于是脚本读到上一个角色的残留界面（曾导致 6 个角色身份校验误报）。
    这里先删旧文件，失败则重试，并校验文件确实是新的。
    """
    for attempt in range(retries):
        sh("shell", "rm", "-f", "/sdcard/u.xml")
        r = sh("shell", "uiautomator", "dump", "/sdcard/u.xml")
        out = r.stdout.decode("utf-8", "ignore") if getattr(r, "stdout", None) else ""
        if XML_LOCAL.exists():
            XML_LOCAL.unlink()
        sh("pull", "/sdcard/u.xml", str(XML_LOCAL))
        if XML_LOCAL.exists() and XML_LOCAL.stat().st_size > 400:
            xml = XML_LOCAL.read_text(encoding="utf-8", errors="ignore")
            if "hierarchy" in xml:
                return xml
        time.sleep(1.2)
    # 最后一次尽力而为
    sh("pull", "/sdcard/u.xml", str(XML_LOCAL))
    return XML_LOCAL.read_text(encoding="utf-8", errors="ignore") if XML_LOCAL.exists() else ""


def texts(xml):
    import re
    return [t for t in re.findall(r'text="([^"]+)"', xml) if t.strip()]


def tap_text(xml, needle):
    import re
    for m in re.finditer(r"<node[^>]*>", xml):
        tag = m.group(0)
        a = re.search(r'text="([^"]+)"', tag)
        b = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', tag)
        if a and b and needle in a.group(1):
            v = [int(x) for x in b.groups()]
            x, y = (v[0] + v[2]) // 2, (v[1] + v[3]) // 2
            sh("shell", "input", "tap", str(x), str(y))
            return True
    return False


def inject(persona_file):
    src = PERSONAS / persona_file
    # 用 run-as 写入 App 私有目录（adb push 到 /data/data 需要 root，run-as 可行）
    remote_tmp = "/data/local/tmp/persona_state.json"
    sh("push", str(src), remote_tmp)
    sh("shell", f"run-as com.fitshape sh -c 'cat {remote_tmp} > {STATE_REMOTE}'")
    sh("shell", f"rm {remote_tmp}")
    # 重启 App 让 Store.load 读到新状态
    sh("shell", "am", "force-stop", "com.fitshape")
    # 等待 force-stop 完成，避免旧进程写回状态
    time.sleep(1)
    sh("shell", "am", "start", "-n", "com.fitshape/.MainActivity")
    # 冷启动 + Compose 首帧需要时间，久一点确保读到新注入的状态
    time.sleep(9)


def snap(name):
    SHOTS.mkdir(parents=True, exist_ok=True)
    sh("shell", "screencap", "-p", "/sdcard/s.png")
    sh("pull", "/sdcard/s.png", str(SHOTS / f"{name}.png"))


if __name__ == "__main__":
    personas = [f for f in sorted(PERSONAS.glob("p*.json")) if ".card." not in f.name]
    if len(sys.argv) > 1:
        personas = [p for p in personas if sys.argv[1] in p.name]
    for p in personas:
        pid = p.stem
        print("=== injecting", pid)
        inject(p.name)
        xml = dump()
        ts = texts(xml)
        # 断言：界面显示的体重必须与角色卡的起始体重一致（允许 ±0.5 的日志波动）
        card = json.loads((PERSONAS / f"{p.stem}.card.json").read_text(encoding="utf-8"))
        expected = card["profile"]["startWeightKg"]
        def _nums(texts):
            """抽出界面上的数值。Compose 可能把「68.0」与「 kg」拆成相邻两个节点，
            因此同时支持「68.0 kg」合并文本与「68.0」+「 kg」分离文本两种形态。"""
            out = []
            for i, t in enumerate(texts):
                t = t.strip()
                if t.endswith("kg"):
                    head = t[:-2].strip()
                    if head.replace(".", "", 1).isdigit():
                        out.append(float(head))
                        continue
                    # 单位单独成节点：看前一个节点是不是纯数字
                    if i > 0:
                        prev = texts[i - 1].strip()
                        if prev.replace(".", "", 1).isdigit():
                            out.append(float(prev))
            return out

        ok = any(abs(v - expected) < 0.6 for v in _nums(ts))
        print("  home:", ts[:8])
        print("  identity check: expected %.1fkg -> %s" % (expected, "OK" if ok else "MISMATCH"))
        snap(f"{pid}_home")
        # 记录页（看目标联动）
        if tap_text(xml, "记录"):
            time.sleep(1.5)
            xml2 = dump()
            print("  progress:", [t for t in texts(xml2) if "kg" in t or "%" in t][:8])
            snap(f"{pid}_progress")
        # 我的页（看疾病/忌口）
        sh("shell", "input", "keyevent", "4")
        time.sleep(0.8)
        xml = dump()
        if tap_text(xml, "我的"):
            time.sleep(1.5)
            xml3 = dump()
            print("  profile:", [t for t in texts(xml3) if "忌口" in t or "→" in t or "已记录" in t][:6])
            snap(f"{pid}_profile")
    print("done, shots in", SHOTS)
