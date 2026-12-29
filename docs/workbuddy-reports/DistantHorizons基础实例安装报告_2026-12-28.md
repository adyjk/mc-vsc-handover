# Distant Horizons 安装报告（基础实例）

**日期**：2026-12-28 23:40
**目标实例**：`1.21.1-Fabric 0.19.5`（基础实例，199 模组整合包）
**副产物**：AI 实例 `1.21.1-Fabric 0.19.5 - AI` 的同类修复（见文末）

---

## 一、为什么"装了模组但没生效"

用户反馈"打开游戏了，模组都没放到模组文件夹里"。核查后发现**两个独立原因**：

### 原因 1：开错了实例（主因）

| 实例 | mods 数量 | 有无 DH | 用户是否在此游玩 |
|---|---|---|---|
| `1.21.1-Fabric 0.19.5 - AI` | 78 jar | ✅ 3.4.1 | 上次修复的目标 |
| **`1.21.1-Fabric 0.19.5`（基础）** | **81 jar** | **❌ 无** | **← 实际开的这个** |
| `1.21.1-Fabric 0.19.5 - 手玩` | 80 jar | ✅ 3.3.3 | — |

基础实例的 mods 里只有 `sodium-fabric-0.8.15` 和 `iris-fabric-1.8.14-beta.1`，**没有 Distant Horizons**。日志证据：

```
C:\Users\Administrator\AppData\Roaming\.minecraft\versions\1.21.1-Fabric 0.19.5\logs\latest.log
[23:31:21] [main/INFO]: Loading 199 mods:
```

### 原因 2：DH jar 曾经被删除过，但配置残留

基础实例里留着完整的 DH 配置和历史数据：

- `config/DistantHorizons.toml` —— `_version = 6`（对应 DH 3.x）
- `saves/世界/data/DistantHorizons.sqlite` —— **14.65 GB**（LOD 数据金字塔，DetailLevel 0–8）
- `saves/新世界/data/DistantHorizons.sqlite` —— 451 MB

说明**这个整合包以前跑过 DH**，LOD 数据一直好好地存在那儿，只是 jar 被删了。

同时配置里还留着三个隐患：

```
config/DistantHorizons.toml:416   enableRendering = false        ← 渲染被关
options.txt  resourcePacks         file/Distant Horizons汉化材质包2.4.3-1.16.5-1.21.11.zip
```

那个 2.4.3 版汉化包与 DH 3.4.1 不兼容，启动日志明确报：

```
Removed resource pack distanthorizons from options because it is no longer compatible
```

---

## 二、三个改动

全部改动前已在 E 盘沙箱验证通过（见第四节）。

| # | 位置 | 改动 | 原因 |
|---|---|---|---|
| 1 | `mods/` | 新增 `DistantHorizons-3.4.1-1.21.1-fabric-neoforge.jar`（30.2 MB） | jar 缺失 |
| 2 | `config/DistantHorizons.toml:416` | `enableRendering = false` → `true` | 渲染被关，有 LOD 数据也不画 |
| 3 | `options.txt` | 移除 `Distant Horizons汉化材质包2.4.3`（资源包 11 → 10） | 版本不兼容，启动时被自动踢 |

**备份**：`1.21.1-Fabric 0.19.5/_dhbase_backup_20261228_233956/`（原 toml + 原 options.txt）

回滚方式：把备份里的两个文件放回原位，并从 `mods/` 删除 DH jar。

---

## 三、为什么基础实例也要装 DH

基础实例才是用户日常游玩的整合包（Cobblemon、Mega Showdown、cardinal-components 等 199 个模组）。它的存档 `世界` 里有 14.65 GB 的 DH LOD 数据 —— 这份数据只有在 DH 装回并开启渲染后才会被用上。

之前只在 AI 实例（78 模组的机器人实验实例）装 DH，方向错了：AI 实例里只有 `AI世界` 那份 451 MB 存档，用户日常根本不在那个实例里玩。

---

## 四、沙箱验证（改动前在 E 盘跑通）

沙箱实例：`E:\ai-sandbox\mc\1.21.1-base-test`
- mods / config / defaultconfigs / shaderpacks / resourcepacks / scripts 全量复制
- 存档用 `新世界`（451 MB DH 数据库），避开了 `世界` 那份 14.65 GB
- 同一套 Java 21 + 完整 classpath（79 项，含 8 个 natives-windows）

### 测试 1：199 模组 + DH 3.4.1 + Fog + Iris + BSL 共存

```
[23:36:45] [main/INFO]: Loading 200 mods:
[23:37:09] [Render thread/INFO]: Distant Horizons, Version: 3.4.1
[23:37:09] [Render thread/INFO]: [DistantHorizons] Config initialised
[23:37:09] [Render thread/INFO]: Distant Horizons client Initialized.
[23:37:12] [Render thread/INFO]: DH Ready, binding Iris event handlers...
[23:37:12] [Render thread/INFO]: DH Iris events bound.
[23:37:12] [Render thread/INFO]: DH rendering definition bound to: [OpenGL]-[OPEN_GL]
[23:37:13] [Render thread/INFO]: Using shaderpack: BSL_v10.1.1.zip
```

