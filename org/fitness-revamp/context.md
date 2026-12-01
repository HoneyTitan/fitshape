# 健身计划 App 改造 · 共享事实包

## 项目
路径：`C:\Users\Administrator\Documents\deepseek-harness\default-workspace\fitness-app`
Kotlin 2.0.21 / Jetpack Compose / AGP 8.7.3 / JDK 17 (`F:\DevTools\jdk-17`) / SDK 35 / Kotlin 单测。
构建：`$env:JAVA_HOME='F:\DevTools\jdk-17'; F:\DevTools\gradle-8.9\bin\gradle.bat :app:testDebugUnitTest :app:assembleDebug --no-daemon`
模拟器：`F:\DevTools\Android\platform-tools\adb.exe`，emulator-5554（1440×3200, API 35）。

## 用户 7 项需求（原话要点）
1. **去掉 3D 身体模型**：没用，删除模块与入口。
2. **差异化训练计划**：按身高/体重/体脂制定不同、合理、符合需求的计划，包含有氧+无氧。
3. **训练记录 bug**：误点「完成计划」后又「开始今天计划」，之前的锻炼记录被清空——今天实际消耗了 400+ kcal，重练后只计 200+ kcal。
   **要求**：同一天重复训练要累加，不能覆盖；「今日摄入」还要对比**日常活动消耗**（上班/学习/睡眠/娱乐的估算 kcal），而不只是训练消耗。
4. **界面适配与返回导航**：
   - 自动适配不同机型高宽比，不要写死高度/比例；
   - 左上角返回键太小、难点；
   - 子页面点返回直接退出 App（应返回上一级）；
   - 首页按返回要二次确认退出。
   参考优秀 App 的人性化交互。
5. **体重可修改且联动**：首页可改体重，但「我的」页展示的目标不变。要修复数据联动，围绕真实用户习惯。
6. **补全「我的」选项**：重点部位、可用器械要全。
7. **健康人文关怀建议**：想瘦某部位该吃什么/不吃什么/做什么运动；提高免疫力；合理睡眠时段；失眠怎么办；疾病忌口。
   目标：安全、健康、高情绪价值、富有人文关怀。

## 关键代码事实（已读源码）
- `ui/App.kt`：顶层 `FitShapeApp` 用 `tab`/`session`/`bodyModel` 三个 state 切换；子页面 `session`、`bodyModel` 是全屏分支，**没有返回栈**；未处理系统返回键。
- `ui/Home.kt`：`HomeScreen` 有 `WeightDialog` 改体重，调 `vm.logBody()` 只写 body log；`target()` 用 `effectiveProfile()`，其 `startWeightKg` 仍是初始值 → 目标不联动。
- `ui/WorkoutSession.kt`：`finish()` 调 `vm.saveWorkout()` 新增一条 `WorkoutRecord`；`savedKcal`/`savedMinutes` 只是本会话变量。`burnedOn(date)` 累加当日所有 workouts，所以重复训练其实是累加的——**疑似用户感知的 bug 另有根因**（需核实：是否 `logBody` 或 UI 只显示最后一次/重开页面状态丢失）。
- `model/Models.kt`：`Profile`(startWeightKg/targetWeightKg)、`BodyLog`、`WorkoutRecord`、`PlanDay`、`AppData`。`FocusArea` 7 项、`Equipment` 14 项、`GoalBody` 8 项。
- `core/Planner.kt`：已含 cardio 逻辑，`cardioMinutes()` 按 phase/focus 给 0–30 分钟；器械严格过滤。
- `core/CalorieMath.kt`：`EnergyTarget.bmr/tdee/kcal/deficit`；`budgetWithBurn(burned)` 只把训练消耗按 50% 计入预算；无日常活动分项估算。
- `data/AppViewModel.kt`：`updateProfile()` 保存并 regenerate；`logBody()` 合并当天 log；`recommendTarget()` 用 startWeightKg。
- `ui/ProfileScreen.kt`：目标卡显示 `profile.startWeightKg → profile.targetWeightKg`；器械/部位已用枚举全量渲染，但枚举项可能不够全。
- `ui/Components.kt`：公共卡片/按钮/输入等（646 行）。
- 资源：`res/values/strings.xml` app_name=健身计划；图标已换。

## 验收标准
- 单测全绿，新增测试覆盖：体重修改联动、同日训练累加、日常活动消耗估算、计划差异化（有氧无氧）。
- 模拟器实测：返回导航、首页二次确认、体重修改后各页目标一致、不同机型比例不溢出。
- 3D 模块相关文件/入口/资源移除干净，编译无残留引用。

## 2026-12-01 新部门接管体检（只读）

- 单测：`:app:testDebugUnitTest --rerun-tasks --no-daemon` → BUILD SUCCESSFUL（57s，22 tasks executed）。
- 静态核对：`Body3D/BodyModel/MorphSolver/Segmental/model3d` 在 `app/src` 中 0 命中（3D 已移除）。
- 已存在实现：`WorkoutDraft`、`DailyActivity`、`BackHandler`、`loadDraft/saveDraft`、`undoableWorkoutIds`、`core/WeightReconciler.kt`、`core/PlanScaler.kt`、`DailyBurn.kt`。
- 枚举规模：`FocusArea` 13 项、`Equipment` 23 项。
- 待核实：模拟器手测返回导航/二次退出/体重联动/同日训练累加/多机型适配；`deleteWorkout` 未按该名出现，撤销实现需定位。
- 结论：README 的多数声明有代码支撑；剩余不足需以运行时测试和用户当前体感为准，不能只信文档。
- 建议内容有出处、标注估算、无医疗承诺。
