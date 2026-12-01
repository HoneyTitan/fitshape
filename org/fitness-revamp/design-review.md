# 健身计划 App · 设计走查与规范（第三轮）

> 角色：设计部主任。范围：**只读走查 + 规范输出**，不改任何 App 源代码。
> 唯一主方法论：`app-ui-ux-best-practices`（Convention Track / General Skill Mode），按 `design-department` 路由，未与 `hallmark` 同轮主控；不照搬模板，取其中的「register 证据先行、5 维 dial、审计分级、token/组件 recipe、无障碍硬底线」方法。
> 事实纪律：本文所有「现状」均引用当前源码文件:行号；未做模拟器实测的结论一律标「静态判断」，不冒充「已实测」。

---

## 0. 证据基线（读了什么）

- 需求：`org/fitness-revamp/requirements-brief.md`、`context.md`。
- 源码：`ui/App.kt`(153)、`ui/Home.kt`(500)、`ui/Components.kt`(649)、`ui/Onboarding.kt`(756)、`ui/ProfileScreen.kt`(387)、`ui/HealthAdviceScreen.kt`(181)、`ui/WorkoutSession.kt`(458)，并补读 `ui/FoodScreen.kt`、`ui/PlanScreen.kt`、`ui/theme/Theme.kt`、`MainActivity.kt`、`core/HealthContent.kt`、`core/DietaryGuard.kt`、`model/Models.kt`（只看结构）。
- 规则来源：`app-ui-ux-best-practices/references/design-audit.md`（Audit 0–5）、`references/anti-patterns.md` §Accessibility Violations（Touch target <44pt / WCAG 2.5.5、text 4.5:1）。

**Register 推导（证据先行，不用「高级/精致」这类空词）**：本项目是工具型健康 App，核心用户是真人日常打卡（可能单手、饭后、疲惫状态），品牌色已是墨黑+薄荷绿+青柠（`theme/Theme.kt:17-28`），文案是结论先行+可操作（`core/HealthContent.kt:6`）。据此定 dial：Energy=quiet（低饱和、状态色只用于反馈）、Finish=polished（24dp 圆角卡片+1dp 描边，`Components.kt:68-75`）、Density=sparse（卡片间距 12–14dp）、Weight=light→medium（标题 Bold、正文常规）、Seriousness=solemn-leaning（健康/疾病内容带免责，不能玩笑）。**结论：现状大方向匹配 register，问题集中在"触控可达性 + 顶部安全区 + 信息层级"，不是视觉风格重做。**

---

## 1. 走查发现（现状问题 · 文件:行号）

### 1.1 顶部贴边 / 状态栏安全区（Critical，直接对应"最顶上的按钮太上面了"）

| # | 位置 | 现状 | 用户后果 |
|---|---|---|---|
| A1 | `MainActivity.kt:12` | 开启 `enableEdgeToEdge()`，内容绘制到状态栏下 | 这是"贴边"的**根因** |
| A2 | `ui/App.kt:97-126` | `Scaffold` 只吃 `padding`（含 bottom bar），**全项目无任何 `statusBarsPadding()` / `windowInsetsPadding(WindowInsets.statusBars)`**（全仓 grep 0 命中） | 5 个 Tab 页顶部标题、体重按钮都顶到状态栏 |
| A3 | `ui/Home.kt:81-84` | `LazyColumn` 的 `contentPadding.top=14.dp`；第 86–98 行第一项即为标题+体重按钮 | 14dp 是**内容内边距**，不是系统安全区；在 1440×3200 上状态栏约 24–32dp，体重按钮实际贴着状态栏，拇指从屏幕顶缘滑落即误触 |
| A4 | `ui/HealthAdviceScreen.kt:54-71` | 返回键行 `padding(horizontal=12.dp, vertical=10.dp)`，`LazyColumn` 又 `top=8.dp` | 返回键中心距顶约 10+24=34dp，**落在状态栏/刘海区**；用户原话"左上角返回键太小、难点"（context.md:16）与此吻合 |
| A5 | `ui/WorkoutSession.kt:153-171` | 退出键行 `padding(horizontal=12.dp, vertical=10.dp)` | 训练中满手汗时退出键贴边，最易误触/难点 |
| A6 | `ui/Onboarding.kt:148-173` | 顶部行 `padding(horizontal=20.dp, vertical=14.dp)`，step>0 时 48dp 返回键 | 首启引导页同样贴边；`step=0` 用 38dp Spacer 占位，左右视觉重量不对称 |
| A7 | `ui/PlanScreen.kt:54-61`、`ui/ProfileScreen.kt:71-79`、`ui/FoodScreen.kt:67-75`、`ui/ProgressScreen.kt:58` | 四个 Tab 页统一 `top=14.dp` 起排标题 | 整 App 顶部节奏一致地偏上，属全局规范缺口而非单页 bug |

