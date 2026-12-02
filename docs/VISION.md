# 视觉通道（给 AI 组织接上眼睛）

> 状态：**已上线**。任何 Agent（含子代理、各部门角色）都有 `see_image` 工具。

## 一、能力形态

| 层 | 实现 | 谁能用 |
|---|---|---|
| **工具**（主通道） | 插件 `@local/dsh-vision` 注册的 `see_image` | 所有 Agent，即喊即响应 |
| **模型路由** | profile 内 `llm-pi-ai` 的 `glm-4.6v-flash` 路由（显示名 **GLM-V4.6-Flash**） | 重启 DSH 后出现在模型列表，可当独立模型选 |
| **命令行兜底** | `tools/see.py` | 不依赖 DSH 进程，排查问题用 |

三者同一个模型（智谱 **GLM-4.6V-Flash**，免费）、同一把 key（DSH 凭据库 `llm-pi-ai/glm-4.6v-flash`）。

## 二、`see_image` 用法

```
see_image(
  images: ["fitness-app/org/fitness-revamp/design-shots/v8_plan.png"],
  question: "这个页面的层级和对齐有什么问题？"
)
```

- 路径相对**会话工作目录**（不是子目录），跨目录请写全 `fitness-app/...`
- 可一次传多张做对比
- `question` 省略则默认做设计评审

## 三、已验证

| 验证 | 结果 |
|---|---|
| 工具注册 | `cordis_inspect_query` Tool 列表出现 `see_image` ✅ |
| 主 Agent 调用 | 成功返回计划页评审 ✅ |
| **子代理调用** | `agent-1` 用 `see_image` 同批看两张图，输出具体评审（读到「1/2次」「52分钟·约206 kcal」「PROFILE」「68.0→62.9」）✅ |
| 视觉可靠性 | 曾准确指出我拍到的是**空白启动页**，OCR 复核一致 ✅ |

## 四、设计部的接入

- 新增岗位：**视觉评审员（`design/visual-reviewer`）**，契约含 5 条检查项与 5 条禁止项
- 评审基准：`org/design/aesthetic-rubric.md`（6 维度 0–2 分，总分 ≤6 不可交付）
- 派工信号：视觉评审 / 看图 / 截图评审 / 设计验收 / 好不好看 / UI 检查

## 五、必须知道的限制

1. **返回描述，不是像素**：视觉模型会看错。关键结论要用 `tools/ocr_check.py` 或像素统计复核。
2. **免费额度限流**：HTTP 429 常见；插件内置 4 次退避重试，仍失败就稍后重试。
3. **`max_tokens` 上限 1024**：智谱该系列超过会 400，插件已固定 1024，所以回答偏短。
4. **模型路由需重启**：`llm-pi-ai` 的 provider 在插件启动时注册，改配置后要重启 DSH 才进模型列表；
   不重启也能用 `see_image`，不影响能力。
5. **子代理选模型受限**：子代理只能继承父路由（报 `explicit selection is limited to the parent route`），
   所以「让子代理用视觉模型」要靠 `see_image` 工具，而不是给子代理换模型。
6. 不用于医疗、安全、财务等高风险判断。

## 六、截图纪律

用 `tools/snap_when_ready.py <输出> <期望文字>` 等界面真正渲染再拍。
直接 `screencap` 很容易拍到启动页——已经踩过一次，视觉模型当场指出「页面只有图标」。
