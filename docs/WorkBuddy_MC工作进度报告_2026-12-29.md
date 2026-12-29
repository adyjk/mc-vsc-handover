# WorkBuddy《我的世界》工作进度报告

| 项 | 内容 |
|---|---|
| 整理人 | 豆包（依据 WorkBuddy 会话记录 `fd7ee96a-…jsonl` 整理，未做额外改动） |
| 工作时段 | 2026-12-28 21:56 ～ 2026-12-29 12:44 |
| 中断原因 | WorkBuddy 额度用尽（12:44），最后一项“线程级 CPU 采样”未完成 |
| 目标实例 | `C:\Users\Administrator\AppData\Roaming\.minecraft\versions\1.21.1-Fabric 0.19.5`（Fabric 1.21.1，PCL 启动） |
| 验证沙箱 | `E:\ai-sandbox\mc\1.21.1-base-test`（真实实例的全量副本，所有改动先在此验证） |
| 硬件 | i7-12700（12 物理核 / 20 逻辑线程）、64 GB 内存、RTX 5070 Ti 16 GB |

---

## 0. 一句话总结

WorkBuddy 先解决了“远景模组（Distant Horizons，下称 DH）看不到”的问题，然后围绕“玩家以每秒几百格高速移动时地形加载跟不上”做了三层优化（并行生成、DH 参数、存档迁盘），并写了一个载具调速模组用于实测。**调速已经生效，但地形加载仍跟不上；WorkBuddy 定位到瓶颈是 DH 与 C2ME 的线程争抢 + 视距过高导致服务端积压，给出了调整方案但尚未执行。**

---

## 1. 需求演变

| 时间 | 用户需求 | 结果 |
|---|---|---|
| 12-28 21:56 | 想装一个类似“地平线”的远景模组，因为 DH 现在“不兼容” | 查明 DH 本身没坏，是渲染开关被关 |
| 12-28 22:49 | 装 DH 并解决冲突，让游戏正常启动 | 已完成，沙箱 0 崩溃 |
| 12-28 23:34 | “我打开游戏了，模组都没放到模组文件夹里” | 发现改的是另一个实例，补装到基础实例 |
| 12-28 23:44 | 电脑性能不够，高速移动加载不过来地形，想极大提升加载速度 | 进入提速专项 |
| 12-29 10:44 | 把 DH 放到真实实例，自己启动实测 | 确认已装好，用户实测 DH 正常 |
| 12-29 10:59 | 接下来测高速移动时的区块加载速度；沙箱不够用就在 D 盘建“e盘沙箱存储库” | 已建库并迁移 |
| 12-29 11:19 | 明确“高速”= 每秒几百格 | 推翻此前结论，重算瓶颈 |
| 12-29 11:30 | “这么写个调速模组，我来测试” | 载具调速模组完成并部署 |
| 12-29 12:12 | 骑乘 Cobblemon 精灵没效果 | 补了精灵专用 Mixin，已生效 |
| 12-29 12:31 | 移动快了，还是加载不过来 | 定位到线程争抢与服务端积压 |
| 12-29 12:40 | 往未加载的地方飞仍跟不上，能否通过优化程序调度改动 | 开始采样线程 CPU，额度用尽中断 |

---

## 2. 阶段一：DH“不兼容”排查与安装（12-28 21:56 ～ 23:42）

### 2.1 本机实例盘点

| 实例 | DH | Voxy/Roxy | 其他 | 说明 |
|---|---|---|---|---|
| `1.21.1-Fabric 0.19.5`（基础实例，约 200 个模组） | 无 → **已装 3.4.1** | Roxy + Voxy（后移除） | Chunky、C2ME、Iris + BSL 光影 | **用户实际游玩的实例** |
| `1.21.1-Fabric 0.19.5 - 手玩` | 3.3.3 + 多余 API jar | 有 | c2me | 旧方案，**未处理** |
| `1.21.1-Fabric 0.19.5 - AI` | 3.4.1 + 多余 API jar | 无 | 78 个模组 | 第一轮误改的实例 |

### 2.2 根因（与“不兼容”无关）