> 判断：用户说的"最顶上的按钮"不是单指首页某个按钮，而是**全局顶部栏没有状态栏安全区**（A1+A2 根因，A3–A7 表现）。

### 1.2 触控区 <48dp（High）

| # | 位置 | 尺寸 | 问题 |
|---|---|---|---|
| B1 | `ui/FoodScreen.kt:160` | `Modifier.size(28.dp).clickable { vm.deleteMeal }`，内部图标 `padding(6.dp)` → 实际图标 ~16dp | 删除是**不可逆操作**却给最小触控区；与 44pt/48dp 底线冲突（anti-patterns.md:748） |
| B2 | `ui/WorkoutSession.kt:314` | `size(44.dp)` 有氧完成勾选 | 训练中手指潮湿，44dp 勉强、建议 48dp |
| B3 | `ui/Components.kt:176-181` | `GhostButton` 用裸 `TextButton` 无最小高度 | "清空今天""跳过休息""撤销"等破坏性/关键次操作点击区随文字高度（约 24–28dp） |
| B4 | `ui/Components.kt:108-132` | `Pill` 文字 `padding(horizontal=14, vertical=8)` + labelLarge(14sp) → 高约 30dp | 疾病/忌口标签、食物分类、速度选择全用它，单点易漏 |
| B5 | `ui/Components.kt:134-148` | `Tag` `padding(horizontal=8, vertical=3)` + labelSmall(11sp) → 高约 17dp | 当前只展示（非点击）尚可，但一旦做成"点标签删除忌口"必须放大 |
| B6 | `ui/HealthAdviceScreen.kt:89`、`ui/HealthAdviceScreen.kt:168-172` | `TextButtonSmall` 用裸 `Text.clickable` | "查看全部"点击区约 14dp 高 |
| B7 | `ui/WorkoutSession.kt:380-393` | `TexButton` `clickable` + `padding(horizontal=16, vertical=10)` → 约 38dp | "下一个动作"训练中高频点击，低于 48dp |
| B8 | `ui/Components.kt:243-263` | `StepButton` 48dp ✅ 合规 | 作为正面参照列出，说明团队已有合规组件，统一复用即可 |
| B9 | `ui/FoodScreen.kt:126` | 添加食物按钮 `size(44.dp)` | 建议统一到 48dp（与 B2 同理） |

### 1.3 信息层级混乱（Medium–High）

