# Distant Horizons（地平线）修复报告

- 日期：2026-12-28 23:25
- 实例：`1.21.1-Fabric 0.19.5 - AI`
- 方式：**全部改动先在 E 盘沙箱验证通过，再应用到真实实例**
- 备份：`_dhfix_backup_20261228_232210/`

---

## 一、核心结论

**DH 从来没有"不兼容"。** 是三个小问题叠在一起，症状看起来像模组冲突。

其中**真正让你看不到远景的只有一个**：

```toml
# config/DistantHorizons.toml 第 416 行
enableRendering = false     ← 渲染被关了
```

而你的存档里 **110603 条 LOD 数据一直都在**（`AI世界/data/DistantHorizons.sqlite`，451 MB），DetailLevel 0..8 九级完整金字塔：

| DetailLevel | 记录数 |
|---|---|
| 0 | 82,944 |
| 1 | 20,736 |
| 2 | 5,184 |
| 3 | 1,296 |
| 4 | 324 |
| 5 | 81 |
| 6 | 25 |
| 7 | 9 |
| 8 | 4 |

**数据建好了，只是不画。**

---

## 二、三个问题与修法

### 问题 1：多余的 `DistantHorizonsApi-7.3.0.jar`

DH 3.4.1 的 jar 内置了 **211 个 API class**（`com/seibel/distanthorizons/api/`），且 `fabric.mod.json` 的 `depends` 里**没有** `distantthorizons-api`：

```json
"depends": {
  "fabricloader": ">=0.16.9",
  "fabric-api-base": "*",
  "fabric-lifecycle-events-v1": "*",
  "fabric-resource-loader-v0": "*",
  "minecraft": ["1.21", "1.21.1"],
  "java": ">=21"
}
```

Modrinth 的 API 页面也明写 *"Don't Download Unless You Are A Developer. This is automatically included in the DH mod jar."*

**修法**：从 `mods/` 移出，移到备份目录。

### 问题 2：`enableRendering = false` ← **这是元凶**

**修法**：改为 `true`。

### 问题 3：不兼容的汉化材质包

`options.txt` 里挂着：
```
file/Distant Horizons汉化材质包2.4.3-1.16.5-1.21.11.zip
```
2.4.3 版配 3.4.1 不兼容，游戏启动时会自动踢掉它 —— 日志里那句：
```
Removed resource pack distanthorizons from options because it is no longer compatible
```

**修法**：从资源包列表移除。**想要汉化请单独下对应 3.4.x 版本的材质包**（旧的 2.4.3 不能用）。

---

## 三、沙箱验证结果

在 `E:\ai-sandbox\mc\1.21.1-DH-test`（完整实例副本 + 真实存档 + 真实配置）跑通了四组实验：

| 实验 | 组合 | 结果 |
|---|---|---|
| 基线 | 原样 | 启动失败（沙箱 classpath 缺 LWJGL natives，非游戏问题）→ 修好后通过 |
| 实验 1 | 移除多余 API jar | ✅ `Distant Horizons, Version: 3.4.1` / `Config initialised` / `client Initialized`，零崩溃 |
| 实验 2 | 再关掉 Iris 光影 | ✅ 无崩溃（证明光影不是元凶） |
| 实验 3 | 打开 `enableRendering` + 开光影 + 真实存档 | ✅ 无崩溃 |
| 回归 | 同步真实实例最终状态 | ✅ 全绿 |

关键日志（回归跑）：
```
[23:22:56] Distant Horizons, Version: 3.4.1
[23:22:56] [DistantHorizons] Config initialised
[23:22:56] Distant Horizons client Initialized.
[23:23:00] DH Ready, binding Iris event handlers...
[23:23:00] DH Iris events bound.
[23:23:01] Using shaderpack: BSL_v10.1.1.zip
```
崩溃计数 0，不兼容资源包警告 0。

### 顺带确认的兼容性

| 项 | 结论 |
|---|---|
| Iris 1.8.14-beta.1 + DH | ✅ `DH Iris events bound` |
| BSL v10.1.1 | ✅ 内含 `dh_terrain.fsh/vsh`、`dh_water.fsh/vsh` 全套 DH 程序 |
| Sodium 0.8.15 | ✅ |
| Fabric Loader 0.19.5 | ✅ 门槛 ≥0.16.9 |
| `fabric-api-base` / `lifecycle-events-v1` / `resource-loader-v0` | ✅ 都在 fabric-api 0.116.19 里 |
| `entityculling` / `continuity` / `entity_texture_features` | ✅ 无冲突 |

