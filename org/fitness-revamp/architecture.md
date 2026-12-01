# 健身计划 App 7 项改造 · 架构与实施方案

> 角色：研发部架构师 · 版本：v1（基于当前源码实读） · 日期：2026-11-30
> 工作范围：仅产出本方案，`org/fitness-revamp/architecture.md`；不改 App 源码。
> 事实来源：`context.md` + 实读 `ui/App.kt`、`ui/WorkoutSession.kt`、`ui/Home.kt`、`ui/Components.kt`、`ui/ProfileScreen.kt`、`ui/BodyModel.kt`、`ui/SegmentReport.kt`、`ui/Onboarding.kt`、`ui/ProgressScreen.kt`、`data/AppViewModel.kt`、`data/Store.kt`、`core/Planner.kt`、`core/CalorieMath.kt`、`core/WorkoutMath.kt`、`core/Feedback.kt`、`model/Models.kt`、`MainActivity.kt`、`app/build.gradle.kts` 及全部单测。

---

## 0. 结论摘要（给决策者）

1. **需求 3 的“训练记录被清空”不是数据层覆盖 bug，而是“会话未提交就丢失 + 提交后 UI 只显示本次”的复合问题。** 源码证据：`AppViewModel.saveWorkout()` 是 `workouts + record`（追加，`AppViewModel.kt:270`），`burnedOn()` 是 `filter{date}.sumOf{kcal}`（累加，`AppViewModel.kt:80`）；但 `WorkoutSessionScreen` 的所有进度（`doneMap`/`elapsed`/`cardioDone`）只存在 `remember` 内存态（`WorkoutSession.kt:55-60`），顶部 `X`（`:115`）和左上角返回键 `onExit()` 无任何确认，直接丢弃未提交会话；`WorkoutSummary` 只显示 `savedKcal`（本次会话，`:97-106`），用户会把“只看到 200+”误判为“之前 400+ 被覆盖”。**方向：加草稿持久化 + 退出二次确认/自动提交 + Summary 显示今日累计 + 本次可撤销。**

2. **需求 5 的体重联动是真 bug**：`effectiveProfile()` 把 `startWeightKg = p.startWeightKg` 原样返回（`AppViewModel.kt:58-63`），`logBody()` 只写 body log 不改 profile（`:243-257`），`Home.WeightDialog` 保存只调 `logBody`（`Home.kt:398-405`），而 `ProfileScreen` 目标卡显示 `profile.startWeightKg → profile.targetWeightKg`（`ProfileScreen.kt:86`）——起点永远停在初始值。

3. **需求 2 的有氧/差异化已有基础但太粗**：`Planner.cardioMinutes()` 只按 phase + focus 给 0–30 分钟（`Planner.kt:198-207`），与身高/体重/体脂/体能不直接相关；差异化主要来自经验、目标、器械、部位（`:137-165, :268-295`）。需要把人体测量学参数接入强度/容量。

4. **需求 4 的根因是“无导航栈 + 无 BackHandler”**：`App.kt:42-95` 用 `tab`/`session`/`bodyModel` 三个互斥 state 切换，子页面是全屏分支而非栈；`MainActivity` 未拦截返回，子页返回由系统直接 `finish()` 退出 App；返回键点击区 `Box(Modifier.size(40.dp))`（`WorkoutSession.kt:115`、`SegmentReport.kt:60`、`Onboarding.kt:158`、`BodyModel.kt:139`）均低于 48dp 可访问性下限。

5. **需求 1 的 3D 删除面已厘清**：入口 `Home.kt:174` 与 `ProgressScreen.kt:113` 的 `BodyModelEntry` + `App.kt:47/53-54/87/91`；模块 `Body3DView.kt`、`BodyModel.kt`、`SegmentReport.kt`、`core/Segmental.kt`；测试 `MorphSolverTest.kt`、`SegmentalTest.kt`、`BodyAssetTest.kt`；资源 `assets/model3d/*`。删完这些，Home 末尾条目需重排。

6. **落地顺序（依赖驱动）**：P0 数据/导航地基 → P1 需求 1+3+4（用户体感最强，彼此有耦合）→ P2 需求 5+2（共享 profile/energy 口径）→ P3 需求 6+7（依赖前述数据模型稳定）。每步验收见第 6 节。

---

## 1. 逐需求根因判断

### 需求 1 · 去掉 3D 身体模型
- **根因**：产品判断“没用”；技术上它是一个与主线（计划/饮食/训练）无数据耦合的独立分支，删除成本低但引用面必须清干净。
- **证据**：
  - 入口：`Home.kt:58/174`（`onOpenBodyModel` 参数 + `BodyModelEntry`）、`ProgressScreen.kt:39/113`（同）、`App.kt:47`（`bodyModel` state）、`:53-54`（全屏分支）、`:87/91`（回调）。
  - 模块：`BodyModel.kt`（`BodyModelEntry`/`BodyModelScreen`）、`Body3DView.kt`（含 `object MorphSolver`）、`SegmentReport.kt`、`core/Segmental.kt`。
  - 资产：`app/src/main/assets/model3d/{body_male,body_female}{,_normal}.jpg` + `body_male.bin`/`body_female.bin`（glob 实测）。
  - 单测：`src/test/.../data/MorphSolverTest.kt`（`:18` 读 `body_male.bin`）、`BodyAssetTest.kt`（`:16` 读 model3d 目录）、`core/SegmentalTest.kt`。
- **判断**：纯删除，无数据迁移；但**先做 P0 导航栈重构再删**可避免在旧 `App.kt` 分支上白改一次（依赖见第 6 节）。