| # | 位置 | 现状 | 问题 |
|---|---|---|---|
| C1 | `ui/Home.kt:125-146` | 能量环 208dp + 三个 StatTile + 一段 2 行长公式说明（"今日热量缺口 … = TDEE … − 目标摄入 …"）挤在同一张卡 | 首屏最显眼位置给了解释性文字，真正的"今天做什么"（训练卡）被挤到第 4 项 |
| C2 | `ui/Home.kt:89-90` | `Caps` + `headlineLarge("今日")` 叠在标题位，随后体重按钮同排 | 日期/第 N 天/标题/操作同排，3 种以上字型 stacking，违反"首屏 ≤3 种字型"（design-audit.md:116-119） |
| C3 | `ui/HealthAdviceScreen.kt:75-81` + `118-124` | 长免责声明出现**两次**（顶部卡 + 底部小字），中间穿插 5 个分类、部位 Pill 行、依据 Tag | 免责被淹没；疾病条目 `AdviceCard` 的"依据/证据/免责"密度过高（130-163） |
| C4 | `ui/ProfileScreen.kt:316-330` | "健康建议"入口埋在设置列表末尾，摘要写"瘦哪里吃什么·免疫力·睡眠·疾病忌口"一长串 | 用户最关心的"疾病忌口"入口在深层，与首页入口（`Home.kt:179-196`）重复但文案不一致 |
| C5 | `ui/WorkoutSession.kt:193-301` | 单卡内依次：动作名→3 个 Tag→次数→休息秒+cue→"完成情况（点数字可回退）"→组数格→按钮→上/下一个 | 训练中"现在该做什么"被提示性内容包围；`TexButton("下一个动作")` 用自定义组件而主操作用 `PrimaryButton`，层级靠颜色而非尺寸区分 |
| C6 | `ui/Onboarding.kt:298-308` + `742-752` | 医疗免责在欢迎页和确认页各出现一次且措辞不同 | 重复且不一致，用户难判断哪句是正式条款 |
| C7 | `ui/Components.kt:184-203` | `InfoBanner` 只用 `bodySmall` + 圆点色块表达语气 | 依赖颜色而非文字标签传达"提示/警告"，色觉障碍用户受损（anti-patterns.md:750） |

---

## 2. 顶部安全区与触控规范（可直接落地）

### 2.1 设计原则

1. **系统栏是系统栏，内边距是内边距**：`enableEdgeToEdge()` 保留（视觉更通透），但每个根布局必须显式消费 `WindowInsets.statusBars`，**不允许用固定 `top=14.dp` 代替**（A1/A2 根因）。
2. **不假画状态栏**：遵循 skill 的 "no fake OS chrome"，只留白，不绘制时间/信号/电量。
3. **拇指可达区**：两种目标屏的 dp 宽度接近（见下表），差异主要在高度——把**高频操作压到屏幕下 2/3**，顶部只放返回/标题/状态，不放主操作。

### 2.2 两种屏幕的换算与安全区数值

> 换算取 `density ≈ screenWidthDp 基准`：1440×3200 常见 `sw400dp / density 3.6` → **400×889dp**；1080×2400 常见 `sw360dp / density 3.0` → **360×800dp**（均为静态推算，真机以 `WindowInsets.statusBars.getInsets(density)` 为准，规范给的是 fallback 常量）。

| 项 | 1440×3200 (≈400×889dp) | 1080×2400 (≈360×800dp) | 规范取値 |
|---|---|---|---|
| 状态栏高度（含 cutout 保守值） | 28–32dp | 24–28dp | `statusBarPadding = max(insets, 28.dp)` |
| 顶部 bar 总高（状态栏以下） | 64dp | 60dp | **64dp**，紧凑页 60dp |
| 返回键尺寸 | 48dp | 48dp | **48×48dp** |
| 返回键距屏幕左边缘 | 16dp | 12dp | **16dp**（≥12dp 且留出误触区） |
| 返回键距状态栏底 | 8dp | 8dp | **8dp**（bar 内垂直居中） |
| 标题起始基线距状态栏底 | 16dp | 14dp | **16dp** |
| 拇指舒适区（单手，屏幕下 2/3） | y ≥ 296dp | y ≥ 267dp | 主 CTA 放底部距底 24dp |
| 顶部操作禁区 | y < 96dp（状态栏+bar+8） | y < 92dp | 仅放返回/标题/状态，不放删除/提交 |

### 2.3 落地规范（Compose 结构，伪代码，不改源码）

