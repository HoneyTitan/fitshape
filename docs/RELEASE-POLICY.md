# 发布与凭证规范

> 责任岗位：**总经办 · 发布员（general/publisher）**
> 触发：用户说「发版 / 发布 / 更新版本 / 上传 APK / 改版本号」时，交给这个岗位。

## 一、版本号规则

| 字段 | 位置 | 规则 |
|---|---|---|
| `versionCode` | `app/build.gradle.kts` | **整数，必须严格递增**。它是 App 判断有没有新版本的唯一依据，忘了加 1 就发版 = 用户永远收不到更新 |
| `versionName` | `app/build.gradle.kts` | 面向用户显示，形如 `1.4`、`1.5` |
| `versionCode`（清单） | `tools/updateserve/manifest.json` | **必须与 APK 内的 versionCode 完全一致**，否则要么不提示更新，要么下到不匹配的包 |

当前基线：`versionCode = 5 / versionName = 1.4`（已发布）。
下个版本从 `versionCode = 6 / versionName = 1.5` 起步。

**版本号语义约定**

- 只改内部实现、用户无感 → `1.4 → 1.4.1` 也可以，但 `versionCode` 照样 +1
- 有用户可见功能 → 第二位 +1（`1.4 → 1.5`）
- 不跳号、不复用、不回退

## 二、GitHub 凭证处理

**存放位置**：`C:\Users\Administrator\Desktop\github_PAT.txt`（本机，用户提供，账号 HoneyTitan）

使用规则（硬约束）：

1. **只在内存里读**，拼进请求头 `Authorization: Bearer <token>` 用完即弃。
2. **绝不**写进源码、README、提交信息、`docs/`、`.env`、git remote URL 的持久配置。
3. **绝不**在对话、日志、截图、命令回显里打印完整 token；最多打印前缀与长度用于确认取到了。
4. 推送时使用一次性 URL（`https://<user>:<token>@github.com/...`）后**立即**把 remote 改回无 token 的形式。
5. 发现 token 出现在提交历史里 → 立刻停止、告知用户去 GitHub 撤销，再走安全部。
6. 建议用户定期轮换；本规范不假定 token 永久有效。

> 已有 `.gitignore` 排除 `local.properties`、`*.apk`、构建产物；凭证文件在仓库之外（桌面），不受版本控制。

## 三、发布流程（每次照做，不许跳步）

```powershell
$env:JAVA_HOME='F:\DevTools\jdk-17'

# 1. 改版本号：versionCode +1，versionName 更新
# 2. 打包（更新地址固定指向本仓库清单）
F:\DevTools\gradle-8.9\bin\gradle.bat :app:clean --no-daemon
F:\DevTools\gradle-8.9\bin\gradle.bat :app:testDebugUnitTest :app:assembleDebug --no-daemon `
  -PupdateUrl=https://raw.githubusercontent.com/HoneyTitan/fitshape/main/tools/updateserve/manifest.json

# 3. 建 Release 并上传 APK（tag 与 versionName 对应）
#    POST /repos/HoneyTitan/fitshape/releases
#    POST <upload_url>?name=fitshape-X.Y.apk

# 4. 重新生成清单，sha256 / sizeBytes 取自同一个 APK 文件
python tools/make_update_manifest.py --apk <apk> `
  --base-url https://github.com/HoneyTitan/fitshape/releases/download/vX.Y `
  --name fitshape-X.Y.apk --out tools/updateserve --changelog "…"

# 5. 提交清单并推送
git add tools/updateserve/manifest.json docs/RELEASE-X.Y.md
git commit -m "发布 vX.Y" && git push
```

## 四、发布后必须验证（不做等于没发）

| 检查 | 方法 | 通过标准 |
|---|---|---|
| 仓库页面 | GET 仓库 URL | HTTP 200 |
| Release 资产 | GET `/releases/latest` API | tag、资产名、大小对得上 |
| APK 直链 | HEAD 请求资产 URL | 200 且 `Content-Type: application/vnd.android.package-archive` |
| 清单可读 | GET `raw.githubusercontent.com/.../manifest.json` | 200，`versionCode` 与 APK 一致 |
| 用户端行为 | 装上一版，打开 App → 我的 → 更新区 | 出现「发现新版本 X.Y」并可下载安装 |

> raw.githubusercontent 有 CDN 缓存，刚推完没立刻生效属正常，等几分钟再验。

## 五、发错了怎么办

Android 不支持「撤回已安装的版本」。所以：

- **不能**靠删 Release 来撤销——已装的用户不受影响，没装的会 404
- 正确做法：**立刻发更高 versionCode 的修复版**，让用户通过正常更新链路升上去
- 如果错误会导致数据损坏，先让用户停止使用并在发布说明里写清规避步骤

## 六、仓库可见性

当前 **公开**（`HoneyTitan/fitshape`）。这是自动更新能工作的前提——私有仓库的 Release 资产需要令牌才能下载，App 没有也不该有令牌。

改可见性属于影响所有用户决策，**必须由用户决定**，发布员不得自行更改。

## 七、网络：git 必须走本机代理

本机系统代理是 `127.0.0.1:10810`。**直接 `git push` 会被重置**（`Recv failure: Connection was reset`），
即使浏览器能打开 GitHub。git 不读系统代理，必须显式指定：

```powershell
git -c http.proxy=http://127.0.0.1:10810 -c https.proxy=http://127.0.0.1:10810 push origin main
```

或一次性写进配置：

```powershell
git config --global http.proxy http://127.0.0.1:10810
git config --global https.proxy http://127.0.0.1:10810
```

判断方法：`Invoke-WebRequest https://github.com` 成功但 `git ls-remote` 失败 → 就是代理没走。

> 发布员在推送失败时先查这条，不要反复重试或怀疑令牌。
## 八、更新源必须国内可达（2026-12 修订）

**背景**：v1.5 用户实测报错 `failed to connect to raw.githubusercontent.com ... after 10000ms`。
`raw.githubusercontent.com` 在中国大陆经常不可达，只用它 = 更新功能对国内用户完全不可用。

**现在的规则**：

1. 清单与 APK 都必须**多源**，App 侧依次尝试，任一成功即可。
2. 清单首选 **jsDelivr**（国内有节点）：
   `https://cdn.jsdelivr.net/gh/HoneyTitan/fitshape@main/tools/updateserve/manifest.json`
   备选：`fastly.jsdelivr.net`、`gcore.jsdelivr.net`、`raw.githubusercontent.com`
3. APK 主地址用 GitHub Release，镜像写进清单的 `apkMirrors`（jsDelivr 指向仓库内的同版本 APK）。
4. 需要镜像的 APK 必须提交到 `tools/updateserve/fitshape-<版本>.apk`（`.gitignore` 已加例外）。

**jsDelivr 缓存陷阱（必读）**：

- jsDelivr 对 `@main` 的**分支解析有约 12 小时缓存**，`purge.jsdelivr.net` 只能刷文件、刷不掉分支指针。
- 因此发版后**清单内容可能最长延迟 12 小时才生效**。
- 想立刻生效：把清单写成**版本化文件名**（如 `manifest-1.7.json`）并在打包时把该路径写进 `-PupdateUrl`，
  新路径没有历史缓存，立即可用。这是后续发布推荐做法。

**验证方法**：在一台**连不上 raw.githubusercontent** 的网络环境（或用本机模拟器，它的 raw 也不通）装包，
点「检查更新」，必须返回「已是新版本」或「发现新版本」，而不是「检查更新失败」。