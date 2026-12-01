# 健身计划 App · 项目规则

## 接管方式

- 本项目由新部门体系接管：`需求分析师 → 总经办 → 部门主任 → 专家`。
- 新需求先出需求简报（显性/隐性/验收标准），再派工；单点修复可直接做。
- 跨部门方案或部门分歧走 `review-council`：最多 3 轮，第 3 轮仍不一致必须给 2–4 个选项由用户选。

## 共享事实包

- `org/fitness-revamp/context.md`：需求原话、代码事实、验收标准。
- `org/fitness-revamp/architecture.md`：架构师的改造方案（是计划，不等于已实现）。
- `docs/VERIFICATION.md`：历史验证记录。

## 交付门（DoD）

1. 单测：`$env:JAVA_HOME='F:\DevTools\jdk-17'; F:\DevTools\gradle-8.9\bin\gradle.bat :app:testDebugUnitTest --rerun-tasks --no-daemon` 全绿。
2. 构建：`:app:assembleDebug` 成功。
3. 模拟器手测：返回导航、首页二次确认、体重联动、同日训练累加、多机型不溢出。
4. 安全：离线、无网络权限、本地数据可清除、不记录敏感信息。
5. 文档与代码不一致时，以代码、测试输出、截图为准。

## 事实纪律

- README 与 architecture.md 是声明，不是证据；不得把“计划”说成“已完成”。
- 未验证的修复标「未验证」，不虚构通过。
- 改动前先读共享事实包，避免重复上一轮已经确认过的结论。