```kotlin
// 规范 token（建议放 ui/theme/Dimensions.kt，供全 App 复用）
object FsSpace {
    val StatusBarMin = 28.dp
    val TopBarHeight = 64.dp
    val TouchMin = 48.dp
    val ScreenGutter = 16.dp
    val CtaBottom = 24.dp
}

// 所有全屏页统一壳：先吃系统栏，再排 64dp top bar
@Composable
fun FsTopBar(title: String, onBack: (() -> Unit)?, trailing: @Composable (() -> Unit)? = null) {
    Row(
        Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBars)   // A1–A7 的根治点
            .height(FsSpace.TopBarHeight)
            .padding(horizontal = FsSpace.ScreenGutter),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) Box(
            Modifier.size(FsSpace.TouchMin).clickable { onBack() },
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Rounded.ArrowBack, "返回") }
        Spacer(Modifier.width(12.dp))
        Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
        trailing?.invoke()
    }
}

// Tab 页首屏：Scaffold 的 innerPadding 已经含 bottom bar；
// 顶部改为 windowInsetsPadding(statusBars) + 原 14dp 内容间距，二者叠加而非二选一
LazyColumn(
    modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars),
    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 28.dp),
) { /* ... */ }
```

**组件硬规则**：
- 所有 `clickable` 的最小命中区 ≥48×48dp；图标可 18–24dp，但外层 Box/Surface 必须撑到 48dp（修 B1/B3/B4/B6/B7）。
- `GhostButton` / `TextButtonSmall` / `Pill` 统一加 `defaultMinSize(minHeight = 48.dp)`。
- 不可逆操作（删除单条饮食、清空今天、撤销训练）不得用 <48dp 命中区，且必须与相邻项间距 ≥8dp。
- **不写死高度比例**：现有 `height(132.dp)`/`height(150.dp)`（`Onboarding.kt:278,350,474`）用于剪影可以保留，但布局容器用 `weight`/`heightIn`，`WorkoutSession.kt:336` 底部按钮区用 `navigationBarsPadding()` 避免被手势条遮挡（当前未处理，静态判断）。

---

## 3. 「疾病忌口记录 + 误食提醒」交互设计

> 后端/纯函数已有 `core/DietaryGuard.kt`（`knownConditions()`、`recommendationsFor()`、`hits()`、`mergeTaboos()`、`reminderText()`），`core/HealthContent.kt` 已有 7 条疾病建议（E1–E7）。本节只定**交互与状态**，不复制医疗判断。

### 3.1 入口（解决 C4：入口太深、文案不一致）

- **主入口**：「我的」页在"健康建议"卡**之上**新增一张 `FsCard`，标题 `疾病与忌口`，副标题 `记录身体状况 → 自动生成忌口清单 → 饮食提醒`，右侧箭头。使用统一 `HealthAdvice` 语义色（danger 12% 底 + 图标），与首页健康建议卡（`Home.kt:179-196`）视觉同源。
- **次入口**：首页健康建议卡副标题改为 `饮食推荐 · 睡眠 · 疾病忌口`，点击后 Health 页顶部固定一个 `疾病与忌口` 快捷条，避免用户再回"我的"。
- **录入时机**：引导流程结束后的"可选补充"卡片（非强制步骤，不增加首启负担）。

### 3.2 信息架构（三屏，状态机）

```
[我的] → 疾病与忌口页 (ConditionScreen)
   ├─ 已记录状况：chips（可点进编辑/删除）
   ├─ 从疾病一键加入忌口：按 condition 调 DietaryGuard.recommendationsFor()
   ├─ 自定义忌口：输入框 + "添加"
   ├─ 忌口清单：每行 = 词 + 来源标签(疾病/自定义) + 删除(48dp)
   └─ 只读饮食建议卡：recommend/recommend + note + 免责
```

**状态流转（Compose）**：