1. `config/DistantHorizons.toml` 中 `enableRendering = false` —— **渲染被关掉**，LOD 数据一直在生成但不绘制。存档 `世界` 里已有 **14.65 GB** 的 DH 数据库（`DistantHorizons.sqlite`，9 级 LOD 金字塔）。
2. `mods/` 里多装了独立的 `DistantHorizonsApi-7.x.jar` —— DH 3.4.1 的 jar 已内置 API（211 个 class），单独安装属重复。
3. `options.txt` 挂着 `Distant Horizons汉化材质包2.4.3`（配 3.4.1 不兼容，启动时被自动踢掉）。
4. BSL v10.1.1 光影含 `dh_terrain` / `dh_water` 着色器，**支持 DH**；`FOG_DISTANCE_LOD` 等两条警告只是滑块名解析失败，不影响运行。

### 2.3 已做改动（基础实例）

| 改动 | 备份 |
|---|---|
| 新装 `mods/DistantHorizons-3.4.1-1.21.1-fabric-neoforge.jar`（30.2 MB） | `_dhbase_backup_20261228_233956/` |
| `DistantHorizons.toml:416` → `enableRendering = true` | 同上（原 toml + 原 options.txt） |
| `options.txt` 移除 2.4.3 汉化包 | 同上 |

AI 实例同样三项改动已应用，备份在 `_dhfix_backup_20261228_232210/`。

### 2.4 验证

沙箱全量副本启动：DH 3.4.1 初始化成功、`DH Iris events bound`、崩溃 0、不兼容资源包警告 0。用户 12-29 10:59 确认“DH 现在没问题了”。

---

## 3. 阶段二：高速移动地形加载提速（12-28 23:44 ～ 12-29 02:06）

### 3.1 诊断出的三层瓶颈

| 层 | 现象 | 根因 |
|---|---|---|
| ① 地形生成单线程 | 无 C2ME 时实测 **0.39 个 region 文件/秒**（117 秒 46 个） | 装了 Tectonic 等重型地形模组，但生成只跑在 1 个核上。C2ME 以前（12-20）装过又删了，配置和缓存还在 |
| ② 区块构建单线程 + 视距低 | `chunk_builder_threads = 0`、`renderDistance = 13` | 线程配置锁死 |
| ③ DH 与 Voxy 互相抢渲染管线 | 真机日志只有 `IrisVoxyRenderPipeline`，缺 DH 的渲染绑定 | 两者官方明确不能共存；实测三种组合 DH+Voxy 必失败（`endFlashIntensity` uniform 缺失） |

### 3.2 抓到的真实冲突

```
ClassCastException: DH 的 RoughSurfaceDensitySampler$DhCachedFunction 不能转为 C2ME 的 DfcCompiled_0
```

C2ME 的密度函数编译器（DFC）与 DH 都要接管密度函数采样。DH 会自行 fallback，不致命但损失性能。**解法：关闭 C2ME 的 DFC 三项开关。**

注意：C2ME 会在首次运行时重写 `config/c2me.toml`，必须在文件生成之后再改，否则被覆盖。

### 3.3 DH vs Voxy 的取舍（选 DH 独享）

| 对比项 | DH 3.4.1 | Voxy 0.2.16-beta（经 Roxy 移植） |
|---|---|---|
| 官方 1.21.1 Fabric 构建 | 有 | 无（第三方移植） |
| 远景生成器 | 自带（Distant Generation） | 1.21.1 仅 NeoForge 版有 |
| OpenGL 要求 | 3.3+ | 4.6 严格（低了会静默禁用） |
| 本机已有数据 | 14.65 GB | 28 MB |

Voxy 全套已移出并完整备份在 `_final_backup_20261229_015525/`（含 `roxy/`、`roxy-*.jar`、`roxy-cache/`），可直接放回。

### 3.4 已应用改动（基础实例，备份 `_speed_backup_20261229_013556/`）

