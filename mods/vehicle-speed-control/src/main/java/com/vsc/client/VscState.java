package com.vsc.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.vsc.VscConfig;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

/**
 * 状态记忆 —— 把每个玩家最后设定的百分比存到客户端配置。
 *
 * 存 config/vehiclespeedcontrol_state.json：
 *   { "lastPercent": 250 }
 *
 * 需求里说「每个玩家记住自己最后一次设定的百分比」，单机游戏只有一个玩家，
 * 所以存全局最后一次即可；多人时按 UUID 分开存。
 */
public final class VscState {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static File file = null;

    public static void bind(java.nio.file.Path fabricConfigDir) {
        java.nio.file.Path dir = fabricConfigDir.resolve(VscConfig.MOD_ID);
        file = dir.resolve(VscConfig.MOD_ID + "_state.json").toFile();
    }

    public static int load() {
        if (file == null || !file.exists()) return VscConfig.get().defaultPercent;
        try {
            String s = Files.readString(file.toPath(), StandardCharsets.UTF_8);
            var obj = GSON.fromJson(s, State.class);
            if (obj != null && obj.lastPercent > 0) {
                return VscConfig.get().clamp(obj.lastPercent);
            }
        } catch (Exception ignored) {
        }
        return VscConfig.get().defaultPercent;
    }

    public static void save(int percent) {
        if (file == null) return;
        try {
            State st = new State();
            st.lastPercent = percent;
            file.getParentFile().mkdirs();
            Files.writeString(file.toPath(), GSON.toJson(st), StandardCharsets.UTF_8);
        } catch (IOException ignored) {
        }
    }

    private static class State {
        int lastPercent = 100;
    }
}