### 需求 2 · 差异化训练计划（身高/体重/体脂→有氧+无氧）
- **根因**：不是“没有算法”，而是算法输入维度不足 + 有氧处方过于粗糙。
- **证据**：
  - `Planner.generate()` 已用 `profile.equipment/experience/goal/focus/weeklyDays` 和 `target.phase` 生成无氧（`Planner.kt:62-95, :137-165, :268-295`），同动作每周≤2次、孤立≤1次（`:282-284`）。
  - `cardioMinutes()` 仅 `when(phase)` 给 15/20/12/10/0 分钟，bonus 只看 `FocusArea.FULL|WAIST`，上限 30（`:198-207`）——**与身高/体重/体脂/体能完全无关**。
  - `EnergyTarget.bmr/tdee` 已用身高/体重/体脂（`CalorieMath.kt:68-85, :160-164`），但 `Planner` 拿到的只有 `phase`，丢失了精细数值。
  - `Profile` 有 `bodyFatPct/heightCm/startWeightKg/experience`，但 `currentWeightKg()` 取最新 log（`AppViewModel.kt:50-52`），`effectiveProfile()` 未把最新体重写回 `startWeightKg`（见需求 5）。
- **判断**：做“输入增强 + 处方分级”，不重写生成器；把能量密度与人体测量学映射为有氧时长/强度、组次微调，保持纯函数可测。

### 需求 3 · 训练记录 bug（重点）
- **判断结论：数据层没有覆盖；是“未提交会话丢失 + UI 感知误导”的复合问题。**
- **源码证据链**：
  1. `AppViewModel.saveWorkout()`（`AppViewModel.kt:259-271`）：`id = UUID` + `mutate { it.copy(workouts = it.workouts + record) }` → **追加，不覆盖**。
  2. `burnedOn(date)`（`AppViewModel.kt:80`）：`data.workouts.filter { it.date == date }.sumOf { it.kcal }` → **同日多笔累加**。
  3. `WorkoutSessionScreen.finish()`（`WorkoutSession.kt:84-95`）：按 `doneSets/totalSets` 比例、`timeFactor` 折算后 `saveWorkout` 一次，写 `savedKcal/savedMinutes` 内存变量。
  4. **丢失路径**：`remember { mutableStateMapOf() }` / `elapsed` / `cardioDone`（`WorkoutSession.kt:55-60`）只在内存；顶部 `Box(Modifier.size(40.dp).clickable { onExit() })`（`:115`）与系统返回（当前 `App.kt` 未拦截 → Activity finish）均**无确认**直接丢弃整个 session。用户“做了 400+ kcal 的量但没点底部完成，误触退出 → 记录为 0；重练只完成一部分 → 只记 200+”，与现象完全吻合。
  5. **感知路径**：`WorkoutSummary`（`WorkoutSession.kt:97-106, :327-368`）只显示 `savedKcal`（本次会话），不显示今日累计；`TrainingCard` 的 `done = vm.workoutsOn(today).isNotEmpty()`（`Home.kt:157`）只判“有无”，练两次也只显示“今日已完成”+“再练一次”，没有累计数字；`Review.daily` 的“训练”项只显示 `burnedKcal`（`Feedback.kt:107-112`），而 `burnedKcal = burnedOn()`（`AppViewModel.kt:125`）是累计——**两处口径不一致，用户更容易觉得“数字对不上=被覆盖”**。
- **结论**：不新增“覆盖”逻辑；新增“草稿 + 提交确认 + 累计展示 + 撤销误提交”。

### 需求 4 · 界面适配与返回导航
- **根因**：
  - `App.kt` 三个互斥 state 无栈结构，子页面返回靠回调 `session=null`，系统返回键直接退出（`WorkoutSession.kt:115` 的 `onExit` 是唯一“返回”手段，且是 40dp 的 X）。
  - `MainActivity.kt` 仅 `setContent { FitShapeApp() }`，无 `OnBackPressedDispatcher` 自定义；
  - 写死尺寸遍地（见第 5 节），且 `BodyModel.kt:160/169` 用 `weight(0.56f)/weight(0.44f)` 固定上下比例——短屏上滑杆区被挤压。
- **证据**：`App.kt:45-54`、`:83-93`；`WorkoutSession.kt:115`；`SegmentReport.kt:60`；`Onboarding.kt:158`；`BodyModel.kt:139`。

### 需求 5 · 体重可修改且目标联动
- **根因**：profile 的 `startWeightKg` 从不随 body log 更新，`targetWeightKg`/`targetBodyFatPct` 不会重算。
- **证据**：
  - `WeightDialog` 保存只调 `vm.logBody(...)`（`Home.kt:398-405`），而 `logBody`（`AppViewModel.kt:243-257`）只写 `data.logs`。
  - `effectiveProfile()`（`:58-63`）注释说“用最新体脂覆盖初始值”，但 `startWeightKg = p.startWeightKg` 显式保留初始值。
  - `recommendTarget(profile)`（`:157-162`）用 `profile.startWeightKg` 反推目标；`ProfileScreen` 保存时调它（`ProfileScreen.kt:272-273`），但首页改体重不会触发。
  - `ProfileScreen` 目标卡显示 `profile.startWeightKg → profile.targetWeightKg`（`:86`），因此永远显示初始体重。
- **判断**：真联动缺失。需定义“当前体重”为唯一事实源，目标按去脂体重守恒重算。

### 需求 6 · 补全“我的”选项（重点部位、可用器械）
- **根因**：不是 UI 没渲染全，而是**枚举清单本身不够全**，且 `equipment` 只作为过滤集合，`focus` 只影响孤立动作/提示。
- **证据**：
  - `ProfileScreen` 已用 `FocusArea.entries.chunked(2)`（`:206`）与 `Equipment.entries.chunked(3)`（`:232`）全量渲染。
  - 但 `FocusArea` 仅 7 项（`Models.kt:45-52`：瘦腿/瘦腰/瘦背/翘臀/直角肩/手臂线条/全身减脂），无“胸/腹核心/肩颈/小腿/臀腿/跟腱”等；`Equipment` 14 项（`:61-75`），无“史密斯架/蝴蝶机/坐姿划船/腿举/椭圆机/划船机”等常见器械。
  - `Planner.focusMuscles()`（`Planner.kt:237-258`）只为 7 个 focus 映射肌肉，`extraPatternFor()`（`:224-235`）只覆盖部分组合。