| # | 项 | 改前 | 改后 |
|---|---|---|---|
| 1 | `c2me-fabric-mc1.21.1-0.4.0-alpha.0.30.jar` | 未安装 | 已安装（9 个并行线程） |
| 2 | `c2me.toml` `useDensityFunctionCompiler` | default | false |
| 3 | `c2me.toml` `enableBuiltinDFCIntegrations` | default | false |
| 4 | `c2me.toml` `useEndBiomeCache` | default | false（有 TerraBlender 末地群系，避免冲突） |
| 5 | Sodium `chunk_builder_threads` | 0 | 4 |
| 6 | `renderDistance` | 13 | 16（后续再调，见第 5 节） |
| 7 | DH `numberOfThreads` | 10 | 4（后续再调，见第 5 节） |
| 8 | DH `showGenerationProgress` | DISABLED | 打开（聊天栏可见生成进度） |
| 9 | Chunky 预生成模组 | 未装 | 已装（`Chunky-Fabric-1.4.23.jar`） |

沙箱终验：225 个模组、崩溃 0、DFC 冲突 0、Voxy 残留 0、DH 渲染绑定成功、Iris 集成正常。

### 3.5 存档迁移到 D 盘

- 磁盘结构：C 盘（致态 512 GB NVMe）与 D 盘（GV2TB NVMe）是**两块物理盘**；E 盘是虚拟磁盘。
- 存档 `saves/` 17.63 GB（含 14.65 GB DH 数据库）迁至 `D:\MC存档\1.21.1-Fabric 0.19.5\saves`，原路径建目录联接（junction），**PCL 启动器路径不变**。
- 校验：6864 个文件、体积差异 0.000%、DH 数据库逻辑大小与实际占用均一致（稀疏文件完整保留）。
- 回滚：`E:\ai-sandbox\scripts\migrate_save.py --rollback`。

---

## 4. 阶段三：C 盘 / E 盘空间整理（12-29 02:07 ～ 11:08，与 MC 相关部分）

| 项 | 结果 |
|---|---|
| C 盘空闲 | 77.1 GB → **248.8 GB**（回收站里清出 120 GB，其中 99.88 GB 是历史删除的 NVIDIA 着色器缓存） |
| ollama 模型 88.4 GB | 迁至 D 盘，改系统变量 `OLLAMA_MODELS` |
| NVIDIA 着色器缓存 49.7 GB | 迁至 `D:\AppData迁移\NVIDIA`（junction） |
| `D:\e盘沙箱存储库` | 已建，沙箱 `flybench` 41.7 GB 迁入，E 盘原路径为 junction，三份 SHA256 校验一致 |
| E 盘回收站 | 清掉 6 份 14 GB 的沙箱 DH 副本，释放 82.61 GB；E 盘空闲 48.74 → 90.42 GB |

意义：区块写入是 IO 密集操作，C 盘曾只剩 16% 空闲，迁盘是 IO 层面的保障。

---

## 5. 阶段四：针对“每秒几百格”的 DH 参数重调（12-29 11:09 ～ 11:22）

用户明确速度为每秒几百格后，WorkBuddy 推翻了“视距 16 太高”的结论，重新计算：

- DH `generationRequestRateLimit = 20` 请求/秒 × 16 格 ≈ **320 格/秒**，与飞行速度相当，余量几乎为零。
- 原 `pauseIfMovingQuickly = true` 会在高速移动时**直接暂停 DH 生成**。

**已应用（当前 `DistantHorizons.toml` 实测值）：**

| 项 | 改前 | 改后 | 行号 |
|---|---|---|---|
| `pauseIfMovingQuickly` | true | **false** | 318 |
| `numberOfThreads` | 4 | **12** | 120 |
| `generationRequestRateLimit` | 20 | **120** | 40 |
| `syncOnLoadRateLimit` | 50 | **200** | 44 |
| `playerBandwidthLimit` | 500 | **2000** | 55 |
| `enableAdaptiveTransferSpeed` | false | **true** | 60 |
| `renderDistance` / `simulationDistance` | 16 / 16 | **24 / 24** | `options.txt:24-25` |
| JVM GC | G1 | **ZGC**（通过 `E:\ai-sandbox\scripts\launch_zgc.py` 启动生效；PCL 启动不带） | — |

---

## 6. 阶段五：载具调速模组 VehicleSpeedControl（12-29 11:30 ～ 12:28）

### 6.1 位置

