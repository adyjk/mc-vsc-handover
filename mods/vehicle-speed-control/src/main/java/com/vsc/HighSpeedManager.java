package com.vsc;

import com.vsc.net.VscNetworking;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.Entity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.Vec3d;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 高速移动模式（服务端判定）。
 *
 * 思路：骑乘时水平速度超过 highSpeedEnterBps 并保持 highSpeedHoldTicks，
 *       进入高速模式 → 通知客户端把视距压到 fastViewDistance（默认 2）；
 *       速度降到 highSpeedExitBps 以下并保持 highSpeedExitHoldTicks → 退出并恢复原视距。
 *
 * 速度测量同时取「实体速度向量」和「每 tick 位移」，取较大值，
 * 防止某些模组坐骑在服务端速度向量不同步时测不到。
 */
public final class HighSpeedManager {

    private static final class State {
        boolean active;
        int aboveTicks;
        int belowTicks;
        int lastVehicleId = Integer.MIN_VALUE;
        double lastX;
        double lastZ;
        boolean hasLast;
    }

    private static final Map<UUID, State> STATES = new ConcurrentHashMap<>();

    /** 仅专用服务器用：进入高速模式前保存的全局视距 */
    private static int dedicatedBaseViewDistance = -1;

    private HighSpeedManager() {}

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(HighSpeedManager::onServerTick);
    }

    public static boolean isHighSpeed(UUID uuid) {
        State s = STATES.get(uuid);
        return s != null && s.active;
    }

    public static void clear() {
        STATES.clear();
        dedicatedBaseViewDistance = -1;
        ChunkPrefetcher.onServerStopped();
    }

    private static void onServerTick(MinecraftServer server) {
        VscConfig cfg = VscConfig.get();
        var pm = server.getPlayerManager();

        // 在线玩家状态更新
        for (ServerPlayerEntity player : pm.getPlayerList()) {
            UUID id = player.getUuid();
            State st = STATES.computeIfAbsent(id, k -> new State());

            if (!cfg.highSpeedMode) {
                if (st.active) {
                    st.active = false;
                    VscNetworking.sendHighSpeed(player, false, cfg.fastViewDistance);
                    System.out.println("[VSC][高速模式] 配置已关闭，退出高速模式: " + player.getName().getString());
                }
                st.aboveTicks = 0;
                st.belowTicks = 0;
                ChunkPrefetcher.release(player);
                continue;
            }

            double speed = measureHorizontalSpeed(player, st);

            // 前方走廊预取：按速度自行决定开/停（内部判断 corridorPrefetch + 阈值）
            ChunkPrefetcher.tick(player, speed);

            if (speed >= cfg.highSpeedEnterBps) {
                st.aboveTicks++;
                st.belowTicks = 0;
                if (!st.active && st.aboveTicks >= cfg.highSpeedHoldTicks) {
                    st.active = true;
                    VscNetworking.sendHighSpeed(player, true, cfg.fastViewDistance);
                    System.out.println("[VSC][高速模式] 进入: 玩家=" + player.getName().getString()
                            + " 速度=" + fmt(speed) + " blk/s"
                            + " (进入阈值 " + fmt(cfg.highSpeedEnterBps) + ", 保持 " + cfg.highSpeedHoldTicks + " tick)"
                            + " → 视距压到 " + cfg.fastViewDistance);
                }
            } else if (speed <= cfg.highSpeedExitBps) {
                st.belowTicks++;
                st.aboveTicks = 0;
                if (st.active && st.belowTicks >= cfg.highSpeedExitHoldTicks) {
                    st.active = false;
                    VscNetworking.sendHighSpeed(player, false, cfg.fastViewDistance);
                    System.out.println("[VSC][高速模式] 退出: 玩家=" + player.getName().getString()
                            + " 速度=" + fmt(speed) + " blk/s"
                            + " (退出阈值 " + fmt(cfg.highSpeedExitBps) + ", 保持 " + cfg.highSpeedExitHoldTicks + " tick)"
                            + " → 视距恢复");
                }
            }
            // 介于退出阈值和进入阈值之间：滞回区，计数器保留不动
        }

        // 清理已离线玩家
        STATES.keySet().removeIf(id -> {
            if (pm.getPlayer(id) == null) {
                ChunkPrefetcher.drop(id);
                return true;
            }
            return false;
        });

        // 专用服务器（非整合服务端）没法改客户端渲染视距，只能改服务端全局视距
        if (!server.isSingleplayer()) {
            boolean anyActive = STATES.values().stream().anyMatch(s -> s.active);
            if (anyActive && dedicatedBaseViewDistance < 0) {
                dedicatedBaseViewDistance = pm.getViewDistance();
                pm.setViewDistance(cfg.fastViewDistance);
                System.out.println("[VSC][高速模式] 专用服务端全局视距 " + dedicatedBaseViewDistance
                        + " -> " + cfg.fastViewDistance);
            } else if (!anyActive && dedicatedBaseViewDistance >= 0) {
                pm.setViewDistance(dedicatedBaseViewDistance);
                System.out.println("[VSC][高速模式] 专用服务端全局视距恢复到 " + dedicatedBaseViewDistance);
                dedicatedBaseViewDistance = -1;
            }
        }
    }

    /** 水平速度（格/秒）：实体速度向量与每 tick 位移取较大值；没骑乘返回 0 */
    private static double measureHorizontalSpeed(ServerPlayerEntity player, State st) {
        Entity vehicle = player.getVehicle();
        if (vehicle == null) {
            st.hasLast = false;
            st.lastVehicleId = Integer.MIN_VALUE;
            return 0.0;
        }

        double x = vehicle.getX();
        double z = vehicle.getZ();

        double velocitySpeed = 0.0;
        Vec3d v = vehicle.getVelocity();
        if (v != null) {
            velocitySpeed = Math.hypot(v.x, v.z) * 20.0;
        }

        double deltaSpeed = 0.0;
        if (st.hasLast && st.lastVehicleId == vehicle.getId()) {
            deltaSpeed = Math.hypot(x - st.lastX, z - st.lastZ) * 20.0;
        }
        st.lastX = x;
        st.lastZ = z;
        st.lastVehicleId = vehicle.getId();
        st.hasLast = true;

        double speed = Math.max(velocitySpeed, deltaSpeed);
        if (speed < 0.0 || Double.isNaN(speed) || Double.isInfinite(speed)) return 0.0;
        return speed;
    }

    private static String fmt(double v) {
        return String.format("%.1f", v);
    }
}