**崩溃计数 0**。Fog-fabric 无冲突。

---

## 五、Fog-fabric 兼容分析（基础实例独有）

基础实例装了 `Fog-fabric-1.11.0-1.21.1`，AI 实例没有。查证结论：

### 结论：能共存，不会崩

- Fog 官方 Modrinth 页的"兼容模组"栏写的是 **"Distant Horizons: planned for the future"** —— 计划中，未实现
- GitHub `IMB11-Mods/JavaEditionMods#231`（Distant Horizons compatibility）**至今 Open**，作者回复"还没动工"
- DH 3.x 的"不兼容模组"名单里**没有 Fog**（点名的是 Chunky、WWOO、Alex's Caves、Oculus）

### 但有个关键设置让它自动让路

`config/fog/config.json`：

```json
"disableModWhenIrisShaderPackIsEnabled": true
```

**开了 Iris 光影时 Fog 自动禁用**，所以 BSL 开着的情况下两者根本不同时生效。

### 如果关掉光影用 Fog

则需要注意雾效对齐（DH 与 Fog 各管各的）：

- DH 侧 `enableVanillaFog = false`（默认）→ 原版雾被关，**Fog 也就基本失效**
- 若想保留 Fog 的氛围：把 DH 的 `enableVanillaFog` 改成 `true`，再用 `Simple Fog Control` 一类模组把雾距对齐
- 经验公式：原版 RD=16、DH RD=256 → 雾终点设在 `16.0`（256/16）附近
- DH 侧 `colorMode` 选 `USE_WORLD_FOG_COLOR` 最接近 Fog 的世界雾色

**建议**：既然你要远景，就保持光影开着用 DH 自己的雾，别折腾 Fog 对齐。

---

## 六、DH 3.5.0 升级（未执行）

DH 3.5.0-1.21.1 已发布（2026-12-24），主要变化：

- VRAM 占用降低约 66%（新顶点格式）—— **Iris 需要更新才能吃到这个优化**
- 渲染距离上限从 4096 chunks 提到 200 万 chunks（整个世界）
- 最低 LOD 细节级别从 8 提到 20
- 支持树木/结构/植被的表面生成
- 新增 BlockID API

**没自动升的原因**：你之前从 DH 3.3.3 → 3.4.1 时，配置版本号从 4 跳到 5，DH **自动重置过一次配置**（`lodChunkRenderDistanceRadius` 等全部回默认值）。升级会再来一次同样的事，而你这份配置已经调好了。

要升就单独做：下载新 jar 替换旧的，启动后检查 `config/DistantHorizons.toml` 的 LOD 半径是否被重置（当前是 256），必要时改回来。

---

## 七、AI 实例的同类修复（上一轮已完成）

| 位置 | 改动 | 备份 |
|---|---|---|
| `mods/DistantHorizonsApi-7.3.0.jar` | 移出（DH 3.4.1 内置 211 个 API class，官方页明写 API 已内置） | `_dhfix_backup_20261228_232210/` |
| `config/DistantHorizons.toml:416` | `enableRendering` → `true` | 同上 |
| `options.txt` | 移除 `Distant Horizons汉化材质包2.4.3` | 同上 |

AI 实例没有 Fog-fabric，且 DH 3.4.1 + Iris + BSL 已验证零崩溃。

---

## 八、待办

| 项 | 状态 |
|---|---|
| `手玩` 实例 | **未处理** —— DH 3.3.3 + 多余 `DistantHorizonsApi-7.2.0.jar`，且有 `c2me-fabric`（DH 官方要求 C2ME 关掉多线程世界生成才能共存） |
| DH 3.5.0 升级 | 未执行，等你决定 |
| `世界` 存档的 14.65 GB LOD 数据 | 装回 DH 后应自动启用，未实测（沙箱用的是 `新世界` 那份 451 MB） |

---

## 九、沙箱与工具

```
E:\ai-sandbox\
├─ mc\1.21.1-DH-test\      AI 实例副本
├─ mc\1.21.1-base-test\    基础实例副本（199 模组）
├─ scripts\mc_sandbox_run.py       启动器（MC_INSTANCE 环境变量切实例）
├─ scripts\apply_dh_base.py        基础实例安装脚本（--dry-run 预演）
└─ scripts\apply_dh_fix.py         AI 实例安装脚本
```

流程：改代码在沙箱 → 编译/启动验证 → 通过后应用到真实实例 → 提交。

**所有游戏进程均以 WM_CLOSE 正常退出，无强杀。**