```kotlin
// UI 状态：单一数据源，避免散落 remember
data class ConditionUiState(
    val conditions: List<String> = emptyList(),      // 已记录疾病
    val customTaboos: List<String> = emptyList(),    // 用户自填忌口
    val draftCondition: String = "",
    val draftTaboo: String = "",
    val pendingRemoval: String? = null,              // 二次确认
)

// 事件
sealed interface ConditionEvent {
    data class AddCondition(val name: String) : ConditionEvent
    data class RemoveCondition(val name: String) : ConditionEvent
    data class AddCustomTaboo(val word: String) : ConditionEvent
    data class RemoveTaboo(val word: String) : ConditionEvent
    data class ApplyPreset(val condition: String) : ConditionEvent // 一键加入疾病默认忌口
}

// ViewModel 侧纯派生（可直接复用现有 DietaryGuard）
val mergedTaboos: List<String>
    get() = DietaryGuard.mergeTaboos(uiState.customTaboos, uiState.conditions)
val recommendations: List<DietaryGuard.Recommendation>
    get() = uiState.conditions.map { DietaryGuard.recommendationsFor(it) }
```

**录入界面长什么样**：
1. `FsTopBar("疾病与忌口", onBack)`（复用 §2.3）。
2. 第一张卡 `我的身体状况`：`LazyRow` 常驻 7 个 `Pill`（`DietaryGuard.knownConditions()`），选中态用 primary + 勾选图标，"其它/不确定" → 自由文本 + 明确提示"只在本地保存，不上传"。
3. 第二张卡 `忌口清单`：分两组——`来自疾病（自动）`、`我自己加的`；每行右侧删除按钮 48dp（`Surface(Modifier.size(48.dp))`），删除弹 `AlertDialog` 二次确认，文案"不再提醒「腌」吗？已记录的高血压仍会给出饮食建议。"
4. 第三张卡 `给你的饮食参考`：按已选疾病折叠展开，每个含 `推荐吃`/`尽量少吃` 两列 + `note`，底部固定 `InfoBanner("一般科普，不替代医生诊疗；具体限额请遵医嘱。")`。
5. 底部 `PrimaryButton("完成", 52dp+)`，写回 ViewModel（工程侧落盘字段：建议 `conditions` / `customTaboos` 加进 `Profile` 或 AppData，需研发确认）。

### 3.3 误食提醒（解决"要提醒但不骚扰"）

**触发点**：`FoodScreen` 的两条录入路径——`FoodPicker → onPick`（`FoodScreen.kt:200-208`）与 `CustomFoodDialog → onAdd`（`213-219`）。两者在 `vm.addMeal(...)` **之前**插入拦截：

```kotlin
val hits = DietaryGuard.hits(foodName, mergedTaboos)
if (hits.isNotEmpty() && !reminderAlreadyShownToday(hits)) {
    pendingIntake = PendingIntake(food, grams, meal, hits) // 弹出确认，不先写入
} else {
    vm.addMeal(...) // 静默写入
}
```

**提醒形式（分层，不一律弹大窗）**：

| 层级 | 条件 | 形式 | 交互 |
|---|---|---|---|
| L1 强提醒 | 命中**疾病默认忌口**且当天该词未提醒过 | `AlertDialog` 弹窗，标题不用"警告/危险" | 三个等权按钮：`仍要记录` / `改份量`（回到数量对话框）/ `换一样`（回到食物选择）；`onDismissRequest` 视为"取消本次" |
| L2 轻提醒 | 命中**用户自定义忌口**，或当天同词已提醒过 | 顶部 `Snackbar`（复用 `App.kt:60` 的 `SnackbarHostState`）4s 自动消失 | 文案 `「腌」在你的忌口清单里，记下了。点这里查看/改`；可点开清单 |
| L3 不提醒 | 用户已点过"仍要记录"且同一天同一食物词再次录入 | 静默写入 | 只在该 meal 行加一个 `info` 小标记（非弹窗） |

**同一天不重复的实现（建议给研发）**：
```
key = "${todayIso()}|${hit.lowercase()}"
remember/DataStore 中维护 Set<String> shownReminderKeys；
L1 弹出即写入 key；跨天自动失效（按 todayIso 前缀过滤）；
"仍要记录" 额外写入 suppressKey（同食物词的 L2/L3 也跳过）。
```
纯函数边界：把 `shouldRemind(hits, shownKeys, suppressKeys, todayIso)` 做成 `DietaryGuard` 扩展，TDD 覆盖"同日同词只一次、跨天重置、多词命中取最高级"。

