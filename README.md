# 交接给 TRAE：MC 载具调速模组（VSC）+ PaperSpace 场景

> 写于 2026-12-29（UTC+8）。这份 README 是给接手 AI 的总入口：先看第 0、1 节，再按任务 A / B 直接开工。
> 更细的现场数据在各 `docs/` 报告里，链接都给了。

---

## 0. 30 秒看懂

你要接两块**互相独立**的工作：

| 任务 | 是什么 | 代码在哪 | 当前阶段 / 首先干什么 |
|---|---|---|---|
| **A. VSC 模组** | Minecraft 1.21.1 Fabric「载具调速（Vehicle Speed Control）」模组，已加**高速移动模式**（自动压渲染视距）+**游戏内配置界面** | 本仓库 `mods/vehicle-speed-control/`（原生源码原来在 `E:\ai-sandbox\mods\vehicle-speed-control`，不在 git，**现已收录进本仓库**） | ① 肉眼验收配置界面；② 攻坚高速飞行区块加载治本方案（走廊预取，脚手架 `E:\ai-sandbox\mods\chunk-director` 为空） |
| **B. PaperSpace** | Windows 3D 游戏式窗口墙（纯 C++20 + Win32 + D3D11，WGC 抓真实窗口贴成卡片、魔方主体、可进卡操作） | 公开仓库 https://github.com/adyjk/PaperSpace ，本机 `C:\Users\Administrator\Doubao\chats\2026-12-23\new-chat-1\PaperSpace` | **最先修用户昨天报的 bug：「场景里截屏又截到桌面了」**；再按 README 已知问题清单继续 |

**关键环境约束**：全部在本机 Windows 真桌面（`DESKTOP-ROH11L8`）执行和测试，**不要用云主机**；用户不接受只给方案，要能直接执行/验证的结果；任何任务/排障做完要落一份可读的 md 报告（改动前后 + 实测数据）。

**可直接发给 TRAE 的网页**：
- 本仓库（总交接 + MC 全部文档 + VSC 完整源码）：https://github.com/adyjk/mc-vsc-handover
- PaperSpace 仓库（公开，含源码 + README + docs/ARCHITECTURE.md + docs/reports/）：https://github.com/adyjk/PaperSpace
- PaperSpace 专属交接单：https://github.com/adyjk/PaperSpace/blob/main/docs/HANDOVER_2026-12-29.md

---

## 1. Git 同步体检（2026-12-29 核实）

| 仓库 | 可见性 | 本地路径 | 分支 / 远端 | 同步结果 | 备注 |
|---|---|---|---|---|---|
| `adyjk/mc-vsc-handover`（本次新建） | **Public** | `C:\Users\Administrator\Doubao\chats\2026-12-29\new-chat\mc-vsc-handover` | `master` → `origin/master` | 本提交即最新 | 因 `mc-lan-bot` 是私有仓库 TRAE 网页打不开，所以新建公开仓库承接：MC 全部文档镜像 + VSC 源码 |
| `adyjk/mc-lan-bot` | Private | `C:\Users\Administrator\Doubao\chats\2026-12-28\new-chat-27\mc_lan_bot` | `master` → `origin/master` | 交接前 clean，与远端 **0/0 同步**（提交 `3bed865`）；本次交接文档也已同步提交推送 | 原 MC 文档归档地，含 bot JS，不含 VSC 源码 |
| `adyjk/PaperSpace` | **Public** | `C:\Users\Administrator\Doubao\chats\2026-12-23\new-chat-1\PaperSpace` | `main` → `origin/main` | 交接前 clean，与远端 **0/0 同步**（提交 `9577762`，39 commits）；本次新增 `docs/HANDOVER_2026-12-29.md` + README 链接，已推送为 `555b5d4` | 仅有 1 个未跟踪文件 `cosmic_orb_v3_crop.miora`（**不是代码，保留勿删，未入库**） |

> 另外：`E:\ai-sandbox\build\PaperSpace\Release\PaperSpace.exe` 是本地最新构建产物（12-28 21:09）；仓库内 `release/PaperSpace.exe`（12-28 22:37，361472 字节）是入库的发布版。运行日志写在 exe 同目录 `paperspace.log`。

---

