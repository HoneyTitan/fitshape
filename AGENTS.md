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
4. 安全：用户数据仅存本机、不上传；网络权限（`INTERNET` + `REQUEST_INSTALL_PACKAGES`）**只用于应用内更新**，不得引入统计/广告/账号；本地数据可清除。
5. 文档与代码不一致时，以代码、测试输出、截图为准。

## 发布

- 发布与版本号由 **总经办 · 发布员（`general/publisher`）** 负责：契约用
  `org.mjs prompt general/publisher --task "…"` 渲染。
- 版本号、凭证处理、发布验收、发错回滚：一律按 [`docs/RELEASE-POLICY.md`](docs/RELEASE-POLICY.md) 执行。
- 硬规则：`versionCode` 严格递增且与 `manifest.json` 一致；PAT 不回显、不提交、不写日志；
  发布后必须亲自验证用户端能收到更新；改仓库可见性必须由用户决定。

## 事实纪律

- README 与 architecture.md 是声明，不是证据；不得把“计划”说成“已完成”。
- 未验证的修复标「未验证」，不虚构通过。
- 改动前先读共享事实包，避免重复上一轮已经确认过的结论。