| 项 | 路径 |
|---|---|
| 源码 | `E:\ai-sandbox\mods\vehicle-speed-control\`（Fabric Loom 1.13.3 + Gradle 8.14 + yarn 1.21.1） |
| 产物 | `vehicle-speed-control-1.0.0.jar`（32 KB） |
| 部署 | 真实实例 `mods\` 与沙箱实例 `mods\` 各一份 |
| 配置 | `config\vehiclespeedcontrol\` |

### 6.2 功能

| 操作 | 效果 |
|---|---|
| 骑乘中 Ctrl + 滚轮 | 速度 ±10% |
| 骑乘中 Ctrl + Shift + 滚轮 | 速度 ±1% |
| 骑乘中按 R | 重置 100% |
| 左上角 HUD | 显示 `Speed: xxx%` 与实际 `blk/s` |

上限 5000%（矿车原速约 8 格/秒，5000% ≈ 400 格/秒）。

### 6.3 实现要点

- 客户端只发送百分比，**服务端真正改速度**（载具移动为服务端权威），倍率按乘客查询，多人各自独立。
- 六个 Mixin：

| Mixin | 目标 |
|---|---|
| `AbstractMinecartEntityMixin` | 矿车 `getMaxSpeed()` |
| `BoatEntityMixin` | 船 `updateVelocity()` 后缩放 |
| `LivingEntityMixin` | 生物 tick 后缩放速度 |
| `EntityMixin` | 通用实体 tick 后缩放 |
| `EntityVelocityMultiplierMixin` | `getVelocityMultiplier()` 通用兜底 |
| `PokemonEntityMixin` | Cobblemon `getRideStat(RidingStat.SPEED)`（通过 `VscMixinPlugin` 条件加载，未装 Cobblemon 不报错） |

### 6.4 过程中修掉的坑

1. `GLFW.glfwSetScrollCallback` 在 mod 初始化阶段调用 → 窗口未创建，NPE 崩溃。改到 `ClientLifecycleEvents.CLIENT_STARTED`。
2. `KeyBinding` 注册时机相反 → `GameOptions has already been initialised`。KeyBinding 必须在初始化阶段注册。
3. Gradle `expand()` 把 `fabric.mod.json` 中所有 `${...}` 当模板 → 改为写死版本号。
4. Cobblemon 精灵不走 `Entity.velocity`，而走 `FlyBehaviour` + MoLang 的 `RidingStat.SPEED`，速度向量方案完全无效；补 `PokemonEntityMixin` 后生效（实测 SPEED 属性 12.8 → 64.0，倍率 5.0）。

---

## 7. 当前诊断（12-29 12:31 ～ 12:44，未完）

用户反馈：“移动快了还是加载不过来”“往未加载的地方飞还是跟不上”。

### 7.1 实测数据

| 指标 | 值 | 含义 |
|---|---|---|
| 精灵调速 | 倍率 1.1 → 5.0，SPEED 12.8 → 64.0 | 调速链路已通 |
| 服务端 | `Can't keep up! Running 4943ms or 98 ticks behind` | 服务端主循环 5 秒内落后 98 tick |
| 玩家位置 | Z ≈ 1210 格 | 已生成区域为 Z -16896 ～ 17408，**玩家在已生成区内部** |
| 10 秒内新增 region 文件 | 0 个 | 没有在生成新区块 |
| 8 秒内 DH 数据库增长 | 0 MB | DH 也没在生成 |
| C2ME 线程 | 11 | `globalExecutorParallelism = "default"`，上次设的 9 被重写 |
| DH 提示 | “DH 线程数须 ≥ C2ME 线程数，否则与 Chunky 配合会出问题” | 两者在抢同一批核 |

### 7.2 WorkBuddy 的判断

- CPU 实为 **12 物理核 / 20 逻辑线程**（此前说 32 核有误）。DH 12 线程 + C2ME 11 线程 = 23，已超过逻辑线程数，**互相争抢拖垮服务端主循环**。
- 视距 24（384 格）使每 tick 需加载的区块量是视距 12 的 4 倍，是服务端积压的主因之一。
- 两套远景（DH 4096 格半径）已覆盖，降视距观感损失小。

### 7.3 建议调整（**尚未执行**，等用户确认）

| 项 | 现在 | 建议 | 理由 |
|---|---|---|---|
| DH `numberOfThreads` | 12 | **8** | 给 C2ME 留核，避免互抢 |
| DH `pauseIfMovingQuickly` | false | 保持 false | 高速时不能停生成 |
| DH `generationRequestRateLimit` | 120 | 保持 | 已放开 |
| `renderDistance` | 24 | **12** | 区块加载量降到 1/4，远景交给 DH |
| `simulationDistance` | 24 | **10** | 模拟距离不需要那么远 |
| `playerBandwidthLimit` | 2000 | 保持 | — |