## 2. 任务 A：VSC 模组（Minecraft 1.21.1 Fabric）

### 2.1 背景一句话
用户骑乘 Cobblemon 的 Noivern（等载具）高速飞行时画面**定格**。此前排查结论：不是 tick 过载、不是纯渲染、不是 DH 占用，而是**客户端玩家脚下的区块列还没到位**（实体 tick 需要所在列）。视距 8 时 100 格/秒 ≈ 106 列/秒新增区块流；把视距压到 2 时约 31 列/秒。用户已否决的路线：阶梯测速、现成区块调度模组（BCL/LCL 等实测失败回滚）、**完全不加载区块只留 DH**（结果就是定格画面）。已落地：高速移动模式自动把渲染视距压到 2（实测生效）；**治本方向：高速时限制生成范围 / 前方走廊预取**。

### 2.2 已完成功能（源码都在 `mods/vehicle-speed-control/`）
- **基础调速**：骑乘中 Ctrl+滚轮 ±10%、Ctrl+Shift+滚轮 ±1%、R 重置；HUD 显示百分比和实际 blk/s。
- **高速移动模式**（2026-12-29 新增，已实测）：
  - `com.vsc.HighSpeedManager`：服务端 `END_SERVER_TICK` 每 tick 取「速度向量×20」与「每 tick 位移×20」的较大值作为水平速度；滞回：≥ `highSpeedEnterBps` 保持 `highSpeedHoldTicks` → S2C 发包 `vehiclespeedcontrol:high_speed(active, viewDistance)`；≤ `highSpeedExitBps` 保持 `highSpeedExitHoldTicks` → 退出；专用服务器用 `playerManager.setViewDistance` 兜底并恢复。
  - `com.vsc.client.VscHighSpeed`：客户端改 `options.getViewDistance().setValue()` —— 因为 1.21.1 `IntegratedServer.tick` 每 tick 用客户端 options 覆盖服务端视距，改客户端选项整合服务端自动跟随；退出/断线/关游戏恢复原视距。
  - 实测日志（17:27–17:28 用户本人飞行）：142.1 blk/s 进入 → `客户端渲染视距 8 -> 2` + `Changing view distance to 2, from 8`；28.4 / 0.0 blk/s 退出恢复 8；`options.txt` 仍保持 `renderDistance:8`。
  - 新增 7 个配置字段：`highSpeedMode`、`highSpeedEnterBps=80.0`、`highSpeedExitBps=50.0`、`highSpeedHoldTicks=20`、`highSpeedExitHoldTicks=20`、`fastViewDistance=2`、`showHighSpeedHud=true`。
- **游戏内配置界面**（2026-12-29 新增，**尚未肉眼验收**）：
  - `com.vsc.client.VscConfigScreen`：纯原版控件（`Screen` + `ElementListWidget` 可滚动行 + 自定义 IntSlider），Gson 深拷贝草稿，点「完成」才 `replace + validate + 保存`，15 项全可调。
  - `com.vsc.client.VscModMenu`：实现 `ModMenuApi`；`fabric.mod.json` 已加 `"modmenu": ["com.vsc.client.VscModMenu"]`，recommends modmenu。
  - `build.gradle`：`modCompileOnly files("libs/modmenu-11.0.0.jar")`（仅编译期依赖，不打进 jar；jar 已随源码放进 `mods/vehicle-speed-control/libs/`）。
  - 编译问题已修：`ElementListWidget.addEntry` 是 protected → 用 `RowList.addRow()`；滚动条坐标方法 1.21.1 是 `getScrollbarX()`。
- 类清单：`com.vsc.{VehicleSpeedControl, VscConfig, VehicleSpeed, HighSpeedManager}`、`com.vsc.net.VscNetworking`（SetPercentPayload / SyncPercentPayload / HighSpeedPayload）、`com.vsc.client.{VscClient, VscHud, VscKeys, VscState, VscHighSpeed, VscConfigScreen, VscModMenu}`、`com.vsc.mixin.{AbstractMinecartEntityMixin, BoatEntityMixin, LivingEntityMixin, EntityMixin, EntityVelocityMultiplierMixin, PokemonEntityMixin, VscMixinPlugin}`。