**文案（不吓人、不骚扰、可操作）**：

- 标题：`记之前，跟你确认一下`
- 正文：`「咸菜」在你的忌口清单里（来自高血压）。这顿已经记了也没关系，只是提醒你留意。`
- 三级按钮：`仍要记录` / `改份量` / `换一样`
- 轻提醒：`「奶茶」在忌口清单里，已经记下了。想调整可以随时改。`
- 底部小字：`只是提醒，不是禁止；具体饮食限制请遵医嘱。`

> 文案纪律：不用"警告/危险/千万别吃/你可能健康受损"；用"留意/确认/已经记下"；给退路（三选一）而不只给 OK。与 `DietaryGuard.reminderText()` 现有语气一致，可沿用其结构。

**组件结构清单（新增，均复用现有组件）**：
`ConditionScreen` → `FsTopBar` / `ConditionChips` / `TabooRow(48dp 删除)` / `PresetApplyRow` / `RecommendationCard` / `InfoBanner`；
`FoodReminderDialog`（基于 `AlertDialog`，三按钮 + 免责小字）；
`FoodReminderSnackbar`（`SnackbarHostState`，带 action）。

---

## 4. 建设性改进意见（7 条，每条：现状 → 改法 → 用户价值）

### 4.1 全局顶部安全区（Critical）
- **现状**：`MainActivity.kt:12` 开 edge-to-edge，但全项目无 `statusBarsPadding`；`Home.kt:83`、`HealthAdviceScreen.kt:56`、`WorkoutSession.kt:156`、`Onboarding.kt:153` 均用固定 10–14dp 顶边距 → 按钮贴状态栏（用户原话直接命中）。
- **改法**：按 §2 抽 `FsTopBar` + `windowInsetsPadding(WindowInsets.statusBars)`，返回键 48dp、左 16dp、bar 64dp，全部页面统一替换。
- **价值**：单手从顶部滑下不会误触返回/退出；不同刘海/挖孔机型不再"看运气"。

### 4.2 触控命中区统一到 48dp（High）
- **现状**：`FoodScreen.kt:160` 删除键仅 28dp；`WorkoutSession.kt:314` 44dp；`Components.kt:176-181,108-132` 的 Ghost/Pill 实际 24–30dp；`HealthAdviceScreen.kt:168-172`、`WorkoutSession.kt:380-393` 同类。
- **改法**：`Components.kt` 给 GhostButton/Pill/TexButton 加 `defaultMinSize(48.dp)`；删除/清空类按钮强制 48dp + 8dp 间隔；保留 `Components.kt:254` 已合规的 48dp StepButton 作样板。
- **价值**：饭后、手汗、地铁单手场景下"点得到"，减少误删与重复点。

### 4.3 疾病忌口从" buried 信息"变成可执行记录（High）
- **现状**：疾病内容只以静态文章存在（`HealthContent.kt:128-157`、`HealthAdviceScreen.kt:94-116`），用户无法记录"我有高血压"；入口在 `ProfileScreen.kt:316-330` 列表末尾且文案与首页不一致（`Home.kt:191`）。
- **改法**：按 §3 新增 `ConditionScreen` + 我的页独立入口卡；复用 `DietaryGuard.knownConditions/recommendationsFor/mergeTaboos` 生成个性化忌口与推荐。
- **价值**：从"读科普"变成"我的计划会提醒我"，直接兑现用户原话。

### 4.4 误食提醒分级，强提醒一天一次（High）
- **现状**：无提醒路径；`FoodScreen.kt:200-219` 的 `onPick/onAdd` 直接 `vm.addMeal`，静默落库。
- **改法**：在 addMeal 前插入 §3.3 拦截（L1 弹窗 / L2 Snackbar / L3 静默）+ `shownReminderKeys` 按 `todayIso|词` 去重。
- **价值**：真被提醒到，但同一句不会一天弹十次；用户有"仍要记录/改/换"的掌控感，不产生被规训的烦躁。

