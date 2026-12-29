package com.vsc;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * 模组配置 —— 速度上下限、步进、HUD 开关、默认百分比。
 * 存在 config/vehiclespeedcontrol.json。
 */
public class VscConfig {

    public static final String MOD_ID = "vehiclespeedcontrol";
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    // ---- 可调项 ----
    /** 速度百分比下限 */
    public int minPercent = 10;
    /** 速度百分比上限（默认 5000 —— 高速场景需要很高倍率才能达到几百格/秒） */
    public int maxPercent = 5000;
    /** 每次调整的步进（%） */
    public int stepPercent = 10;
    /** 精细调整步进（Shift + 滚轮） */
    public int fineStepPercent = 1;
    /** 是否显示 HUD */
    public boolean showHud = true;
    /** 默认百分比（未记忆过时的初始值） */
    public int defaultPercent = 100;
    /** HUD 显示位置：0=左上 1=右上 2=左下 3=右下 */
    public int hudPosition = 0;
    /** 是否在 HUD 上显示具体格/秒速度 */
    public boolean showBlocksPerSecond = true;

    // ---- 高速移动模式 ----
    /** 是否启用高速移动模式（骑乘速度超过阈值自动压视距，降速自动恢复） */
    public boolean highSpeedMode = true;
    /** 进入高速模式的水平速度阈值（格/秒） */
    public double highSpeedEnterBps = 80.0;
    /** 退出高速模式的水平速度阈值（格/秒），应小于进入阈值形成滞回 */
    public double highSpeedExitBps = 50.0;
    /** 超过进入阈值需连续保持的 tick 数（20 tick = 1 秒）才进入 */
    public int highSpeedHoldTicks = 20;
    /** 低于退出阈值需连续保持的 tick 数才退出 */
    public int highSpeedExitHoldTicks = 20;
    /** 高速模式下压到的渲染视距（2 = 最小；每边 5 列，新增区块流约为视距 8 的 30%） */
    public int fastViewDistance = 2;
    /** 高速模式下是否在 HUD 显示提示 */
    public boolean showHighSpeedHud = true;

    // ---- 前方走廊预取（chunk-director）----
    /** 是否启用前方走廊预取（高速时提前给前方区块开票据） */
    public boolean corridorPrefetch = true;
    /** 预取提前量（秒）：按当前速度提前这么多秒的行程开票据，1~10 */
    public double corridorLookaheadSeconds = 2.5;
    /** 走廊宽度（列，自动取奇数），1~9 */
    public int corridorWidthChunks = 5;
    /** 走廊最远提前多少列（上限，8~128） */
    public int corridorMaxAheadChunks = 48;

    private static VscConfig INSTANCE = new VscConfig();
    private static Path configDir = null;

    public static VscConfig get() {
        return INSTANCE;
    }

    public static void load(Path fabricConfigDir) {
        configDir = fabricConfigDir.resolve(MOD_ID);
        File f = configDir.resolve(MOD_ID + ".json").toFile();
        if (f.exists()) {
            try {
                String s = Files.readString(f.toPath(), StandardCharsets.UTF_8);
                JsonObject o = JsonParser.parseString(s).getAsJsonObject();
                INSTANCE = GSON.fromJson(o, VscConfig.class);
                INSTANCE.validate();
                // 把新增字段（高速模式等）写回配置文件，方便手动改
                INSTANCE.save();
            } catch (Exception e) {
                System.err.println("[VSC] 配置解析失败，使用默认值: " + e.getMessage());
                INSTANCE = new VscConfig();
            }
        } else {
            INSTANCE.save();
        }
    }

    public void validate() {
        if (minPercent < 1) minPercent = 1;
        if (maxPercent < minPercent) maxPercent = minPercent;
        if (stepPercent < 1) stepPercent = 1;
        if (fineStepPercent < 1) fineStepPercent = 1;
        if (defaultPercent < minPercent) defaultPercent = minPercent;
        if (defaultPercent > maxPercent) defaultPercent = maxPercent;
        if (hudPosition < 0 || hudPosition > 3) hudPosition = 0;
        if (highSpeedEnterBps < 1.0) highSpeedEnterBps = 1.0;
        if (highSpeedExitBps < 0.0) highSpeedExitBps = 0.0;
        if (highSpeedExitBps > highSpeedEnterBps) highSpeedExitBps = highSpeedEnterBps;
        if (highSpeedHoldTicks < 1) highSpeedHoldTicks = 1;
        if (highSpeedExitHoldTicks < 1) highSpeedExitHoldTicks = 1;
        if (fastViewDistance < 2) fastViewDistance = 2;
        if (fastViewDistance > 32) fastViewDistance = 32;
        if (corridorLookaheadSeconds < 1.0) corridorLookaheadSeconds = 1.0;
        if (corridorLookaheadSeconds > 10.0) corridorLookaheadSeconds = 10.0;
        if (corridorWidthChunks < 1) corridorWidthChunks = 1;
        if (corridorWidthChunks > 9) corridorWidthChunks = 9;
        if ((corridorWidthChunks & 1) == 0) corridorWidthChunks++; // 保持奇数
        if (corridorMaxAheadChunks < 8) corridorMaxAheadChunks = 8;
        if (corridorMaxAheadChunks > 128) corridorMaxAheadChunks = 128;
    }

    public void save() {
        if (configDir == null) return;
        try {
            Files.createDirectories(configDir);
            Files.writeString(configDir.resolve(MOD_ID + ".json"),
                    GSON.toJson(this), StandardCharsets.UTF_8);
        } catch (IOException e) {
            System.err.println("[VSC] 配置保存失败: " + e.getMessage());
        }
    }

    /** 把百分比夹到合法区间 */
    public int clamp(int percent) {
        if (percent < minPercent) return minPercent;
        if (percent > maxPercent) return maxPercent;
        return percent;
    }

    /** 深拷贝一份（配置界面用它做草稿，点「完成」才生效） */
    public VscConfig copy() {
        VscConfig c = GSON.fromJson(GSON.toJson(this), VscConfig.class);
        c.validate();
        return c;
    }

    /** 用草稿替换当前配置并写盘 */
    public static void replace(VscConfig c) {
        c.validate();
        INSTANCE = c;
        INSTANCE.save();
    }
}