### 2.3 本机运行与构建环境
- MC 实例目录：`C:\Users\Administrator\AppData\Roaming\.minecraft\versions\1.21.1-Fabric 0.19.5`
- 已部署 jar：`mods\vehicle-speed-control-1.0.0.jar`（51,355 字节，12-29 17:29:07 覆盖，含配置界面 + 底部提示行重叠修正，**需重启游戏生效**）；旧版备份：`.bak_20261229_172423`（无配置界面版）、`.bak_20261229_170939`（高速模式前）。
- 模组配置：`config\vehiclespeedcontrol\vehiclespeedcontrol.json`；状态记忆 `config\vehiclespeedcontrol_state.json`。
- 启动：`Start-Process python E:\ai-sandbox\scripts\launch_zgc.py --world 世界 --username SpeedTester`（日志 `E:\ai-sandbox\logs\launch_*.log`）；关闭：`python E:\ai-sandbox\scripts\close_mc.py`；部署：`E:\ai-sandbox\scripts\deploy_vsc.ps1`（自动备份旧 jar 并校验）。
- 构建（无 gradlew，用本机 Gradle 8.14 离线构建）：
  - JDK：`C:\Program Files\Eclipse Adoptium\jdk-21.0.12.8-hotspot`
  - Gradle：`C:\Users\Administrator\.gradle\wrapper\dists\gradle-8.14-bin\38aieal9i53h9rfe7vjup95b9\gradle-8.14\bin\gradle.bat`
  - 构建需设 `JAVA_HOME` 并加 `--offline`；Loom 1.13.3 / yarn `1.21.1+build.3` / fabric-api `0.116.19+1.21.1` / fabric-loader 0.16.5；产物 `build\libs\vehicle-speed-control-1.0.0.jar`。