**两条无害警告**（只影响滑块，不影响运行）：
```
Unable to resolve shader pack option menu element "FOG_DISTANCE_LOD"
Unable to resolve shader pack option menu element "LOD_TAPER_WAVES"
```
BSL 声明了 DH 的屏幕选项，但 Iris 1.8.14-beta.1 解析不了这两个名字。

### 启动日志里的其他错误都与 DH 无关
- `cobblemon:textures/pokemon/...` 缺失、`pointblank:item/ammodefault` 缺失 —— 资源包缺文件
- `Found animation that is not set to loop ... T-posing` —— Cobblemon 动画
- `Mixin target juuxel.adorn... was not found` —— Cobblemon 的 Adorn 附属没装，可选
- `Mixin target net.caffeinemc.mods.sodium.client.gui.SodiumOptionsGUI was not found` —— midnightcontrols 的 Sodium 兼容层，可选

---

## 四、已应用的改动（真实实例）

| # | 改动 | 位置 |
|---|---|---|
| 1 | 移出 `DistantHorizonsApi-7.3.0.jar` | `mods/` → `_dhfix_backup_20261228_232210/removed_...jar` |
| 2 | `enableRendering = false` → `true` | `config/DistantHorizons.toml:416` |
| 3 | 移除不兼容汉化材质包 | `options.txt` 的 `resourcePacks` |

**回读验证**：mods 里只剩 `DistantHorizons-3.4.1-1.21.1-fabric-neoforge.jar`；配置第 416 行 = `true`；资源包列表无 DH 条目。

---

## 五、你现在该做什么

1. 用启动器打开 `1.21.1-Fabric 0.19.5 - AI` 实例
2. 进 `AI世界`
3. **按 F3**，确认右侧有 DH 相关显示（`Distant Horizons` / LOD 信息）
4. **原版视距保持 8–12**（别调高，原版视距只影响近距离细节，远处由 DH 接管）
5. 站在高处看地平线

如果远景还是空的，看 `logs/latest.log` 里 `Distant Horizons` 段落，重点是 LOD 加载和 `lodChunkRenderDistanceRadius`（当前 256）。

---

## 六、附带信息

- **DH 有新版 3.5.0-1.21.1**（日志提示）。我没自动升级 —— 升级会重置部分配置（3.3.3 时就因版本号 4→5 清过一次配置）。要升的话单独下 jar 替换，然后检查 `config/DistantHorizons.toml`。
- **两个实例的 DH 版本不同**：`AI` 实例是 3.4.1，`手玩` 实例是 3.3.3。`手玩` 实例还有个 `c2me-fabric`，**DH 官方 wiki 要求 C2ME 关掉多线程世界生成**才能共存 —— 你在那个实例里如果也遇到问题，先去 C2ME 配置里关掉它。
- **`手玩` 实例也有同样的三个问题**（多余的 API jar、`enableRendering` 状态待查、不兼容材质包待查）。我没动它 —— 要一起修就说。

---

## 七、附：关于 Voxy（你说"比地平线厉害"的那个）

Voxy 确实技术上更强（GPU compute shader 构建几何、indirect draw、常驻 mapped buffer），但在你这个环境有两个硬门槛：

1. **官方没有 1.21.1 构建** —— 支持列表是 1.20.4 然后直接跳 1.21.6+。要装得靠第三方 Roxy 翻译层（Voxy jar 放 `mods/roxy/` 而不是 `mods/`）或社区 backport。
2. **Voxy 只渲染磁盘上已存在的区块，不生成远景** —— 新世界一开始远景是空的，得先探索或 `/voxy import world "AI世界"`。DH 能自己生成远景。

你的 RTX 5070 Ti 报 OpenGL 4.6，**满足** Voxy 的硬件门槛（它低于 4.6 会静默禁用自己）。

**我的建议**：先把 DH 修好（已经修好了），它对你当前的需求（看到远景）足够了。真要试 Voxy，等 DH 跑顺了再单独建个实例对比，别在同一个实例里混装 —— 两者抢同一份 LOD 数据，官方明确说不能共存。
