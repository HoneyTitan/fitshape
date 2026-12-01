# 前期调研与技术选型（2026-11-30）

结论先行：**没有可直接复用的完整方案**。成熟项目要么是「用户自建 routine」的后端系统（wger），
要么是「跟计时做动作」的离线播放器（Feeel），都不做「按目标身材 + 现有器械自动生成计划」。
因此本项目的计划引擎为自研规则引擎，数据模型与安全边界借鉴了下列项目**已验证的设计决策**（均只借鉴思路，未复制代码）。

## 1. 同类开源项目

| 项目 | License / 活跃度 | 技术栈 | 与本需求的关系 |
| --- | --- | --- | --- |
| [wger](https://github.com/wger-project/wger) | AGPL-3.0，7.3k★，2026-11 仍活跃 | Django + DRF + Flutter | 训练/营养/身体测量的领域模型与渐进规则最完整 |
| [Feeel](https://gitlab.com/enjoyingfoss/feeel) | AGPL-3.0，111★，2026-08 有提交 | Flutter（F-Droid） | 离线动作库 + 计时训练，完全无账号 |
| [Kenko](https://github.com/Iamlooker/Kenko) | GPL-3.0，231★，2026-11 迁移至 Codeberg | Kotlin 原生 | 训练日记与渐进超负荷的本地存储 |
| train-now（[GitCode](https://gitcode.com/dijkspicy/train-now)） | **license 与 star 未能验证** | Kotlin + Compose | 宣称「本地决策引擎 + 动作库 + 周历」，仅作方向参考 |

### 1.1 wger：值得借鉴的三件事

- **计划 = 配置表 + 迭代游标，而不是固定课表**：`Routine → Day → Slot → SlotEntry → *Config(Weight/Reps/Rest/Sets/Rir)`，
  每条进阶规则是 `iteration + value + operation + step + repeat + requirements`，
  由**上一轮日志**决定是否放行（`Day.need_logs_to_advance`）。→ 本项目的「+1 次 / +2.5% 重量 / 第 4 周减量」沿用这个思路，但简化为固定处方。
- **体重/体脂/围度共用一张时序表**（`measurements.Measurement`，`source` 区分手动/设备/计算）。→ 本项目用单一 `BodyLog` 时序列表。
- **热量达成用容差带**（±3% / ±7% / ±10% 分档），而不是精确相等。→ 复盘的「达标」判定采用 ±7% 容差。

### 1.2 Feeel：离线动作库的发布方式

`assets/json/exercisebaseinfo.json`（411 条，来自 wger 动作库快照）随安装包发布，每条带
`category / muscles / equipment / license / license_author / translations`。→ 本项目同样把动作库与食物库打进 APK，
并在数据层保留 `equipment / difficulty / primary muscles` 字段；动作内容为自建中文库（未复制其数据）。

### 1.3 不采用的部分

- wger 的 AGPL 代码、Feeel 的 AGPL 数据：**不复制**，只借鉴模型与交互。
- wger 的「用户自建 routine + 复杂进阶规则」：与「自动生成、降低门槛」的产品目标冲突，v1 不做。
- 后端 / 账号 / 云同步：与「隐私优先、离线可用」冲突，v1 不做。

## 2. 计算口径与出处

| 口径 | 取值 | 出处 |
| --- | --- | --- |
| Mifflin-St Jeor | 男 `10W+6.25H−5A+5`，女 `−161` | [PMC5027002](https://pmc.ncbi.nlm.nih.gov/articles/PMC5027002/table/T2/) |
| Katch-McArdle | `370 + 21.6 × LBM` | [PMC12425712](https://pmc.ncbi.nlm.nih.gov/articles/PMC12425712/table/T1/) |
| 活动系数 | 久坐 1.2 / 轻 1.375 / 中 1.55 / 高 1.725 / 极高 1.9（**本项目改为 1.2–1.6 的「不含训练」日常活动量**） | [PAHO](https://recursos.opas.org.br/zh/tools/daily-calories) |
| 海军围度法 | 公制公式见 README；测点：男平脐腰围，女最细处腰围 + 最宽臀围，颈围喉结下 | [calculator.net](https://www.calculator.net/body-fat-calculator.html) |
| MET 公式 | `kcal/min = MET × 3.5 × kg / 200`；额外训练用净 MET（−1） | [ACSM（Medscape）](https://emedicine.medscape.com/article/88648-overview) |
| MET 值 | 力量 3.5–6.0、自重 3.0–6.5、快走 4.8–5.5、慢跑 7.5–8.5、单车 6.8–9.0、跳绳 11.0、椭圆 5.0–9.0 | [2024 Compendium](https://pacompendium.com/) |
| 减脂速度 | 500–1000 kcal/d，周降 0.5–1% 体重 | [CDC](https://www.cdc.gov/healthy-weight-growth/losing-weight/index.html)、[PMC2917500](https://pmc.ncbi.nlm.nih.gov/articles/PMC2917500/table/T4/) |
| 蛋白质 | 增肌 1.6–2.2 g/kg；减脂 1.4–2.4 g/kg | [PMC13757920](https://pmc.ncbi.nlm.nih.gov/articles/PMC13757920/)、[ISSN 立场](https://www.tandfonline.com/doi/10.1080/15502783.2026.2740266) |
| 必需体脂下限 | 男 2–5%，女 10–13%；健康健身区间男 14–17%、女 21–24% | [InBody 复述 ACE 表](https://inbodyusa.com/blogs/inbodyblog/getting-a-30-percent-body-fat/) |
| 7700 kcal/kg 的局限 | 代谢适应、体重掉的不全是脂肪、前 1–2 周水分流失 → 只给区间 | [PMC4035446](https://pmc.ncbi.nlm.nih.gov/articles/PMC4035446/) |

## 3. 方案对比与取舍

| 方案 | 成熟度 | 与约束的贴合度 | 可借鉴点 | 风险 |
| --- | --- | --- | --- | --- |
| 照搬 wger（后端 + Flutter） | 高 | 低（要服务器、要账号） | 领域模型、容差带 | AGPL、部署成本、与离线目标冲突 |
| 照搬 Feeel（Flutter 播放器） | 中 | 低（无计划生成） | 离线动作库发布 | 只有计时，无热量/复盘闭环 |
| 自研 Kotlin 规则引擎 + Compose | 中 | 高 | — | 计划质量依赖规则设计，需要测试兜底 |
| 引入 ML / LLM 生成计划 | 低 | 中 | — | 不可解释、离线不可行、幻觉动作 |

**选择自研规则引擎**，理由：可解释（每条计划能说清为什么）、可单测、完全离线、包体小。
代价是多样性有限（每周动作池固定），用「换一批」与按目标部位加权缓解。

## 4. 关键取舍（与参考项目的偏离）

1. **活动系数不含训练**（1.2–1.6），训练消耗单独用净 MET 计算 → 避免「TDEE 已含训练 + 再吃回运动消耗」的双重计算。wger 用 PAL 小时模型，更精确但对填写要求高，不适合一键上手。
2. **运动消耗只返还 50%** 到当日额度，并显示「运动挣回」→ 抵消运动后食欲补偿与估算误差。
3. **器械严格「必需项全部具备」**：宁可少推荐，也不推荐做不了的动作（如没有训练凳就不排哑铃卧推）。
4. **不承诺周期**：只给 `X–Y 周` 区间 + 「每 2 周校准」，并在文案里说明 7700 kcal 法则的局限。
5. **安全兜底优先于目标**：BMI<18.5 取消缺口；热量不低于 BMR 与性别下限；每周降重上限 1%；未成年人不建议主动减重。
6. **明示局部减脂不成立**：瘦腿/瘦腰/瘦背只影响动作分配，不改写生理事实。

## 5. 主要风险与对策

| 风险 | 对策 |
| --- | --- |
| TDEE 高估 → 越练越胖 | 活动系数下调为不含训练、复盘中「体重 5 天不动」直接提示核查漏记，并建议 −100 kcal 或多走 2000 步 |
| 运动消耗重复计算 | 净 MET + 50% 返还 + 首页显式区分「目标摄入 / 运动挣回」 |
| 围度测量误差（1 cm ≈ 1–2% 体脂） | 提供测点说明、合理区间校验（异常值不收）、与体重趋势交叉验证 |
| 新手盲目加重 | 组次处方写「留 2 次余力」，减脂期 12–15 次，第 4 周减量 |
| 无器械动作质量差 | 补充桌下反向划船、毛巾划船/下拉、墙壁天使等替代动作，并在计划里提示「加一条弹力带收益最大」 |
| 数据丢失 | JSON 原子写入（tmp + rename）、路径可见、可清空重来 |


## 6. 可变形人体模型复核（2026-11-30）

用户要求「逐渐改变的人体模型、肌肉/脂肪剖面图」。逐个核实 GitHub 仓库与 license 后：

| 项目 | ★ | 最近提交 | License（核实） | 形态 | 脂肪/肌肉分层 | 体积 |
| --- | --- | --- | --- | --- | --- | --- |
| [naver/anny](https://github.com/naver/anny) | 666 | 2026-11-04 | 代码 Apache-2.0 / 网格 **CC0**（SMPL-X 拓扑另为非商用） | 参数化 3D（身高体重年龄滑杆） | 无 | ~47MB |
| [mpfb2](https://github.com/makehumancommunity/mpfb2) | 819 | 2026-11-26 | 源码 **GPLv3** / 素材 CC0 | Blender 网格+形态键 | 无 | ~87MB |
| [makehuman](https://github.com/makehumancommunity/makehuman) | 1670 | 2024-08 | 源码 **AGPL** / 素材 CC0 | 桌面程序 | 无 | ~71MB |
| [SMPL-X](https://github.com/vchoutas/smplx) | 2782 | 2024-08 | **非商用**，需 Meshcapade 授权 | 参数化 3D | 无 | 需申请 |
| [bodyapps-viz](https://github.com/OpnTec/bodyapps-viz) | 1523 | 2022-09（停更） | 代码 LGPL-3.0 | three.js 体型可视化 | 无 | ~15MB |
| [BodyParts3D 镜像](https://github.com/Kevin-Mattheus-Moerman/BodyParts3D) | 196 | 2026-11 | 仓库 MIT / 数据 **CC BY-SA 2.1 JP** | 器官 STL | 有肌肉骨骼、**无皮下脂肪** | ~910MB |
| [Z-Anatomy](https://github.com/Z-Anatomy/Models-of-human-anatomy) | 334 | 2026-11 | **CC BY-SA 4.0** | Blender 解剖 | 肌肉骨骼，脂肪层未验证 | ~100MB |

**结论**：可合法打包的「可变体型网格」存在（Anny / MakeHuman 素材 CC0），但**没有开源资产自带皮下脂肪层**；
解剖类项目都是器官级网格，且多为 ShareAlike / GPL / AGPL，不适合闭源分发。SMPL 系一律非商用。
因此不做 3D，改为 **Compose Canvas 程序化 2D**（0 资产、0 许可风险、可连续插值）。

### 方案对比

| 方案 | 包体 | 离线 | 随体脂连续变化 | 成本 | 法律风险 |
| --- | --- | --- | --- | --- | --- |
| 3D 实时（glTF + 形态键） | 8–25MB | 好 | 最好 | 高 | 用 Anny/CC0 低 |
| 预渲染图片序列 | 6–20MB | 好 | 中（帧间跳） | 中 | 取决于源模型 |
| **2D Canvas 程序化** | **≈0** | 最好 | 最好（解析函数） | 中 | **零** |
| 嵌入 Visible Human 切片 | 每张 50–150KB | 好 | 差 | 低 | 低（公有领域） |

### 落地参考系数

- 皮下脂肪约占全身脂肪 80%（[BioNumbers 103694](https://bionumbers.hms.harvard.edu/bionumber.aspx?id=103694)，源 Spalding 2008 Nature）；脂肪组织含脂率约 85%
- 中大腿肌肉横截面积—全身骨骼肌量相关 R²≈0.77–0.79（[AJCN](https://ajcn.nutrition.org/article/S0002-9165%2822%2903679-6/fulltext)）
- 围度定义与回归可参考 [ANSUR II](https://www.openlab.psu.edu/datasets/ansur2/) 与 ISO 8559-1

**坦白说明**：腹/臂/腿的脂肪分配百分比没有单一权威开源表，本项目用「腹部 0.30 / 大腿 0.14 / 上臂 0.045」的估算系数，
在 UI 里明确写「示意，不是医学影像」，且只用于表达相对变化。

## 7. 头部产品参考（体型/复盘）

| 产品 | 关键设计 | 采用 / 放弃 |
| --- | --- | --- |
| Keep | 体测报告直接导向课程/计划 | ✅ 复盘结论直接给明日动作 |
| MyFitnessPal | 照片与数值绑定同一时间点；官方建议每周称一次 | ✅ 体重记录附带同日数据；文案弱化单日波动 |
| Noom | 目标用区间/带宽；维持模式切换目标含义 | ✅ 周期只给区间，不给日期承诺 |
| Model My Diet | 当前与目标**并排**、多视角 | ✅ 新增「并排对比」模式 |
| Apple Fitness Trends | 对比窗口 + 一句可执行建议，无总分强制 | ⚠️ 保留评分但降权，重点在建议 |
| Figa/Body Visualizer | 3D「未来身材」+ 时间表 | ❌ 资产重、易制造假精度 |

反模式规避：不做「X 周练成」承诺；不把 3D/AI 预测当结果；不因断签清零（无连续打卡胁迫）；
体脂显示保留一位小数但在文案里说明误差；无记录时不判「达标」。

## 8. 体型可视化的实现

- 正视图：三层 Path（皮肤 → 皮下脂肪 → 肌肉）+ 肌肉线条 + 骨骼提示，肩/腰/臀按去脂体重与脂肪量开方缩放
- 剖面：腹部/上臂/大腿三处同心椭圆，脂肪环按脂肪量、肌肉环按去脂体重缩放；极坐标保证不穿模
- 交互：滑杆在「现在 ↔ 目标」之间连续插值；另有并排模式
- 数值同步展示体重、体脂、脂肪量、去脂体重与相对变化
- 明确标注「示意，不是医学影像」，避免把估算包装成测量


## 9. 真实 3D 模型与节段报告（2026-11-30 追加）

### 9.1 结论：没有现成的「带部位脂肪 morph 的 GLB」

- Sketchfab 上 anatomy + downloadable + CC0 的检索结果为 0；CC-BY 的都是静态雕塑，且下载要登录。
- SMPL / SMPL-X / VPoser 全系非商用，不能进包。
- BodyParts3D / Z-Anatomy 有肌肉，但要么 CC BY-SA（传染性）要么 100–900MB，且没有皮下脂肪层。
- **唯一可闭源分发的部位化方案**：MakeHuman / MPFB2 的 base mesh + `.target` 文件，官方 CC0，FAQ 明确允许闭源商用。
  它的 targets 里正好有 `upperarm-fat-incr`、`upperleg-fat-incr`、`buttocks-volume-incr`、`torso-muscle-pectoral-incr`、
  `stomach-navel-out` 等逐部位、分左右的位移目标。

### 9.2 采用的做法

1. 下载 `makehuman/data/3dobjs/base.obj`（19158 顶点 / 18486 四边面）与 16 个 target；
2. Python 解析 `.target`（`顶点索引 dx dy dz`）并烘焙成二进制：`body.bin`（位置/法线/索引 + 8 个 morph 位移）；
3. 用 Khronos `gltf-validator` 校验过 GLB 版本（0 error），最终因 WebView 的 WebGL 在本机不合成而改用原生 GLES；
4. Android 端 `GLSurfaceView` + 自定义 shader 渲染，`glBufferSubData` 实时更新顶点；
5. morph：female / abdomen / arm_fat / thigh_fat / glute / chest_muscle / arm_muscle / leg_muscle。

**为什么不用 WebView + three.js**：页面的 WebGL canvas 在模拟器上虽然 `renderer.info.render.triangles=36972`，
但 `screencap` 里只有 WebView 的背景色，说明 WebGL 内容没有合成进窗口；换成 GLSurfaceView 后同一帧立刻可见。详见 VERIFICATION。

### 9.3 节段分析

- InBody 是 DSM-BIA 五段直测，**没有公开的全身→五段公式**；因此本项目只做确定性拆分并显式标注「估算」。
- 拆分比例（归整自分段 BIA/DXA 文献）：脂肪 男 手臂 5%×2 / 躯干 45% / 腿 19%×2，女 4.5/42/21；
  去脂体重 手臂 6%×2 / 躯干 50% / 腿 17%×2。
- 标准值：BMI 22 的标准体重，男 18% / 女 25% 体脂，肌肉按去脂软组织的 52% 计；百分比 = 实测/标准 ×100。
- 展示：左右上肢、躯干、左右下肢的肌肉/脂肪 kg、百分比、升降箭头、横条，页脚写明「估算，非医学测量」。


## 10. 人体模型探索（已整体移除，2026-11-30 晚）

> 用户真机使用后反馈「3D 身体模型没什么用」，本节记录的历史探索已全部从代码中删除；
> 以下仅作决策留档，不再随 APK 分发任何 3D 资产或渲染代码。

## 10（历史）. 改用已购商业网格（2026-11-30，已废弃）

### 10.1 为什么换

MakeHuman 是 CC0 的免费基础网格，但它是**平滑的低模**：没有皮肤细节贴图，morph 位移只有 1.2–4.1 cm，
放大 2.5–8 倍才看得出来，本质上仍是「能变形的示意图」。用户要求的是商业级人体（ZBrush 风格、
8K 皮肤贴图、真实雕塑出来的胖/瘦形态），因此改用买来的 3D Scan Store「Morphable Male + Female –
Stylised Base Mesh」。

### 10.2 这个资产的三个关键事实（决定了管线）

1. **拓扑一致**：Male/Female 的 Athletic/Heavy/Skinny 六份 FBX 都是 32,078 顶点 / 32,076 四边面 / 单一
   `DiffuseUV`。所以「胖」「瘦」不是换模型，而是**同一套顶点的位移场**，A→B 直接相减即可。
2. **男/女同拓扑**：把男体作为基准、女体当第 8 个「形态」时，相邻顶点位移差的均值/位移均值 = 0.046，
   比官方 `Heavy` 形态键（0.091）还平滑 → 说明两者顶点是一一对应的，可以做性别 morph（本版仍拆成两个文件，
   因为性别切换本来就是整页重建，没必要多背一组位移）。
3. **没有肌肉形态键**：只有 Skinny/Heavy 两个键，肌肉只能靠「沿顶点法线外扩」合成。

### 10.3 方案对比

| 方案 | 成熟度 | 与约束的贴合 | 结论 |
| --- | --- | --- | --- |
| Blender 4.2 无头批处理导出自定义二进制 | 高（官方 io_scene_fbx + bpy 形态键直读） | 完全可控，能一并做 UV 拆缝、分区权重、贴图降采样 | **采用** |
| three.js `FBXLoader` 在 Node 里解析 | 中（纯 JS，需要 fflate/纹理桩） | 只拿到几何，形态键与 UV 拆缝还得自己写 | 备选 |
| assimp CLI | 中 | 需要额外下载二进制；形态键导出到中间格式再解析，链路更长 | 不用 |
| 直接解析 FBX 7.3 二进制 | 低（数组 zlib、嵌套记录都得自己写） | 只为读顶点不值得 | 不用 |

### 10.4 分区权重怎么定

不靠手工刷权重，而是用解剖学高度比 + 侧向/前后位置做**平滑梯形窗**（导出脚本里 7 个 mask）：

- 腹部 `h 0.49–0.71`、`|x| < 18 cm`、正面（z>−6 cm）；臀部 `h 0.41–0.58`、背面（z<−3 cm）
- 胸 `h 0.63–0.83` 正面；大腿 `h 0.23–0.50`、小腿 `h 0.02–0.30`，都在 `2 < |x| < 26 cm`（避开裆部中轴与外轮廓）
- 手臂：把顶点投影到「肩(≈20,135) → 手(≈60,92)」的轴上取参数 t，t∈[0.02,0.40] 为上臂、[0.46,0.82] 为前臂，
  再用 `|x| > 13 cm` 把躯干排除

权重写成 0–255 的 uint8，运行时先按滑杆合成两个标量（变胖/变瘦）与一个肌肉位移，再逐顶点应用，
一次重建 33,640 个顶点约 3 次乘加，滑杆拖动无卡顿。

### 10.5 许可证

3D Scan Store 的资产购买后允许在作品/应用中使用与修改，**不允许转售或再分发原始网格**。
因此仓库里只保留烘焙后的 `body_*.bin`（内部私有格式）与降采样贴图，原始 `.rar`、FBX、ZTL、8K TGA 不入库。

### 10.6 「增胖像气球」的诊断与收敛（用户反馈后修正）

用两个量化指标判断「像不像正常人体」，不靠肉眼：

1. **位移幅度**：`Heavy` 形态键腹部位移均值 13.8 cm，直接 100% 施加会在腰腹鼓出——真实皮下脂肪
   即使肥胖期也很少一次增加 13 cm。收敛到 40%（≈5.5 cm）后接近合理范围。
2. **折痕（crease）**：统计相邻三角面法线夹角。基线 p99=39.2°；硬权重下加脂肪会多出 75 条 >25° 的折痕边。
   把分区权重做 16 次邻接平滑 + 重叠处归一化后，单点扇区的折痕增量为 0–20 条，且位移上限受控。

这两点都写进了 `tools/fat_quality.py`（离线数值检查）与 `MorphSolverTest`（JVM 回归测试）。

### 10.7 关于「脂肪/肌肉透视层」（已按用户要求移除）

曾按用户要求实现过透视层：同一套顶点沿法线内缩、半透明皮肤 + 暗红肌肉壳。用户随后表示「透视那个不要了」，
已完整回退——UI 开关、内层网格缓冲、着色器分支、相关单测全部删除。当前 3D 页只保留单层皮肤网格渲染与 7 个部位滑杆。
这里保留记录，是为了说明「不是做不到，而是产品上不需要」：底层网格仍是完整人体，若以后要恢复，从版本历史取回即可。