- **判断**：扩枚举 + 扩肌肉映射 + 扩器械池（`assets/data/exercises.json` 的动作需与新器械 id 对齐，否则过滤后候选为空）。

### 需求 7 · 健康人文关怀建议
- **根因**：当前只有冷冰冰的公式文案与免责声明（`Home.kt:176-183`、`ProfileScreen.kt:284-297`、`Feedback.kt` 全篇），无“局部瘦身饮食/免疫力/睡眠/失眠/忌口”的内容模块。
- **证据**：`Content.foods()` 提供食物库（`AppViewModel.kt:33`），但无按目标/症状检索的建议层；`CalorieMath` 有安全兜底（BMI<18.5、未成年人，`CalorieMath.kt:175-182`）可作为建议的安全边界。
- **判断**：新增纯静态/规则化内容模块（离线 JSON + 规则匹配），严格标注估算与非医疗承诺。

---

## 2. 数据结构 / 状态设计变更

### 2.1 总原则
- **单一事实源**：当前体重以最新 `BodyLog` 为准（`currentWeightKg()` 已有）；body log 变更必须触发 profile 派生字段与计划重算。
- **可逆优先**：所有“完成/删除”类操作提供撤销窗口（训练记录、误提交）。
- **纯函数内核**：新增计算全部放 `core/`，无 Android 依赖，单测覆盖；UI 只做状态呈现。

### 2.2 Model 变更（`model/Models.kt`）
1. **`Profile` 增字段，不改旧字段语义**（向后兼容）：
   - `startWeightKg` 保持“建档体重”语义（历史锚点，不随日常称重改）。
   - 新增 `currentWeightSource: WeightSource = LOG_OR_PROFILE`（枚举 `PROFILE_ONLY / LOG_OR_PROFILE`），供迁移期控制。
   - 不改 `targetWeightKg` 类型；目标联动通过**重算写入**而非展示层派生（见 2.4）。
2. **`BodyLog` 增可选字段**：`source: String = "manual"`（`manual`/`scale`/`onboarding`），不改必填性。
3. **新增 `WorkoutDraft`（@Serializable，落盘）** —— 需求 3 核心：
   ```
   WorkoutDraft(
     id: String,              // 固定 "today" 或按 date 唯一
     date: String,
     dayIndex: Int,
     title: String,
     doneSetsByExercise: Map<String, Int>,
     cardioDone: Boolean,
     elapsedSec: Long,
     startedAtEpochMs: Long,
     updatedAtEpochMs: Long,
   )
   ```
   存储于 `AppData.draft: WorkoutDraft?`（单草稿，同日只保留一个进行中训练；再次“开始今天计划”若已有草稿则提示“继续上次/重新开始”）。
4. **`WorkoutRecord` 增可选字段**：`source: String = "manual"`（`manual`/`recovered_draft`/`auto_saved`）、`dayIndex` 已有；**不需要 `dailyActivityBurn` 字段落在 record 上**（见 2.3）。
5. **`AppData` 增字段**（全部带默认值，`@Serializable` + `ignoreUnknownKeys=true` 保证旧存档可读）：
   - `draft: WorkoutDraft? = null`
   - `dailyActivity: DailyActivity? = null`（见 2.3）
   - `version: Int = 2`（迁移版本号；`Store.load()` 检测到旧版时补默认值并回写）
   - `undoableWorkoutIds: List<String> = emptyList()`（简单撤销栈，仅保留当日最近 1–3 笔）

### 2.3 要不要加 `dailyActivityBurn` 字段？
- **结论：加，但加在 `AppData.dailyActivity`（按日记录）而非 `Profile` 或 `WorkoutRecord`。**
- 形态：
  ```
  DailyActivity(
    date: String,
    sleepH: Double,        // 睡眠时长
    workStudyH: Double,    // 工作/学习（坐/站）
    choresH: Double,       // 家务
    leisureH: Double,      // 娱乐/屏幕/社交（非运动）
    activeMinutes: Int,    // 非计划性步行/通勤等（可由用户填步数换算）
    source: String = "user_input",  // user_input / estimate
  )
  ```
  用 `List<DailyActivity>` 按日存（与 meals/logs 一致），查询 `activityOn(date)`；默认由 `ActivityLevel` + 时长模板生成**占位估算**，用户可覆盖。
- **不再加 `EnergyTarget.dailyActivityBurn`**：`EnergyTarget` 是一次计算的产物（由 profile + 当前体重生成），活动消耗作为**当日变量**由 `DailyActivity` 提供，避免把“易变的日数据”塞进“目标快照”。
- `burnedOn()` 语义保持不变（仅训练净消耗）；新增 `activityBurnOn(date)` 与 `totalBurnOn(date) = burnedOn + activityBurnOn`。UI 两个数字分开展示。

### 2.4 体重目标联动规则（需求 5 的核心设计）
定义 `reconcileWeight(vm)`：每当 `logBody` 成功写入新体重（且变化 > 0.05kg）时：
1. `newWeight = 最新 BodyLog.weightKg`；
2. `bf = resolveBodyFat(profileWithLatestBf, newWeight).first`（沿用 `CalorieMath.resolveBodyFat`，`CalorieMath.kt:120-134`）；
3. `goalBf = profile.goal.bfMin + (profile.goal.bfMax - profile.goal.bfMin) * 0.45`（与 `recommendTarget` 口径一致，`AppViewModel.kt:159`）；
4. `newTargetWeight = CalorieMath.targetWeightForBodyFat(newWeight, bf, goalBf)`（`CalorieMath.kt:137-141`，去脂体重守恒）；
5. **写回** `profile.targetWeightKg = round1(newTargetWeight)`、`profile.targetBodyFatPct = goalBf`，并 `regeneratePlan()`；
6. `effectiveProfile()` 改为 `startWeightKg = currentWeightKg()`（不再保留初始锚点用于目标计算）；展示层“起始体重”用单独的 `createdAt` 初始值，与目标卡解耦。
- **约束**：目标体重允许为 0（未设置）时不自动写回，只在用户主动设置目标后才联动；BMI<18.5 时 `CalorieMath.target()` 已有安全兜底（`CalorieMath.kt:176-179`），联动不得绕过。
- **用户感知**：`WeightDialog` 保存后 Toast “目标已按新体重调整为 X kg”；`ProfileScreen` 目标卡改显示 `当前体重 → 目标体重`，另起一行小字“起始 X kg”。

