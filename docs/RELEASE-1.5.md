# FitShape 1.5 发布说明

- **versionCode**：`6`（上一版 `5`，严格递增）
- **versionName**：`1.5`
- **APK**：`fitshape-1.5.apk`，17,580,047 字节（16.77 MB）
- **SHA-256**：`3a9df63cad455520def2ce9e7893609458e3ea0145371556139b3163f456e4f4`
  修正：见 `tools/updateserve/manifest.json`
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

## 发布检查

- [x] `versionCode` 6 严格递增，且与 `manifest.json` 一致
- [x] 单测 149 项全绿
- [x] Release 资产上传成功
- [ ] 清单 CDN 生效（推送后等待）
- [ ] 旧版本 App 端能检测到 1.5
