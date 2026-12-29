package com.vsc.client;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.MinecraftClient;

/**
 * 高速移动模式（客户端侧）：收到服务端通知后临时压低「选项 → 渲染距离」，
 * 退出时恢复原值。
 *
 * 为什么改客户端选项而不是只改服务端视距：
 *   1.21.1 整合服务端每 tick 都会用客户端 options.renderDistance 覆盖服务端视距
 *   （IntegratedServer.tick 里 Math.max(2, options.viewDistance)），
 *   只改服务端会被立刻改回去。改客户端选项后，整合服务端下一 tick 自动跟着压到 2，
 *   同时客户端自己的区块加载范围（ClientChunkManager）也跟着缩小。
 */
public final class VscHighSpeed {

    private static boolean active = false;
    private static boolean applied = false;
    private static int savedRenderDistance = -1;
    private static int currentFastViewDistance = 2;

    private VscHighSpeed() {}

    public static boolean isActive() {
        return active;
    }

    public static int getFastViewDistance() {
        return currentFastViewDistance;
    }

    public static void init() {
        // 离开世界 / 关游戏时必须把视距改回去，避免 options.txt 被写成 2
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) ->
                client.execute(() -> reset(client)));
        ClientLifecycleEvents.CLIENT_STOPPING.register(VscHighSpeed::reset);
    }

    /** 服务端 S2C 通知入口（主线程执行） */
    public static void onState(boolean nowActive, int fastViewDistance) {
        MinecraftClient client = MinecraftClient.getInstance();
        currentFastViewDistance = fastViewDistance;
        active = nowActive;
        if (nowActive) {
            if (!applied) {
                savedRenderDistance = client.options.getViewDistance().getValue();
                applied = true;
            }
            int target = Math.max(2, Math.min(32, fastViewDistance));
            if (client.options.getViewDistance().getValue() != target) {
                client.options.getViewDistance().setValue(target);
                System.out.println("[VSC][高速模式] 客户端渲染视距 " + savedRenderDistance + " -> " + target);
            }
        } else {
            restore(client);
        }
    }

    private static void restore(MinecraftClient client) {
        if (client == null || !applied) return;
        applied = false;
        int back = savedRenderDistance;
        savedRenderDistance = -1;
        if (back >= 2 && client.options.getViewDistance().getValue() != back) {
            client.options.getViewDistance().setValue(back);
            System.out.println("[VSC][高速模式] 客户端渲染视距恢复到 " + back);
        }
    }

    public static void reset(MinecraftClient client) {
        active = false;
        restore(client);
    }
}