### 2.5 导航栈（需求 4）
- **方案选型**：不引入 `navigation-compose` 新依赖（当前 build.gradle 无它，`app/build.gradle.kts:51-67`），用 Compose 状态栈 + BackHandler，成本低、可控。
- 在 `FitShapeApp` 内维护：
  ```
  sealed interface Route { data object Onboarding; data class Tab(val i:Int); data object Workout; data object BodyModel; data object SegmentReport }
  var backStack by remember { mutableStateOf(listOf<Route>(Route.Tab(0))) }
  fun push(r) / fun pop() / fun replaceRoot(r)
  ```
  - Tab 切换用 `replaceRoot(Tab(i))`（Tab 之间不互相入栈，符合主流 App 习惯）；
  - 进入子页（Workout/BodyModel/SegmentReport）`push`；子页返回 `pop`；
  - 系统返回键：`BackHandler` 统一在顶层按栈处理（见第 4 节）。
- **训练会话草稿与栈的关系**：`Workout` 出栈时按 2.2 草稿规则处理（自动保存 or 确认丢弃），不能简单 `pop`。

### 2.6 训练会话草稿的生命周期（需求 3）
- 进入 `WorkoutSessionScreen`：`vm.loadDraft()` → 有同日草稿则恢复 `doneMap/elapsed/cardioDone` 并提示“继续上次训练”，用户可选“重新开始”（清空草稿，但**不删已提交记录**）。
- 每次完成一组/有氧切换：`vm.saveDraft(draft.copy(...))`（节流 1–2s + `Lifecycle.Event.ON_STOP` 强制落盘）。
- 点顶部 X / 系统返回：`showExitConfirm = true`，三选一：**“保存并退出”（把当前进度按同口径折算成一条 WorkoutRecord，标记 source=auto_saved）+ “丢弃进度” + “继续训练”**。
- 点底部“完成训练”：`finish()` → `saveWorkout(source=manual)` → `clearDraft()` → 进入 Summary（显示今日累计 + 本次，见 2.7）。
- 进程被杀/崩溃：下次进入靠落盘草稿恢复，430 kcal 的量不再凭空消失。

### 2.7 Summary 与撤销
- `WorkoutSummary` 参数增 `todayTotalKcal`、`todayTotalMinutes`、`onUndo()`。
- 文案：“本次会话 **X** kcal · 今日累计 **Y** kcal（含本次）”；按钮“撤销本次记录”（`onUndo` 调 `vm.deleteWorkout(recordId)`，`undoableWorkoutIds` 保留最近 3 笔，7 天后清理）。
- `TrainingCard` 的 `done` 判断改为 `todayTotalKcal > 0` 并展示累计值，消除 UI 口径不一致。

---

## 3.「今日摄入对比日常活动消耗」计算口径（需求 3 附加）

### 3.1 核心口径：避免重复计算
- 现有 `TDEE = BMR × ActivityLevel.factor`（`CalorieMath.kt:85`），其中已包含“日常活动 + 计划训练之外”的活动量。
- 若再独立估算日常活动消耗并叠加到预算，会**双重计算**。
- **采用的口径**：
  1. `TDEE` 仍作为“维持热量”的基线（已含日常活动）。
  2. 日常活动分项只用于**展示与校核**：“日常活动消耗 ≈ TDEE − BMR − 训练净消耗 − 食物热效应(TEF)”，并给出分项占比。
  3. 预算公式保持 `budgetWithBurn(burned) = kcal + burned × 0.5`（`EnergyTarget.kt:43,47`），**不因日常活动额外增加额度**；日常活动的“挣回”已隐含在 TDEE 里。
  4. 用户若想“靠多走路挣回额度”，用 `stepBurn()` 的**增量步数**而非全天活动量：`额外额度 = (今日步数 − 基准步数) × KCAL_PER_KG_PER_STEP × 体重 × EXERCISE_CREDIT`。

### 3.2 BMR 各分项拆分（可落地估算）
把一天 24h 拆成 5 个互斥时段，用 MET 表估算，**总时长合计必须 = 24h**（睡眠按 7–9h 可由用户填）：

| 分项 | 建议 MET 常量 | 时长来源 | 估算公式 |
|---|---|---|---|
| 睡眠/基础 | 0.95（≈1.0×BMR） | `sleepH`（默认 8h，允许 6–10h） | `BMR/24 × sleepH × 0.95` |
| 工作/学习（坐） | 1.3（站 1.8） | `workStudyH`（默认 8h） | `MET × 3.5 × kg / 200 × 分钟` |
| 家务（打扫/做饭/洗衣） | 2.5–3.3（取 2.8） | `choresH`（默认 1.5h） | 同上 |
| 娱乐/屏幕/社交 | 1.3–1.5（取 1.4） | `leisureH`（默认 5.5h） | 同上（站立娱乐取 1.8） |
| 运动（计划训练） | 由动作 MET（`exercises.json`，CARDIO_MET=5.8，`WorkoutMath.kt:11`） | `WorkoutRecord.minutes` | `CalorieMath.netBurn(met, kg, min)`（`CalorieMath.kt:151-152`）净消耗，避免与 TDEE 重叠 |

- **校验式**：`Σ(睡眠/工作/家务/娱乐 MET 消耗) ≈ (TDEE − BMR − 训练净 − TEF)`，其中 `TEF ≈ 摄入 kcal × 0.10`（`EnergyTarget` 未显式算 TEF，用 10% 经验值）。
  - 偏差 > 15% 时 UI 标注“填表时长与活动系数不一致，以 TDEE 系数为准”，不覆盖预算。
