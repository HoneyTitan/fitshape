# FitShape 1.5 发布说明

- **versionCode**：`6`（上一版 `5`，严格递增）
- **versionName**：`1.5`
- **APK**：`fitshape-1.5.apk`，17,580,047 字节（16.77 MB）
- **SHA-256**：`3a9df63cad455520def2ce9e7893609458e3ea0145371556139b3163f456e6f4`
  （与 `tools/updateserve/manifest.json` 中一致）
- **下载**：<https://github.com/HoneyTitan/fitshape/releases/download/v1.5/fitshape-1.5.apk>
- **清单**：<https://raw.githubusercontent.com/HoneyTitan/fitshape/main/tools/updateserve/manifest.json>

## 本次改动（用户可见）

目标身材卡片的人体配图从「几何小人 / 肌群解剖线」换成**男/女人体线稿（croquis 风格）**：

1. 男性、女性各一套轮廓，身体结构一致、比例区分明显
2. 去掉乳头与下体的细节线条；**保留**腋下、大腿内侧等结构分界线
3. 线稿为白色描边资源，运行时按主题色染色，深色模式同样适配
4. 卡片尺寸从 74×112dp 放大到 96×160dp，细线在小尺寸下不再糊成一片

## 技术说明

- 资源：`app/src/main/res/drawable-nodpi/body_contour_male_figure.png`、`body_contour_female_figure.png`
- 生成脚本：`tools/build_croquis_v5.py`（提取线稿 + 去敏感块）、`tools/clean_specks_final.py`（成品图清碎片）
- 许可证：参考图由用户提供，**许可证未知**，详见 `docs/THIRD-PARTY.md`

## 发布验证（逐项实测）

| 检查 | 方法 | 结果 |
|---|---|---|
| 版本递增 | `aapt2 dump badging` | `versionCode=6 versionName=1.5` ✅ |
| 清单一致 | GET raw manifest | `versionCode=6`，`sizeBytes=17580047` ✅ |
| 仓库页面 | GET 仓库 URL | HTTP 200 ✅ |
| Release 资产 | GET `/releases/latest` | `tag=v1.5`，资产 `fitshape-1.5.apk` 16.77MB ✅ |
| APK 直链 | HEAD 资产 URL | 200，`application/vnd.android.package-archive`，17580047 字节 ✅ |
| 单测 | `testDebugUnitTest` | 149 项，0 失败 ✅ |
| **旧版检测** | 装 1.4 打开 → 我的 → 检查更新 | 显示「发现新版本 1.5 / 当前 1.4 · 新版本 16.8 MB」✅ |
| **新版不误报** | 装 1.5 打开 → 我的 | 显示「已是新版本」✅ |
| **App 内下载** | 1.4 端点「立即更新」 | ⚠️ 本机模拟器未完成：模拟器不把 App 流量走宿主代理，连接 GitHub 资产域名失败（`failed to connect to`）。**属测试环境限制**，非代码缺陷；APK 本体已在宿主侧校验（200 / 大小 / sha256 全对）。 |

## 已知限制

- 自动更新依赖 GitHub Release 公开资产。本机模拟器必须先给 App 侧流量配代理才能下载，真机正常网络无此问题。
- 参考图许可证未核实，上架前需替换为有明确授权或原创素材（替换 PNG 即可，代码不用改）。
