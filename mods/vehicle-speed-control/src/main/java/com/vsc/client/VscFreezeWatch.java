package com.vsc.client;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.ChunkPos;

/**
 * 客户端“定格”观测器。
 *
 * 高速飞行时画面定格的直接原因是：客户端自己脚下那一列区块还没收到，
 * 玩家/坐骑实体不在客户端世界里 → 人物消失、镜头不动。
 * 这里每 tick 检查脚下区块是否已到客户端，把每次“缺列 → 补到”记成一次定格，
 * 输出持续毫秒数，便于对比改动前后（预取关/开）的定格次数与总时长。
 *
 * 只打日志，不改任何游戏行为。
 */
public final class VscFreezeWatch {

    private static boolean frozen = false;
    private static long frozenSince = 0L;
    private static int count = 0;
    private static long totalMs = 0L;
    private static long lastSummary = 0L;

    private VscFreezeWatch() {}

    public static void init() {
        ClientTickEvents.END_CLIENT_TICK.register(VscFreezeWatch::onTick);
    }

    public static int getCount() {
        return count;
    }

    public static long getTotalMs() {
        return totalMs;
    }

    private static void onTick(MinecraftClient client) {
        if (client.world == null || client.player == null) {
            frozen = false;
            lastSummary = 0L;
            return;
        }

        ChunkPos cp = client.player.getChunkPos();
        boolean loaded = client.world.getChunkManager().isChunkLoaded(cp.x, cp.z);
        long now = System.currentTimeMillis();

        if (!loaded) {
            if (!frozen) {
                frozen = true;
                frozenSince = now;
            }
        } else if (frozen) {
            frozen = false;
            long dur = now - frozenSince;
            count++;
            totalMs += dur;
            System.out.println("[VSC][定格] 第 " + count + " 次，持续 " + dur + " ms"
                    + "（脚下区块 " + cp.x + "," + cp.z + " 刚到）");
        }

        if (now - lastSummary >= 20000L) {
            if (lastSummary != 0L && count > 0) {
                System.out.println("[VSC][定格] 累计 " + count + " 次 / " + totalMs + " ms");
            }
            lastSummary = now;
        }
    }
}