- **常量落地位置**：新增 `core/ActivityMath.kt`（纯函数），常量参照 `CalorieMath.kt:45-54` 的 companion object 风格：
  ```
  const val MET_SLEEP=0.95, MET_WORK_SIT=1.3, MET_WORK_STAND=1.8,
        MET_CHORES=2.8, MET_LEISURE=1.4, TEF_RATIO=0.10, DEFAULT_SLEEP_H=8.0
  ```
- **用户交互**：首页能量卡下加“日常活动估算”折叠区，5 个时间输入（小时），自动补足到 24h（剩余归“其他/基础”）；显示“日常活动约 X kcal（其中训练 Y kcal）”，并标注“MET 估算 ±10–15%，非医疗建议”。
- **需求 3 验收口径**：训练记录累加 + 日常活动对比同时可见（今日摄入 vs 日常活动消耗 vs 训练净消耗），三数分列，不再混为一个“运动挣回”。

---

## 4. 安卓返回键在 Compose 中的正确处理

### 4.1 事实与官方机制
- 当前 `MainActivity` 只 `setContent`，未注册 `OnBackPressedDispatcher` 回调；Compose 子页面靠回调 `onExit`，**系统返回键不会被它拦截**（`WorkoutSession.kt:115` 的 X 不响应系统返回）。
- 官方 [`BackHandler`](https://developer.android.google.cn/guide/navigation/custom-back?hl=en)（`androidx.activity.compose.BackHandler`，已在 `activity-compose:1.9.3` 依赖中，`app/build.gradle.kts:53`）用法要点：
  - `BackHandler(enabled = true) { /* 处理返回 */ }`；**必须无条件调用**，用 `enabled` 控制开关，不要放进 `if` 分支（源码注释明确：条件调用会改变组合顺序，导致多个 handler 优先级不稳定）。
  - 多个 `BackHandler` 同时 enabled 时，**最后组合的那个优先响应**（`BackHandler.kt` 源码 Precedence 段）。
  - `onBack` 回调里**只更新状态**，不直接调用 Composable（Dialog 等由正文按状态渲染）。
- 参考开源实践：[`torlando-tech/columba` PR #457](https://github.com/torlando-tech/columba/pull/457) 在根 Tab 页用 `BackHandler` + `LaunchedEffect` 做“2 秒内二次返回退出”，核心模式：第一次返回设 flag + Toast，`LaunchedEffect(flag)` 延时 2s 自动复位，第二次在窗口内 `finish()`。该模式验证过“根页防误退”。

### 4.2 本项目的落地写法（伪代码）
```kotlin
@Composable
fun FitShapeApp(vm: AppViewModel = viewModel()) {
    val context = LocalContext.current
    var backStack by remember { mutableStateOf(listOf<Route>(Route.Tab(0))) }
    var showExitConfirm by remember { mutableStateOf(false) }
    var exitArmed by remember { mutableStateOf(false) }   // 首页二次确认
    val top = backStack.last()

    // 训练未完成草稿的退出确认（WorkoutSession 内部也用 BackHandler；此处为栈级兜底）
    BackHandler(enabled = !showExitConfirm) {
        when (top) {
            is Route.Tab -> {
                if (top.i == 0) { // 首页：二次确认退出
                    if (exitArmed) (context as? Activity)?.finish()
                    else { exitArmed = true; Toast.makeText(...).show() }
                } else backStack = listOf(Route.Tab(0)) // 非首页 Tab 回首页，不直接退出
            }
            is Route.Workout, is Route.BodyModel, is Route.SegmentReport -> {
                // 子页：返回上一级（pop），训练页由内部拦截先落草稿
                backStack = backStack.dropLast(1)
            }
            is Route.Onboarding -> { /* onboarding 内部步骤栈优先处理 */ }
        }
    }
    LaunchedEffect(exitArmed) {
        if (exitArmed) { delay(2000); exitArmed = false }
    }
    if (showExitConfirm) ExitConfirmDialog(...)  // 由状态驱动，不在 BackHandler 里调 Dialog
    // ... 按 top 渲染页面
}
```
- **训练页内部再放一个 `BackHandler(enabled = !finished && !showExitConfirm)`**（按官方优先级，后组合的优先），调 `vm.saveDraft()` + 弹三选一确认；退出确认弹窗打开时用 `enabled=false` 让顶层兜底不抢事件。
- **Onboarding 内部步骤**：已有 `back()`（`Onboarding.kt:158`），给它套一层本地 `BackHandler(enabled = step > 0)`，第一步再交给顶层。
- **左上角返回键点击区**：所有 `Box(Modifier.size(40.dp))` 改为 `Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)` + `minimumInteractiveComponentSize`（Material3），并加 `semantics { contentDescription = "返回" }`。

### 4.3 二次确认退出的实现要点
1. **只在首页（根 Tab 0）启用“二次返回退出”**；其他 Tab 第一次返回回首页（避免用户误以为 App 退出）。
2. `exitArmed` 用 `remember` 保存，`LaunchedEffect(exitArmed)` 内 `delay(2000)` 自动复位；切离首页时 `exitArmed=false`。
3. 确认方式二选一：**Toast（轻量，推荐）** 或 `AlertDialog`；本方案首页用 Toast（与 columba 一致），训练草稿用 Dialog（需要用户决策）。
4. **不要**在 `BackHandler` 回调里直接 `finish()` 之外的副作用（不写库、不弹 Composable）；训练草稿落盘放回调内是允许的（非 UI 副作用），但建议先更新状态再在 `LaunchedEffect` 落盘。
5. 手势返回与实体返回键都走同一 `OnBackPressedDispatcher`，无需分别处理；但若接入 `navigation-compose` 则不要混用两个 BackHandler 抢事件。

---

## 5. 界面自适应：写死尺寸清单与修复方案

### 5.1 实测清单（`grep '\.height(\d+\.dp)|\.width(\d+\.dp)|\.size(\d+\.dp)'`，共 208 处，挑高风险项）
| 文件 | 位置 | 写死值 | 风险 | 修复方案 |
|---|---|---|---|---|
| `Components.kt` | `:272` | `EnergyRing size = 208.dp` | 小屏（320dp 宽）环形+3 个 StatTile 溢出 | `size = min(208.dp, LocalConfiguration.screenWidthDp.dp - 64.dp)`；或 `Modifier.fillMaxWidth(0.7f).aspectRatio(1f)` |
| `Components.kt` | `:160` | `PrimaryButton height(52.dp)` | 可保留（按钮最小触控高度），但建议 `heightIn(min=52.dp)` 允许长文案增高 | `defaultMinSize(minHeight=52.dp)` |
| `Components.kt` | `:341` | `MiniRing size(64.dp)` | 低风险 | `sizeIn(min=64.dp)` |
| `Components.kt` | `:254` | `StepButton size(40.dp)` | 触控区偏小 | `sizeIn(min=48.dp)` |
| `Home.kt` | `:225` | `Box width(52.dp).height(52.dp)` | 低风险（装饰） | 可保留 |
| `Home.kt` | `:309` | `Box width(6.dp).height(6.dp)` | 低风险（圆点） | 可保留 |
| `WorkoutSession.kt` | `:115` | `Box size(40.dp)` **返回键** | **触控太小，误触/难点** | `sizeIn(min=48.dp)` + `minimumInteractiveComponentSize` |
| `WorkoutSession.kt` | `:194` | `Surface size(46.dp)` 组数按钮 | 略低于 48dp | `sizeIn(min=48.dp)` |
| `WorkoutSession.kt` | `:270` | `Surface size(44.dp)` 有氧勾选 | 同上 | `sizeIn(min=48.dp)` |
| `SegmentReport.kt` | `:60` | `Box size(40.dp)` 返回键 | 同上 | `sizeIn(min=48.dp)` |
| `BodyModel.kt` | `:139` | `Box size(40.dp)` 返回键 | 同上（模块将删） | 删除模块后消失 |
| `Onboarding.kt` | `:158` | `Box size(38.dp)` 返回键 | 同上 | `sizeIn(min=48.dp)` |
| `Onboarding.kt` | `:278,:350,:474,:512,:671` | `height(150/132/132/56/118).dp` | 小屏高宽比下内容重叠/截断 | 改 `heightIn(min=...)` + `wrapContentHeight()`；性别卡 `:350` 改为 `aspectRatio(0.9f).heightIn(min=110.dp,max=160.dp)` |
| `ProfileScreen.kt` | `:78` | `height(112.dp).width(74.dp)` 剪影 | 低风险但比例固定 | `heightIn(min=96.dp,max=128.dp).aspectRatio(74f/112f)` |
| `ProfileScreen.kt` | `:132,:143` | `width(104.dp)` + `height(84.dp)` 目标卡 | 横屏/折叠屏卡片过窄 | `widthIn(min=96.dp,max=140.dp)` + `heightIn(min=80.dp)` |
| `ProgressScreen.kt` | `:99,:128,:208` | `height(150/110/110).dp` 图表 | 固定高度在长屏留白、短屏挤压 | `heightIn(min=110.dp,max=180.dp).fillMaxWidth().aspectRatio(2.2f)` 或 `weight` |
| `ProgressScreen.kt` | `:232,:237` | `width(48/80).dp` 图例 | 低风险 | 可保留 |
| `FoodScreen.kt` | `:126,:160` | `size(32/28).dp` 添加/删除 | 触控偏小 | `sizeIn(min=48.dp)`，图标仍 18dp |
| `BodyModel.kt` | `:160,:169` | `weight(0.56f)/weight(0.44f)` | 固定上下比例，短屏滑杆被挤压 | 模块删除，无需修复；若保留则改 `weight(1f, fill=false)` + `heightIn(min=...)` |

### 5.2 通用自适应规则（写入后续 UI 规范）
1. **交互控件**最小触控区 48dp（`sizeIn(minWidth=48.dp,minHeight=48.dp)`），图标可小但点击区不小。
2. **容器高度**用 `heightIn(min/max)` + `wrapContentHeight()` 替代 `height(dp)`；内容多时允许滚动（`verticalScroll`）。
3. **比例类**（剪影/图表/环形）用 `aspectRatio` + `fillMaxWidth`，让宽高随屏宽联动。
4. **宽屏/折叠屏**：用 `BoxWithConstraints` 或 `LocalWindowInfo` 读 `windowSizeClass` 决定单列/双列；优先 `LazyColumn`/`LazyRow` 而非固定 `Row`。
5. **删除 3D 后的 Home 重排**：移除 `item { BodyModelEntry }`（`Home.kt:174`）后，把“健康人文建议”卡片（需求 7）插入到该位置，保持列表节奏；底部免责声明文案（`Home.kt:176-183`）合并进新卡片，避免空尾。
6. **Edge-to-edge**：`MainActivity` 已 `enableEdgeToEdge()`（`MainActivity.kt:12`），`Scaffold` 的 `padding` 已用（`App.kt:81`），子页面（Workout/SegmentReport/BodyModel）需补 `WindowInsets.systemBars.asPaddingValues()`，否则状态栏遮挡。

---

## 6. 落地顺序与验收标准（依赖 + 并行）

### 6.1 阶段与依赖图
```
P0 地基（串行）
 ├─ P0-A 数据迁移与模型扩展（AppData.version=2、WorkoutDraft、DailyActivity、撤销栈）
 ├─ P0-B 导航栈 + BackHandler 统一返回（依赖 P0-A 的 Route 定义；与 P0-A 可并行写，合并测）
 └─ P0-C core 层新增 ActivityMath + 体重联动纯函数（依赖 P0-A 字段；可与 P0-B 并行）

P1 用户体感（依赖 P0）
 ├─ P1-1 需求 3：草稿持久化 + 退出确认 + Summary 累计/撤销（依赖 P0-A draft + P0-B 返回栈）
 ├─ P1-2 需求 1：删除 3D 模块/入口/资源/测试（依赖 P0-B 导航栈；与 P1-1 可并行，合并于 App.kt 冲突处）
 └─ P1-3 需求 4：自适应尺寸 + 48dp 触控区 + 首页二次确认（依赖 P0-B；与 P1-1/P1-2 可并行）

P2 数据与计划（依赖 P0-C，可与 P1 后期并行）
 ├─ P2-1 需求 5：体重联动（logBody→reconcileWeight→regeneratePlan；依赖 P0-C）
 └─ P2-2 需求 2：Planner 差异化 + 有氧分级（依赖 P0-C 的精细能量值；与 P2-1 共享 profile 口径，需协调合并）
     └─ P2-3 日常活动展示 UI（依赖 P0-C ActivityMath + P1-1 的累计口径）

P3 内容与补全（依赖 P0/P1 稳定）
 ├─ P3-1 需求 6：扩 FocusArea/Equipment 枚举 + 动作库映射（依赖 P2-2 的 Planner 肌肉映射）
 └─ P3-2 需求 7：健康人文建议模块（依赖 P3-1 的内容结构；可先出静态 JSON）
```

### 6.2 每步验收标准（DoD）
| 阶段 | 验收标准 |
|---|---|
| **P0-A** | 旧存档（version=1）加载不崩、自动补默认值并回写；`AppDataTest` 覆盖；编译通过。 |
| **P0-B** | 子页（Workout/BodyModel/SegmentReport）系统返回键回到上一级而非退出；首页第一次返回 Toast、2s 内第二次退出；非首页 Tab 返回回首页；无 BackHandler 条件调用。 |
| **P0-C** | `ActivityMath` 纯函数单测：五分项时长合计 24h、MET 公式与 `CalorieMath.netBurn` 一致；体重联动 `reconcileWeight` 单测：改体重后 targetWeight 按去脂守恒重算、BMI<18.5 不触发减脂。 |
| **P1-1** | 单测：`saveWorkout` 同日两笔 → `burnedOn` = 两者之和；草稿 save/load/clear 往返一致。模拟器：完成 5 组后点 X → 弹三选一；选“保存并退出”后今日累计包含该笔；重进同日训练提示“继续上次”；Summary 显示“本次 + 今日累计”；“撤销本次”后累计回滚。 |
| **P1-2** | `grep` 全仓无 `BodyModel/Body3D/MorphSolver/Segmental/model3d` 残留（含 `Home.kt:174`、`ProgressScreen.kt:113`、`App.kt:47/53-54/87/91`）；`assets/model3d/` 删除；相关 3 个测试文件删除；`:app:testDebugUnitTest` 全绿；Home 列表无空尾。 |
| **P1-3** | 模拟器切 1440×3200 与 720×1280（或 emulator 改分辨率）无横向溢出；所有返回键点击区 ≥48dp；Onboarding 性别卡/图表不重叠；首页二次返回退出按 P0-B 工作。 |
| **P2-1** | `WeightDialog` 改体重保存后：首页“距离目标”、Profile 目标卡、Home 能量环的 target 三处一致；`recommendTarget` 用新体重；单测覆盖。 |
| **P2-2** | 单测：同身高不同体重/体脂生成的有氧分钟数或强度不同；CUT/RECOMP 都有有氧+无氧；BULK 有氧=0 仍有无氧；器械过滤后候选不为空（含 `_test` 固定 seed）。 |
| **P2-3** | 首页能量卡显示三数：今日摄入 / 日常活动消耗 / 训练净消耗；五分项时长合计 24h 校验；口径文案标注“非医疗建议 ±10–15%”。 |
| **P3-1** | `FocusArea` 新增≥5 项、`Equipment` 新增≥6 项；`Planner.focusMuscles()`、`extraPatternFor()` 覆盖新项；动作库含新器械 id，生成的计划不出现“无可用动作”日。 |
| **P3-2** | 建议含“局部瘦身吃什么/不吃/做什么”“免疫力”“22:00–23:00 入睡/7–9h”“失眠应对”“常见疾病忌口”；每条有出处标注、估算标识、无治愈承诺；单测校验文案含免责声明。 |
| **全局** | `$env:JAVA_HOME='F:\DevTools\jdk-17'; F:\DevTools\gradle-8.9\bin\gradle.bat :app:testDebugUnitTest :app:assembleDebug --no-daemon` 全绿；adb 安装到 emulator-5554 手测上述路径。 |

---

## 7. 风险识别与对策（至少 3 个会导致返工的具体风险）

### 风险 1 · 草稿持久化与导航栈耦合导致“保存/退出”语义反复返工（高）
- **场景**：P0-B 做返回栈时若只做 `pop`，P1-1 的训练草稿确认就无法插入；反过来若训练页和顶层都注册 `BackHandler`，按官方“后组合优先”规则会抢事件，出现“点返回直接丢草稿退出”。
- **对策**：P0-B 阶段就定义 `Workout` 出栈必须经过 `vm.finalizeDraft()` 钩子（返回 `Keep/Discard/Commit` 决策）；训练页内部 `BackHandler(enabled = !showExitConfirm)`，弹窗打开时禁用；顶层兜底 `BackHandler(enabled = !showExitConfirm && !trainingActive)`。合并前写一个“两个 BackHandler 优先级”的仪器化手测用例。**依赖顺序硬约束：P1-1 必须在 P0-B 合入后再开。**

### 风险 2 · 体重联动重算目标触发计划全量重生成，导致用户历史计划/训练记录被“重置”错觉（高）
- **场景**：`updateProfile()` 当前实现是 `mutate{copy(profile)}` + `regeneratePlan()`（`AppViewModel.kt:201-204`），`regeneratePlan()` 用 `System.currentTimeMillis()` 作 seed（`AppViewModel.kt:197`）→ 每次改体重计划完全不同；用户会觉得“目标一改计划全乱了”，进而投诉“和训练记录清空一样”。
- **对策**：(a) 改体重只重算 `targetWeightKg`/`targetBodyFatPct` 与能量目标，**保留 plan 结构**，只微调强度标注；(b) 若必须重生成，用固定 seed（`profile.createdAt`）保持动作可复现；(c) `WorkoutRecord` 与 `PlanDay.index` 解耦（记录已存 title/index，重生成不影响历史打卡）；(d) 单测断言“logBody 前后 workouts/meals 数量不变”。**这是最容易被误判成需求 3 复发的地方，必须在 P2-1 前对齐。**

### 风险 3 · 日常活动消耗与 TDEE 双重计算，导致预算虚高、减脂方案失效（中高）
- **场景**：若把新算出的“日常活动 600 kcal”直接加到 `budgetWithBurn()`，等于在 `TDEE = BMR × 1.4`（已含活动）之上再加一次，预算虚高 600 kcal；用户按此吃到超量还不自知。
- **对策**：严格执行第 3.1 节口径——日常活动只做展示/校核，不进预算；预算只加“训练净消耗 × 0.5”和“增量步数 × 0.5”；`Review.daily` 的 `budget` 继续用 `target.budgetWithBurn(burned)`（`Feedback.kt:38`）。单测断言“填入日常活动后预算不变”。**若产品坚持要“活动挣回额度”，单独写 `incrementalStepCredit`，不要动 `budgetWithBurn`。**

### 风险 4 · 删除 3D 模块漏掉测试/资源引用，构建产物带残留或测试红（中）
- **场景**：`MorphSolverTest.kt:18` 直接读 `src/main/assets/model3d/body_male.bin`，`BodyAssetTest.kt:16` 读 model3d 目录；只删 UI 文件（`Body3DView.kt`/`BodyModel.kt`/`SegmentReport.kt`）不删测试与资源 → `:app:testDebugUnitTest` 红；`Segmental.kt` 若无其他引用可删，但 `SegmentReport.kt` 依赖它，删顺序错会编译失败。
- **对策**：按“测试 → UI → core → 资源 → 入口”逆依赖顺序删；删除后跑 `grep -rn "BodyModel\|Body3D\|MorphSolver\|Segmental\|model3d"` 必须 0 命中（build/ 目录除外）；再跑完整构建命令。**注意 `BodySilhouette`（`Components.kt:387`）是目标身材剪影，与 3D 无关，务必保留**（`ProfileScreen.kt:76/141`、`Onboarding.kt:671` 依赖）。

### 风险 5 · 扩器械/部位枚举后动作库候选为空，生成“空计划”（中）
- **场景**：`Planner.isUsable()`（`Planner.kt:263-266`）要求动作器械全部属于 `allowed`；若新增器械 id（如 `smith_machine`）但 `assets/data/exercises.json` 没有对应动作，或用户只勾选了新器械，某 pattern 会 `cands.isEmpty()`（`Planner.kt:281`）→ 该 slot 跳过 → 当天动作数不足/全空。
- **对策**：(a) 每个新器械至少配 2 个动作入库；(b) `Planner.generate()` 末尾加兜底：`if (chosen.isEmpty())` 用徒手动作填充；(c) `ProfileScreen` 保存前校验“至少选中 1 种可用器械”，空则提示；(d) 单测遍历所有器械组合断言每天 exercises 非空。**扩枚举与改动作库必须同一 PR，否则必返工。**

### 风险 6 · 二次确认退出与训练草稿确认叠加，出现“按一次返回弹两个窗”（中）
- **场景**：首页 `exitArmed` Toast 与训练页 `showExitConfirm` Dialog 若状态未互斥，从训练页返回时可能先 `pop` 到首页又把 `exitArmed` 置位，导致意外退出。
- **对策**：`exitArmed` 只在 `Route.Tab(0)` 且 `backStack.size==1` 时允许置位；任何 `push/pop` 操作统一 `exitArmed=false`；加仪器化用例“训练中连按两次返回不应退出 App”。

---

## 8. 调研来源与偏离说明（按全局规则）

| 来源 | 借鉴 | 偏离及原因 |
|---|---|---|
| [Android 官方“提供自定义返回导航”](https://developer.android.google.cn/guide/navigation/custom-back?hl=en) | `BackHandler(enabled)` 无条件调用、多 handler 后组合优先、`onBack` 只改状态 | 未引入 Navigation Compose：本项目仅 5 个 Tab + 3 个子页，状态栈更轻，避免新依赖与迁移成本 |
| [androidx BackHandler.kt 源码](https://raw.githubusercontent.com/androidx/androidx/androidx-main/activity/activity-compose/src/main/java/androidx/activity/compose/BackHandler.kt) | `enabled` 随生命周期自动开关、`SideEffect` 更新回调、优先级规则 | 本项目无 `NavigationEventDispatcherOwner`，直接用 `activity-compose:1.9.3` 自带的 `LocalOnBackPressedDispatcherOwner` 通路即可 |
| [torlando-tech/columba PR #457](https://github.com/torlando-tech/columba/pull/457)（根 Tab 二次返回退出） | `LaunchedEffect` 2s 自动复位 `exitArmed`、仅根页启用 | 我们增加“非首页 Tab 返回回首页”和“训练页草稿确认优先级”，比纯二次退出多一层导航语义 |
| [olshevski/compose-navigation-reimagined](https://github.com/olshevski/compose-navigation-reimagined) | 栈式路由 + 独立 backstack 的设计思想 | 未采用该库：引入第三方导航会与现有 `remember` state 大改冲突，收益不抵风险 |

> 说明：所有 MET/BMR 常量沿用项目现有 [`docs/RESEARCH.md`](../../docs/RESEARCH.md)（若不存在则以 `CalorieMath.kt:60-65` 注释为准）的 Mifflin-St Jeor / Katch-McArdle / ACSM MET 口径；新增的 0.95/1.3/2.8/1.4 为通用 MET 表经验值，属估算，已在 UI 文案标注。未核实/无出处的内容（如具体食物的“提高免疫力”功效）不得写成医疗结论。

---

## 9. 交付物边界
- 本文档是唯一交付物；**未修改任何 App 源代码**。
- 实施时需按第 6 节 PR 拆分，每 PR 独立可构建、可回滚；合并顺序即依赖顺序，标记“可并行”的 PR 合并前需解决 `App.kt`/`Models.kt`/`Planner.kt` 三处冲突热点。
