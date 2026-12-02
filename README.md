<div align="center">

<img src="src/assets/pocketpal-dark-v2.png" alt="Pocket Chick logo" width="120" />

# 小黄鸡 Pocket Chick 🐤

**一款住进手机的开源 AI 伙伴——聊天、生图、玩乐、绘本、冒险，多种玩法全部离线运行在您的设备上**

An open-source AI companion that lives on your phone — chat, image generation, play, picture books and adventures, all running offline on your device.

基于 [llama.cpp](https://github.com/ggml-org/llama.cpp) 与 [llama.rn](https://github.com/mybigday/llama.rn) 构建 · 二开自 [PocketPal AI](https://github.com/a-ghorbani/pocketpal-ai)（MIT License）

[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)

</div>

---

## 📦 仓库 / Repository

- 开源仓库：https://github.com/Hmission/pocketpal-ai-fork
- 欢迎 Star、Issue 与 Pull Request，共同把「端侧 AI」做得更好。

## 🐣 简介 / Intro

**中文**：与传统「联网问答」不同，小黄鸡的模型运行在您的设备本地——不需要服务器，不需要联网，更不需要把对话上传给任何第三方。您的每一次提问、每一段对话，都只留在您自己的手机里。整个项目已在 GitHub 完全开源——欢迎 Fork、二次开发与共建。

**English**: Unlike cloud-based chatbots, Pocket Chick runs models entirely on your device — no servers, no internet, and no third party ever sees your conversations. Every question and every reply stays on your phone. The entire project is fully open source on GitHub — fork it, extend it, build your own.

## 💡 项目理念 / Why This Project

这个项目把当前手机端能跑的 AI 能力基本都做了进来：多模型聊天、端侧生图（DreamLite / SD3.5 / Z-Image）、图像编辑、图像反推提示词、4× 超分、离线语音（转写 + 合成）、玩具工坊。跑通这些链路的过程，也是不断踩坑和填坑的过程——下面是部分踩坑记录，如果你也在做端侧 AI，也许能帮你少走弯路。

项目定位是「好玩的数字生命玩具」，刻意不追求生产力——AI 不一定是工具，也可以是伙伴。

**This project packs in nearly every AI capability a phone can run: multi-model chat, on-device image generation (DreamLite / SD3.5 / Z-Image), image editing, image-to-prompt, 4× upscaling, offline voice (STT + TTS), and a toy workshop.** Getting these pipelines to work meant hitting — and fixing — a lot of real-device pitfalls. The table below lists the ones most likely to save you a detour.

Pocket Chick is intentionally not a productivity tool. It's a "digital pet" — AI doesn't have to be a tool; it can be a companion.

## 🕳️ 踩坑记录（节选）/ Pitfalls We Hit (Selected)

> 均为真机（Redmi K90 / 小米 13，Adreno）实测记录，细节见 `docs/`（POCKETPAL_PRODUCT_SPEC §2.5、SD35_OPENCL_WHITE_IMAGE_ANALYSIS、POCKETPAL_MODEL_MATRIX）。

| 坑（现象 / 根因） | 我们的做法 |
|---|---|
| Qwen3 TE int8 动态量化毁掉 hidden states 离群通道（余弦相似度 0.17）→ 生图糊图 | TE 改用 fp16 ONNX（余弦 1.0）；若必须量化，验证 kept 区余弦 ≥ 0.97 |
| DMD2 蒸馏模型 sigmas NaN 溢出 → 纯黑图 | VAE 缩放因子对齐官方 1024 基线 |
| OpenCL 算子融合（RMS_NORM+MUL）跳写中间 buffer，split_qkv 的 view 读未初始化内存 → 全 NaN 白图 | 先做融合正确性审计，再用 op 级 NaN 检查（GGML_OPENCL_DEBUG_NAN），不先怀疑设备 |
| 512px VAE 解码 graph 需 1.94GB buffer → OOM | tiled 解码：rel_size=0.5 → 416MB，9 tiles 跑通 |
| Z-Image cross-attn 值域 ±1e4，Adreno fp16 内核累积溢出 → 白图 | 按模型区分 GPU 策略（manifest note）：SD3.5 恢复 Adreno 内核（提速 4.8–13×），Z-Image 保持双禁用保稳定；排查期曾误全局禁用（XMEM=0 + DISABLE=1），根因确认与 GEMM 无关后已恢复 |
| Adreno Vulkan 后端 ErrorDeviceLost，社区零成功案例 | 走 OpenCL（ARM 官方推荐路径），Vulkan 不启用 |
| 量化 embedding（Q6_K）被引擎强制升 F32 → 1483MB 超硬件单次分配上限 → 崩溃 | 改为升 F16（742MB） |
| HyperOS PSS 看护（6GB 阈值）硬杀进程，固定 4GB 预算让 4B 主力只敢给 4096 上下文（装不下工具 schema 基线 ~4.5K，智能体框架跑不开） | 预算改为**设备感知**（启动实测可用内存，上限 9GB，fallback 4GB），策展表重排 4B→16384 / 2B→32768，KV 保持 f16；启动审计自愈降档、用户手调主权不碰 |
| 上下文压缩目标线 70%：80% 触发时只释放 ~10% 容量 → **每 2-4 轮触发一次 LLM 摘要**，priorSummary 增量退化为整段重写、碎片化叠加损耗 | 目标线对齐行业（Claude Code auto-compact / LangChain）：触发 80% → **压到半水位 50%**（COMPACT_TARGET_WATERMARK=0.5），一次顶 10+ 轮 |
| ONNX/Llama session 释放未 await → 内存叠加 OOM | 异步释放统一 await 收口 |

排查过程中的一个可用经验：出现 NaN 或崩溃时，先对比跨设备的 NaN 指纹（K90 与小米 13 指纹一致 → 不是设备问题），再深入算子层定位，避免在设备差异上白费时间。

**One method that kept working:** when a NaN or crash appeared, we compared NaN fingerprints across devices before blaming the hardware (two different Adreno phones showed the identical fingerprint — not a device issue), then dug into operator-level behavior. Details live in `docs/` (POCKETPAL_PRODUCT_SPEC §2.5, SD35_OPENCL_WHITE_IMAGE_ANALYSIS, POCKETPAL_MODEL_MATRIX).

## ✨ 功能特性 / Features

| 中文 | English |
|---|---|
| 🚫 完全离线运行，无网络也能使用 | Fully offline — works without a network |
| 📦 支持多种开源大模型，自由下载、切换与卸载 | Supports many open-source models — download, switch, and remove freely |
| 🎨 端侧本地生图（DreamLite / SD3.5 / Z-Image），创作全程不离开设备 | On-device image generation (DreamLite / SD3.5 / Z-Image) — your creations never leave your phone |
| 🖼️ 图像反推提示词（Qwen3.5-4B 视觉通道），看懂图片、一键复刻再创作 | Image-to-prompt (Qwen3.5-4B vision) — understand any picture, recreate it in one tap |
| 🔍 端侧图像放大（RealESRGAN），一键 4× 超分，内置写实 / 动漫双模型 | On-device upscaling (RealESRGAN) — one-tap 4× super-resolution, with photo & anime models |
| 🖼️ 全屏看图与手势缩放，双指捏合、拖拽、单击关闭 | Full-screen viewer — pinch-to-zoom, pan, tap to close |
| 🎙️ 离线语音全链路：语音转文字 + 语音合成朗读，无网也能说话 | Full on-device voice — offline speech-to-text & text-to-speech, no network needed |
| 🧠 智能体意图与用途标签，按写作 / 代码等场景智能选型 | Agent intent & capability tags — smart model selection by task (writing / coding) |
| ⚡ 轻量启动，即开即用 | Lightweight — ready to use instantly |
| 🌍 多语言界面（14+ 语言） | Localized UI (14+ languages) |
| 🆓 完全开源， 欢迎贡献与二次开发 | Fully open source — contributions and derivative works are welcome |

## ✨ 近期亮点 / Recent Highlights

**v2.0.0 以来（2026-08）我们重做了大量体验，下面是面向用户的关键更新：**

- **创作工坊升级**：图像反推提示词（Qwen3.5-4B 视觉通道，图片 → 提示词 → 一键复刻生图）+ 音频工坊（SenseVoice 音频转写 / Kokoro、Supertonic 语音合成），产物统一入画廊管理。
- **语音朗读**：聊天回复流式朗读，系统音色免安装即用，可选 Kitten / Kokoro / Supertonic 端侧引擎。

- **聊天页体验重做**：意图会话级状态机、助手卡 chrome 合并、顶栏紧凑化、发送钮双态、n_ctx 单一事实源按内存预调、模型用途标签（写作/代码）智能选型。
- **端侧图像放大**：内置 RealESRGAN（x4plus 写实 / animevideov3 动漫），tiled 推理，可在 App 内直接超分任意图片；配套全屏看图与手势缩放（双指捏合、拖拽、单击关闭）。
- **生图任务化与诊断**：每次生成 / 编辑都是持久化任务，失败页支持一键复制完整诊断报告并重试；全 App 报错统一「一键复制」到剪贴板并落盘。
- **模型目录双轨**：下载模型落应用专属目录（零权限、Play 合规），同时支持自定义目录（系统选择器），换机不丢模型。
- **卸载保留开关**：系统设置新增「卸载后保留聊天记录」开关（默认开）。

完整变更详见 [CHANGELOG.md](CHANGELOG.md)。

## 👨‍💻 开发者视角 · 底层改造 / Under the Hood

> 不下载 App 也能看到我们怎么把端侧 AI 做到可用。以下三块是全仓复用价值最高的改造——完整设计与真机数据在 `docs/` 对应 SPEC（见文末文档表）。
> Skip the install — here is how we made on-device AI actually usable. Three areas with the highest reusability; full designs and real-device data live in the SPECs linked below.

### 1) 模型上下文治理：让每个模型用满它的内存空间 / Context Governance

手机端「默认上下文很短」是通病——直接后果是长对话一轮即满、工具调用跑不开。我们的三层治理（[POCKETPAL_CONTEXT_COMPACTION_SPEC](docs/POCKETPAL_CONTEXT_COMPACTION_SPEC.md) + [CHAT_UI_SPEC §18.6](docs/POCKETPAL_CHAT_UI_SPEC.md)）：

- **每模型人工策展默认 n_ctx 表**：模型越小上下文越长（KV 便宜 + 快），上限 = GGUF `context_length`。主力档：Qwen3.5-4B **16384**、Qwen3.5-2B / MiniCPM5-1B **32768**、Ministral-3-3B 24576、Gemma-3-4B 32768……（原 4B 档只有 4096，装不下工具 schema 注入后的提示词基线 ~4.5K，智能体框架直接跑不开）
- **设备感知内存预算** `resolvePssSafeBudget`：预算 = 启动实测可用内存（上限 9GB，fallback 4GB），替代固定 4GB 一刀切；KV cache 保持 f16，不加量化旋钮（锋利不预设）
- **策展表版本化拉齐** `CURATED_TABLE_VERSION`：预设档位随表版本一次性升档（老用户不会被旧短值永久钉死），用户手调主权不碰
- **压缩目标线行业对齐**：触发 80% → **压到半水位 50%**（`COMPACT_TARGET_WATERMARK=0.5`），治「每 2-4 轮触发一次摘要、碎片化叠加损耗」的小额滚动；摘要输入预算随 n_ctx 上探；水位双源校准（字符估算 + 上轮实测钉底）、生成预留、摘要工作集预算化（B19.1 真机血证链路）
- **真机数据（Redmi K90 / 骁龙 8 Elite）**：4B + 16K f16 KV 加载 PSS **4.15GB**、推理全量驻留 **4.74GB**，全程无被杀；5275 tokens prefill 仅占上下文 32%，剩余 ≈ 20+ 轮短对话

### 2) 跑分体系：基准不是实验室玩具，是真机实证仪表盘 / Benchmark & Telemetry

设计：[PERF_BENCHMARK_DESIGN](docs/PERF_BENCHMARK_DESIGN.md)

- **基准总控台三用例**：聊天推理（真实流式链路）/ 生图（DreamLite 同源入口）/ 温控耐久（连跑 3 轮），自动导航到页、真实负载、零新链路
- **1Hz 遥测**：PSS / CPU / 温度 / 功耗 / GPU 负载随采 → 四轴跑分卡 + 段位（走地鸡 → 战斗鸡 → 神鸡），数值全部真机实测、N/A 诚实置灰不编造
- **任务级 JSONL 落盘 + 统一回放**：进程被杀保留断点轨迹可重算跑分卡；聊天回合与生图任务同库同规
- **真机数据**：K90 全套件 LLM 77s（10 tok/s）→ 生图 54s → 耐久 3 轮，总时长 4m23s，综合分 46
- 顺手做过的性能攻坚：Adreno OpenCL 提速 SD3.5 至 10.7 分钟级；Mali 半精度内核 **2.9-3.4×**（[CLPROF] 算子榜单纠偏后命中正确内核，本地内存减半 + fp16 管线）

### 3) 端侧智能体框架：小模型也能跑工具调用 / On-device Agent Framework

从 AIOS 裁剪的完整工具调用栈（[WORKSPACE_SPEC](docs/POCKETPAL_WORKSPACE_SPEC.md) + [WORKSPACE_TOOL_ERROR_FEEDBACK_SPEC](docs/workspace/WORKSPACE_TOOL_ERROR_FEEDBACK_SPEC.md)）：

- **Talent 工具注册表**：pact 声明 → 工具定义 → 多轮 tool loop → 全局重试纪律（同一工具连败 2 次才可放弃，失败先按示例修正重试）
- **错误回传「定位 + 导航」三字段**：工具失败回传模型时不仅给错误描述，还带正确调用示例（guide）——4B 级小模型靠示例自纠，失败不再是终局（真机实证：Hermes 缺 Buffer 的 `WRITE_FAILED` 透传后模型按示例自动重试）
- **产物工作区三协议**：写作 / 冒险 / 玩具统一「目录 + 索引 + 分段读取」——对话是过程、产物是文档，上下文压缩只动过程永不碰产物
- **记忆三段治理（存 → 治 → 用）**：对话落盘 → 事实/事件/见解抽取（事件 30 天 TTL）→ 蒸馏治理按钮 + 时效三闸（瞬时状态/新闻/失败记录不污染记忆）
- **DRC 远程调试**：事件流 + 指南针三字段（定位/导航/深入），真机问题排查不再靠猜

### 4) 端侧 GPU 内核优化：把纸面算力变成出图速度 / OpenCL Kernel Optimization

> 手机 SoC 纸面算力（K90 Adreno 840 ≈ 3.7 TFLOPS FP32 / 18MB GMEM）远高于我们实际能吃到的——差距全在内核不在硬件。我们在这块的完整调研结论与开源共建计划见 [POCKETPAL_OPEN_KERNEL_PLAN](docs/POCKETPAL_OPEN_KERNEL_PLAN.md)。**这些优化全部落在 OpenCL/Vulkan 开放 API 之上，不会被官方驱动迭代淘汰。**

真机战绩（全部实测，K90 / Adreno 840 + REDMI K Pad / Mali-G925）：

| 优化 | 设备 | 效果 |
|---|---|---|
| OpenCL 后端 + xmem GEMM 激活 | K90 / Adreno 840 | SD3.5 512² 全链路 2h+ → **10.7 min（提速 11×+）** |
| Z-Image XMEM 真关 + tiled VAE | K90 / Adreno 840 | 655s（**10.9 min，提速 3.6×**，nan/inf=0） |
| Mali 半精度三内核（half local + **fp32 累加**） | K Pad / Mali-G925 | 512² 采样 69→24.2 s/步（**2.86×**，画质无损 nan=0） |
| [CLPROF] 算子级探针纠偏 | 同上 | 首轮凭猜改 mul_mv flat 仅 1.09× → 命中 tiled GEMM 后 **2.86×** |
| tiled VAE 解码 | K90 / Adreno 840 | graph buffer 1.94GB → 416MB，9 tiles 跑通（OOM 根治） |

社区可复用的方法（做引擎的朋友直接拿去用）：

1. **先 profiling 再优化，凭猜必打错靶**：ggml-opencl 自带 `CL_QUEUE_PROFILING` 编译开关 + 运行 env 门控 + logcat top-N 聚合；我们首轮凭猜改 mul_mv flat 只拿到 1.09×，探针命中 mul_mm tiled GEMM（71.1%）后同法半精度化拿到 2.86×
2. **编译期宏 ≠ 运行时能力**：凡 vendor-specific 内核（`cl_qcom_*` 扩展、qcom 内置函数）必须运行时 `gpu_family` 过滤再编译，否则 Mali 驱动直接编译报错/崩溃
3. **fp32 累加铁律**：Mali 全 fp16 累积曾致 NaN（6.18 事故）；半精度红利只在 tiled GEMM（画幅越大占比越高），flat GEMV 无收益；fp32 累加 + half 存储是安全组合
4. **NaN 先对比跨设备指纹**，再查算子，不先怪设备：K90 与小米 13 NaN 指纹一致 → 排除设备差异，直达算子层
5. **Adreno 正确路径是 OpenCL 不是 Vulkan**：Vulkan 在 Adreno 上 ErrorDeviceLost、社区零成功案例；ARM 官方推荐 OpenCL

我们想把这套经验做成**开源的端侧内核工具（PocketCL）**——设备指纹 DB + 内核集合 + 跑分回注，欢迎引擎作者一起共建（见方案文档）。

## 🛠 技术栈 / Tech Stack

- **React Native + TypeScript** — 跨平台应用
- **llama.cpp / llama.rn** — GGUF 大模型端侧推理
- **ONNX Runtime** — DreamLite 端侧图像生成引擎（文生图 + 图像编辑）
- **@pocketpalai/react-native-speech** — 端侧 TTS 语音合成（Kitten / Kokoro / Supertonic / 系统音色）
- **sherpa-onnx（SenseVoice）** — 端侧 ASR 音频转写（全 App 唯一语音输入链：聊天语音 / 电话模式 / 音频工坊）
- **OpenCL** — Adreno GPU 加速（SD3.5 生成提速至 10.7 分钟级）

## 📸 截图 / Screenshots

> 真机实拍（Redmi K90 / HyperOS），更多界面见 `assets/screenshots/`。

<p align="center">
  <img src="assets/screenshots/screenshot-1.jpg" alt="Screenshot 1" width="230" />
  <img src="assets/screenshots/screenshot-2.jpg" alt="Screenshot 2" width="230" />
  <img src="assets/screenshots/screenshot-3.jpg" alt="Screenshot 3" width="230" />
</p>

<p align="center">
  <img src="assets/screenshots/screenshot-4.jpg" alt="Screenshot 4" width="230" />
  <img src="assets/screenshots/screenshot-5.jpg" alt="Screenshot 5" width="230" />
  <img src="assets/screenshots/screenshot-6.jpg" alt="Screenshot 6" width="230" />
</p>

## 🚀 快速开始 / Quick Start

```bash
yarn install
# Android
cd android && ./gradlew assembleRelease
# iOS
cd ios && pod install && open PocketPal.xcodeproj
```

开发环境与常用命令详见 [AGENTS.md](AGENTS.md) 与 [docs/getting_started.md](docs/getting_started.md)。

## 📥 生图模型下载源与手动安装 / Model Download Sources & Manual Install

> **App 内「设置 → 模型」可直接下载生图模型**（v2.0.2 起下载中断会自动重试并从断点续传，不再一次断流就整次失败）。
> 如果网络不稳或想用下载工具加速，可按本节从源站手动下载；放入手机目录后回到 App 下拉刷新即可识别。
>
> The in-app model page downloads these models directly. If your network keeps dropping, download from the sources below with a resumable downloader (ADM / IDM / aria2), place the files in the paths below, then pull-to-refresh in the app.

**放置目录（Android）**
- 普通生图模型 → `内部存储/Documents/AIOS/models/`
- DreamLite 的 6 个文件 → `内部存储/Documents/AIOS/dreamlite/`
- 文件名必须与「本地文件名」完全一致（部分源站文件是子目录/别名，需要改名）；下载后核对字节数，不一致说明没下完
- 源站：国际源 `huggingface.co`（国内直连不通，需全局模式梯子；也可把域名换成镜像 `hf-mirror.com`）；国内源 `modelscope.cn`（推荐，可直连）

### 1) DreamLite Mobile（主线推荐，全设备，约 6.4 GiB）

- 源仓：[HF](https://huggingface.co/QDD110/DreamLite-mobile-ONNX) · [魔搭](https://modelscope.cn/models/zensignGG/DreamLite-mobile-ONNX)
- 6 个文件（放 `dreamlite/`，两源同名）：
  - `unet_masked.onnx`（1,561,735,173 B）
  - `vae_decoder.onnx`（4,912,510 B）
  - `vae_encoder.onnx`（4,910,603 B）
  - `te_q8.gguf`（1,834,427,328 B）
  - `te_fp16.onnx`（5,069,907 B）
  - `te_fp16.onnx.data`（3,441,164,288 B）
- 直链：HF `https://huggingface.co/QDD110/DreamLite-mobile-ONNX/resolve/main/<文件名>`；魔搭 `https://modelscope.cn/models/zensignGG/DreamLite-mobile-ONNX/resolve/master/<文件名>`

### 2) SD 3.5 Medium（全设备，约 3.7 GiB，5 个文件）

| 本地文件名 | 源站路径/名字 | 大小 | 国际源（HF） | 国内源（魔搭） |
|---|---|---|---|---|
| `sd35_medium_q4_k_m.gguf` | `sd3.5_medium-Q4_K_M.gguf` | 1,787,064,768 B | [下载](https://huggingface.co/city96/stable-diffusion-3.5-medium-gguf/resolve/main/sd3.5_medium-Q4_K_M.gguf) | [下载](https://modelscope.cn/models/city96/stable-diffusion-3.5-medium-gguf/resolve/master/sd3.5_medium-Q4_K_M.gguf) |
| `sd35_clip_l.safetensors` | `text_encoders/clip_l.safetensors`（需改名） | 246,144,152 B | [下载](https://huggingface.co/Comfy-Org/stable-diffusion-3.5-fp8/resolve/main/text_encoders/clip_l.safetensors) | [下载](https://modelscope.cn/models/AI-ModelScope/stable-diffusion-3.5-fp8/resolve/master/text_encoders/clip_l.safetensors) |
| `sd35_clip_g.safetensors` | `text_encoders/clip_g.safetensors`（需改名） | 1,389,382,176 B | [下载](https://huggingface.co/Comfy-Org/stable-diffusion-3.5-fp8/resolve/main/text_encoders/clip_g.safetensors) | [下载](https://modelscope.cn/models/AI-ModelScope/stable-diffusion-3.5-fp8/resolve/master/text_encoders/clip_g.safetensors) |
| `sd35_vae.safetensors` | `vae/diffusion_pytorch_model.safetensors`（需改名） | 167,666,902 B | [下载](https://huggingface.co/stabilityai/stable-diffusion-3.5-medium/resolve/main/vae/diffusion_pytorch_model.safetensors)（官方仓库需登录同意许可，建议国内源） | [下载](https://modelscope.cn/models/AI-ModelScope/stable-diffusion-3.5-medium/resolve/master/vae/diffusion_pytorch_model.safetensors) |
| `lora_humanpose.safetensors` | 可选 LoRA（生图页开关默认关，建议一起下） | 83,138,888 B | [下载](https://huggingface.co/QDD110/SD35-HumanPose-LoRA/resolve/main/lora_humanpose.safetensors) | [下载](https://modelscope.cn/models/zensignGG/SD35-HumanPose-LoRA/resolve/master/lora_humanpose.safetensors) |

### 3) Z-Image-Turbo（仅高端 Qualcomm Adreno，约 6.9 GiB，3 个文件）

| 本地文件名 | 源站路径/名字 | 大小 | 国际源（HF） | 国内源（魔搭） |
|---|---|---|---|---|
| `z_image_turbo_q4_k.gguf` | `z_image_turbo-Q4_K.gguf` | 3,864,250,304 B | [下载](https://huggingface.co/leejet/Z-Image-Turbo-GGUF/resolve/main/z_image_turbo-Q4_K.gguf) | [下载](https://modelscope.cn/models/leejet/Z-Image-Turbo-GGUF/resolve/master/z_image_turbo-Q4_K.gguf) |
| `zimage_llm.gguf` | `Qwen3-4B-Q4_K_M.gguf`（需改名；仅魔搭有） | 2,497,281,312 B | — | [下载](https://modelscope.cn/models/unsloth/Qwen3-4B-GGUF/resolve/master/Qwen3-4B-Q4_K_M.gguf) |
| `ae.safetensors` | `split_files/vae/ae.safetensors` | 335,304,388 B | [下载](https://huggingface.co/Comfy-Org/z_image_turbo/resolve/main/split_files/vae/ae.safetensors) | [下载](https://modelscope.cn/models/Comfy-Org/z_image_turbo/resolve/master/split_files/vae/ae.safetensors) |

### 4) FLUX.2 Klein 4B（实验性，约 2.9 GiB，3 个文件；TE 与 Z-Image 共用）

| 本地文件名 | 源站路径/名字 | 大小 | 国际源（HF） | 国内源（魔搭） |
|---|---|---|---|---|
| `flux-2-klein-4b-Q4_K_M.gguf` | 同名 | 2,604,311,104 B | [下载](https://huggingface.co/unsloth/FLUX.2-klein-4B-GGUF/resolve/main/flux-2-klein-4b-Q4_K_M.gguf) | [下载](https://modelscope.cn/models/unsloth/FLUX.2-klein-4B-GGUF/resolve/master/flux-2-klein-4b-Q4_K_M.gguf) |
| `zimage_llm.gguf` | `Qwen3-4B-Q4_K_M.gguf`（需改名；仅魔搭有，与 Z-Image 共用） | 2,497,281,312 B | — | [下载](https://modelscope.cn/models/unsloth/Qwen3-4B-GGUF/resolve/master/Qwen3-4B-Q4_K_M.gguf) |
| `flux2_vae.safetensors` | `split_files/vae/flux2-vae.safetensors` | 336,211,292 B | [下载](https://huggingface.co/Comfy-Org/vae-text-encorder-for-flux-klein-4b/resolve/main/split_files/vae/flux2-vae.safetensors) | [下载](https://modelscope.cn/models/Comfy-Org/vae-text-encorder-for-flux-klein-4b/resolve/master/split_files/vae/flux2-vae.safetensors) |

> FLUX.2 Klein 的 GPU 路径存在已知纹理问题（计划上游修）；CPU 可出正确图但很慢。普通用户不建议作为首个模型。

### 5) Krea2 Turbo（实验性，不推荐普通用户，约 9.9 GiB，3 个文件）

| 本地文件名 | 源站路径/名字 | 大小 | 国际源（HF） | 国内源（魔搭） |
|---|---|---|---|---|
| `Krea-2-Turbo-Q4_K_M.gguf` | `TURBO/Krea-2-Turbo-Q4_K_M.gguf` | 7,216,993,376 B | [下载](https://huggingface.co/realrebelai/KREA-2_GGUFs/resolve/main/TURBO/Krea-2-Turbo-Q4_K_M.gguf) | [下载](https://modelscope.cn/models/realrebelai/KREA-2_GGUFs/resolve/master/TURBO/Krea-2-Turbo-Q4_K_M.gguf)（未逐字节校验） |
| `Qwen3VL-4B-Instruct-Q4_K_M.gguf` | 同名 | 2,497,281,664 B | [下载](https://huggingface.co/Qwen/Qwen3-VL-4B-Instruct-GGUF/resolve/main/Qwen3VL-4B-Instruct-Q4_K_M.gguf) | [下载](https://modelscope.cn/models/Qwen/Qwen3-VL-4B-Instruct-GGUF/resolve/master/Qwen3VL-4B-Instruct-Q4_K_M.gguf) |
| `wan_2.1_vae.safetensors` | `split_files/vae/wan_2.1_vae.safetensors` | 253,815,318 B | [下载](https://huggingface.co/Comfy-Org/Wan_2.1_ComfyUI_repackaged/resolve/main/split_files/vae/wan_2.1_vae.safetensors) | [下载](https://modelscope.cn/models/Comfy-Org/Wan_2.1_ComfyUI_repackaged/resolve/master/split_files/vae/wan_2.1_vae.safetensors) |

> Krea2 在 16GB 级设备上实测会因内存不足被系统杀掉，属模型体积 + 引擎约束，非下载问题。

### 6) Wan 2.1 T2V 1.3B（实验性 / 暂不可用，仅国际源，约 4.0 GiB，3 个文件）

| 本地文件名 | 源站路径/名字 | 大小 | 国际源（HF） |
|---|---|---|---|
| `Wan2.1-T2V-1.3B-Q4_K_M.gguf` | 同名 | 982,716,640 B | [下载](https://huggingface.co/samuelchristlie/Wan2.1-T2V-1.3B-GGUF/resolve/main/Wan2.1-T2V-1.3B-Q4_K_M.gguf) |
| `umt5-xxl-encoder-Q3_K_M.gguf` | 同名 | 3,055,097,696 B | [下载](https://huggingface.co/city96/umt5-xxl-encoder-gguf/resolve/main/umt5-xxl-encoder-Q3_K_M.gguf) |
| `wan_2.1_vae.safetensors` | `split_files/vae/wan_2.1_vae.safetensors` | 253,815,318 B | [下载](https://huggingface.co/Comfy-Org/Wan_2.1_ComfyUI_repackaged/resolve/main/split_files/vae/wan_2.1_vae.safetensors) |

### 下载中断排查 / Troubleshooting

- **`stream was reset: CANCEL`**：这是 Android 下载层 OkHttp 报出的 HTTP/2 流被重置（来源通常是 CDN/中间代理），不是您的 Wi-Fi 坏了。v2.0.2 起 App 会自动重试（最多 6 次）并从断点续传；重试仍失败时点「重试」会继续从断点下载，不会从头再来。
- **半截文件不再算「已下载」**：模型页按「文件存在且字节数与清单严格一致」判定完成；未下完的套件不会再显示已下载。
- **HF 官方 `stabilityai/stable-diffusion-3.5-medium` 是 gated 仓库**：需登录并同意许可（配 HF Token），SD3.5 的 VAE 建议直接用上表国内源链接。
- **大文件建议用支持断点续传的工具**：ADM（Android）、IDM / Motrix / aria2（电脑）。aria2 示例：

  ```bash
  aria2c -c -x16 -s16 -k1M -o unet_masked.onnx \
    "https://modelscope.cn/models/zensignGG/DreamLite-mobile-ONNX/resolve/master/unet_masked.onnx"
  ```

- 本次整理的直链与字节数于 2026-12-02 实测（ModelScope 全部 200；HF 镜像 302/307，SD3.5 官方 VAE 除外）；如源站更新导致大小不符，以源站为准并在 Issue 反馈。

## 🤝 贡献 / Contributing

欢迎任何形式的贡献：提交 [Issue](https://github.com/Hmission/pocketpal-ai-fork/issues)、发起 [Pull Request](https://github.com/Hmission/pocketpal-ai-fork/pulls)、翻译文案或分享使用经验。

- 提交规范：Conventional Commits（见 [CONTRIBUTING.md](CONTRIBUTING.md)）
- 行为准则：[CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md)

## 💬 交流探讨 / Contact

欢迎一起探讨端侧 AI、数字生命玩具，或任何有趣的想法。

Feel free to reach out if you'd like to discuss on-device AI, digital pets, or anything interesting.

- 微信 / WeChat：`YanZhi_CO_Ltd`
- 邮箱 / Email：[qiaomimi1314@gmail.com](mailto:qiaomimi1314@gmail.com)

## 🌍 多语言 / Localization

当前启用 14 种语言：简体中文、繁體中文、English、日本語、한국어、فارسی、עברית、Indonesia、Melayu、Polski、Português (PT/BR)、Русский、Українська。

- 文案维护：`src/locales/*.json` + [docs/APP_INTRO_COPY.md](docs/APP_INTRO_COPY.md)（介绍文案库，三版式 × 多语言）
- 语言注册：`src/locales/index.ts`

## 📄 文档 / Docs

| 文档 | 说明 |
|---|---|
| [docs/POCKETPAL_PRODUCT_SPEC.md](docs/POCKETPAL_PRODUCT_SPEC.md) | 产品文档（定位/里程碑/功能设计/亮点） |
| [docs/POCKETPAL_CONTEXT_COMPACTION_SPEC.md](docs/POCKETPAL_CONTEXT_COMPACTION_SPEC.md) | 上下文压缩机制设计（水位双源校准 / 生成预留 / 半水位目标线） |
| [docs/PERF_BENCHMARK_DESIGN.md](docs/PERF_BENCHMARK_DESIGN.md) | 跑分与遥测设计（三用例总控 / 1Hz 采样 / JSONL 回放 / 跑分卡） |
| [docs/POCKETPAL_WORKSPACE_SPEC.md](docs/POCKETPAL_WORKSPACE_SPEC.md) | 智能体产物工作区（写作/冒险/玩具三协议：目录+索引+分段读取） |
| [docs/workspace/WORKSPACE_TOOL_ERROR_FEEDBACK_SPEC.md](docs/workspace/WORKSPACE_TOOL_ERROR_FEEDBACK_SPEC.md) | 工具调用错误回传协议（定位+导航三字段 + 重试纪律） |
| [CHANGELOG.md](CHANGELOG.md) | 更新日志（Keep a Changelog） |
| [docs/APP_INTRO_COPY.md](docs/APP_INTRO_COPY.md) | App 介绍文案库（三版式 × 多语言） |
| [docs/POCKETPAL_CHAT_UI_SPEC.md](docs/POCKETPAL_CHAT_UI_SPEC.md) | 聊天页 UI 设计规范 |
| [docs/POCKETPAL_IMAGEGEN_UI_SPEC.md](docs/POCKETPAL_IMAGEGEN_UI_SPEC.md) | 生图页 UI 设计规范 |
| [docs/POCKETPAL_MODEL_MATRIX.md](docs/POCKETPAL_MODEL_MATRIX.md) | 模型选型矩阵 |
| [docs/POCKETPAL_IMAGE_GEN_UPGRADE_PLAN.md](docs/POCKETPAL_IMAGE_GEN_UPGRADE_PLAN.md) | 生图升级计划（含 DreamLite 接入全记录） |
| [docs/POCKETPAL_OPEN_KERNEL_PLAN.md](docs/POCKETPAL_OPEN_KERNEL_PLAN.md) | 开源端侧内核工具方案（PocketCL：设备指纹 / 内核集合 / 跑分回注） |

## 📝 版本记录 / Changelog

请参阅 [CHANGELOG.md](CHANGELOG.md)。

## 💝 开源声明 / Open Source

本项目基于 [PocketPal AI](https://github.com/a-ghorbani/pocketpal-ai)（MIT License）二次开发，源码已在 GitHub 完全开源，遵循开放、透明的开源精神，欢迎贡献与二次开发。

- 上游作者：Asghar Ghorbani（[a-ghorbani](https://github.com/a-ghorbani)）
- 生图引擎：[stable-diffusion.cpp](https://github.com/leejet/stable-diffusion.cpp)、[DreamLite](https://huggingface.co/LemmeStudio/DreamLite)
- 推理引擎：[llama.cpp](https://github.com/ggml-org/llama.cpp)（MIT）、[llama.rn](https://github.com/mybigday/llama.rn)（MIT）

## 📄 License

[MIT](LICENSE)

Copyright (c) 2024 Asghar Ghorbani（上游）
Copyright (c) 2026 Pocket Chick contributors