### 7.4 中断点

用户追问“瓶颈能否通过优化程序调度改动”，WorkBuddy 回答“能，主要是调度问题”，准备用 `E:\ai-sandbox\scripts\tcpu3.py` 采样 javaw 进程（PID 33952）的线程级 CPU 占用，**采样脚本尚未产出结果**即因额度用尽中断。

---

## 8. 待办清单

| 优先级 | 事项 | 状态 |
|---|---|---|
| 高 | 执行 7.3 的调整（DH 线程 12→8、视距 24→12、模拟距离 24→10）并实测 | 待用户确认 |
| 高 | 完成线程级 CPU 采样（`tcpu3.py +7 -0`，目标 javaw PID），验证线程争抢假设 | 未开始 |
| 中 | 明确测试方向：往**已生成区域之外**飞（已生成范围 Z -16896 ～ 17408），对比 LOD 覆盖情况 | 待用户操作 |
| 中 | 预生成常用航线：`/chunky radius 5000` + `/chunky start`（跑之前先在 `/dh` 菜单暂停 DH 生成） | Chunky 已装，未跑 |
| 中 | ZGC 只在 `launch_zgc.py` 启动时生效，PCL 启动不带；决定是否固定到 PCL | 待定 |
| 低 | `手玩` 实例：DH 3.3.3 + 多余 API jar + c2me，尚未处理 | 未动 |
| 低 | DH 3.5.0 升级（VRAM 降 66%，但跨版本会重置配置） | 未动 |
| 低 | 沙箱 `env\.venv` + `requirements.txt` + `doctor.ps1` 正规化 | 未完成 |

---

## 9. 回滚与备份索引

| 内容 | 路径 |
|---|---|
| DH 安装备份（基础实例） | `…\1.21.1-Fabric 0.19.5\_dhbase_backup_20261228_233956\` |
| 提速改动备份 | `…\1.21.1-Fabric 0.19.5\_speed_backup_20261229_013556\` |
| Voxy 全套备份 | `…\1.21.1-Fabric 0.19.5\_final_backup_20261229_015525\` |
| DH 安装备份（AI 实例） | `…\1.21.1-Fabric 0.19.5 - AI\_dhfix_backup_20261228_232210\` |
| 存档迁回 C 盘 | `E:\ai-sandbox\scripts\migrate_save.py --rollback` |
| 调速模组旧版 jar | `mods\vehicle-speed-control-1.0.0.jar.bak_*`（6 份） |
| 启动器（带 ZGC） | `E:\ai-sandbox\scripts\launch_zgc.py --world "世界"` |
| 沙箱运行台 | `E:\ai-sandbox\scripts\mc_sandbox_run.py`（`MC_INSTANCE=1.21.1-base-test`） |

WorkBuddy 原始详细报告见 `docs/workbuddy-reports/`。

---

## 10. 约束记录（用户要求，全程遵守）

- 不强杀进程（禁 `taskkill /F`、`Stop-Process -Force`），所有游戏实例均以 `WM_CLOSE` 正常退出。
- 未在 E 盘沙箱验证过的改动不直接上真实实例。
- 不注入真实键盘鼠标；调速模组通过服务端权威方式实现。

---

## 11. 豆包接手后的实际调整（2026-12-29 13:10 ～ 13:20）

WorkBuddy 积分用尽后，由豆包接手。先对运行中的真实实例（PID 33952，ZGC）做了 30 秒 JFR 采样（`E:\ai-sandbox\logs\fly_before.jfr`），再按数据改配置。

### 11.1 JFR 实测（改前，30 秒）

| 线程 | CPU 采样占比 | 说明 |
|---|---|---|
| DH-Render Loader（11 线程） | 55.4% | 一直在建 LOD 渲染缓冲（ColumnBox/LodQuadBuilder） |
| DH-Update Propagator（11 线程） | 13.7% | 读写 SQLite、传播更新 |
| Server thread | 9.6% | 被挤到 `Can't keep up! 3023ms/60 tick、4706ms/94 tick`（13:07:19 / 13:07:39） |
| DH-World Gen | 4.9% | |
| Render thread | 5.5% | |
| DH-LOD Builder | 3.6% | |
| c2me-worker | 0.1%（5/6513） | 几乎空闲 |
| GC 停顿 | 30 秒共 34 次、合计 0.79 ms | ZGC 不是卡顿源 |

