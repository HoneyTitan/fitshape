# 发布与自动更新

## 用户侧是什么体验（这就是全部）

1. 你发布了新版本
2. 用户下次打开 App → 首页/「我的」出现「**发现新版本 1.4**」
3. 用户点一下「**立即更新**」
4. App 后台下载 → 自动弹出系统安装界面
5. 用户点「安装」→ 完成

用户**不需要知道**「更新源」「manifest」「versionCode」这些词，App 里也没有任何输入框。这些全是发布者侧的事。

## 唯一做不到的事

**普通应用无法零点击静默安装。** Android 强制系统安装器弹窗，用户必须点一次「安装」。
只有系统签名应用、设备所有者（MDM）、root 才能静默装。这不是本 App 的缺陷。

首次使用还需用户允许一次「安装未知应用」（系统会引导）。

## 发布者怎么做（一次性配置 + 每次发版）

### 1. 准备一个静态地址（一次性）

任选其一，要求 **HTTPS**：

| 方案 | 说明 |
|---|---|
| GitHub Releases | 免费稳定，推荐；把 APK 传到 Release，`manifest.json` 提交到仓库用 raw 链接 |
| 对象存储 | 阿里云 OSS / 腾讯 COS / Cloudflare R2，开静态访问 |
| 自己的服务器 | 丢进 Nginx 静态目录 |

假设你最终拿到：`https://your.domain/fitshape/`

### 2. 每次发版：改版本号 → 打包

```powershell
$env:JAVA_HOME='F:\DevTools\jdk-17'

# 先改 app/build.gradle.kts 里的 versionCode（必须递增）和 versionName
F:\DevTools\gradle-8.9\bin\gradle.bat :app:assembleRelease `
  -PupdateUrl=https://your.domain/fitshape/manifest.json
```

`-PupdateUrl` **只在发版时传一次**。它会把这个地址烧进 APK，用户侧不可见也不可改。
不传这个参数 → 更新功能完全不启用，App 保持纯离线。

### 3. 生成清单

```powershell
python tools/make_update_manifest.py `
  --apk app/build/outputs/apk/release/app-release.apk `
  --base-url https://your.domain/fitshape `
  --changelog "一键更新；打卡日历；计划自动续轮"
```

生成 `tools/updateserve/` 下的 APK 副本 + `manifest.json`。

### 4. 上传这两个文件

把 `manifest.json` 和 APK 都传到第 1 步的地址下，确认浏览器能直接打开：

- `https://your.domain/fitshape/manifest.json` → 返回 JSON
- `https://your.domain/fitshape/app-release.apk` → 能下载

完成。用户下次开 App 就会看到更新提示。

## 清单格式

```json
{
  "versionCode": 5,
  "versionName": "1.4",
  "apkUrl": "https://your.domain/fitshape/app-release.apk",
  "sha256": "f01a080d…",
  "sizeBytes": 17294434,
  "changelog": "一键更新；打卡日历",
  "minSdk": 26,
  "mandatory": false
}
```

| 字段 | 作用 |
|---|---|
| `versionCode` | **必须大于**用户当前版本才会提示；相等或更小一律忽略（防降级） |
| `apkUrl` | 安装包地址，公网必须 HTTPS |
| `sha256` | 安装包指纹；对不上直接丢弃，防止下到半截或被篡改 |
| `sizeBytes` | 用于显示体积和下载进度 |
| `changelog` | 显示给用户看的更新说明 |
| `minSdk` | 系统版本低于此值不提示 |

## 本机自测（不花钱、不部署）

```powershell
# 1) 造一个「新版本」包（版本号要比当前大）
#    改 versionCode/versionName 后打包，指定本机地址
gradle :app:assembleDebug -PupdateUrl=http://127.0.0.1:8000/manifest.json

# 2) 生成清单 + 起本地服务器
python tools/make_update_manifest.py `
  --apk app/build/outputs/apk/debug/app-debug.apk `
  --base-url http://127.0.0.1:8000 --out tools/updateserve --serve
```

模拟器侧：

```powershell
adb reverse tcp:8000 tcp:8000
adb shell appops set com.fitshape REQUEST_INSTALL_PACKAGES allow
```

> 用 `127.0.0.1` + `adb reverse` 而不是 `10.0.2.2`：模拟器 NAT 下载十几 MB 的文件会中断
> （`unexpected end of stream`），`adb reverse` 稳定。真机走公网 HTTPS 没有这个问题。

## 安全约束（已内置）

- 只接受 **HTTPS**；明文 http 仅放行 `127.0.0.1 / localhost / 10.0.2.2`（见 `res/xml/network_security_config.xml`）
- **拒绝降级**：远端 `versionCode` 必须严格大于当前
- **SHA-256 校验**：不匹配立即删除下载文件并提示失败
- **minSdk 门槛**：系统版本不满足不提示
- 地址为空 → 整个更新功能不启用，App 完全离线
- 不上传任何用户数据；`INTERNET` 权限仅用于拉清单和下载 APK

> 注意：本项目早期是「完全离线、无网络权限」。为支持自动更新新增了
> `INTERNET` 与 `REQUEST_INSTALL_PACKAGES` 两个权限，这是用户明确要求的功能，
> 数据本身仍然全部存在本地、不上传。

---

## 本项目当前的发布方式（GitHub）

仓库：[`HoneyTitan/fitshape`](https://github.com/HoneyTitan/fitshape)（公开）

更新链路：

```
App 启动
  └─ GET https://raw.githubusercontent.com/HoneyTitan/fitshape/main/tools/updateserve/manifest.json
       └─ versionCode 比当前大？
            └─ 下载 https://github.com/HoneyTitan/fitshape/releases/download/vX.Y/fitshape-X.Y.apk
                 └─ SHA-256 校验 → 拉起系统安装
```

### 每次发版步骤

```powershell
$env:JAVA_HOME='F:\DevTools\jdk-17'

# 1) 改 app/build.gradle.kts：versionCode +1，versionName 改成新版本
# 2) 打包（更新地址固定指向本仓库的清单）
F:\DevTools\gradle-8.9\bin\gradle.bat :app:assembleDebug `
  -PupdateUrl=https://raw.githubusercontent.com/HoneyTitan/fitshape/main/tools/updateserve/manifest.json

# 3) 建 Release 并上传 APK
gh release create vX.Y app/build/outputs/apk/debug/app-debug.apk `
  --title "vX.Y …" --notes-file docs/RELEASE-X.Y.md

# 4) 重新生成清单（versionCode 必须与 APK 一致）
python tools/make_update_manifest.py `
  --apk app/build/outputs/apk/debug/app-debug.apk `
  --base-url https://github.com/HoneyTitan/fitshape/releases/download/vX.Y `
  --name fitshape-X.Y.apk --out tools/updateserve --changelog "…"

# 5) 提交清单，GitHub raw 生效后用户打开 App 就会看到更新
git add tools/updateserve/manifest.json && git commit -m "发布 vX.Y" && git push
```

注意事项：

- `manifest.json` 里的 `versionCode` 必须和上传的 APK 完全一致，否则要么不提示、要么下到旧包
- 清单走 `raw.githubusercontent.com`，CDN 有几分钟缓存；刚推完没立刻生效是正常的
- APK 传在 Release 资产里而不是提交进 git（仓库里 `*.apk` 已忽略）