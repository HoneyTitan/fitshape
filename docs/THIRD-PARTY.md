# 第三方资源与许可

## 人体轮廓几何

`app/src/main/assets/data/body_outline_male.json` 与 `body_outline_female.json` 中的路径几何
派生自开源项目 **react-native-body-highlighter**：

- 仓库：https://github.com/HichamELBSI/react-native-body-highlighter
- 版本：3.1.4
- 许可：MIT
- 版权：Copyright (c) 2022 ELABBASSI Hicham

使用方式：仅提取其按肌群分块的 SVG 路径数据，转换为归一化点集，在 Compose 中以**描边**
方式绘制（不填充），并按目标体型增减可见肌群与线宽。未复制其 React 组件代码。

```
MIT License

Copyright (c) 2022 ELABBASSI Hicham

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE.
```

## 已评估但未采用

| 资源 | 许可 | 未采用原因 |
|---|---|---|
| [@musclemap/assets](https://www.npmjs.com/package/@musclemap/assets) | 仓库许可证标识不明确 | 无法确认可商用 |
| [Solar body-shape 图标](https://svgicons.com/icon/191949/body-shape-minimalistic-linear) | CC BY 4.0 | 需要署名且只有图标级细节，不如解剖路径 |
| [Open Peeps](https://www.xiusheji.com/index.php/freebies/5558.html) | CC0 | 手绘风格与本产品调性不符 |
| [PhyloPic](https://www.phylopic.org/) | CC0 | 只有动物剪影 |

## 人体线稿（croquis 风格，当前使用）

`app/src/main/res/drawable-nodpi/body_contour_female_figure.png` 与 `body_contour_male_figure.png`

- **来源**：由用户提供的两张参考图（女性、男性各一张，croquis 线稿）分别提取而来
- **处理**：提取线条 → 去掉胸部与下体的敏感细节（只保留外轮廓）→ 白色描边 + 运行时染色
- **男性版本**：由用户提供的男性参考图提取；同样去掉了乳头与下体线条，并清除了右下角「AI 生成」水印
- **生成脚本**：`tools/build_croquis_assets.py`（女性）、`tools/build_male_from_ref.py`（男性），可随时重跑
- **许可证：未知 / 未核实**。参考图由用户提供，版权归属与商用授权需由用户自行确认。
  如后续取得明确授权或换用 CC0 素材，替换上述两张 PNG 即可，代码无需改动。

> 此前使用的 MIT 解剖路径（react-native-body-highlighter）已停用，但保留在文档中备查。