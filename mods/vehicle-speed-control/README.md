# 载具调速模组（Vehicle Speed Control）

**目标版本**：Minecraft 1.21.1 + Fabric 0.19.5
**依赖**：Fabric API、Fabric Loader

---

## 一、怎么用

| 操作 | 效果 |
|---|---|
| 骑乘中 + **Ctrl** + **滚轮** | 速度 ±10%（步进可配） |
| 骑乘中 + **Ctrl** + **Shift** + **滚轮** | 速度 ±1%（精细调节） |
| 骑乘中按 **R** | 重置回 100% |
| 屏幕左上角 | 实时显示 `Speed: 250%` 和实际速度 `12.3 blk/s` |

- **必须在骑乘状态下**才能调节（没上车时滚轮不响应）
- 上限默认 **5000%**，下限 **10%**
- 每个玩家记住自己最后设定的百分比，下次上任意载具自动沿用

### 上手 3 步

1. 找一辆矿车（`/summon minecart`）或坐上马
2. 按住 **Ctrl**，滚轮上滚 → 速度提升（每次 +10%）
3. 想要更细的粒度就按住 **Ctrl + Shift** 滚轮（每次 +1%）

> 想调高到几百格/秒，可以按住 Ctrl 快速滚到 1000% 以上，
> 上限 5000% 是为了防止失控（撞墙/出界）。

---

## 二、支持的载具

| 类别 | 实现方式 |
|---|---|
| **矿车**（动力/箱子/漏斗/TNT 等） | 覆写 `getMaxSpeed()`，走原版移动逻辑 |
| **船 / 竹筏** | 缩放 `updateVelocity()` 后的速度向量 |
| **马 / 驴 / 骡 / 骆驼 / 猪等生物** | 缩放 tick 后的速度向量 |
| **其他模组载具**（飞机/飞船/列车） | 通用兜底：缩放任意 Entity 的速度向量 |

> 兜底层保证"任何能骑的 Entity 都能调速"，识别不了也不会崩溃。

---

## 三、配置文件

`config/vehiclespeedcontrol.json`：

```json
{
  "minPercent": 10,
  "maxPercent": 5000,
  "stepPercent": 10,
  "fineStepPercent": 1,
  "showHud": true,
  "defaultPercent": 100,
  "hudPosition": 0,
  "showBlocksPerSecond": true
}
```

| 字段 | 含义 |
|---|---|
| `minPercent` / `maxPercent` | 速度百分比上下限 |
| `stepPercent` | 普通调整步进（Ctrl+滚轮） |
| `fineStepPercent` | 精细调整步进（Ctrl+Shift+滚轮） |
| `showHud` | 是否显示 HUD |
| `defaultPercent` | 初始百分比（未记忆时） |
| `hudPosition` | 0=左上 1=右上 2=左下 3=右下 |
| `showBlocksPerSecond` | HUD 是否显示实际格/秒 |
| `highSpeedMode` | 是否启用高速移动模式（默认开） |
| `highSpeedEnterBps` | 进入高速模式的水平速度阈值（格/秒，默认 80） |
| `highSpeedExitBps` | 退出高速模式的水平速度阈值（格/秒，默认 50） |
| `highSpeedHoldTicks` | 超过进入阈值需保持的 tick 数（默认 20 = 1 秒） |
| `highSpeedExitHoldTicks` | 低于退出阈值需保持的 tick 数（默认 20） |
| `fastViewDistance` | 高速模式下压到的渲染视距（默认 2，最小 2） |
| `showHighSpeedHud` | 高速模式下 HUD 是否显示红色提示 |

### 高速移动模式（2026-12-29 新增）

骑乘时服务端每 tick 测水平速度（取「载具速度向量」与「每 tick 位移」较大值）：
- 速度 ≥ `highSpeedEnterBps` 且连续保持 `highSpeedHoldTicks` → 发 S2C `vehiclespeedcontrol:high_speed(active=true)`，
  客户端把「选项 → 渲染距离」临时压到 `fastViewDistance`（默认 2），整合服务端下一 tick 自动跟着压视距；
- 速度 ≤ `highSpeedExitBps` 且连续保持 `highSpeedExitHoldTicks` → 通知客户端恢复原渲染视距；
- 中间区间为滞回区，不切换；离开世界/关游戏时客户端强制恢复原视距。
- 专用服务器（非整合）没有客户端选项可改，则改 `PlayerManager.setViewDistance` 全局视距并在无人高速时恢复。

状态记忆文件：`config/vehiclespeedcontrol_state.json`

---

## 四、实现要点

### 客户端 / 服务端分工
载具移动是**服务端权威**的，纯客户端改速度会被服务器回拉。
所以：
- 客户端只负责：读滚轮 → 算百分比 → 发包（通道 `vehiclespeedcontrol:set_percent`）
- 服务端负责：真正修改载具速度

### 为什么按「乘客」而不是「实体」记倍率
生物的速度属性是共享的（同一匹马所有玩家共享），会互相干扰。
按乘客查倍率天然支持多人各调各的。

### 高速场景的注意点
调速上限 1000% 是**相对原版速度**的倍率：
- 矿车原速约 8 格/秒 → 1000% 约 80 格/秒
- 马原速约 10 格/秒 → 1000% 约 100 格/秒

如果你要的是**每秒几百格**，建议：
1. 把 `maxPercent` 提到 `10000`（配置里改，无需重编译）
2. 但要注意 —— 载具会直接撞墙/卡住/飞出世界，**这不是 DH 加载速度的问题**

> 高速移动时的**地形加载**瓶颈在 DH 侧（`generationRequestRateLimit`），
> 与载具速度是两回事。载具调速只是让你能快速到达测试点。

---

## 五、构建

```bash
# 项目位置
E:\ai-sandbox\mods\vehicle-speed-control

# 编译
gradle build

# 产物
build/libs/vehicle-speed-control-1.0.0.jar
```

部署脚本：`E:\ai-sandbox\scripts\deploy_vsc.ps1`（自动备份旧版）
