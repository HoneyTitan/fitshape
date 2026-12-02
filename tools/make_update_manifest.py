# -*- coding: utf-8 -*-
"""生成更新清单（manifest.json），并可一键在本机起一个测试用静态服务器。

用法：
  # 1) 先生成发布包
  gradle :app:assembleDebug
  # 2) 生成清单（把 APK 放到同一个可访问的目录）
  python tools/make_update_manifest.py --apk app/build/outputs/apk/debug/app-debug.apk \
      --base-url https://your.domain/fitshape --out tools/updateserve
  # 3) 本机自测（模拟器用 10.0.2.2，或 adb reverse 后用 127.0.0.1）
  python tools/make_update_manifest.py --apk ... --base-url http://127.0.0.1:8000 --out tools/updateserve --serve

清单字段说明见 app/src/main/java/com/fitshape/core/UpdateManifest.kt
"""
import argparse
import hashlib
import json
import os
import shutil
import subprocess
import sys
from pathlib import Path


def sha256_of(path: Path) -> str:
    h = hashlib.sha256()
    with path.open("rb") as f:
        for chunk in iter(lambda: f.read(1 << 20), b""):
            h.update(chunk)
    return h.hexdigest()


def apk_version_code(apk: Path) -> int:
    """用 aapt2 读 versionCode；读不到就要求手动指定"""
    candidates = [
        Path(r"F:\DevTools\Android\build-tools\36.0.0\aapt2.exe"),
        Path(r"F:\DevTools\Android\build-tools\35.0.0\aapt2.exe"),
    ]
    for aapt in candidates:
        if aapt.exists():
            r = subprocess.run([str(aapt), "dump", "badging", str(apk)],
                               capture_output=True, text=True, errors="ignore")
            for line in r.stdout.splitlines():
                if line.startswith("package:") and "versionCode=" in line:
                    part = line.split("versionCode=")[1].split()[0].strip("'")
                    return int(part)
    return 0


def apk_version_name(apk: Path) -> str:
    candidates = [Path(r"F:\DevTools\Android\build-tools\36.0.0\aapt2.exe")]
    for aapt in candidates:
        if aapt.exists():
            r = subprocess.run([str(aapt), "dump", "badging", str(apk)],
                               capture_output=True, text=True, errors="ignore")
            for line in r.stdout.splitlines():
                if line.startswith("package:") and "versionName=" in line:
                    return line.split("versionName=")[1].split()[0].strip("'")
    return ""


if __name__ == "__main__":
    ap = argparse.ArgumentParser()
    ap.add_argument("--apk", required=True, help="要发布的 APK 路径")
    ap.add_argument("--base-url", required=True, help="访问根地址，如 https://your.domain/fitshape")
    ap.add_argument("--out", default="tools/updateserve", help="输出目录")
    ap.add_argument("--name", default="", help="服务器上的文件名，默认沿用 APK 文件名")
    ap.add_argument("--changelog", default="", help="更新说明")
    ap.add_argument("--mandatory", action="store_true", help="标记为强制更新")
    ap.add_argument("--serve", action="store_true", help="生成后在本机起静态服务器（默认 8000 端口）")
    ap.add_argument("--mirrors", default="", help="APK 备用地址，逗号分隔（国内 CDN 镜像）")
    args = ap.parse_args()

    apk = Path(args.apk)
    if not apk.exists():
        sys.exit(f"APK 不存在: {apk}")
    code = apk_version_code(apk)
    name = apk_version_name(apk)
    if code <= 0:
        sys.exit("无法读取 versionCode，请确认 build-tools/aapt2 可用")
    fname = args.name or apk.name
    out = Path(args.out)
    out.mkdir(parents=True, exist_ok=True)
    shutil.copy2(apk, out / fname)

    manifest = {
        "versionCode": code,
        "versionName": name or str(code),
        "apkUrl": args.base_url.rstrip("/") + "/" + fname,
        "sha256": sha256_of(out / fname),
        "sizeBytes": (out / fname).stat().st_size,
        "changelog": args.changelog,
        "minSdk": 26,
        "mandatory": bool(args.mandatory),
        "apkMirrors": [u.strip() for u in args.mirrors.split(",") if u.strip()],
    }
    mpath = out / "manifest.json"
    mpath.write_text(json.dumps(manifest, ensure_ascii=False, indent=2), encoding="utf-8")
    print("已生成:", mpath)
    print(json.dumps(manifest, ensure_ascii=False, indent=2))

    if args.serve:
        print(f"\n本机静态服务器: http://127.0.0.1:8000/manifest.json  (Ctrl+C 退出)")
        print("模拟器访问宿主机请用 10.0.2.2；或先执行 adb reverse tcp:8000 tcp:8000 再用 127.0.0.1")
        subprocess.run([sys.executable, "-m", "http.server", "8000",
                        "--bind", "0.0.0.0", "--directory", str(out)])