- 源码备份：`E:\ai-sandbox\mods\_backup_vsc_20261229_highspeed\`（旧 src / jar / 配置）。
- 环境版本要点（1.21.1 映射坑）：`ServerPlayerEntity.getViewDistance()` 是 per-player（来自客户端 SyncedClientOptions）；`ServerChunkLoadingManager.getViewDistance(player)=clamp(playerVD,2,watchDistance)`；`PlayerManager.setViewDistance` 发 ChunkLoadDistanceS2CPacket；C2ME 的 `notickvd`（`MixinThreadedAnvilChunkStorage.modifyMaxVD` 把 setViewDistance 上限 32→65536、`MixinChunkTicketManager.method_14049` 调 `NoTickSystem.setNoTickViewDistance(vd+1)`）；客户端 `onChunkLoadDistance` → `setServerViewDistance` + `ClientChunkManager.updateLoadDistance`。

### 2.4 待办（按优先级）
1. **肉眼验收配置界面**：重启游戏 → Mod Menu 列表进入 Vehicle Speed Control 配置页 → 确认 15 项可滚动、可改、保存后 `vehiclespeedcontrol.json` 变化、重进保持（上次用桌面自动化验证被用户打断，源码编译与 ModMenu 入口已确认）。
2. **高速飞行区块加载治本（核心遗留）**：在高速模式期间限制/调度区块生成范围，或做**前方走廊预取**（chunk-director 目前是 `E:\ai-sandbox\mods\chunk-director` 空脚手架）。注意用户明确要"控制区块生成范围"、且"完全不加载区块只留 DH"已被否决。
3. 专用服务器（非整合）的 `playerManager.setViewDistance` 分支未实测。
4. 可选：游戏内配置界面接入 Cloth Config / YACL（实例里已有）或补中文本地化（当前 lang 只有几个键）。

### 2.5 必读文档（都在本仓库 `docs/`）
- [MC高速飞行卡顿_录像分析_2026-12-29.md](docs/MC高速飞行卡顿_录像分析_2026-12-29.md) — 用户录像逐帧 + 用户亲测结论（定格=客户端脚下区块未到位）
- [MC新区块加载链路与线程分工报告_2026-12-29.md](docs/MC新区块加载链路与线程分工报告_2026-12-29.md) — 进新区块时哪些线程在加载、各管什么（16 份线程转储 + JFR 归因）
- [MC_VSC高速移动模式改动报告_2026-12-29.md](docs/MC_VSC高速移动模式改动报告_2026-12-29.md) — 高速模式设计、字段、实测日志
- [MC_VSC配置界面改动报告_2026-12-29.md](docs/MC_VSC配置界面改动报告_2026-12-29.md) — ModMenu + 原版控件配置页实现细节
- [MC游戏结构与当前配置报告_2026-12-29.md](docs/MC游戏结构与当前配置报告_2026-12-29.md) — 实例 mods/配置/options/DH/C2ME 现状
- [附录_mods清单_2026-12-29.txt](docs/附录_mods清单_2026-12-29.txt)
- [MC加载模组方案核查_现成模组可用性_2026-12-29.md](docs/MC加载模组方案核查_现成模组可用性_2026-12-29.md) — TapTap 推荐的 BCL/ChunkPilot/LCL/SeamlessChunks 3 真 1 假，现成调度模组试装失败回滚记录
- [MC加载问题_交接报告_给评审AI_2026-12-29.md](docs/MC加载问题_交接报告_给评审AI_2026-12-29.md)
- [MC高速飞行卡顿诊断与调整报告_2026-12-29.md](docs/MC高速飞行卡顿诊断与调整报告_2026-12-29.md)
- `docs/workbuddy-reports/` — 早期 WorkBuddy 系列报告（DH 安装/修复、高速飞行地形加载等）

---

## 3. 任务 B：PaperSpace（Windows 3D 窗口卡片墙）

### 3.1 现状
- 技术栈：纯 C++20 + Win32 + Direct3D 11 + WGC（Windows.Graphics.Capture）+ C++/WinRT 投影头，无第三方框架；构建见仓库 README（CMake + VS Build Tools "Visual Studio 18 2026" + Windows SDK 10.0.26100，`CMakeLists.txt` 里 `PS_WINSDK_INC` 写死本机 SDK 路径）。
- 最近功能（`git log`）：`9577762` 场景键位可改绑 + 射线光标限制在目标窗口内 + 干净场景 HUD + 组合键截图修复；之前有 XAML 弹层/悬浮窗渲染层、弹窗去重、目标窗口/场景/全屏桌面三种截图模式、射线指针模式、设置页、实体桥（`127.0.0.1:8077` 本地模型驱动第二实体）、模型实体交互状态机等。
- 文档：`README.md`（构建/操作/已知问题，12-28 更新）；`docs/ARCHITECTURE.md`（设计史与踩坑，大更新到 12-24，之后新增功能看 `README.md`、`docs/reports/` 与源码）；`docs/reports/` 有最近 12-28 的排查报告（XAML 弹层分类、弹窗重复卡片、射线指针、截图非全屏排查等）。

### 3.2 最高优先 bug：「场景里截屏又截到桌面了」
用户原话（12-29 多次反馈）：*"还有场景里截屏又截到桌面了"*。需要真机复现并修。

**现场与证据**：
- 截图目录 `C:\Users\Administrator\Pictures\PaperSpace\`：
  - `desktop_20261229_171838_650.png` ← 17:18:38 生成，**内容是桌面截图**（用户说"又截到桌面了"）
  - `desktop_20261229_143654_384.png` ← 14:36:54 同类
  - 同目录同时也有正常的 `scene_*.png`（如 17:19、17:21 之后的场景截图）。
- 当前用户设置 `%LOCALAPPDATA%\PaperSpace\settings.ini`（12-29 实测内容）：
  ```ini
  [display]
  screenshot_mode=0        ; 0=全屏桌面(排除 3D 壳)，1=场景画面(壳 backbuffer)，2=目标窗口(射线目标原始分辨率)
  [control]
  first_person=1
  [keys]
  move_forward=0:87 / move_back=0:83 / move_left=0:65 / move_right=0:68
  move_up=0:32             ; 用户改成 Space
  move_down=4:0            ; 用户改成 Shift
  exit_mode=2:27           ; Alt+Esc
  screenshot_key=2:82      ; Alt+R
  confine_key=2:49         ; Alt+1
  enter_card_key=0:13      ; Enter
  reset_layout_key=0:82    ; R（注意与截图键共用主键 R）
  toggle_view_key=0:66     ; B
  ```
- 关键代码（本地仓库 `src/main.cpp`）：
  - `L2869–2910`：截图键判定。低级键盘钩子会把截图键吞掉并置 `g_rayShot`（`main.cpp:1144–1150` 附近，`ExactModsMatch` 匹配 `screenshotKey`）；
    - `g_mode == InputMode::Scene`（3D 场景）→ **固定 `wantSceneShot = true`**（`L2883–2885` 注释写明不再走桌面截图设置）；
    - `g_mode == InputMode::RayPointer`（指针模式/在卡里）→ 走 `g_settings.screenshotMode`：`2` 有目标时截目标窗口 `window_*.png`，`1` 截场景，**`0` 走 `wantFullShot` → 截全屏桌面 `desktop_*.png`**；
  - `L3714–3722`：`wantSceneShot` → `CaptureBackBuffer` → `SaveScreenshot(..., L"scene", ...)`；
  - `L3725–3733`：`wantFullShot` → `CapturePrimaryMonitorBgra` → `SaveScreenshot(..., L"desktop", ...)`；
  - `src/screenshot.cpp`：`MakeScreenshotPath(prefix)` 时间戳命名 + 写 `图片\PaperSpace\*.png` + `CopyBgraToClipboard` 写剪贴板；`src/user_settings.cpp` 读写 `%LOCALAPPDATA%\PaperSpace\settings.ini`。
- **可能原因（待真机确认，不要当已定论）**：`desktop_*.png` 文件名只可能来自 `L3729`（`wantFullShot`），而 3D 场景分支不会产生它 → 说明触发那次截图时程序处于 `RayPointer` 模式（指针模式），且 `screenshot_mode=0`，于是按设置截了全屏桌面；也可能与 `Alt+R` 组合键在指针模式/低级钩子里的 `g_rayShot` 触发时机有关。`screenshot_key=Alt+R` 与 `reset_layout_key=R` 共用 R 键，`BindingModsMatch` 对 `mods==0` 的普通键允许额外 Shift 但 Ctrl/Alt 必须不按，需核对钩子里是否也一致。
- **用户期望**：在"场景里"（包括卡片指针模式？先向用户确认或按"场景内操作"理解）按截图键应该截 **PaperSpace 场景画面（scene_*.png）**，而不是桌面。
- **修复建议**：① 最小改动：设置默认 `screenshot_mode=1`（场景画面），或在 `RayPointer` 模式且没有 target/不是目标窗口模式时 fallback 到 scene；② 更符合直觉：3D 场景/指针模式默认都截 PaperSpace 场景画面，全屏桌面/目标窗口只在设置里显式选；③ 修复后要在真机（设置页切换三种模式 + 在 3D 场景内 / 指针模式内各按一次组合键）验证生成文件名和内容，并把样本路径写进报告。改完记得更新 `README.md` 和 `docs/` 报告。

### 3.3 其他已知问题（README "已知问题 / 待办"，均未修）
1. **输入转发兼容性**：Chromium（Edge）对 `PostMessageW` 合成输入无效（需 CDP `Input.dispatch*` 或 `SendInput` 方案）；提权窗口 UIPI 丢弃；`WM_IME_*` 没转发 → 中文输入法不可用。
2. **性能/稳定性**：每个 quad 一次动态 VB `Map/Discard`（魔方 27×6×2 + 卡片/描边 ≈ 342 次/帧，应合批/实例化）；WGC 帧池只有 2 缓冲且回调线程与渲染线程共用 device 建 SRV 有竞态（应 3 缓冲/预建 SRV/CopyResource）；不处理 `Present` 返回 / `ResizeBuffers` / `DEVICE_REMOVED`；抓帧失败 Entry 不重试；Shutdown 释放顺序有 UAF 风险。
3. **交互细节**：灰卡（最小化窗口）点击仍走 `ActivateWindow` 恢复窗口而不是进指针模式；`tools/*.ps1` 自动化合成输入时用户真鼠标同时动会干扰（cam yaw 跳变 / 首击 miss），不代表回归。

### 3.4 验证手段
- 真机运行（本机 Windows 桌面；仓库 `release/PaperSpace.exe` 或 `E:\ai-sandbox\build\PaperSpace\Release\PaperSpace.exe`）；日志 `paperspace.log`；截屏输出 `C:\Users\Administrator\Pictures\PaperSpace\`。
- 自动化脚本：`tools/*.ps1`（ESC 分层、指针模式、魔方、平面墙等）、`tools/interaction-test/`；`PaperSpace.exe --entity-selftest`（固定相机、忽略真实键鼠的双源 hover 自测）。
- 注意：用户常开着游戏/其他窗口，截图与输入自动化前先确认前台窗口，别用云主机。

---

## 4. 通用约束与用户偏好（请 TRAE 遵守）
- **只在本机 Windows 真桌面操作**，拒绝改用云主机（用户明确偏好）。
- **交付即用**：结果要能直接执行/使用/验证；排障完必须落可读 md 报告（过程、改动前后、验证数据），不要只在聊天里说结论。
- **多 AI 协作**：给 WorkBuddy / TRAE / 豆包发消息时先发带身份短消息，再落盘报告/改代码（用户已有实测流程）；不要反复问"要不要改"。
- **用户的否决记录（别回头走）**：阶梯测速；现成区块调度模组（BCL/LCL/ChunkPilot 等，实测 3 真 1 假且装后失败回滚）；"完全不加载区块只留 DH"；模组配置只改 JSON 不让游戏内改（用户要求"能在游戏里模组菜单改"）。
- 用户偏好简洁直接、因果和判断依据要说清、事实准确并给可靠依据。
- 如果你能操作电脑：可直接扫盘确认路径与运行状态；关键路径见上（MC 实例 `C:\Users\Administrator\AppData\Roaming\.minecraft\versions\1.21.1-Fabric 0.19.5`；VSC 源码本地 `E:\ai-sandbox\mods\vehicle-speed-control` 与本仓库 `mods/vehicle-speed-control` 同源；PaperSpace 本地 `C:\Users\Administrator\Doubao\chats\2026-12-23\new-chat-1\PaperSpace`）。

---

## 5. 建议接手顺序
1. **PaperSpace 截图 bug**：先真机复现，看 `settings.ini` + `paperspace.log` + 生成文件名，按 3.2 定位修复并实测三种截图模式。
2. **VSC 配置界面验收**：重启游戏，确认 17:29 版 jar 被加载、Mod Menu 配置入口能开、能保存。
3. **VSC 高速飞行治本**：从 `docs/MC新区块加载链路与线程分工报告` 和录像分析出发，做走廊预取 / 生成范围控制，用用户实测飞行（`launch_zgc.py` + `deploy_vsc.ps1`）验证。
4. **PaperSpace 已知问题**：按 README 待办顺序（输入转发 Chromium → 性能/稳定性 → 交互细节）。

---

## 6. 本次整理动作与验证记录（2026-12-29）
- 同步核查：`git fetch` + `git status -sb` + `git rev-list --left-right --count origin/...` → `mc-lan-bot` = 0/0（clean，私有，GitHub API 匿名访问 404）；`PaperSpace` = 0/0（clean，公开，API 确认 `private=False`，default_branch=main）；VSC 源码此前只在本地 `E:\ai-sandbox\mods\vehicle-speed-control`，没有任何 git 仓库跟踪。
- 新建公开仓库 `adyjk/mc-vsc-handover`（GitHub API 创建，private=false）；把 `mc_lan_bot/docs/` 全部报告（10 个文件 + `workbuddy-reports/` 5 篇）镜像进来，并收录 VSC 模组完整可编译源码（`mods/vehicle-speed-control/`：`src/` 19 个 Java + 资源 + `libs/modmenu-11.0.0.jar` + `build.gradle/gradle.properties/settings.gradle/README.md`，排除 `.gradle/`、`build/`）。
- PaperSpace：新增 `docs/HANDOVER_2026-12-29.md`，README 文档段加链接；提交 `555b5d4` 已推 `origin/main`；未跟踪的 `cosmic_orb_v3_crop.miora` 未动。
- `mc_lan_bot/docs/` 同步收录本交接单与 PaperSpace 交接单，已提交推 `origin/master`（保持原私有仓库不暴露 bot 代码）。
- 推送后核对：`git status -sb` 与 `git ls-remote origin` 一致；`https://raw.githubusercontent.com/adyjk/mc-vsc-handover/master/README.md` 可匿名访问。