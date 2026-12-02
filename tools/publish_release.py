# -*- coding: utf-8 -*-
"""创建 GitHub Release v1.5 并上传 APK（令牌只在内存中使用，不打印）。

用法：python tools/publish_release.py v1.5 1.5 <apk路径> [changelog]
"""
import hashlib
import json
import os
import sys
import urllib.request

REPO = "HoneyTitan/fitshape"
TOKEN_FILE = os.path.join(os.path.expanduser("~"), "Desktop", "github_PAT.txt")
PROXY = "http://127.0.0.1:10810"


def token():
    with open(TOKEN_FILE, "r", encoding="utf-8") as f:
        t = f.read().strip()
    return t


def req(url, method="GET", data=None, headers=None, json_body=None, proxy=PROXY):
    h = {"Authorization": f"Bearer {token()}", "Accept": "application/vnd.github+json",
         "User-Agent": "fitshape-release"}
    if headers:
        h.update(headers)
    body = data
    if json_body is not None:
        body = json.dumps(json_body).encode()
        h["Content-Type"] = "application/json"
    op = urllib.request.build_opener(urllib.request.ProxyHandler({"http": proxy, "https": proxy}))
    r = urllib.request.Request(url, data=body, headers=h, method=method)
    with op.open(r, timeout=180) as resp:
        raw = resp.read()
        return resp.status, (json.loads(raw) if raw else {})


def main():
    tag = sys.argv[1]
    name = sys.argv[2]
    apk = sys.argv[3]
    changelog = sys.argv[4] if len(sys.argv) > 4 else ""

    size = os.path.getsize(apk)
    with open(apk, "rb") as f:
        sha = hashlib.sha256(f.read()).hexdigest()

    body = (
        f"### 本次更新\n\n{changelog}\n\n"
        f"- versionCode: **6** / versionName: **{name}**\n"
        f"- 大小: {size/1024/1024:.2f} MB\n"
        f"- SHA-256: `{sha}`\n\n"
        "App 内「我的 → 检查更新」会自动检测到本版本。\n"
    )

    status, rel = req(f"https://api.github.com/repos/{REPO}/releases", "POST", json_body={
        "tag_name": tag, "name": f"FitShape {name}", "body": body, "draft": False, "prerelease": False,
    })
    print(f"release created: HTTP {status}, id={rel.get('id')}, tag={rel.get('tag_name')}")
    print("html_url:", rel.get("html_url"))

    upload_url = rel["upload_url"].split("{")[0]
    asset_name = f"fitshape-{name}.apk"
    with open(apk, "rb") as f:
        data = f.read()
    status, asset = req(f"{upload_url}?name={asset_name}", "POST", data=data,
                        headers={"Content-Type": "application/vnd.android.package-archive"})
    print(f"asset uploaded: HTTP {status}, name={asset.get('name')}, size={asset.get('size')}")
    print("browser_download_url:", asset.get("browser_download_url"))


if __name__ == "__main__":
    main()