### 4.5 首页信息层级重排（Medium）
- **现状**：`Home.kt:117-149` 首屏大卡塞能量环+3 StatTile+长公式；真正行动入口训练卡在 `:153-169` 第 4 项；标题区 `:89-90` 叠 3 种字型。
- **改法**：首屏只保留"今日摄入/预算/剩余"三个数（公式收进 `InfoBanner` 可展开）；训练卡上移到第 2 项；标题区收敛为 `Caps(日期)` + `headlineLarge(今日)`，体重按钮移到右上角 48dp 图标+数值。
- **价值**：打开 App 3 秒内知道"今天该干什么"，而不是先读一段数学。

### 4.6 健康页免责与分类降噪（Medium）
- **现状**：`HealthAdviceScreen.kt:75-81` 与 `:118-124` 两次长免责，中间 5 分类 + 部位 Pill + 每卡 2–3 个 Tag（`:139-163`）→ 疾病条目 E1–E7 的要点被埋。
- **改法**：免责合并为顶部一条可折叠 `InfoBanner`（默认一行+「展开」）；每条 AdviceCard 固定"结论 / 少吃 / 推荐 / 一句依据"四行结构，证据 Tag 只保留 1 个；疾病条目优先显示用户已记录的状况（与 §4.3 联动，置顶）。
- **价值**：健康信息可读、可扫、可信；免责仍在但不喧宾夺主。

### 4.7 破坏性操作的防错与反馈（Medium）
- **现状**：`FoodScreen.kt:181` "清空今天"为裸 GhostButton 无二次确认；`FoodScreen.kt:160` 删除 28dp 无确认；`ProfileScreen.kt:353` 重置有确认但文案偏硬；`WorkoutSession.kt:447-452` 撤销仅文字无确认。
- **改法**：统一 `ConfirmDialog` 组件（标题问句+后果一句+`取消/确认`），删除/清空类先确认；执行后用 `Snackbar` 提供"撤销"（复用 `App.kt:60` 的 SnackbarHost），撤销窗口 4s。
- **价值**：减少"手滑清空一整天记录"的不可逆挫败，符合真人使用而非理想操作。

---

## 5. 质量门与验证清单（设计侧，交给测试/研发）

- [ ] 1440×3200 与 1080×2400 各截图一页：返回键中心距顶 ≥ 状态栏+8dp，标题不压状态栏。
- [ ] 用 `uiautomator` 或 Accessibility Scanner 扫：所有 `clickable` ≥48dp，文本对比度 ≥4.5:1。
- [ ] 真人路径：我的 → 疾病与忌口 → 添加"高血压" → 一键加入忌口 → 饮食页记"咸菜" → 弹窗 → 选"改份量" → 同日再记"咸菜" → 仅 Snackbar；次日重置为弹窗。
- [ ] 视觉审计：无假状态栏、无紫黑底/渐变按钮/玻璃发光；首屏 ≤3 种字型；主 CTA 在下 2/3。
- [ ] 以上为**规范与走查清单**，本次未改源码、未跑模拟器，故不声称已通过；由测试/研发按 DoD 验证。

---

## 6. 方法论对照（借鉴与偏离）

- **借鉴**：`app-ui-ux-best-practices` 的 register 五维推导（本文 §0，每个 dial 引源码）；`design-audit.md` 的分级（Critical/High/Medium）与首屏 ≤3 字型、对比度/触控硬底线；`anti-patterns.md` 的 "Touch target <44pt" 与 "no fake OS chrome"。
- **偏离**：skill 默认要求用户确认视觉方向 A/B/C 并生成 token/PRD——本次是**既有项目的走查与规范**，用户只要一份 md 且不给改源码，故进入 General Skill Mode，直接给唯一方向（沿用现有墨黑+薄荷 register），不新造色板、不强行 A/B/C、不写 `tokens.css`。
- **未做的实测**：README/architecture 是声明不是证据（项目 AGENTS.md），本文所有数值为基于源码与常见 density 的规范建议，真机 insets 以运行时为准。
