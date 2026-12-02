# 视觉通道（让主模型能「看图」）

主模型是纯文本的，看不到像素。这里记录给主模型补「眼睛」的两条通道。

## 一、当前可用的通道：`tools/see.py`

```powershell
# 设计评审（默认提示词）
python tools/see.py org/fitness-revamp/design-shots/v8_plan.png

# 自定义问题
python tools/see.py 图.png --q "这个按钮颜色和背景对比够吗？"

# 多图对比
python tools/see.py a.png b.png --q "对比这两版的间距和对齐"
```

- 模型：智谱 **GLM-4.6V-Flash**（免费），失败自动降级到 `glm-4v-flash`
- key：优先读 DSH 凭据库 `~/.dsh/.credentials.yaml` 的 `llm-pi-ai/glm-4.6v-flash`，
  读不到才退回桌面明文文件 → 桌面那个 `GLM-V4.6-Flash.txt` 可以删
- 免费额度高峰会 429，脚本已内置退避重试

**已验证它确实在看图**，不是瞎编：

| 验证 | 结果 |
|---|---|
| 身材剪影截图 | 正确说出「四肢有粗细变化、不是棍子」「三个剪影区别明显」「体脂 8-11%」 |
| 误拍的空白页 | 正确指出「页面只有图标、过空、没有文字内容」——和本地 OCR 结果一致（只有状态栏两个字） |
| 真实计划页 | 正确读出「上肢A/下肢A、5 个动作、52 分钟、3×12、今天状态」并给出对齐/间距问题 |

## 二、已配置但需重启生效的通道：DSH 原生视觉路由

在 `~/.dsh/profiles/desktop/cordis.patch.yml` 加了 `llm-pi-ai` 路由：

```yaml
- id: llm-pi-ai
  name: "@deepseek-ai/dsh-llm-pi-ai"
  config:
    providers:
      glm-4.6v-flash:
        displayName: GLM-V4.6-Flash
        api: openai-completions
        baseURL: https://open.bigmodel.cn/api/paas/v4
        models:
          - id: glm-4.6v-flash
            name: GLM-4.6V-Flash
            input: [text, image]     # 关键：声明能吃图片
            contextWindow: 65536
            maxTokens: 4096
```

凭据存于 `~/.dsh/.credentials.yaml`（`kind: api-key`，不进项目、不进 git）。

**现状与限制**：

1. LLM 路由在插件启动时注册，**需要重启 DSH 应用**后才会出现在模型列表里。
2. 子代理显式选模型受策略限制（报 `explicit selection is limited to the parent route`），
   所以即使路由注册了，也必须先有 model-selection policy 或把主模型切过去，否则子代理仍用不了。
3. 因此目前以 `tools/see.py` 为主通道；它调的是同一个模型、同一个 key，效果与走路由一致。

## 三、边界

- 视觉模型给的是**描述**，不是我的像素感知；它也会看错。所以重要判断我会用本地 OCR
  （`tools/ocr_check.py`）或像素统计交叉验证——已发生一次：它说「空白页」，
  OCR 证实只有状态栏，是对的。
- 涉及医疗、安全、财务的判断不能只靠视觉描述。
- 截图前请用 `tools/snap_when_ready.py <输出> <期望文字>`，等界面真渲染出来再拍，
  否则会拍到启动页（这个坑已经踩过一次）。
