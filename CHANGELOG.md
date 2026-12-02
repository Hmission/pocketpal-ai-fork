# Changelog

本项目所有重要变更均记录在此文件。

格式基于 [Keep a Changelog](https://keepachangelog.com/zh-CN/1.1.0/)，
版本号遵循[语义化版本](https://semver.org/lang/zh-CN/)（.version / package.json / Android build.gradle / iOS project.pbxproj 四处同步）。

## [Unreleased]

> 本段为 v2.0.1（2026-09-03）之后的累计记账（2026-09-08 补登：v2.0.1 之后已落 60 笔
> 而本段此前为空，属登记面遗漏，不是无变更）。**是否升版与定版仍待裁**，本段只记账不定版。

### 模型下载断流修复：自动续传 + 完成字节校验 + 生图套件重试（2026-12-02，§186）

- **下载不再一次断流全败**：Android 下载器对网络中断/5xx/416/字节不符自动重试（最多 6 次，指数退避），保留半截文件按 Range 续传；重试期间不向界面误报失败
- **完成态硬校验**：以下载清单字节数为准，截断文件不得标记为已下载；生图套件按「全部文件字节数一致」判定完成
- **生图套件「重试」修复**：此前重试只查聊天模型列表，对生图套件是空操作；现按失败任务的 URL 恢复用户所选源并重入套件下载（跳过已完成、续传半截）
- **续传一致性**：续传带 If-Range（ETag/Last-Modified）；服务端忽略 Range 或文件已变更时自动整下
- **下载前台通知**：多 GB 下载提升为 dataSync 前台服务，降低后台/锁屏被系统限流杀进程的概率；Android 13+ 通知需系统通知权限
- **错误文案**：断流/超时不再直接展示 OkHttp 原始英文，改为「网络中断，点击重试从断点继续」（原始信息保留在日志）

### 模型归属标注：联网（远程）模型可辨识（2026-11-07，§185）

- **聊天模型选择面板**：远程（联网）模型卡片标题旁新增「联网」徽章（语义色取 tertiary，与本地模型的「已加载 / 管家驻场」徽章同规格）；本地模型不显示该徽章
- **聊天顶栏模型胶囊**：当前模型为联网模型时显示「qwen3.8-flash · 联网」，提醒对话内容已离开本机（如 qwen3.8-flash 走百炼 API key，非本地推理）
- 判定统一 `model.origin === ModelOrigin.REMOTE`；文案入 l10n（en: Online / zh: 联网），其他语言按既有规则回退英文
- 纯展示层：不改变加载/选择/推理链路；新增两条组件单测（远程卡有徽章、本地卡没有；顶栏后缀）

### K90 largeHeap 吸收 + 8B 解封实证 + 挂账处置（2026-11-07，§182/§183）

- **Android `largeHeap` 开启**：解决大模型（9B 级）在 HyperOS PSS 看护下加载即被杀的问题——K90 真机 A/B 实证（拉取实装 APK 读 manifest：旧包无此标记、新包 `largeHeap=true`）；三连加载 PSS 峰值 6.03/6.13/6.48GB，零被杀、零 `Context is full`
- **内存估算改按模型实际生效 n_ctx**：内存检查/适配徽标此前按全局默认估算（本机 4096），与每模型档位不一致；现按 `getModelNCtx(model.id)` 估算，避免低估/误判
- **构建链修复**：host 工具链按多来源（`ANDROID_HOME` / `ANDROID_SDK_ROOT` / `%LOCALAPPDATA%` / `$HOME`）发现 Android SDK 的 ninja；文件头写明 Windows 须在 vcvars64 环境构建（否则 `LNK1104: kernel32.lib`）；修复 `gradlew` 执行位
- **8B 模型解封（K90）**：旧标注「K90 PSS 看护硬杀不可用」系 largeHeap 前结论，已被实测推翻——24576 档三连加载 + 推理零被杀（PSS 峰值 6.26/6.33/7.11GB、`activeNCtx=24576`、`contextFull:false`）；加载前有可见「内存警告 → 继续」确认。`MODEL_MATRIX` / 模型卡文案 / 选型注释同步订正；代码位仍推荐 2.6B（工具调用专长，钦定不变）
- **挂账**：项53（外部 fork ③ 静默降档机群）关闭为**不收**——验收判据已达成，且仓内已有可见降档机构（PSS 启动审计）；新增项54（估算器对 hybrid 架构按全注意力算 KV，偏保守使策展档被审计降档，待后续建模）

### P2/P3 施工规划卷与自卷假账更正（2026-09-09，§171，规划不实现）

- **新立 `POCKETPAL_WAVE_PLAN_P2P3.md`**（type: plan）：把 §170 方案表的 P2/P3 行升级为
  施工级规格（现状 file:line / 改动面 / 判据 / 成本 / 红线 + 收口 checklist），
  接力窗读一卷即可开工；**施工细节只存一份**，审计卷与台账仅留指针
- **先推翻自己上波两行**：项 36③④ 实物是「stderr `dup2` 无轮转 / `batch_count=1` 硬编」
  而非我写的 `stopReason`/`n_swap`（两个参数名在本仓全量零命中，属臆造）；W9b-V/W9c
  实为**图标尺寸收 token 两波**（登记在 ICON_SPEC §4.5，不在 BACKLOG）——已在 C 卷新增 §十 订正
- **两处锋利判断**：stderr 探针服务的是已定 dormant 的 Vulkan 路线→**先判该删再谈该转**
  （加轮转=给死路续命）；`UIStore.showError` 空实现且**生产零调用方**→按能删不加删之，
  而 `PalSheet` 静默吞保存失败、`chat.ts` 模板失败 `return ' '` 才是真缺口
- **口径定案（含一次反向自纠）**：曾断言「benchmark.* 22 疑闲置是含假阳的上界（探针不认
  `l10n.a.b` property access）」——**该修正本身方向错了，已跑定案脚本推翻**：PERF 卷口径
  （字面量 或 `.leaf`）跑出 28 并**逐位复现**，§170 口径因「叶子名任意位置出现即判活」而只得 22，
  为 28 的**严格子集**（漏判 6 条，含 PERF 卷自己警告过的动态下标 `suite.labels.endurance`）
  → **22 是含假阴的下界**；教训两条：为纠错写的新断言同样要实测；HEAD 复验只保证“文档写了”
  不保证“写的是真”——它校引用不校真值
- **跑分页国际化的真结论**（定案后仍成立）：非注释中文硬编码实测只 **4 处**且 en.json **从未建键**
  ——属“从未建”非“有键未接”，故 28 个闲置键**不能当接线素材**；另 `rankOf().ascii` 会进分享像素卡，
  非拉丁语言下 ascii 不得本地化
- **恢复工具路径收口单点**（`imageGenStore.ts`）：§170 HEAD 复验抽出的真缺陷——目录一旦变更
  该工具会**静默扫空路径不报错**；零行为变更
- **不写死会漂移的量**：未推送提交数改为现查指令（写死的数字必然随下一笔提交失真）
- **本波不实现 P2/P3 本体**；项 41/44/35 保持待裁，未动用户数据与引擎禁区

### 链路审计 C 卷：文档↔代码全量对账与销账（2026-09-08，§170，纯治理波）

- **零行为变更**：本波不改任何运行时代码，只回答三件事——本窗规划是否全部落地、视频主线到哪一步、有没有「文档规划了但代码没闭环」的项
- **符号层零假账**：把文档「已完成」行的反引号符号逐条去代码里查存在性，首跑 13 条“假账”**全部是探针口径错**（漏扫 .hpp/locales JSON/仓根、点号整串匹、文件名拿去匹正文、否定语境未排除、l10n 按扁平键统计），修完降到 1 条且为历史日志里的临时脚本名；最可疑的 `AgentRunner.errorOutcome` 手工回读确为真实函数
- **真问题在反方向——代码已闭环而账未销 5 处**（已逐项验代码并当场销账）：视频 P3 真机状态未更新、Adreno 双 env 已按族分治仍列待办、SD3.5 experimental 已复核不标仍列「待定」、onnxruntime patch 已有后置钩子仍记“需手动重放”、反推被误列为「JS 写盘通道」（实物零写盘）
- **全灰图收窄**：33 个产物里 4 个体积异常小（8178B×2/12432B/12764B，主流 320–790KB）→ 文件本身近零熵平色，**与缩略图渲染无关**；其中两张落在白图根因修复之后，即修复后仍偶发。定性口径直接复用仓内既有测量法（白占比 + 唯一色数），像素级确认待接机；**不给灰图加自动重生成、不加 UI 检测提示**
- **新立三事**：项 42 `audit:gate-reentry` 自动闸（把 §168 死锁变成提交前必拦，现有 5 道闸无一能拦）、项 43 销账惯例（销账与落码同波提交）、项 44 `embed_kernel.py` 无 encoding（一行修但落点在引擎禁区，待豁免）

### 视频主线 P0/P1：首个视频模态模型入引擎与登记（2026-09-08，VIDEO_GEN_SPEC v0.2→v0.4）

- **t5xxl 专用文本编码器槽**：加载链补 `t5xxl_path` 入参（JNI 参数序与 Kotlin `external fun` 严格同序），`is_split_model` 同步纳入 t5xxl——否则走「一体式」分支触发逐张量双重量化（Klein 纹理事故同型）
- **首个视频模态条目 Wan 2.1 T2V-1.3B**：按 §57 防漂移锁三处同波登记（MODEL_MATRIX + `BUILTIN_MANIFESTS` + `CATALOG_IMAGEGEN`），manifest 新增 `modality` 一维（默认 image，**存量条目零改动**），页面形态由派生值驱动——**不新增视频 tab**（400dp 顶栏宽度硬账）
- **就绪文案不再谎报**：视频模型选中后明写「视频生成尚未接入，不能出图」（旧文案统一承诺「可以出图」）；后端不再硬编码显示 CPU，按实际 backend 渲染
- **OpenCL kernel cache 环境变量删除**：本 vendored 引擎无该变量的任何消费者（ggml-opencl.cpp 只读八个 env）且旧值指向不存在的宿主包——双重无效，**定性为死变量删除**而非改对路径

### 在飞任务与资源安全（2026-09-08，IMAGEGEN_QUEUE_SPEC v0.6）

- **加载/卸载移出 native 队列线程**：`nativeLoadModel`（分钟级、持 `g_mutex`）与 `free_sd_ctx`（GB 级权重数十秒）不再阻塞同队列后续调用——用户可感知面：**按「停止」没反应**
- **幽灵任务改为按「产物证据」收编**：水合时不再一律判死——native 写盘通道（txt2img）产物已落盘且**严格唯一**则收编为 success（`durationMs` 取实测落盘时刻）；JS 写盘通道（DreamLite/超分/反推/TTS）续体随运行时销毁，不可能有产物，**不去造假收养**
- **失败文案与实测对齐**：旧文案「应用在上次生成中被强制退出」与 `pidof` 前后相同相矛盾——真实发生的是 MIUI 回收 Activity 导致 RN 运行时重建，改按通道说真话

### 幽灵任务治理真机闭环与死锁根治（2026-09-08，IMAGEGEN_QUEUE_SPEC v0.8）

- **水合内自锁根治**：native 产物收养分支为拿 `outDir` 而调 `init()`，而 `init()` 末行 `await ensureReady()` 等的正是本次尚未 settle 的水合 → **整条写路径永久挂起**（真机表现：重启后 running 卡永不结束）。改为只取路径的纯函数 `imageOutDirPath()`（`init()` 共用，路径仍单点定义）
- **计时起点守卫**：水合出的 running 卡无本进程 `genStartedAt`，无守卫时把 epoch 秒当已耗时渲染成 `1788871961s`；起点缺失改显 `--`（与跑分面板缺值同一记号）
- **失败文案再收一格**：删掉「界面被系统回收」这一因果断言（真机证明仅销毁 Activity 时任务照常跑完并落盘），只写可观察事实
- **真机验收**：JS 通道分支 `adopted=0 failed=1`（活库终态为新文案）；native 收养分支 `adopted=1 failed=0` + `duration_ms` 实测 + 相册计数 +1（产物文件为受控注入，证明的是收养机制而非自然恢复，夹具已清）
- **顶栏模型胶囊模态标记前置**（项 40）：真机像素证据 `[Wan] [视] Wa…`，修前 `[视]` 被截不可见；零新增控件

### 通话模式与语音链路（2026-09-04→09-07，首版→v2.4）

- **电话模式落地**：顶栏电话图标 + 通话 overlay 全复用现有链（录音/ASR/AgentRunner/流式 TTS）；v2.1→v2.4 多轮真机修复：控制区换位防误触、hooks 顺序致命修、波形语义定案、字幕顺序契约、任务卡不入流、对话流铺满主区 + 真实振幅通道
- **语音链路单一化**：ASR 收为单一路径；TTS 播报门合并 + 引擎能力表；stop 噪音按事实定性根治；录音启停三路径归一（原生忙即报错，不再拿到同一个文件）+ 权限错误分流
- **电话轮单一状态源**：拆掉第二判定源，消除双状态并存；管家复读破口同步根治

### 链式审计 CHAIN_AUDIT W1–W8b（2026-09-05→09-07）

- **队列失败可见性收口 + 队列/保活单状态机**；死码纯删（队列胶囊与跑分云提交残留、双份常量）；`SemanticColors` 手工副本拆掉、模型族徽章色收编 token
- **会话仓储区分「记录不存在」与「数据库故障」**（旧写法把故障读成不存在，会谎报为空会话）
- **图标线条语言归一**：电话/通话页图标被填成实心→单一描边口径（有效描边粗细归一 2.00），图标尺寸裸数字收口至 `iconSize` token（584 处，像素零变化）
- **夜间长任务跨端改名**：`VideoTaskService`→`NightTask`（词面先治理后改名）并迁移通知渠道；指南针七条空标签补 regex，立「登记面↔执行面」双向对账闸

### 测试与构建基建（2026-09-04→09-06）

- 新增 `safeInterval` 轮询原语与两个测试/异步收口闸门；补全落后 spec 的全局 mock（消除整类假失败且不引入 flake）；纠正四处组件测试 theme mock 路径错配；`actionRegistry` 两用例取错 store 实例修正
- `postinstall` 改跨平台 node 脚本（Windows 下 `.sh` 是「回声执行」，从未真正跑过）；收口 `@react-native-voice` 孤儿依赖，修复**从未真正生效**的 onnxruntime 补丁

## [2.0.1] - 2026-09-03

### 聊天页慢速回归修复 + 跑分卡数值位数修复（2026-09-03，大王报障两项，task-47d 窗口）

- **A1 跑分卡单位换算修复（大王报障：内存 16G 显示几万 G）**：PerfMiniRow 两处 PSS 显示（大字/内存胶囊）缺 KB→GB 换算（pssKb 直接喂 gbTinyFmt → 4.2GB 显示成 4404019.0G），与 PerfPanel/AssistantTurnFooter 峰值/PerfHistoryModal 同口径对齐（/1024/1024，组件 2026-08-27 ae26403 重构引入即错）；新建 PerfMiniRow 单测 5 例钉死换算与 N/A 契约 + AssistantTurnFooter 峰值换算哨兵断言
- **A2 回复慢真机取证（K90，大王报障：新会话也慢、所有聊天模型都慢）**：历史回复 footer 实测 104ms/token / 9.61 tok/s / **73007ms TTFT**（「正在准备 100+ 秒」复现）；logcat 加载时序证实 2B 主上下文 n_threads=6 正常（n_threads=4 属管家 promptWriter 独立链路写死）、CPU 是 K90 唯一稳定路径（OpenCL 仅支持 Q4_0/Q6_K，Hexagon 加载 2B 即 App died）——**慢的放大器 = 11 工具 schema+grounding 全量常驻 prefill + enable_thinking 默认 true**
- **A2 任务驱动工具裁剪（新模块 services/talents/taskGating.ts）**：chitchat 仅常驻轻工具（datetime/calculate/note_save/search_memory），web_search/read_url/device_control/writing_doc/render_html/read_html 按显式唤起词补注入，write/code/play/adventure 任务会话全量原样；useChatSession tools 注入面与 allowedTalentNames 面共用同一 gate（纯函数幂等保序）；pact.talents 对账基准不动——每轮 prefill 工具开销大幅收窄，模型不再倾向先调工具
- **A2 thinking 默认值回归 false + v5 迁移回退**：defaultCompletionParams.enable_thinking → false（v3 迁移曾强制开启、CPU 上每轮思考流放大 TTFT）；v5 迁移仅回退「迁移注入的 true」（无 reasoning.enabled=true 配对），用户经 thinking pill 显式开启的保留主权；ChatScreen pill 初始态/fallback 同步
- **B1 双 1Hz 采样器合并**：PendingIndicator 自采样 perfHistory 与 chatTurnPerf 回合遥测在生成期叠加两套 NativeHardwareInfo.getPerfSnapshot()——删除组件内自建采样，chatTurnPerf 唯一采样源 + livePoints 订阅
- **B2 assembleContext 静态文件缓存**：SOUL/USER/AGENTS 三静态文件按 mtime 缓存解析（readStaticFileSafe + in-flight 去重），仅 MEMORY 与 FTS5 召回每轮重读；失败回退直读
- 门禁：tsc 0 错 + jest 330 套件 4676 用例全绿（新增 taskGating 13 例 / PerfMiniRow 5 例 / contextAssembler.cache 4 例；2 个既有失败与本次零交集）
- **真机对照闭环（2026-09-03 覆盖安装新版后 K90 重测）**：同会话「重新生成」——TTFT 73007ms→38614ms（**-47.1%**）、tok/s 9.61→9.99；thinking-toggle 显示「启用思考模式」（v5 回退存量迁移注入的 true 实证）

### 跑分数据链路补全 + 出图按钮任务态转圈统一（2026-08-29，大王报障三项，PERF_BENCHMARK_DESIGN v1.4）

- **K90 GPU 频率/功耗多源探测（大王报障：跑分卡 GPU 频率/功耗恒 --）**：GPU 频率改多源候选链（kgsl gpuclk → kgsl devfreq/cur*freq → /sys/class/devfreq 全目录兜底），单源读数 0/受限自动轮换（骁龙 8 Gen 2+ gpuclk 受限恒 0，K90 复现）；devfreq 节点名放宽含 kgsl/mali（MTK `13000000.mali` 不含 "gpu"，旧匹配漏探致 K Pad 平板 GPU 负载/频率一并读不到）；功耗多源链（current_now→current_avg→其它 power_supply 节点 main/bms/fg*\*→power_now 直读），K90/HyperOS battery current_now 常 0/受限实锤；首次探测路径 println 留痕供新窗口构建后 logcat 实证
- **出图按钮任务进行态转圈统一（flux 等 SD 族真机观察缺转圈）**：GenActionBar 转圈条件从 loading/generating 扩为三段同源（loading/generating/queueRunning）——队列执行中按钮同样转圈+灰置（此前仅灰置无动效）；静态链路复核：直接出图路径 loading/generating 全覆盖（loadModel→loading / generate→generating），无模型族差异，队列执行期是本处补强点
- **跑分卡 SSOT 复核确认（大王五问之①）**：5 生图模型（DreamLite/SD3.5/Z-Image/FLUX.2 Klein/Krea2）+ 反推/编辑/放大均走 runGenTask/runCaptionTask→同一 running 任务页→同一 PerfPanel（progressBody 单函数）+ perfTiers 阈值单源，无第二套；成功卡统一 s.preview 容器（文本/图像同一模态）
- 门禁：tsc 0 错 + Panels 27/27 全绿（新增 queueRunning 转圈用例）；Kotlin 层修改待新窗口 Gradle 构建后 K90 真机验证（本窗口不构建）

### UI 一致性升级（2026-08-27，大王五问裁定 + 真机复审，IMAGEGEN_UI_SPEC v5.9/v5.10 + CHAT_UI_SPEC v2.1 + PERF_BENCHMARK_DESIGN v1.3）

- **反推=生图流程（大王真机复审终修）**：反推/编辑/放大与生成同一路径——任务开始即滚入 running 空白任务页 + **完整 PerfPanel 默认展开**（直接复用，不重做不折叠）；叠图 overlay 全删（旧 absolute 叠图与任务页双渲染导致的内容叠加/遮挡根治）；反推跑分卡片与生图完全一致
- **高级参数与提示词折叠平级（大王复审）**：高级参数钮与内容区独立于提示词折叠（原被误包进 promptCollapsed 作用域），折叠提示词后高级参数仍可用
- **预览容器自适应根治顶部被切**：running/failed 任务页 taskPage 去 overflow:hidden + 顶对齐 + minHeight 240——PerfPanel 默认展开时内容超高不再双向裁切（DreamLite 出图顶部 WaveDots 被切一刀的根因），真机铁证：标题顶部完整 + PerfPanel 全展开在场
- **出图按钮吸底 + 提示词卡折叠**：出图/编辑按钮移入新组件 GenActionBar 底部吸底条（KeyboardStickyView 键盘跟随 + safe-area），提示词卡折叠头单行胶囊——折叠后出图按钮一屏可见（大王真机确认通过）
- **聊天页跑分卡同步 B43**：PendingIndicator 折线 44→56pt（双线+热力带+坐标轴+演出层，归一 PerfMiniRow 共享）；AssistantTurnFooter 展开层加 axes/tempBand/vivid；阈值/格式器抽取 utils/perfTiers 单一事实源（PerfPanel/PerfMiniRow/Footer 三方共用）
- **聊天页顶部横幅全量治理**：BannerBar neutral 灰底 → surface 实底 + outline hairline（消灭灰色）+ 新增 centered prop；BenchmarkHudBar 灰底 → 跑分金 brandAccent 12% wash + 文案居中；BannerRow html-soft-cap/context-remote-hedged 灰变体 → info 语义 wash + 居中；ActiveTaskBanner chat/prompter loading 态隐藏（placeholder 五分支已表达，双提示冗余）；死代码 ModelNotLoadedMessage 删除留痕
- **反推结果卡与图片参数弹窗溢出根治（大王报障）**：captionFullPage 加 overflow:hidden 防溢出 + captionFullBody 改 flex:1 限高方形内 + 拆为「头行（标题+展开/收起钮）+ ScrollView（提示词可滚 nestedScrollEnabled）」——展开全文不再戳天地、可翻页滚动；OverlayCard 底座加 maxHeight:90% + ImageGenScreen infoItem 弹窗内容包 ScrollView（7行参数+长提示词可滚）
- **反推卡两层叠压根治（大王报障）**：删 caption 成功页的 infoOverlayWrap（absolute 胶囊叠压在提示词卡上），信息行「反推·模型·耗时」合并入 captionFullBody 内部第一行（卡片内容流纵向排列 + hairline 分隔），不再两层叠压；真机实证：信息行 y=459-514 与标题行 y=526-580 纵向不叠
- **预览卡片统一模态 + 反推 200 token 限制（大王报障）**：caption 成功页复用标准预览容器 s.preview（方形 aspectRatio:1 与图像页同大小）内 ScrollView 可滚文本（无边框）+ 顶部信息胶囊复用图像页同一 infoOverlay 组件——文本/图像统一同一预览卡片，删 captionFullPage/captionFullBody 等单独卡片 UI；反推 VLM 输出加 CAPTION_INSTRUCTION「within 200 tokens」+ truncateToTokens(200) 截断，不超生图 prompt 上限；真机实证 caption-scroll 1032×1032 与图像预览同尺寸
- **吸底操作条安全区修复（2026-08-29，大王报障）**：出图按钮条在带手势导航设备上被底边裁切——KeyboardStickyView closed=0 贴窗口物理底边而 bottomBar padding 8px < 安全区；KeyboardStickyView 内包 surface 背景垫层（paddingBottom=insets.bottom 内容上移 + 背景延伸到底无断带），同聊天输入条 insets 避让设计语言（IMAGEGEN_UI_SPEC v5.11）
- 门禁：tsc 0 错 + eslint 0 问题 + 受影响 10 套件 126 用例全绿；K90 真机验证（折叠/吸底大王确认 + running 页 PerfPanel 完整默认展开实证截图）

### 上下文治理极限化（2026-08-26，大王裁定「探索上限」，CONTEXT_COMPACTION_SPEC v1.2 + CHAT_UI_SPEC §18.6 v3.8）

- **策展表 v2 重排 + 设备感知预算**：Qwen3.5-4B 4096→**16384**（大王实测可用）、Qwen3.5-2B/MiniCPM5-1B 24576/16384→**32768**、Ministral-3-3B→24576、Gemma-3-4B→32768、LFM2.5-8B→24576、LFM2.5-2.6B→16384（尺寸档同步上探）；策展预算从固定 4GB 改为 `resolvePssSafeBudget`（启动实测可用内存、上限 9GB、fallback 4GB）；KV 保持 f16 不加量化旋钮（锋利不预设）；`CURATED_TABLE_VERSION=2` 版本化拉齐（preset 低档随表升级一次性升档，解除只降不升钉死；user 主权不碰）；启动审计守卫语义不变（预算值换设备口径）
- **压缩大块化**：目标线 70%→`COMPACT_TARGET_WATERMARK=0.5`（触发 0.8 压到半水位，一次顶 10+ 轮，行业对齐 Claude Code auto-compact / LangChain SummaryBufferMemory——治「每次只压一两轮」小额滚动）；摘要输入预算 6000→12000（16K 档一次吃下压到半水位的 slice）；`TOOL_BASELINE_TOKENS=4500` 从注释沉底 + 策展门禁断言（每档 nCtx ≥ 基线 + 对话窗 + 生成预留）
- **死代码清除**：`recommendNCtx` 内存梯子（16G→8192/8G→2048 启动向下保护）删除——正是「默认上下文都很短」的现役源头之一，职责由启动 PSS 审计完整覆盖（App.tsx 同删）
- 顺手修复存量测试腐化 3 处：AboutScreen/modelCatalog（Klein 准入 3→4）/ModelStore（InfoDialog 迁移断言）。门禁：tsc 0 错 + 受影响 19 套件 410 用例全绿 + 全量 4572 过（存量 2：invariants 已知基线 / RN mock 环境 2 套件）；待 K90 真机验证（新档加载 PSS / 多轮压缩触发次数 / 质量 A/B）
- **真机验证闭环（2026-08-26 K90 25102RKBEC 人类模拟路径 + scrcpy 监督，MASTER_LOG §96.5）**：①策展 v2 生效铁证——原生层 `llama_rn_context_mtmd:684 n_ctx=16384` + 顶栏/回复者变「通义千问 4B」；②PSS 实测——加载稳定 **4.15GB**、推理后全量驻留 **4.74GB**，进程全程存活（16K f16 KV 在 K90 站得住，距 6GB 硬线余量 ~1.3GB）；③真实推理——5275 tokens prefill + 思考模式，TTFT 336s、2.79 tok/s、回答正确无复读（对照管家 1B 复读）；④多轮压缩实测转观察项（16K 余量 ≈ 20+ 轮短对话）；⑤过程中确定 HyperOS 输入三通道结论：scrcpy 窗口鼠标最稳（记入经验记忆）

### 跑分演出与基准测试总控

- 生图跑分卡坐标轴+复合图+分级色+演出层（2026-08-25，B43 大王反馈收窄，IMAGEGEN_UI_SPEC v5.7 + PERF_BENCHMARK_DESIGN §10.5.1）：①**坐标轴**——左 Y 刻度按维度单位（PSS→GB/负载→%/温度→°C/功耗→W）+ 底部 X 时间刻度（1Hz 采样索引差=相对秒）+ 水平/垂直网格 + 5GB/6GB 阈值虚线端点标注（虚线语义可读化：紫实线=功耗 #BA68C8，橙虚线=5GB 逼近，红虚线=6GB 硬杀）；②**叠全改复合图**——PSS/功耗折线 + CPU/GPU 负载柱状 + 温度热力带（30→60°C 绿→橙→红），五通道不糊、温度不再与 PSS 主色同橙撞色；③**演出层 vivid**——最新点呼吸光圈 + 彗星尾 + 示波器扫掠光（Animated JS driver，超跑感）；④**指标分级色全接入**——温度/功耗/CPU 频/GPU 频/步耗时两档阈值变色（阈值表登记 §9.2，正常继承中性不再全黑）；⑤**「叠全」chip 置最左**；⑥叠全**图例行**（色点+通道名）。门禁：tsc 0 错 + 54 用例全绿（新增 4 用例），复用方（PendingIndicator/AssistantTurnFooter）零回归；含 v1.2 面板四修前序（去 SoC 小字/弃灰底 hairline/加宽缩字/默认叠全 + jest modulePathIgnorePatterns 基建修复）同链收编；待真机 K90 复验动画帧影响与复合图观感
- 基准套件真机全链路验证通过 + 标准负载契约三次修订（2026-08-25，K90 人类模拟路径 + DRC 导航，PERF_BENCHMARK_DESIGN v0.7）：①诚实失败路径 ×3 验证（聊天/生图模型未加载、推理超时，均复位无半态）；②契约血证修订：LLM 用例新建「基准测试」会话（旧会话 3595 tokens 携带致超时）+ 思考模式显式 completionSettings 钉死关（同机开 >600s/关 77s；override 不入会话参数实证）+ 生图赛道改 generateDreamLiteEntry 页面同源入口（自带按需加载，免双引擎常驻预载）；③全套件跑通：LLM 77s（10.0 tok/s）→ 生图 54.0s（11.6 s/步）→ 耐久 42.4/46.7/42.5s，总时长 4m23s，综合分 46 · 段位走地鸡（MEM 0=双引擎常驻 PSS 峰值破 6GB 硬杀线 / THM 100 / STB 53 / SPD 无基线诚实置灰）；④分享链路验证：系统分享面板唤起 + 文本摘要正确；浅深双模式截图存档；G5：双引擎常驻 PSS 5.76GB 实证；⑤设备侧铁证：HyperOS 双引擎常驻触发 OEM 内存配额 signal 9 杀进程——跑分软件本身成为内存安全分的活证据
- 跑分演出升级与基准测试总控（2026-08-24，B39，PERF_BENCHMARK_DESIGN §10 v0.6，大王裁定：跑分是安慰剂，过程才是药效）：6D 洋葱排查收敛后六波长链落地——①PerfMotion 统一动效引擎（AnimatedNumber 追式缓动首帧锚定不演假动画/保留真实毛刺、OdometerNumber 逐位翻滚、ScoreReveal 揭幕狂飙+光圈+震动，三页共用；跑分金复用 brandAccent 不造新 token）；②聊天页升级不重造：footer 行2 数值接动效 + tok/s 迷你速率条，PendingIndicator 阶段色条（既有 token 二态）+ 心跳波形（卡住/停止平坦=诚实）+ 工具期差分速率（复用 1s 心跳零新定时器）；③生图页 PerfPanel 条形图→SVG 折线渐变面积图（5/6GB 阈值虚线+峰值打标，预览卡片内不溢出红线保持）+ 全数字动效 + 胶囊负载分档变色（砍步耗时环：无分母不画假环）；④基准页原地改造三用例总控台（推理/生图/耐久，自动导航到聊天页/生图页跑真实负载，复用 registerChatSender 调度链 + imageGenStore.generate 零新链路，1Hz 随采→perfScore SSOT 四轴雷达+段位走地鸡/战斗鸡/神鸡，HUD 条可终止）；砍除链：api/benchmark.ts 云提交整体删除、bench() 合成负载/高级参数/双内存通道删除、旧协议结果诚实标记不洗数据；⑤跑分卡分享：纯 JS 像素光栅化（七段码+5×7 点阵，零依赖零用户内容）+ RN 内置 Share（url+文本双带）——不发公网，成绩只住手机里；⑥l10n benchmark.suite 段 en/zh/zh_Hant 三语。门禁：tsc 0 错 + 新增 40+ 用例全绿 + l10n validate；待真机验证（套件全流程+分享+浅深双模式）

### 生图性能

- 跑分卡三修（2026-08-24，ADR-0008 修正）：①**实时数据恒 `--` 根治**——1Hz 轮询 `syncPoll()` 原为手动调用（仅 `loadDreamLiteEntry`/SD generate 路径），DreamLite `generateDreamLiteEntry`/`editDreamLiteEntry`/`upscaleImageEntry`/`runCaptionTask` 在引擎驻留时直接 `generating=true` 从不触发轮询 → `perf` 恒 null；`syncPoll()` 挂入构造器 `nightTaskReaction`（`loading||generating` 翻转处），一处覆盖全部生图入口；②卡片加宽——`taskPage` padding 16→10（面板向预览图宽度靠拢，不超预览卡片）；③底行显示不全根治——指标行横向 ScrollView → `flexWrap` 换行网格（每行 4 项×2 行），7 项指标+历史按钮全部可见。门禁：tsc 零错 + PerfPanel 相关 9/9 + ImageGenScreen/store 873/874（1 例 Panels.test `统一文生图` 为存量失败，与本修无关）
- 专业跑分面板四阶段落地（2026-08-23，PERF_BENCHMARK_DESIGN v0.3，大王裁定专业跑分+落盘回放）：写轮眼调研（安兔兔/Geekbench/3DMark/PerfDog）+ 自学习基线实证后长链落地——①P1 数据扩展：HardwareInfoModule getPerfSnapshot 增 6 指标（CPU 频率/GPU 负载/GPU 频率/温度分区 cpu+gpu/功耗），sysfs 平台探测（Adreno kgsl 优先、devfreq 次选）+ 路径缓存 + N/A(-1) 降级；NPU 利用率无标准 API 诚实模式（不编造）；②P2 面板横版化（预览卡片下半截）：折叠头一行（PSS 大字阈值色 + CPU/GPU/温/功耗胶囊 + SoC 设备小字）+ 迷你曲线条（叠加线 PSS/CPU/GPU/温度/功耗切换）+ 横向指标行（频率/分区温度/功耗/步耗时）+ 历史入口；③P3 落盘：perfRecorder 任务级 JSONL（begin/append/finish + 50 条保留 + 被杀断点轨迹保留），store 任务生命周期接线（beginTask→建文件/1Hz append/finishTask→summary）；④P4 回放：PerfHistoryModal（列表→播放光标逐点推进→统计卡→跑分卡）+ perfScore 分数体系（内存安全=距 6GB 硬杀线余量/温控=温升率/稳定性=峰均比反向，无基线三项加权）。门禁：tsc 0 错 + jest 新增 23 全绿 + Gradle SUCCESS；待真机（K90 GPU 负载/功耗读数 + 落盘回放）
- 放大模型升级与双档可选（2026-08-21，A' 定稿，IMAGE_GEN_UPGRADE_PLAN §6.20）：动漫高清档换官方图片级 x4plus_anime_6B（RRDBNet-6 17MB，静态图质量实锤优于视频级 animevideov3，代价单 tile ~10s）；保留 animevideov3 为「动漫快速」档（快约 4 倍）双档可选（SRStyle 三值 + FILES 三件套 + UpscalePanel 三选项）；推理 EP 加 NNAPI（K90 实测全档收益 1.7-2.7 倍——anime_fast 22.3s/anime 67.6s/general 218.5s vs 小米 13 55.4s/185.0s/~370s；8 Gen 2 回退 CPU 无副作用）；PasSR 无公开权重调查实锤放弃；assets 标记 .v4 强制重复制；真机 DRC 全链路：anime_fast 2× 12.0s / anime 2× 47.3s / 4× 56.4s / general 2× 133.6s，像素取证三档彩色无回归
- DreamLite TE 切 NNAPI EP（K90 实测 TE 编码 -38.5%、全流程 -29.1%；小米 13 持平自动回退，单配置保留）

### 修复

- 聊天生图管家提示词增强「鹦鹉学舌」根治（2026-08-27，CHAT_UI_SPEC v2.2 + IMAGEGEN_MODEL_TRAINING_SSOT v2.5 + MASTER_LOG §101）：报障「生成一个苹果」扩写出海边美女提示词——根因：SYSTEM_PROMPT v3 把 few-shot 示例（女孩海边散步）以纯文本内嵌 system 消息，1B 模型指令遵循弱 + 短输入 + temperature 0.7 → 直接复述示例而非扩写真实主题，且扩写输出零校验直喂生图引擎（静默污染出图）。修复三件套：① 示例抽为 SSOT 常量改 user/assistant 示范对话轮（真实输入为最后一个 user 轮，续写位置正确）+ system 增反复制指令；② temperature 0.7→0.4（确定性改写任务低温抑噪）；③ isParrotingExample 检测闸（词重合 ≥70% 且命中 ≥15 词判复读，只拦几乎原样复述、同主题独立改写不误伤）命中显式抛错 → 回退原文 + 任务卡标「提示词未增强」（复用 enhancedFailed 通道，显式失败不静默）；失败语义由静默返回 null 改显式抛错（chatImageTask/albumBook 两调用方均已验证安全）。门禁：tsc 0 错 + 新增 promptWriter.parrot.test.ts 5 用例 + chatImageTask 9 用例全绿（14/14）；待真机复验（发「生成一个苹果」预期提示词围绕 apple）
- FLUX.2 Klein 生图马赛克根因终局 + CPU 兑现正确性（2026-08-26，13 组对照实证）：Klein 在 OpenCL（Adreno K90 + Mali K Pad）出马赛克/品红，**根因=vendored ggml-opencl 通用内核对 FLUX.2 张量 shape 的 bug**——与量化无关（Q4_0/Q4_K_M/Q4_K_S 全纹理）、与内核变体无关（fp32 通用/fp16-tiled 均坏）、VAE/TE/cfg/分辨率/治理组全排除；CPU（桌面+端侧）干净、Z-Image(FLUX.1) OpenCL 干净 → FLUX.2 特有 shape（txt_in K=7680/img_in K=128/32 通道 patchify）触发。桌面复现被 vendored 设备门禁（白名单/fp16/subgroups）拦截，需移动端 OpenCL 逐 op instrumentation 修内核（上游级，专项立项）。交付：Klein 默认后端精确切回 **CPU** 兑现「能跑」（正确、慢 ~5h），保持 experimental 不误导用户；仅改 backend 单字段，不回滚其它更新。
- DreamLite 非方形画幅生图失败根治 + 编辑单契约（2026-08-24，三机逐台取证，MASTER_LOG §87）：平板 2:3（832×1216）任务 4 步采样完成后死于 VAE 解码（`invalid dimensions for latents Got 152/104 Expected 128/128`）——根因：部署的 vae_decoder.onnx 为静态形状导出（输入写死 [1,4,128,128]），违反官方七档训练桶契约（静态形状是我方 ONNX 导出副作用）；三机部署漂移实证（MD5）：小米13=动态版可用、K90/平板=静态版必败（K90 08-19 同错历史日志补证）。修复（单一版本无设备分叉）：①统一标准件 vae_dyn.onnx（与静态版计算图/权重全同仅形状元数据动态）覆盖推送平板+K90，平板真机同画幅对照实验闭环（imagegen.done 152.2s + PNG IHDR 832×1216）；②DEVICE_DEPLOYMENT_SOP.md 第 9 项改源 + 注明两文件字节数相同必须 MD5 核对（4e6f552e…）；③编辑单契约：新增 DREAM_EDIT_SIZE=1024，生图页三处编辑路径固定 1024²（旧为 min(画幅) 桶外方形糊图风险），与聊天内联编辑/相册封面统一；④FLUX.2 klein manifest note 如实化（旧「4 步 1024px」为照抄 Box 清单失实，端侧尚无实测；暂走 512 级档位，升 1024 档待真机证据）。门禁：tsc 零错 + ImageGenScreen 4 套件 42 用例全绿（含新增编辑固定契约回归用例，顺手修复存量腐化断言「统一文生图」）；欠账：K90 非方形实测待 FLUX 长任务结束
- 记忆时效性三闸治理（2026-08-23，task-3g4 闭环，AIOS_MOBILE_MEMORY_GOVERNANCE 缺口 E）：web_search 真机事故复盘——K90 记忆库混入时效新闻（08-22 "UN Climate Summit"=fact）、瞬时状态（"等待web_search工具可用"=fact）、女妖自述/寒暄多条，模型召回后编造旧闻当新闻、复读失败状态 "not enabled"。三闸：①写入侧 EXTRACTION_SYSTEM v3 排除清单新增三类（瞬时状态/时效内容/失败记录）+ fact 定义收严「长期稳定（跨天仍成立）」；②召回侧 RECALL_DISCLAIMER 统一前缀（useChatSession + butlerContext 收口）：历史片段标注「可能已过时，仅作背景参考，不得当作当前事实」；③治理侧 GOVERN_SYSTEM 新增删除指令（瞬时状态/时效内容/失败记录/自述寒暄——蒸馏自然消化历史污染，不依赖人工清理记忆库）。门禁：tsc 零错 + 9 套件 82 测试全绿（含 v3 提取语义/蒸馏删除指令/召回前缀断言）
- TTS 生成链路噪音/失败根治（2026-08-23，B37，MASTER_LOG §74）：音频工坊合成产物全是低频轰鸣噪声——三引擎根因各异全部实锤：① kokoro 模型（onnx-community）缺 sherpa metadata（sample_rate/n_speakers/has_espeak/style_dim）→ 初始化必失败；tokenizer.json 非 sherpa tokens.txt 格式；② kitten 模型（palshub 0.8）本身坏——onnxruntime 直推任何音色都输出同一噪声，换 sherpa 官方 kitten-nano-en-v0_1（另存 kitten_sherpa.onnx）；③ supertonic unicode_indexer/voice style 为 JSON，sherpa 要求二进制 .bin。核心认知：fork 播放链路与 sherpa 生成链路对同一模型文件格式要求不同。修复：TtsModule.kt 三处路径 + 新增 sherpaConvert.ts（下载后 JS 转换 tokens.txt/unicode_indexer.bin/voice bin）+ 完整性检查同步；真机验证 kokoro（241Hz 基频 500-2k 34%）/ supertonic（486Hz 36%）标准语音，kitten 内容正确（fp16 设备音色偏闷）；门禁 tsc 零错 + 195 测试全绿；下载源修复登记 task-b37 待办

- 工具调用失败根治：指南针三字段下沉（2026-08-22，task-a7e2 闭环，WORKSPACE_TOOL_ERROR_FEEDBACK_SPEC v1）：聊天页「read_url 失败 only http(s) / writing_doc 失败 WRITE_FAILED」成终局——根因：错误回传只有定位缺导航（模型不知怎么改而放弃）+ 无重试纪律 + WRITE_FAILED 吞错。升级：①TalentResult error 加可选 guide（正确调用示例），AgentRunner 拼进 role:'tool' 回传（定位+导航，模型按示例自纠）；②collectSystemPromptFragments 加全局重试纪律（失败先修正重试，同一工具连败 2 次才可放弃并如实说明，不新增计数状态机）；③WritingDocEngine 写动作前 findProject 校验（PROJECT_NOT_FOUND + init 示例，非兜底不自动建目录）+ catch 透传真实错误（WRITE_FAILED: <原因>）；④ReadUrlEngine description 声明只认 http(s) 完整网址（本地路径不是 URL）+ 两处错误带导航；⑤AdventureStateEngine 同类吞错修正；⑥观测：tool.error 事件落盘 + COMPASS CP-APP-009 登记；文档：docs/workspace/WORKSPACE_TOOL_ERROR_FEEDBACK_SPEC.md 登记 INDEX；门禁：tsc 零错 + jest 319 套件 4560 全绿 + 文档审计合规
- 历史图「丢失」误报澄清（2026-08-22，B34，非数据丢失）：小米 13 相册为空实为 08-17 构建的旧 debug 包只读 AsyncStorage（B28 后历史 key 已迁移删除）而 WatermelonDB 私有库不被旧包读取——数据完好（私有库 53 条全 success + 图文件 39 张），覆盖装最新包即恢复显示，零数据损失；K90 相册 73 张自始未丢
- 聊天页语音入口可达性修复（2026-08-22，B33）：语音按钮显隐原仅看系统 Voice 可用性（本地 ASR 就绪时入口不可达）→ 改为「系统 Voice 可用 或 SenseVoice 就绪」任一即显示，本地 ASR 离线入口常态化可见
- 音频双引擎全链路断链根治（2026-08-22，B32，GNU 符号版本不匹配）：sherpa-onnx-jni.so（1.13.6 官方包）需求 `OrtGetApiBase@VERS_1.27.1`，maven central 无 onnxruntime-android 1.27.1 → **全链统一 VERS_1.27.0**：① patches/onnxruntime-react-native+1.24.3.patch 固定版本 1.28.0→1.27.0（build.gradle extractLibs 两处）；② jniLibs sherpa so 换官方 1.13.4 包（so 需求 VERS_1.27.0 精确匹配，JNI 面 134/136 兼容）；③ kotlin-api 保持 1.13.6；④ jniLibs 不放 libonnxruntime.so（aar 提供）；⑤ 清 .cxx 缓存 + 删 1.28.0 残留目录强制重配。APK 内 libonnxruntime/libsherpa-onnx-jni/libonnxruntimejsi 三 so 符号版本统一实证；K90 真机 DRC 复验：audio.transcribe ok（130ms）+ audio.ttsGenerate 显式失败「模型未安装完整」（引擎通、模型缺失显式状态）；此前症状：audio.transcribe/ttsGenerate 双双「原生引擎不可用」（dlopen failed: cannot locate symbol OrtGetApiBase）
- DreamLite 生图灰纹理回归根治（2026-08-21，大王复查双机灰纹理）：编辑链路 mask 边界修复（real-dropIdx）只覆盖 edit 分支——generate 分支未设置 real（保持 0）→ realKept=0 → 条件与 mask 全零 → UNet 零条件去噪=灰纹理；修复 generate 分支补 `real = ids.length`（kept 从 0 恢复 seq-34）；K90 真机红苹果木桌图验证非灰（kept=34）；提交 0378b84
- 相册历史覆盖事故根治 + 持久化架构对齐（2026-08-21，大王发现定调，B27）：imageGenStore 持久化迁移 `mobx-persist-store`（构造即水合/写自动持久化/水合前不写盘——磁盘永不被空数组覆盖），删手写 persistHistory；旧 key 一次性迁移；DRC 直调放大（upscale）不再覆盖相册（真机 46→47 追加实锤）；数据恢复：新增 DRC `imagegen.recoverHistory`（开发工具）扫描磁盘重建 legacy 条目——小米 13 恢复 41 条 + K90 恢复 57 条（8/19-8/20 丢失记录全部找回，图文件本未丢失）；MASTER_LOG §64 复盘留档
- DreamLite 编辑链路根治（2026-08-21，task-9f2e 闭环）：编辑出图与源图完全无关——完整根因链三处：① TE 缺视觉通道 + 指令截断 128（官方 edit 模式用 Qwen3-VL ViT 把 512² 源图编码为 256 视觉 token 注入 prompt_embeds）→ 双段 ONNX 对齐（te_vision_visual 视觉编码 + te_vision_lm 融合 LLM，M-RoPE position_ids 端侧构造，桌面逐值验证）；② **原生解码 HWC/NCHW 排布错乱**（ImageGenModule.kt 返回 HWC 交错，VAE 条件与视觉通道按 NCHW 读 → 双通道错乱）→ 改按通道平面输出；③ **prompt mask 边界错**（用 kept=456 含 LM pad 区 hidden，官方只标真实 token real-drop=297）→ 边界改 real-dropIdx。桌面同契约三 seed 稳定对照 + 真机端到端验证（K90：make it snowy → 红苹果保留+背景保留+雪层，与桌面一致）；TE 双段定稿 CPU EP；提交 95511de + a890f60
- 聊天页 UI 三处优化复查修复（2026-08-20，task-6ad 复查闭环）：① **P0 徽章行 N+1 重复渲染根治**——168823b 在 `Message.renderAssistantTurn` turn 级插入徽章行但 `ChatScreen.renderBubble` 未加类型门控，每个内容块再渲染一行（单块 turn 双徽章）；修复 `message.type !== 'assistant_turn'` 门控，新增 `renderBubble.test.tsx` 三用例防回归（turn 不渲染/text 渲染/用户消息永不渲染，反向验证有效）；② **AssistantAuthorRow 逻辑修正**——author.id 硬编码 `'user'` 改真实 `user.id`（实际 userId='y9d7f8pgn'，原判断恒真致用户消息被误判为助手）、意图选择器初始值从消息快照改会话实时 `activeSessionIntent`（消除行为漂移）、非必要动态 import 改静态（实证 store 无 components 引用、无循环依赖）；③ **顶栏等距度量修正**——初版 gap:10 以触区间距为度量，图标视觉空隙实测 73→99px 越修越大；改 `compactBtnLeft`（alignItems flex-start + marginLeft -6dp 补偿 DotsVerticalIcon viewBox 内留白），真机像素验证胶囊↔加号 35px / 加号↔三点 36px / delta 1px。tsc 零错 + 相关套件全绿
- 出图按钮失效根治（2026-08-20，两台真机 + DRC 三重复现）：`onPress={onGenerate}` 直传 async 函数，RN 把 GestureResponderEvent 作为首参传入——`handleGenerate(event)` 入口 `(event ?? prompt).trim()` 抛 TypeError 被 Bridgeless 事件系统静默吞掉（有按压缩放动效但出图零响应）。回归引入点 commit 44689f8 加 `promptOverride?: string` 参数（供 reroll 用），此前无参时 event 被忽略不炸。修复 `onPress={() => onGenerate()}` 显式无参包装 + testID="imagegen-generate"；RNTL fireEvent.press 传 0 参（源码 handler(...data) 实验实锤）与真机必传 event 的系统性盲区——回归防线 `fireEvent.press(el, {nativeEvent: {touches, changedTouches}})` 显式注入 event 模拟真机
- B19.1 上下文压缩链路根治（2026-08-20，小米 13 DRC 真机血证，全链路验证通过）：决策 compact 正确但压缩执行死锁（摘要请求与主生成双硬错 Context is full）。6D 排查定位：估算与实测双源脱节（banner 用 native 实测 vs 治理用字符估算）、无生成预留可单轮跳满、摘要工作集按字符不限 token 可自身溢出（llama.rn ctx_shift 默认 false 硬错）、防抢引擎检查拦死调度链路自身的摘要请求（handleSendPress 先置 inferencing=true，pre-send 压缩同流程内被 1ms 拦截）。根治六项：水位双源校准（resolveWatermark 消费 lastCompletionResult.used 钉底）+ 生成预留（GENERATION_RESERVE=512 触发线含本轮生成预算）+ 摘要工作集预算化（tokenBudgetToMaxChars 1:1 保守折算 min(6000, n_ctx−400)）+ 满态显式失败（饱和跳过压缩直接照发，context-full banner 用户主权，不静默不换引擎——大王裁定换模型不是正道）+ summarizer 防抢检查限定自动选引擎路径（显式引擎=调用方已裁决）+ createNewSession 重置会话级 ephemeral 快照（欠账会话残留致新会话首条误判 saturated）；撤销错误字符串匹配回退补丁；释放量校验（保护区外全压仍不达缺口诚实 null，target 驱动突破 20 条上限）。真机证据链：send-saturated 满态跳过 → 水位 39%→87% 实测钉底爬升 → summary-ok(342字) → context_compacted(7条) → 压缩后 5/5 轮 contextFull=false + 循环二次压缩 + footer「压缩 19」计数 UI 可见
- 幽灵任务治理：强杀后 running 任务永久卡死根治（2026-08-21，K90 真机实证）：app 强杀/异常退出后 DB 遗留 status='running' 条目，水合恢复时无推理进程——原样恢复永久卡在 running 页（空白预览 + 进度卡 + genStartedAt=0 荒谬耗时 1787313652s）；修复 imageGenStore.ensureReadyImpl 水合+迁移完成后统一将遗留 running 置 failed（errorSummary='生成中断' + errorDetail 说明强杀，内存+DB 双写），失败页可复制/重试/删除；单测 imageGenStore.ghost.test.ts 2 用例（幽灵置 failed + 无幽灵零 patch）；真机验证：重装后 logcat「ghost running tasks marked failed: 1」+ UI 由卡死 running 页 →「生成失败/生成中断」报错页

### 改进

- R4-B mock 边界收口（2026-08-27，测试基建三板斧之 B）：11 处 store/imageGenStore 直连改 barrel + imageGenStore mock（25 字段/方法）+ 测试身份适配（4 套件），[ImageGenStore] migration 警告在受影响套件消失；单独跑受影响核心套件全绿（210+115+9+7+3+47）。R4-A（hooks 桶瘦身 208 处）/C（utils 桶拆）待专用窗口（全量随机红根治目标）
- Krea2 Turbo 端侧接入定论：双门槛无招（2026-08-26，MASTER_LOG §99.4）：全驻留 9.9GB 超 K90 OpenCL 全局 7.5GB → OOM 三连；te=disk 因 Krea2 TE 值域 ±1e10 在 ARM CPU f16 溢出 SIGABRT（已回滚禁用）；Q8_0 CPU/CUDA 全 NaN 为上游缺陷。维持 experimental + high-adreno-only，待上游 ARM f16 精度修复或 ≥24GB 设备，无应用层招。
- R3-P1 低风险拆分三项（2026-08-26，REMAINING_FIX_PLAN v1.2）：GenerationSettingsScreen 1231→197 行（-84%，2 hooks + 7 卡片，testID 契约零破坏）；ChatSessionStore resolver 纯函数抽取（completionSettingsResolver.ts，五层优先级链参数注入化）；ModelStore contextConfig 方法组抽取（-460 行，facade+mixin 现役模式，策展三件套入库）；三闸全绿含 0 warning + 3 套件 337 测试全绿。剩余：R3-P2~P5 分期 / R4 测试基建三板斧（专窗）
- R1 size 常量域 + R5 裁定 + R2 底部留白（2026-08-26，REMAINING_FIX_PLAN v1.1）：补 size token 域（minTapTarget=44/controlHeight=36，29 处替换断根「无档人人自造」）；4 项视觉裁定执行；底部留白 8 处结构修复（bottomOffset 双语义实证、insets/表达式版、无新魔法数）；三闸全绿 + 22 套件 267 测试全绿。剩余：R3 肥件拆分（P1 下波优先）/ R4 测试基建三板斧（专窗）
- 遗留收口全面修复升级方案（2026-08-26，POCKETPAL_UI_REMAINING_FIX_PLAN v1.0）：三专工全量排查定稿——①B59 拆分方案（ModelStore 3766 行→7 方法组 5 期，P1 当场可做）②尺寸域缺失发现（44/36= size 域缺失，补 minTapTarget/controlHeight 常量断根 22 处）③worker 泄漏真话（非句柄泄漏，测试基建累积内存压力，当场修 2 处：PendingIndicator.Dot cleanup + MarkdownProvider 直连）。本轮当场落地 6 处低风险修复（三闸全绿）；剩余 R1-R5 五批分期方案已定稿。真机验证设备：小米 13（K90 占用）
- 标题族补档归档（2026-08-26，PLAN v1.8，B56 系列闭合）：大王裁定后补 typography 档——headlineH2(24)/headlineH3(20)（填补 16/18/22/28 标题区间隙，跟随 headlineH1 命名，均 Inter Medium）；标题族 6 处归档：20×2/24×3 等值替换（零视觉回归）、26→displayS(28) 就近档、40/26 字形豁免登记。依据：20/24 是 4pt 网格值（非野值）+ 标题层级应连续完整 + 补档保留层级（优于归就近档的塌缩）。至此 B56 token 卫生系列全部闭合，唯一剩余为 44 触区/28-150 定位大距（结构修复类）
- 12.5/13 小字归档 + worker 泄漏缓解（2026-08-26，PLAN v1.7）：12.5 小数 4 处→captionM、13 无档 1 处→uiM（零感知）；标题族 11 处豁免登记（字形尺寸/标题层级设计意图，归档会塌缩视觉层级——留设计裁定）；jest.config 加 workerIdleMemoryLimit 512MB 缓解全量跑累积污染（随机失败 5-8→3，失败套件单独跑全绿非回归），根治登记专项待定位全局句柄泄漏源
- B56③ 收口（2026-08-26，PLAN v1.6）：fontSize 等值映射 219 处/56 文件（11→captionS/12→captionM·uiS/14→bodyS·uiM/16→bodyM·titleS/18→titleM，零视觉回归）+ DatabaseInspector 工具屏整文件归一（间距/颜色/圆角/字号全 token 化）+ 标题族 20/24/26/40 豁免清单（11 处待逐处裁定）；至此 B56 token 卫生系列①②③全部完成（等值替换 942 + 高频归一 217 + 颜色 116 + 反推紫 + fontSize 219 + DatabaseInspector）；全量测试 314 suites / 4470 tests 全绿（CircularActivityIndicator cleanup 修复消除泄漏）
- B57-④ 收口 + 反推紫登记（2026-08-26，PLAN v1.5）：Switch 收口 24 处（paper→ui/Switch，accessibilityLabel 全补齐）+ spinner 三源归并 21 处（paper/RN ActivityIndicator→CircularActivityIndicator，全仓清零）+ 动画泄漏修复（Animated.loop cleanup）；反推紫 #6a1b9a 登记 theme.colors.imageInsight 替换 3 处；DS 重复组件收敛至此全部完成（WaveDots/Progress/Chip/Switch/spinner 五件套）
- B56① token 数值对替换 + B60 单槽 v2（2026-08-26，PLAN v1.3）：942 处等值替换/92 文件（spacing/radius/fontSize 落 token 引用，radius 24 归 l 档不扩档）；生图加载两入口前置管家就绪联动（imageGenStore loadModel/loadDreamLiteEntry，幂等非硬闸门）；修复 B58 拆分引入的 infoDialog spyOn 只读 getter 回归（AboutScreen/ModelStore 测试 2 处）；485 处无档位评审清单待裁定
- B57 重复组件收敛①②③（2026-08-26，PLAN v1.2）：三点动画三合一（删除 LoadingBubble 僵尸 + useWaveDots 参数化入 ui/WaveDots + 5 消费点迁移，旧 hook git rm 留痕）；进度条统一（新建 ui/Progress，8 处迁移含 paper ProgressBar 全仓清零）；chip 收口（ui/Chip outline 变体 + color 语义色 + 4 处动作胶囊迁移）；测试 677 用例全绿
- 生图页 UI 优化：出图按钮任务期灰置转圈 + 模型下拉选中描边圆角统一（2026-08-26，B59，MASTER_LOG §97）：出图/编辑按钮 loading/generating 双态灰置（surface 底 + onSurfaceVariant 字 + primary 转圈，转圈覆盖引擎加载期——此前加载期按钮零反馈，首次出图加载模型最耗时时最需要），未加载引导红线不变；模型下拉选中行圆角 8 → 32 对齐浮层面板整卡（音频引擎下拉同样式一并统一）；Panels 22 用例全绿
- B55①带动作 + B58 布局锚点 + 弹窗函数/呈现拆分（2026-08-26，PLAN v1.1）：带动作 Alert 3 处 → confirmDialog（exportUtils 分享/保存选项、androidPermission 去设置）；命令式弹窗函数拆出零依赖 api 层（ui/ConfirmDialog/api + ui/InfoDialog/api，Host register 挂接，工具层改引 api 根治 import 链崩溃）；查看器按钮 insets 感知（TextMessage/ChatView）、DownloadOverlay 对称化、EmbeddedVideoView 三层 flex-end 流式、小锚点 spacing 表达式；token 档位裁定（spacing 不扩档归 4pt 节奏 / radius 补 24 / 40px 字形豁免）
- B52③ Alert 迁移收尾（2026-08-26，DESIGN_SPEC v3.25）：**信息型 19 处 → infoDialog + 二元确认型 17 处 → confirmDialog**（MemoryScreen 删除/治理/清空、ModelDirs 移除、ModelFileCard 删除、ProjectionModelSelector 重载/删除、ProfileSheet 登出、VoicePicker 引擎删除、DevTools Reset、GenerationSettings 清缓存、SquarePalCard 下载/切模/删除、ServerDetails 删服务器、HeaderRight/PalHeaderRight/AuthSheet×9/PalDetailSheet/ContentReportSheet/SidebarContent/ChatInput×5/exportUtils/ModelErrorReportSheet/PalGenerationSettingsSheet 等）——**测试 12+ 套件全量同步**（ConfirmDialog mock + infoDialog 断言），277 用例全绿；**特殊保留 8 处**（服务器多选/文件三选一/带动作按钮/用户在途文件/safeAlert 封装）挂 B55 专项；B53 modelCatalog 在途（Krea2 并行窗口准入未登记 MODEL_MATRIX）、B54 评估完成（联动在编排层，待并行窗口收口）
- 全量链路审计 + B52 收尾（2026-08-26，CHAIN_AUDIT_20260826 全面方案报告 + DESIGN_SPEC v3.24）：①**门禁全链路走查**三闸全绿（guard/lint:prettier/eslint .）+ tsc/l10n/fonts 全过；②**上轮欠账复核**：8 项中 3 项真落码（TTS 镜像/写作 tab/孤儿）✓、2 项部分（InfoDialog 确认型挂批/朗读菜单）⚠️、1 项账实不符（图标残留 12 处）❌→已清、2 项架构未动挂 B54；③**B52 执行**：图标 12 处全量 token 化（theme.iconSize.m/l）+ 长按菜单「全文朗读」落地（ChatView speak 项 + l10n 三语 + 测试 mock 补 iconSize）——grep 零残留、52 套件 716 用例全绿；④**自纠**：invariants 白名单补 DownloadErrorDialog（B46 引入缺口，DESIGN_SPEC §7 要求每波同步）；⑤**6D 洋葱诊断**：根因=预记账无双证校验 + 并行窗口账实互扰 + 挂账无批次；⑥**双证制入 SOP**：「落码=代码证据+测试绿」、「挂账必挂 Gap Ledger 批次」、「窗口收口必 push」；⑦文档治理：INDEX 补 08-25/26 审计登记、DEV_BACKLOG P1#1 销账、星图勘误补治理批与 219 事件；⑧遗留：B53（7 套件红测试，与并行窗口在途改动同源，待对齐）、B54（肥件+单槽）、B52③（确认型 Alert ~23 处迁移 confirmDialog）
- B51：eslint 规则问题全量清零 + 门禁闭环（2026-08-25，DESIGN_SPEC v3.23）：**216 个问题归零——eslint . 全仓 0 错误 0 警告**。①no-inline-styles 59（30 文件内联样式迁 styles，动态样式「基+态」键/组件内变量）；②no-bitwise 42（3 文件二进制解析文件级豁免注释）；③no-void 32（eslintrc allowAsStatement 语句惯用法）；④no-unused-vars 31 / no-useless-escape 18 / exhaustive-deps 13（observer 本地读桥接/latest-ref/表达式提取）/ unstable-nested 9（模块级 render helper）/ no-shadow 6 等；⑤连带：scripts/App.tsx/根 mock 格式清理 + scripts node env（es2021）补配；⑥**pre-commit 挂 eslint 全量 lint**（与 guard:worktree + lint:prettier 三闸）；⑦同期同步 2 个「用户存量 Alert→infoDialog 迁移」测试（IconTile 样式数组 flatten 断言 + useDeepLinking.hubRun）；门禁：tsc 0 错 + 142 套件 1549 用例全绿
- B46/B50 执行（2026-08-25，DESIGN_SPEC v3.22）：①**存量 prettier 1,282 处全仓清零**（src 范围格式化，eslint 仅剩 216 规则问题）+ 新增 `lint:prettier` 脚本 + **husky pre-commit 格式门禁**；②**弹窗范式收尾**——Paper Dialog 4 处全迁 OverlayCard 底座（ModelsResetDialog / DownloadErrorDialog / BenchmarkScreen×2，多动作槽下沉 body 链接，OverlayCard Actions 增 testID），**休眠 components/Dialog 删除销账**，PerfHistoryModal 裸 Modal 已于 3.21 迁 Sheet——底部弹层零裸 Modal、Paper Dialog 零残留；③**4 套件测试同步用户存量 Alert→infoDialog 迁移**（ModelsScreen/ModelFileCard/ProjectionModelSelector/ChatGenerationSettingsSheet——存量迁移前测试全红）；④新增 B51：eslint 规则问题 216 清理（no-inline-styles 59/no-bitwise 42/no-void 32 等，76 文件）；⑤B46 遗留：Alert.alert ~25 处源码使用点待大王裁定
- UI 规范全局整理 + 工程基建修复（2026-08-25，大王决策：修根因/升版登记/修小项/按风险排期，DESIGN_SPEC v3.21）：①**基建门禁恢复**——新增 .gitattributes/.editorconfig + 全仓 2,968 个跟踪文件行尾归一 LF，eslint CRLF 噪音 152,443→0（总问题 152,659→1,498，涉及文件 1,062→195）；7 个误转二进制经 git hash-object 逐一对账无损恢复；②**字号可访问性红线**——22 处 9/10px 清零（captionS 11/14，覆盖 8 组件/屏，SquarePalCard 人为降级回退）；③**PerfHistoryModal 裸 Modal 迁 Sheet 底座**（§12.2，B41 后唯一业务裸 Modal 清除：列表/回放双态 + 二级导航 + 不可见不渲染契约）；④**Gap Ledger 补录 B44-B50**（token 野档 1105+145+239/范式遗留/重复组件/布局锚点/存量 prettier）按风险排期；⑤修正 DESIGN_SPEC 版本行 3.0 不一致与上轮误登记 3.19
- 生图页横幅改造（2026-08-25，大王反馈，IMAGEGEN_UI_SPEC v4.3）：任务完成后弹窗弃屏级 absolute top:458 中间浮条——移入预览卡片（ResultPreview 图区）顶部绝对定位，只压预览卡片不压历史区/创作区，随卡片滚动；去白卡实底 surfaceElevated（大王：不要灰色底）——BannerBar 语义色 12% wash 直接透出（error 红/warning 橙/info 蓝）；瞬时横幅**整卡点击关闭**（保留 ×）+ 3s 自动消失；编辑锁定常驻横幅（不可点关闭，状态同步）；横幅显示期间预览图顶部信息条自动下移不重叠；音频 tab 同一设计语言叠卡片顶部（编辑锁定为生图 tab 专属状态不展示）。门禁：tsc 0 错 + Panels/AudioWorkshopTab 测试 29 用例全绿（新增横幅渲染+整卡关闭+常驻不可点回归）
- 创造工坊抽屉入口图标 v5.4 重绘（2026-08-25，大王裁定，ICON_SPEC §五）：「画笔 × 扳手」→「魔法棒 + 星芒」——扳手工具语义与创造工坊（生图+音频双 Tab）的「创作生成」语义错位；新构图魔法棒沿主对角线（棒尖指向星芒）+ 右上主四芒星 + 左上十字火花 + 右下圆点火花三点围合，AI 创作点石成金语义，20px 缩放下辨识度高；沿用 24×24 全描边 2px 家族规范；唯一使用点抽屉 drawer-imagegen-button，改动面单 SVG + 陈旧注释同步。门禁：tsc 0 错 + SidebarContent 16/16 全绿 + check_icons 合规
- 模型卡片三段式文案（2026-08-22，task-4a1c Box 清单 项2）：DreamLite/SD3.5/Z-Image/FLUX.2 Klein 四个生图模型 note 统一「何时选：…体积：…（精确 GB 拆分）适配：…」三段式——体积数值全部来自 modelCatalog sizeBytes 精确求和 + MODEL_MATRIX 代码注释真机实测（K90/小米 13/Mali 平板），未测项标「待实测」不编造（如 klein 速度）；用户选模型前一次看清「选谁/多大/能不能跑」
- 生图下载存储守卫 + 共享文件去重（2026-08-22，task-4a1c Box 清单 项4/项5）：①**完成态诚实**——生图套件「已下载」判定从只看 main 文件改 main + 全部 extras 逐文件探测（原缺 companion 的套件被误报完整）；②**存储闸门**——生图下载链此前只查权限不查存储（klein ~7GB 级套件入库前无闸门），改单次预扫描驱动：增量判定 = 未存在文件总和（共享 TE zimage_llm.gguf 被 Z-Image/Klein 共用，已存在不占新空间，避免「已装 Z-Image 再装 Klein」被总量误杀），不足显式抛错带精确 GB；③**去重**——预扫描命中的已存在文件跳过下载（显式日志不静默；不做哈希校验——为不存在的损坏场景兜底属预支成本，锋利不做）；单一路径零双扫，零新逻辑复用 catalog 文件清单
- 创造工坊多模态统一（2026-08-23，大王复查·播放器洞察，IMAGEGEN_UI_SPEC v5.5 + AUDIO_UI_SPEC v1.7）：①音频顶栏胶囊弃独立 audioHeaderCapsule 风格 → 与生图 triggerPill 同一设计语言（primary 12% 底 + full 圆角 + primary 1px 描边 + onSurface 文字 + ▾，就绪点内嵌）——同页双胶囊风格消灭；②音频结果区升级**播放器预览窗口**（方形大卡对齐生图预览规格）：中央播放/暂停大按钮 + 时间轴拖动跳播 + 当前/总时长 mm:ss——原生 TtsModule MediaPlayer 扩展 getPlayPosition/seekPlayFile/pausePlayFile/resumePlayFile（无新依赖），JS 500ms 轮询驱动进度；③历史卡改**方形卡**（对齐生图相册 72px 方形缩略图：图标 + 摘要截断），**点击 = 加载到预览窗口**（不再点卡直接播放/复制，操作归预览窗口）——多模态统一：生图=缩略图→大图预览，音频=方形卡→播放器预览，转写=方形卡→文本预览；④生成输入框默认两行（minHeight 44→66，怕用户找不到输入处）；⑤转写段同构（方形卡 + 点击加载文本预览，复制/发送/删除在预览窗口操作条）；门禁：tsc 0 错 + jest 4 套件全绿 + Gradle SUCCESS + K90 真机（播放器跳播/时间轴/暂停/胶囊统一/方形卡）
- 创造工坊全面对齐生图 tab（2026-08-22，大王复查，IMAGEGEN_UI_SPEC v5.4 + AUDIO_UI_SPEC v1.5）：①音频引擎选择弃 react-native-paper Menu → 复用生图 ModelPicker 屏级 overlay 交互（dropOverlay/dropBackdrop 点外收起 + dropPanelAbs 锚定面板 + 行内动作），消灭同页双交互模式；行内 = 引擎名+大小+状态点 + 「下载/删除」按钮（未就绪显下载、就绪显删除，接线 TTSStore deleteNeuralEngine）——composer 三行冗余「已就绪」状态文本删除；②音频结果区升级整卡三态（对齐生图 taskPage）：running = 三点波浪进度卡（复用 useWaveDots + 阶段 + 累计秒）、success = 全文卡、failed = ⚠ 摘要 + 复制报错/重试/删除 三按钮（failTask 已入画廊但此前 UI 只 filter success 不可见——补齐）；③历史条点按联动结果区切换（对齐相册翻页联动，结果区不再恒显最新 [0]）；④m4a/mp3 转码删条（锋利：不做兜底转码，JS 显式只收 wav 16k）；DESIGN_SPEC B32/B35 状态翻 ✅ 已完成
- 创造工坊四修（2026-08-22，大王四问，IMAGEGEN_UI_SPEC v5.3 + AUDIO_UI_SPEC v1.4）：①抽屉入口图标重绘——workshop.svg 画笔×扳手干净 X 交叉（替代 B34 音符构图；画笔沿主对角线带笔尖、扳手沿副对角线带 C 形开口弯头，交叉点居中互不侵入，修 B34 版叠一块）；②音频历史条改横向滚动（对齐生图相册 HistoryStrip：ScrollView horizontal + 固定宽卡片），转写段只列 transcribe 点按复制、生成段只列 tts 点按播放，三域隔离（生图相册 isImageKind 不收音频任务），消灭竖排 slice(0,5) 顶飞 composer；③转写结果卡对齐生图反推卡——默认 3 行折叠 + 点击展开全文 + 操作条补「删除」成三按钮（复制/发送到聊天/删除）；④音频引擎选择（Kokoro/Supertonic/Kitten）移出高级参数 → 顶栏胶囊（当前引擎名 + ⌄ + 就绪点，Menu 三选，audioStore.genEngine 单状态源），兑现「模型只在顶栏」红线（高级参数卡只留音色/速度/步数）
- 抽屉入口三件套（2026-08-22，大王反馈，IMAGEGEN_UI_SPEC v5.2）：①入口文案「画图」→「创造工坊」（zh）/「Studio」（en）/「創造工坊」（zh-Hant，其余语言回退 en，B31 漏改补齐）；②workshop.svg 重绘——全描边 2px 同族（play/alert 语言），画笔斜置 + 音符流出于笔尖对角构图，替代原实心圆散构图；③顶栏生图/音频滑块分段 56→48 再收窄（大王反馈仍过宽）
- 音频工坊 UI 答疑整改（2026-08-22，大王反馈，AUDIO_UI_SPEC v1.3）：「双行输入框」实为产物区空态文案 + 多行输入框双重误解——空态改「暂无音频产物，输入文本后点生成音频」+ 输入框单行视觉（minHeight 44 / maxHeight 88）；「转写卡下一排小按钮」= 纯展示无功能的转写历史横条 → 移除（历史由生图 tab 画廊承载；生成段可点按播放横条保留）
- 创造工坊顶栏滑块按钮 + 模型胶囊缩短（2026-08-22，大王裁定，IMAGEGEN_UI_SPEC v5.1）：①生图/音频双 tab 胶囊合并为单滑块 toggle（同一 pill 容器两段文字 + 高亮滑块 absolute 跟随，点未选中段切换/点选中段不动防误触；testID workshop-tab-image/audio 零变更；比双胶囊窄约 1/3）；②模型选择胶囊缩短 1/3（maxWidth 180→120 + paddingH 10→8），「加载」按钮 flexShrink:0 永不收缩永可见（大王红线）；③K90 真机 uiautomator 取证：滑块两段相邻一体/胶囊 246px/加载按钮完整可见/右缘 48px 不贴边；滑块切音频 tab 成功（顶栏变音频模型胶囊 + SenseVoice 就绪）
- 生图页新手引导交互闭环（2026-08-21，大王思路裁定，IMAGEGEN_UI_SPEC v4.1）：① 非 Dream（SD3.5/Z-Image）未加载时出图按钮不再灰置禁用——点击弹「需要先加载模型」提示 +「去加载」自动展开模型下拉，一步引导加载（再次生成 / 失败重试同链路自动复用）；② 非 Dream 下预览区有图时创作区常驻「编辑」按钮——点击确认后自动切换 DreamLite + 锁定当前图进入编辑预备态（一次点击闭环）；③ 切换模型即清空编辑预备态（防状态残留）；DreamLite 未加载自动加载引擎行为维持不变
- 生图页提示形态统一（2026-08-21，大王裁定，IMAGEGEN_UI_SPEC v4.2 + DESIGN_SPEC §12.4 登记）：底部灰色 Snackbar 全量迁移**顶部横幅**——①位置：absolute 压预览区顶部（白卡实底 + 圆角 + elevation，内嵌 BannerBar 语义色 12% wash，非灰底、不挡底部按钮、对比度合规）；②瞬时反馈（生成完成/保存/复制/反推/错误等 15 处 + 音频工坊 8 处）：3s 自动消失 + × 可关闭；③状态引导（「已锁定当前图…」）：**常驻至编辑预备态结束**（editArming 派生渲染，执行编辑/翻页/切模型自动消失）；④语义色：error=红/warning=橙/其余=info 蓝，编辑预备态期间瞬时横幅让位；生图页底部 Snackbar 绝迹，其余页面不扩散
- 模型加载卡片动效统一（2026-08-21，大王反馈）：聊天页两处模型加载卡片——顶栏选择器卡片（ChatPalModelPickerSheet，原纯文本）与任务切换弹窗加载态（ModelSwitchDialog，原 ActivityIndicator 转圈）——升级为生图任务卡同款动效（三点波浪跳动 + 2% 底条，复用 useWaveDots，JS driver 合规），消除「加载中像卡死」误判；ModelSwitchDialog 移除 ActivityIndicator 统一设计语言；K90 真机复查二次优化——弹窗候选行/加载态模型名改中文简称（getModelDisplayNameWithParams 与选择器同源，替代完整 gguf 文件名）+ 加载态布局重构（三点波浪独立行 + 模型名单行截断防溢出），真机全链路验证通过
- 进度监控卡卡片化（2026-08-19，CHAT_UI_SPEC §18.9 v4.2）：PendingIndicator 容器升级为 assistant 卡片设计语言（assistantBubbleBackground 底色 + messageBorderRadius 圆角），与聊天流卡片同一视觉族；K90 真机三截图验证
- 代码/玩具匠终局选型 LFM2.5-2.6B（2026-08-20，大王钦定）：替代 Ministral-3-3B（迭代合规不稳 PLAY-6）；LFM2.5 族工具调用专长 + 1.67GB PSS 安全（LFM8B 5.16GB 被 K90 HyperOS PSS 看护 6GB 硬杀，厂商锁死不可关）；K90 真机三点验收全绿（选型生效 + 加载 2s + 玩具生成落盘）

### 新增

- Kitten TTS sherpa 生成链下载补齐（2026-08-23，§74.5 遗留闭环，MASTER_LOG §81）：Kitten 双链路文件集互不兼容（fork 播放链 palshub 0.8-fp32 / sherpa 生成链官方 v0.1-fp16），§74.3 真机修复仅手动 push，新装机用户 sherpa 生成链四件套（kitten_sherpa.onnx/voices.bin/tokens.txt/espeak-ng-data/ 119 文件）永不落地、isTtsGenInstalled('kitten') 死检查恒 false——downloadModel 新增 Phase 2：3 固定文件 + espeak 经 HF API tree 动态枚举逐文件下载（已存在跳过），Phase 2 失败仅回滚 sherpa 文件保留播放链可用，估算体积 57MB→100MB 喂磁盘 preflight；Kokoro 换源裁定不动（v1.0→v0.19 属降版本 + fork/sherpa 双链耦合）
- 跑分式性能面板（2026-08-23，ADR-0008 + MASTER_LOG §75）：生图 10-20 分钟等待期黑盒可视化——HardwareInfoModule 新增 `getPerfSnapshot`（扩展既有 TurboModule 不新建：PSS `Debug.getMemoryInfo().totalPss` 与 HyperOS 看护同口径 + RSS 复用 readVmRssKb + CPU% `Process.getElapsedCpuTime` 差分 + 温度 thermal_zone 最大有效值）；imageGenStore 新增 `perf/perfHistory` 轮询（pullSnapshot 并行拉取失败静默不伤主链路，随 syncPoll 启停、停止即清空）；新组件 PerfPanel（PSS 大字 + 阈值色 >5GB 橙/>6GB 红 + 60 点自绘折线 + CPU/温度/步耗时）挂 running 任务页进度卡（overlay 叠图模式不显示）；真机 DRC 全链路实证（`imagegen.start→stage(采样 1/4~4/4)→done`，1024² 约 141s，投屏人眼确认面板挂载）；语义色 PERF_WARN #F5A623 登记 IMAGEGEN_UI_SPEC §9
- 夜间长任务模式（2026-08-23，ONDEVICE_VIDEO_GEN_ANALYSIS §7.1 + MASTER_LOG §76）：生图/未来视频长任务后台不被杀——原生 `VideoTaskService`（前台服务 + 常驻通知 video_task_channel + `PARTIAL_WAKE_LOCK` 24h 上限，`foregroundServiceType="dataSync"`）+ RN 桥 `VideoTaskServiceModule`（start/stop/isRunning，ReactContextBaseJavaModule 免 codegen）+ `VideoTaskServicePackage` 注册；JS `nightTaskRegistry`（引用计数 begin/end/isBusy，零循环依赖）+ imageGenStore MobX `reaction` 单点监听 `loading||generating` 翻转（一处覆盖全部 5 个生成入口 + 未来视频，免逐点埋 begin/end）；ModelStore/TTSStore 进后台释放分支加 `isBusy` 守卫（夜间任务进行中不释放引擎）；真机 DRC 40.7s 生图期间 `isForeground=true`(foregroundId=7001) + WakeLock `ACQ(partial)/REL` 完整，完成后服务自动停止、锁释放
- DRC 生图编排对齐（2026-08-23，MASTER_LOG §77）：`imagegen.generateDreamLite` action 原直调 `generateDreamLiteEntry`（raw 引擎驱动，绕过 beginTask/scrollToPreview/finishTask 编排）→ 与 UI「出图」按钮同链路——DRC 触发即建 running 任务页 + PerfPanel 进度卡可达，消除「同语义双链路」（§75.5 登记的 DRC 协议缺陷根治）
- 电池/Doze 豁免引导（2026-08-23，MASTER_LOG §78）：夜间长任务启动时原生 `BatteryGuard` 检查 `isIgnoringBatteryOptimizations`，未豁免发起 `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` 系统弹窗引导（ONDEVICE_VIDEO_GEN_ANALYSIS §7.1 策略 3 落地，补齐前台服务/WakeLock/AppState 之外的白名单引导一环）
- FLUX.2 Klein 4B 接入（2026-08-22，task-4a1c Box 清单 项1）：①catalog 注册 flux-klein-4b 条目（DiT Q4_0 2.46GB leejet 官方量化 + TE 复用 Z-Image 的 zimage_llm.gguf 不重下 + VAE 独立文件 Comfy-Org 重打包——BFL 官方仓 401 gated 弃用，双源 resolve 200 实锤，MODEL_MATRIX §2 #4 红线同步修正）；②JNI 采样族判定收敛单点——`strstr("z_image")` 单串嗅探漏掉 klein，改 Qwen-TE flow-matching 同族判定（z_image ∪ flux_klein 同组 OpenCL 治理：DISABLE_ADRENO_KERNELS=1 + XMEM 真关，引擎侧 sd.cpp 张量自动识别 VERSION_FLUX2_KLEIN 无需按名分支）；③badgeFlux 徽章链路（ModelPickerPanel + theme token）；速度待 K90 真机实测回填（4B DiT + 4B TE 同常驻）
- PNG 内嵌生成参数（2026-08-22，task-4a1c Box 清单 项3）：出图 PNG 内嵌 tEXt 块（key `aios.gen` App 命名空间，避 WebUI 生态 `parameters` 撞名，UTF-8 JSON：prompt/modelId/steps/cfg/seed/尺寸/backend/耗时），块插 IHDR 之后——**插块非重编码**，IDAT 像素零开销，C 族（JNI stbi_write_png）与 JS 族（DreamLite/超分）共用同一注入函数，零 C/零 Kotlin/零 JNI 签名膨胀；注入单点 = store 四个图像写盘方法返回点（finishTask 非干净汇聚点——音频/caption 也走，弃用），fire-and-forget 注入失败不伤图本体；prompt 字节感知截断 ≤512B（二分缩字符不切多字节序列，中文/emoji 安全）；读回两段式回填 = DB 字段即时打底 + 异步读 PNG meta 覆盖 steps/cfg（prompt 以 DB 为准——meta 内可能截断），metaSyncSeq 防快速翻页慢读覆盖新页；门禁：tsc 零错 + pngUtil 8 单测全绿（块结构合法/IDAT 长度不变/中文 emoji 往返/超长截断合法 UTF-8/外部图同名 key 门控/非 PNG 字节 null）
- TTS 轻量引擎 Kitten 接入（2026-08-22，B34，AUDIO_UI_SPEC）：①**选型血证**——Kokoro/Supertonic 加载峰值超 HyperOS 配额双机被杀（K90 16GB + 小米 13 8GB，servicetracker killProcess），Kitten 57MB 配额内唯一可跑；②**原生配置**——TtsModule kittenConfig（kitten.onnx + 官方 voices.bin 8192B + tokens.txt + dataDir 指 espeak-ng-data），fork 模型 metadata 缺 model_type 用 onnx 库 metadata_props 注入补齐；③**UI 三件套**——引擎 chip 加 Kitten（57MB）/模型管理行加 Kitten 下载行/音色切换 KITTEN_VOICES（Bella/Luna/Rosie/Kiki/Jasper/Bruno/Hugo/Leo），生成按钮门控三分支，modelLabel 三元显 Kitten；④**DRC 动作**——audio.generateTts engine 枚举扩 kitten（DRC_SPEC §5 登记）；⑤**双机实证**——K90/小米 13 DRC 生成 ok（1.25s/1.29s，7.49s 非静音 wav peak 8365），K90 UI 取证（chip 选中态/音色切换/模型行「已就绪」/产物卡「Kitten · 1.2s」/历史卡 (2)）；门禁 tsc 0 错 + jest 26 全绿
- 音频工坊 B33 扩面闭环（2026-08-22，AUDIO_UI_SPEC v1.3）：①**录音输入**——原生 AudioRecordModule（AudioRecord PCM16 16kHz mono 直采 → 手写 WAV 头，MediaRecorder 不支持 wav 容器；RECORD_AUDIO 权限 manifest 声明 + JS PermissionAndroid 引导），工坊转写段「录音转写」按钮（点按开始变红「■ 停止并转写」/再点停止自动转写入画廊）；②**产物卡「重生成」**——复用产物 prompt 复跑当前引擎/音色（handleGenerate 参数化，对齐生图页「再次生成」语义）；③**聊天页本地 ASR**——麦克风按钮 SenseVoice 就绪时走本地录音→本地转写→文本入输入框（离线），未就绪维持系统 Voice；K90 真机全链路实证：录音 17s wav 545KB → SenseVoice 转写 ok → 任务入画廊（kind=transcribe success）/ 输入框回填；门禁：tsc 0 错 + jest 47 全绿（语音测试补 audioStore mock 保持原语义）+ l10n 全 valid + Gradle SUCCESS
- 音频工坊 ASR 转写原生打通（P2 第二阶段，2026-08-21）：sherpa-onnx v1.13.6 官方 android 包本地集成（jniLibs .so + kotlin-api，Windows 免编译），RN wrapper 官方 registry 实勘不可用弃用；自写 NativeModule AsrModule/AsrPackage（与 ImageGenModule 同构）+ OfflineRecognizer 单例（SenseVoice 非流式整段转写，4 线程 CPU）；asrEngine 桥接（nativeReady 懒探测 + 模型齐备检查 + 显式失败不静默）；DocumentPicker 选音频 content:// uri → AsrModule.copyContentUri 原生拷贝到缓存（先 decode 再取 basename + 非法字符 sanitize，2026-08-21 真机实证 ENOENT 修复）；K90 真机全链路验证：选 wav → 拷贝 → 239MB SenseVoice 加载 → 转写 1.2s 输出「你好，小黄鸡，今天天气真不错，我们去公园散步吧。」→ 结果卡（复制/发送到聊天）+ 历史条；模型下载源校准：HF 直连被墙 + k2-fsa/sherpa-onnx-models 仅 ascend-npu 包 → 作者 csukuangfj 官方仓库 + hf-mirror 国内镜像（model.int8.onnx 239MB + tokens.txt，无 config.yaml）；反推指令 few-shot 优化（CAPTION_INSTRUCTION one-shot 示例 + 简洁负面清单，K90 质量观察后 4B 指令遵循最佳实践）；门禁：tsc 零错 + jest 319 套件 4555 全绿（新增 asrEngine 5 用例）+ Gradle 构建成功
- 创作工坊：生图页升级双 tab + 图像反推 + 音频工坊（2026-08-21，IMAGEGEN_UI_SPEC v4 + AUDIO_UI_SPEC v1）：①**图像反推提示词**——Qwen3.5-4B + mmproj（已装机零新增，社区验证反推组合）经 llama.rn 视觉通道（initMultimodal），caption 任务化入画廊（kind='caption' 三态 + 持久化）；生图页操作条五按钮（保存/放大/反推/再次生成/删除，反推紫 #6a1b9a 登记）+ 上传图反推 + 反推结果卡（展开/复制/复刻生图/重推）+ 聊天页发图反推（isCaptionIntent 路由专工，与生图页同源 runCaptionTask）；复刻生图 Sheet 全参数（模型/画幅/步数/CFG/负面词/seed，默认取 composer 当前值）；②**工坊双 tab**——生图/音频工坊页内 tabBar（KnowledgeScreen 同款语义，keep mounted 状态隔离）；③**音频工坊**——转写（SenseVoice int8 229MB，任务化 kind='transcribe' 入画廊 + 复制/发送到聊天；sherpa-onnx RN wrapper 官方 registry 实勘不可用，asrEngine 接口层 + 原生接入登记 P2 第二阶段）+ 朗读（复用既有 TTS 三引擎：Kokoro/Kitten/Supertonic 下载/试听/语音选择）；④**门禁**——MODEL_MATRIX §1.2 反推映射 + §2.2 音频模型清单 + 星图 audio 域 + COMPASS CP-APP-007/008 + ST-APP audio 域；⑤**P0 真机验证（K90，2026-08-21）**——反推视觉通道全链路实证（mmproj 配对 → initMultimodal → processMedia 分块编码 n_past=49 → 57 token 含媒体注入 → 生成 → 懒恢复），全流程 170.7s < 3min 评估线保持 4B；质量观察登记：4B 输出含任务指令说明（指令遵循弱，后续 few-shot 模板优化非阻断）；复刻 Sheet 默认值取 composer 当前值裁定落地；音频工坊双段 UI 真机就位；聊天页普通发图入口 2026-08 裁剪（反推路由能力就位待入口恢复）；tsc 零错 + jest 317 套件 4548 全绿
- 产物工作区与上下文治理升级（2026-08-21，WORKSPACE_SPEC v1，task-012）：①**策展表重排（小模型长上下文）**——MiniCPM5-1B 8192→16384、Qwen3.5-2B/LFM2.5-2.6B 16384→24576、Ministral-3-3B 8192→16384（GGUF 元数据验算 ≤4GB PSS 预算，KV 便宜即长上下文红利）；Qwen3.5-4B 保持（KV 大户 128KB/token 审计自动降档诚实档 4096）、LFM2.5-8B-A1B 保持（K90 PSS 硬杀）；②**产物工作区三协议**（src/services/workspace/）——目录（workspace/writing/<project>/ 大纲+人设+正文分章）+ 索引（每域 index.json 写后置顶）+ 分段读取（`##` 分节只读目标段，单文件 ≤20KB 超限显式拒绝开新章）；③**写作链路闭环（WritingDocEngine 九动作）**——init/list/new_chapter/read_section/read_all/list_sections/append/update_outline/update_persona，产物落盘 + 记忆 fact「在写《X》」+ DRC 埋点 workspace.writing_doc；④**路由与恢复双触发**——WRITE_RE 续写意图（继续写/续写/接着写/写下去）+ 快捷前缀「新建写作项目：/写作项目：」+ 聊天输入快捷行「写作项目」pencil 图标钮（P5 快捷行第五钮，与玩具/冒险同构，大王拍板）；恢复链路索引命中 → 框架文档注入 → 续写，未命中静默；⑤**上下文按需读取**——框架文档内联注入、正文/剧情永不预注入（contextAssembler workspaceContext 参数）；⑥**压缩修正**——输入截断与标记一致性（超预算先裁 slice 本身，杜绝静默丢失；不达缺口诚实 null）+ 摘要产物指针语义（只记「产物已落盘」不复述正文）+ 手动压缩可压全区间；⑦**冒险/玩具补齐**——AdventureStateEngine 增 read/append 多文档（世界设定/角色卡/剧情，白名单防任意路径写盘 + workspace.adventure_state 埋点 + 城主人设引导开档建档/续档先读）；toyChest 既有单层索引直读不动（read_html/玩具箱即消费端）。门禁：tsc 零错 + jest 全绿（workspace 三协议/WritingDocEngine/AdventureStateEngine/taskRouter/压缩 12 新套件）+ 文档同步（POCKETPAL_WORKSPACE_SPEC.md 新建 + PRODUCT_SPEC §4.11 + COMPASS_REGISTRY §4.1）
- 管家记忆闭环 + 用户主权升级（2026-08-21，AIOS_MODEL_SCHEDULING_SPEC §9.7）：① L1 管家直答记忆读侧闭环——butlerReply 注入 buildButlerContext（今日状态/记忆 top4/召回 top3/意图语气，复用既有记忆函数零新逻辑），promptWriter.chat 增 systemExtra 可选参；管家回合对齐会话意图状态机（classifyIntent + setSessionIntent）；② L2 用户主权升级——butler 卡片「✨ 回答不满意？换个更聪明的模型」升级行（ButlerUpgradeRow），chat 任务族选型（与 write 同源）复用懒切换链路，加载成功自动重发同一问题（引擎驻留防抖动）；③ L3 l10n 收口——chat.butlerThinking/butlerUpgrade/taskErrorTitle 等 7 新 key ×15 语 + common.retry，TaskErrorCard title/detail 按 code 渲染端单点生成（调度层零文案），insertTaskError 瘦身（只存 code/retryText/modelName）；④ B23 登记遗漏补录（AssistantAuthorRow 入 invariants 白名单）。门禁：tsc 零错 + jest 313 套件 4486 通过 + l10n:validate 全绿
- 模型全平台分发闭环（2026-08-20~21，B25）：①魔搭 5 仓 15.1GB——Qwen3.5-2B/4B 与 MiniCPM5-1B 管家镜像上传（zensignGG 账号，与 HF 原仓逐字节一致）+ DreamLite ONNX 自制套件 + 自制 HumanPose LoRA；②HF 3 仓（QDD110 账号 write token）——SD35-HumanPose-LoRA + DreamLite-mobile-ONNX 双平台闭环；③catalog 全条目双源化（Qwen×2/MiniCPM/DreamLite 在线可下载，模型页不再「请本地导入」；自制 LoRA 挂 sd35 条目 extras 双源下载）；④baked/merged GGUF 不装机不分发（大王钦定）；⑤SOP/MODEL_MATRIX 对齐（0.6B 标禁止推送、§6.1 补 mmproj-4B + lora 14→16）；⑥token 管道固化 .env（MODELSCOPE_TOKEN/HF_TOKEN，新窗口免找）——远端 206 字节精确匹配（魔搭 5 仓 + HF 3 仓，全量 ~23GB）
- RealESRGAN 通用图像放大能力（2026-08-19，独立通用，不绑定 DreamLite）：双模型内置（x4plus 63MB 通用写实 / animevideov3 2MB 动漫插画）；tiled 推理引擎（256 tile + 16px overlap 羽化 + 输入解码限 1024 + 大图防护 4096 上限）；桥传输 base64（3.1M 装箱过桥峰值 ~150MB OOM 风险 → 改 ~4MB base64 串 + 纯 JS 解码器）；engineMutex 互斥纳入；UpscalePanel 纯参数面板 + 任务化进度；DRC 动作 imagegen.upscale
- 全屏图片查看器 ZoomableImage（2026-08-19→20，3 轮真机复测闭环）：双指捏合缩放（1-4×）+ 拖动平移 + 单击关闭；浅色主题遮罩；Modal 内 GestureHandlerRootView 重新 root；reanimated worklet 指令 + runOnJS；Gesture.Exclusive(composed, tap) 官方 PhotoZoom 范式

### 优化

- 聊天卡片尾角下移 + footer 分隔线（2026-08-20，大王裁定，CHAT_UI_SPEC §20.2 v4.6）：消息卡片尾角从顶部移到底部——用户卡右下直角、回答系（正文/思考/进度卡）左下直角（Bubble·Message·ThinkingBubble·PendingIndicator 同族，四角显式拆分，roundBorder 逻辑镜像至顶部同侧角，组内最后一条形成同侧全直边）；AssistantTurnFooter 按钮栏与信息栏之间加 hairline 分隔横线（与动作槽同分隔语言）。tsc 零错 + jest 58 全绿 + 双机真机验证（小米 13 像素级行扫描 + K90 目视确认）
- 浮层与横幅体系收敛（2026-08-20，B23，DESIGN_SPEC §12 契约 v3.5）：弹窗/横幅/提示面单一事实源——新建 `ui/OverlayCard` 居中弹窗底座（backdrop 遮罩 + surfaceElevated + xl 圆角 + elevation 8 + titleS + Actions 槽），4 命令式弹窗（ConfirmDialog/ModelSwitchDialog/ErrorReportDialog/IntentPicker）+ 业务弹窗（Memory×2/ImageGen 参数/RenameModal）全部迁移；新建 `ui/BannerBar` 横幅底座（语义色 12% wash + hairline + captionM + 统一 Meter），BannerRow/ActiveTaskBanner/DownloadBanner 收敛、进度条三套合一；删除休眠组件 ui/Modal、ui/Sheet、ui/Dialog 与自建 useToast（Paper Snackbar 唯一轻提示）；ErrorSnackbar 图标自绘化（vector-icons 清零）；emoji 清零（IntentPicker ✓/ActiveTaskBanner ⚠️⚙️/BenchResultCard/ToolScreen）；Sheet 底色 surfaceElevated；UpscalePanel 改走 components/Sheet；真机双模式走查 + 修复迁移回归（Sheet 必传 snapPoints，Android enableDynamicSizing 不可用）
- 聊天页 UI 三处优化（2026-08-20，task-6ad，CHAT_UI_SPEC §20）：① 抽取 `AssistantAuthorRow` 单一事实源（模型徽章 + 意图胶囊），`assistant_turn` 与 `text` 消息共用，徽章行置于思考卡/正文卡之前（turn 级仅一次，根除多块路径潜在重复渲染）；② 圆角区分（用户卡右上直角 / 回答系卡片左上直角，Bubble·ThinkingBubble·PendingIndicator 同族同步，删 `borderRadius` 速记改四角显式）；③ 顶栏三控件水平等距（HeaderRight `gap:10`）；④ 补充：正文卡快捷图标间距 6→14 防误触。tsc 零错 + 相关 jest 套件全绿
- DRC 能力 Skill 化挂测试链路（2026-08-19）：母仓新增 drc-remote-debug Skill（动作表/标准测试序列/观测三出口/CP 失败处置），挂啄木鸟测试专工链路 v1.1.2；DRC*SPEC 新增 §9 跨窗口智能体调用（最小提示词模板）；INDEX.md 登记 debug 模块（DRC*\*）；DESIGN_SPEC B19 登记
- DRC 远程调试能力（2026-08-19，src/debug/）：文件双通道（adb push 命令 → App 执行 → 结果/事件落盘）——AI 测试发送 actionId 直接驱动 App（nav.go/chat.send/imagegen.generate 等 9 个动作白名单 + zod 校验），读 events.jsonl/state.json 替代读屏幕；状态指南针（StateCompass 五字段：state/nextAction/label/evidence/terminal，engineStatus 增强）；CP 报错机制（errorRegistry 六模式 + errorReport 报告附指南针编号）；门控 **DEV**||**E2E**（prod release DCE 剥离 + DRC_BRIDGE marker 契约）；开发机工具 scripts/drc/（drc-push/drc-tail/drc-state）；规范文档 docs/DebugRemoteControl/（DRC_SPEC + COMPASS_REGISTRY）
- DRC 方案补完（2026-08-19，Spec 对照审计）：动作注册表扩至 15 个（补 chat.newSession/models.load/models.unload/system.events/imagegen.loadDreamLite/imagegen.generateDreamLite——DreamLite 真机 39s 出图全链路验证，事件流完整记录 start→stage 25/50/75/100%→done）；事件流补 chat.turn_done（useChatSession run_finished）与 imagegen.stage（SD 1Hz 轮询 + DreamLite 采样回调）；独立 src/debug/stateCompass.ts（域级 STATE_MAP：engine/chat/imagegen/model + 未知降级 unknown）；门控改为 **E2E**||BuildInfo.isDevSupport（Hermes 预编译 **DEV** 恒 false 真机实证）；drc-push.js 增 --params-file（Windows PowerShell 引号易错）；单测 5 套 37 用例（+stateCompass/新动作）
- 多玩法品牌标语（2026-08-19~20，大王钦定语）：「住进手机的开源 AI 伙伴——聊天、生图、玩乐、绘本、冒险，多种玩法全部离线运行在您的设备上」替换「部署大语言模型」旧定位；16 语言 about.description + README + APP_INTRO_COPY 三版式 + AGENTS.md + PRODUCT_SPEC §1.1 + GitHub 仓库 description 全链路同步
- 开源边界清理（2026-08-19~20）：.qoder/settings.json 从全 git 历史清除（filter-repo）+ force push；scripts/aios、scripts/governance、scripts/sd35_lora、docs/adr、docs/\_templates 及内部治理文档共 38 文件移除（-4552 行）；.gitignore 扩充 14 条防回潮（只开源工程，不开源开发工具）
- 版本同步单点命令（2026-08-19~20）：scripts/bump-version.js 一处命令四处同步（.version/package.json/build.gradle/pbxproj，versionCode 自增 +1，同版本显式失败）；jest 5/5；AGENTS.md 发布流程改为「单点命令，禁止手工改」；git tag v2.0.0
- 对外介绍同步音频 + 图像反推能力（2026-08-22，B31，APP_INTRO_COPY v1.2）：about.features 新增 2 条（图像反推提示词：看懂图片一键复刻再创作 / 端侧语音全链路：离线转写 + 语音合成朗读）×16 语言；开屏引导 S2 玩法清单扩展（「开口说、听它说」+「照片能放大 4 倍，还能反推成提示词再创作」）×14 语言；README 功能表新增图像反推行 + 语音行升级全链路 + 近期亮点/技术栈同步；README 新增「项目理念 / Why This Project」与「🕳️ 踩坑记录（节选）」——9 条真机坑以「坑是什么 + 我们的做法」两列呈现（TE int8 量化毁 hidden states→fp16 ONNX、sigmas NaN 黑图→VAE 缩放对齐、OpenCL 融合跳写→fusion 审计 + op 级 NaN 检查、512px VAE 内存墙→tiled、Z-Image fp16 溢出→按模型区分 GPU 策略、Adreno Vulkan 不可用→OpenCL、embedding 升 F32 超限→F16、HyperOS PSS 硬杀→4GB 安全预算、session 释放未 await→统一 await）+ 方法论（NaN 指纹跨设备对比），供端侧 AI 开发者参考；门禁：l10n:validate 全绿 + tsc 零错 + AboutScreen 3/3

## [2.0.0] - 2026-08-19

### 新增

- fork 首个自主版本号（2026-08-19）：版本号告别上游 PocketPal AI 遗产（1.16.1）——产品已具备聊天/生图/玩具工坊/记忆绘本/TRPG 冒险/完全开源全新面目，按 semver 定为 2.0.0（versionCode 144）；同步确立版本机制：每次发版四处同步（.version / package.json / build.gradle / pbxproj）+ CHANGELOG 收编定版，开发迭代以构建时间戳区分
- 聊天页八项体验升级（2026-08-20）：①意图会话级状态机——Session 新增 intent 列（schema v8），首轮 classifyIntent 定值落库后沿用，意图胶囊点按四态选择器为唯一写入口（system 语气注入/胶囊/快照同源）；②助手卡 chrome 双行合并——AssistantTurnFooter 行1 动作/行2 统一指标行（captionS + 数值 brandAccent 600 + `·` 分隔），TurnMetricsRow 删除（每卡一块 chrome）；③placeholder 单源决策表——engineStatus 状态中枢五级优先（含管家 loading 分支「正在加载管家模型…」）；④顶栏紧凑化——新建会话 EditBox→加号、双钮 36px 紧凑触区、右侧行 gap 2；⑤发送钮双态描边——不可用=透明底+outlineVariant 圆形描边（删外层 opacity 包裹）；⑥n_ctx 单一事实源+每模型预调——上下文不足弹窗改写 setModelNCtx（与生成设置页同存储自动同步），加载链按内存 ceiling 沿 CONTEXT_LADDER 预调最大可装档（一次预调持久化）；⑦模型用途标签体系——设置页「用途」多选 chips（写作/代码）写 capabilities，选型升级 listModelsForTask（用户标签>指纹>兜底）弹窗多候选单选；⑧快捷行日记/绘本/读屏裁定不加（各有唯一入口，加入口违锋利原则）
- PSS 安全预算（2026-08-19 K90 真机血证）：n_ctx 每模型预调天花板取 min(内存 ceiling, PSS_SAFE_BUDGET 4GB)——厂商 PSS 看护（HyperOS 实测 ~6GB 硬杀）是进程存活真正天花板，估算为理论值宁少勿杀；启动审计 auditPerModelNCtxAgainstPss 自愈旧版预调写入的超限档；用户手调不受限（决策可见）
- 聊天顶栏重构（B18，2026-08-18）：模型胶囊管家感知三档显示（已加载模型→「管家 MiniCPM 1B」→选模型）；选择器卡片化（MODEL_MATRIX 入选说明+徽章+行内加载/卸载+管家禁卸+单槽脚注「加载新模型自动卸载」）
- 状态栏拆解融合进助手卡（B18）：SessionStatusBar 整行删除；意图四色胶囊上移作者行；每输出指标行（上下文余量·落盘·召回展开·情绪）run_finished 快照 turnMetrics；ctx 中文点按直达生成设置；思考胶囊 24px 视觉同高收敛
- B18 复查锋利化（08-19）：选择器加载进度行（正在加载·已耗时 Xs）+ 加载期 sheet 驻留/收尾自动关（关闭单点收敛）；isChatSelectable 收口 GGUF+manifest 名单（sd35 baked 工件不再混入聊天选择器）；死代码清除（engineStatus.summary / getLastExtractionCount）
- 关于页构建时间（开发者预览版，2026-08-18）：Android BuildInfoModule 注入 BUILD_TIMESTAMP，关于页显示「开发者预览版 · 构建于 yyyy-MM-dd HH:mm」并纳入版本复制串，便于同版本号迭代对比
- 生图任务化（2026-08-18）：每次生成/编辑 = 一个持久化任务（running 空白进度页 / success 回填图 / failed 保留报错页）；生成进度不再叠在旧图上；失败页含摘要 + 复制报错/重试/删除按钮
- 报错一键复制（errorReport 统一出口，2026-08-18）：完整诊断报告（摘要/错误/上下文/版本/设备/时间）复制到剪贴板并落盘 /sdcard/Documents/AIOS/logs/；聊天完成失败弹报错弹窗，生图报错唯一出口收敛到预览区（composer 底部不再显示）
- 消息卡片 footer 重新生成按钮（2026-08-18）：复用长按菜单 handleTryAgain 完整能力链（agent 运行中/无激活模型禁用）
- 卸载保留用户开关（2026-08-18）：系统设置「卸载后保留聊天记录」（默认开；关 = 停止快照导出并删除已有快照）
- 描边强化（2026-08-18）：抽屉搜索框 1px 描边 + 聚焦橙黄（primary）；聊天/生图顶栏模型胶囊加 primary 描边
- 测试分发（2026-08-18）：仓库根产出 PocketChick-devpreview-_.apk + pocketchick-preset-models-_.zip（MODEL_MATRIX 全量 17 件，含 TESTER_GUIDE）
- 聊天输入语音输入（设备端 STT，2026-08-17）：发送按钮升级为「空输入显示麦克风 → 录音中变红色停止 → 识别结果实时填入 → 打字后恢复发送」状态机；基于 @react-native-voice/voice 3.2.4（patch-package 适配 AGP8 namespace），Android RECORD_AUDIO / iOS 麦克风权限说明；无语音识别服务的设备自动降级为纯发送按钮（真机实证）
- 聊天输入第二行高度统一 36px（思考胶囊 / 发送 / 语音按钮同一基线，真机 bounds 验证一致）
- 关于页标准版文案（多语 16 语言）：详细介绍段落 + 特性列表 + 开源说明
- 生成设置参数标签 16 语言本地化（completionParamsLabels / completionParamControls，ML 术语保留英文）
- 开源发布准备（2026-08-19）：README 重写（中英双语 + 贡献指南 + 仓库地址）、LICENSE 追加 fork 版权、AGENTS.md 公开版、内部 AIOS 文档移出跟踪；关于页新增 GitHub 仓库入口按钮（16 语言，Linking 直达仓库）；about 文案全面升级为开源定位（description/body/features/openSourceBody 完全开源表述 + 新增 githubRepoDescription）；APP_INTRO_COPY 三版式同步开源定位与仓库地址
- 模型目录双轨架构（ADR-0004 / B15）：HF 等平台下载的模型默认落应用专属规范目录（getExternalFilesDir/models，零权限、Play 合规）；设置页新增「模型目录」入口，自定义目录走系统目录选择器（SAF，只能选文件夹），默认注册 AIOS 共享目录（/sdcard/Documents/AIOS/models）续读存量模型

### 修复

- 聊天页八项复查闭环（2026-08-20）：placeholder 决策表第 4 分支硬编码中文收口 l10n（chat.butlerReady 16 语，de/it/et 回退 en）；生成设置失焦显示与保存同源（读 getModelNCtx，修回跳）；GenerationSettingsScreen 测试模拟路径对齐 setModelNCtx 每模型覆盖（banner 不再改全局）；mock chatSessionStore.taskModelChoice 补 play 槽对齐真实 store；intentLoading 测试时间耦合修复（独白路径硬编码日期翻页即挂，改动态今日）
- 真机反馈五项修复（2026-08-18 二轮）：关于页构建时间独立成行（不再与版本按钮同行溢出）；生图胶囊底色统一为 primary 12%（与聊天页同）；思考开关选中态黑底改标准橙黄底；图片编辑按钮空锚点致真机菜单不弹的根因修复（按钮即锚点，点按弹拍照/相册）
- n_ctx 每模型独立（2026-08-18）：ModelStore.perModelNCtx 覆盖表（持久化）+ 加载链按模型取生效值；生成设置上下文输入框操作活动模型（标签带模型名）；聊天页状态栏 ctx 胶囊点按直达生成设置
- 卸载保留快照路径根治（2026-08-18 真机取证）：watermelondb native 实际落私有根目录（getDatabasePath().replace("/databases","")），旧硬编码 files/ 致导出静默失效；改三候选兼容（根目录/files//databases/）导出取先存在者、恢复多写，K90 实证进后台快照落盘 AIOS/database/
- 权限引导判定根治（2026-08-18 真机取证）：ensureStorageAccess 探测列表混入零权限默认目录（getExternalFilesDir 恒可读）致判定恒真、引导永不弹；改只探测自定义目录（含默认注册 AIOS），全不可读才弹「所有文件访问」引导
- 消息卡片复制按钮丢失（2026-08-18）：门控从 metadata.copyable 改为「内容非空且已完成」（isFinalMessage 单一事实源，PlayButton 同源），旧消息不再缺按钮；按钮组左对齐正文缩进（不再贴卡片边缘）
- 卸载重装快照竞态根治（2026-08-18）：sharedStorageBootstrap 单门（memoized），DB 首查（ensureReady）必先 await 快照恢复，杜绝空库先建导致恢复条件失效；聊天写入后 10s debounce 追加快照导出（前台被杀最多丢 10s 窗口）
- 关于页硬编码中文 MIT 署名行 l10n 化（此前英文界面也显示中文）
- 生成设置参数标签硬编码大写英文（TEMPERATURE/N PREDICT 等）改为多语言文案
- zh_Hant 补齐 modelDirs 10 key（模型文件夹繁中，缺失清零）
- llama.rn 原生库缺失防御（2026-08-17）："JSI bindings not installed" 根因 = llama.rn 0.12.7 上游发布不一致（npm 包代码期望 librnllama*jni*\*.so，官方 prebuilt 无 \_jni），jniLibs 被重装依赖删除后无法自动恢复；新增 scripts/restore-llamarn-jnilibs.js（三级恢复：.tmp 滚动备份 → gradle 构建缓存 → release APK 纯 Node zip 提取）挂接 postinstall，丢失自动修复或显式报错
- 聊天记录卸载丢失（B14）：WatermelonDB JSI 私有库快照机制——进后台导出到共享存储，启动时私有库缺失自动恢复；聊天记录与模型目录同一持久化策略，仅用户主动清数据才丢
- 存储权限设计重做（B13）：以「目录实际可读」判定权限（PermissionsAndroid.check 对 MANAGE 特殊权限不可靠），系统请求优先、永不短路扫描，修复「已授权仍扫不到模型」
- 聊天顶栏图标尺寸统一（B10）：HeaderRight 24→20px 与左侧对齐，新增 iconSize token（xs14/s16/m20/l24/xl28）

## [v1.16.1] - 2026-08-15

### 新增

- 本地生图能力（P5 系列）：DreamLite 端侧图像生成引擎（ONNX 导出，4 步 flow-matching 蒸馏，1024px 输出，纯 JS PNG 编码），支持文生图与图像编辑（VAE Encoder 条件路径）
- SD3.5 / Z-Image-Turbo 模型入场（实验性徽标），模型管理 Manifest 声明式链路
- 模型智能调度（P4）：常驻管家 + 任务驱动 + 聊天内闭环生图，冷却期防错机制 + 内存预设 n_ctx
- 聊天页 UI 重设计（W1-W4）：模型徽章、画图入口、全局 ConfirmDialog 统一弹窗体系、操作条三按钮、返回按钮对齐、品牌色点缀
- 侧拉抽屉与设置页信息架构重构：会话中心 + 聊天头部生图入口 + 三级导航后退
- 品牌二次改名：口袋八哥 → 小黄鸡（英文 Pocket Chick），人设/空态/思考卡片文案全链联动
- 情绪系统（M7）：词库情感打分 + 状态栏展示
- 智能体仪式四件套：开场仪式、意图状态机、收尾协议、自检开关
- 生图历史持久化、存相册、全屏查看/管理、崩溃落盘日志埋点
- 启动恢复上次会话、顶栏模型下拉入口

### 修复

- DreamLite 纯黑图回归：sigmas NaN 溢出根因 + VAE 缩放因子对齐官方 1024
- Vulkan 真机崩溃（Adreno 双后端 hang）→ OpenCL 正确路径 + 失败回退 CPU
- TE 编码后内存释放（降低生成峰值内存），ONNX/Llama session 释放 await
- 生图页 50 张全尺寸大图解码风暴致全页空白
- 本地模型 modelType 未标注导致聊天页列表为空（adoptExisting 补全）
- 长按"从此处删除"、Pal 模型切换确认统一 ConfirmDialog
- 安卓状态栏安全区、抽屉图标差异、输入框分隔线
- 记忆提取真机复测修复（剥离 BOS / 禁用 thinking / JSON 兜底）

### 性能

- OpenCL GPU 加速实证：SD3.5 从 CPU 2h+ 提速到 10.7 分钟（Adreno）
- 全 App 循环动效收口 JS driver（弱引用溢出崩溃根治：推拉反转架构替代节流补丁）
- TE 编码后释放降内存峰值

### 技术架构

- DreamLite 端侧接入全闭环：真实文生图（ONNX TE + llama.rn tokenize + ORT UNet）+ 编辑落地
- 生图引擎单通道 + 同槽互斥（EngineMutex），backend 单点决策上 manifest
- sd.cpp 源码入库（1616 文件，含 ggml）替代 gitlink
- 聊天任务调度链抽 useChatScheduler hook，ChatScreen 瘦身

### 文档

- 产品/技术文档体系：CHAT_UI_SPEC、IMAGEGEN_UI_SPEC、MODEL_MATRIX（模型选型唯一事实源）、MASTER_LOG 主日志（§15 改名 SOP / §18 窗口闭环）、APP_INTRO_COPY（介绍文案库）
- 装机 SOP 定稿：备用机黄金标准核对清单 + 换机铁律 + 存储授权 EACCES 根因

### 其他

- onnxruntime 锁版本 1.28.0 防动态版本漂移
- 生图模型与 LLM 列表双层过滤隔离（Manifest 文件集合）
- 撤回 DeepSeek Hermes 错误登记，模型清单管辖边界明确

## [PocketPal AI v1.16.1] - 上游基线

- 本项目基于 [PocketPal AI](https://github.com/a-ghorbani/pocketpal-ai)（MIT License）v1.16.1 fork 二开
- 上游功能基线：本地 GGUF 模型聊天、Pals 角色、TTS、Hugging Face 模型下载、CPU/GPU/NPU 加速