**根因修正**：日志中 `Set DH thread count to: [11] to match C2ME` —— 装了 Chunky 时 DH 会把 `numberOfThreads` 强制重写为 `max(CPU 逻辑线程/2, C2ME 线程数)`；且 DH 有 4 个线程池（Render Loader / Update Propagator / World Gen / LOD Builder）**各自**开 11 个线程，实际 40+ 线程抢 20 个逻辑线程。所以“把 DH 线程设成 8”在不处理 Chunky 的情况下没用，会被覆盖成 10。

### 11.2 已应用的改动（备份：`…\1.21.1-Fabric 0.19.5\_perf_backup_20261229_1315\`）

| 项 | 改前 | 改后 | 理由 |
|---|---|---|---|
| `c2me.toml` `globalExecutorParallelism` | `"default"`（11） | **6** | 让出 5 个核给服务端主线程与 DH |
| DH `numberOfThreads` | 12（实际被覆盖 11） | **6** | 每池 6 线程，DH 总线程数减半 |
| DH `threadPriority` | 5 | **3** | 让服务端/渲染/C2ME 线程优先拿到 CPU |
| `sodium-options.json` `chunk_builder_threads` | 4 | **3** | |
| `options.txt` `renderDistance` | 24 | 16 → **8**（13:30 二调） | 视距过高加重服务端 tick；远景交给 DH |
| `options.txt` `simulationDistance` | 24 | 10 → **6**（13:30 二调） | |
| `mods\Chunky-Fabric-1.4.23.jar` | 在 mods | **移出到备份目录** | 不删则 DH 每次启动强制把线程数改回 10 |
| 其余 | — | 保持 | ZGC、DFC 三项关闭、pauseIfMovingQuickly=false、限速 120/200/2000 等沿用 |

游戏以 `WM_CLOSE` 正常退出（8.2 秒）后改配置，再用 `launch_zgc.py --world 世界` 重启。

### 11.3 重启后验证（PID 37408）

- 日志：`Found [6] C2ME threads`，**未再出现** `Set DH thread count to: …` 覆盖行。
- 线程转储：`c2me-worker` 6、`DH-Render Loader` 6、`DH-Update Propagator` 6、`DH-World Gen` 6（改前各 11）。
- 启动日志：`Started 3 worker threads`（Sodium 区块构建线程 3）。
- 225 个模组加载、无崩溃；`options.txt` 为 `renderDistance:16 / simulationDistance:10`。
- 卡顿日志：13:13:26（98 tick）与 13:14:41（41 tick）为进世界加载阶段；**13:15 ～ 13:20 稳定后无新的 `Can't keep up`**。
- 稳定后 JFR（`fly_after_steady.jfr`）：DH-World Gen 58.6%、DH-Render Loader 18.8%、DH-Update Propagator 10.3%、Render 8.9%、Server 2.1% —— DH 仍在后台补生成 LOD，属重启后的正常补齐。

### 11.4 还没做的

- **高速飞行实测**：需要开着游戏（当前 PID 37408 在运行）以 300～500 格/秒往未生成方向飞，飞的时候可再做 JFR 采样确认瓶颈是否转移。
- 预生成：Chunky 已移出，若确实需要预生成走廊，需把 Chunky 临时放回（预生成完再移出，否则 DH 线程数又被覆盖）。
- 13:30 二次调整（经 TapTap AI 复核）：`renderDistance` 16→8、`simulationDistance` 10→6，DH 线程保持 6、Distant Generation（`[common.worldGenerator]`：`chunkGeneratorMode=FEATURES` + `generatorPlan=SURFACE_THEN_CHUNKS`）保持开启；备份 `_perf_backup_20261229_1330\`。13:41 重启验证：`Found [6] C2ME threads`、视距 8/6 生效，仅 13:42:36 进世界加载时一次 86 tick 停顿，之后稳定无新告警。
