package com.vsc;

import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ChunkLevelType;
import net.minecraft.server.world.ChunkLevels;
import net.minecraft.server.world.ChunkTicketType;
import net.minecraft.server.world.ServerChunkManager;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Vec3d;

import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 前方走廊预取（chunk-director 的服务端实现）。
 *
 * 问题：原版按玩家“已经到达”的区块发票据，高速移动时（几百格/秒）等你进入某一列才开始
 *       生成/读盘，客户端只能等 —— 表现就是人物和坐骑消失、画面定格。
 *
 * 做法：速度超过阈值时，沿当前水平速度方向提前 {@code corridorLookaheadSeconds} 秒
 *       （上限 {@code corridorMaxAheadChunks} 列）给前方走廊开自定义票据（等级 FULL），
 *       让服务端在你到达之前把这些列生成/读盘/打光完；
 *       走廊收窄时把落在后面的票据立刻撤掉，避免不必要的生成与内存占用。
 *
 * 票据带 30 秒过期（600 tick），即使异常退出也不会长期占着区块。
 */
public final class ChunkPrefetcher {

    /** 参数是区块列坐标（ChunkPos.toLong）；600 tick = 30 秒后自动过期 */
    private static final ChunkTicketType<Long> CORRIDOR =
            ChunkTicketType.create("vsc_corridor", Comparator.comparingLong(Long::longValue), 600);

    /** FULL = 区块完整加载（生成 + 光照 + 可发包），但不强制实体 tick */
    private static final int TICKET_LEVEL = ChunkLevels.getLevelFromType(ChunkLevelType.FULL);

    private static final class Corridor {
        final Set<Long> issued = new HashSet<>();
        ServerWorld world;
        boolean hasLastPos;
        double lastX;
        double lastZ;
        double dirX = 1.0;
        double dirZ = 0.0;
        int logCooldown;
        long totalAdded;
        long totalRemoved;
    }

    private static final Map<UUID, Corridor> STATES = new HashMap<>();

    /** 每隔多少 tick 打一条汇总日志 */
    private static final int LOG_INTERVAL = 40;

    private ChunkPrefetcher() {}

    /**
     * 每个服务端 tick 调用一次（由 HighSpeedManager 驱动）。
     *
     * @param speedBps 当前水平速度（格/秒），低于 highSpeedEnterBps 时自动收摊
     */
    public static void tick(ServerPlayerEntity player, double speedBps) {
        VscConfig cfg = VscConfig.get();
        UUID id = player.getUuid();

        if (!cfg.corridorPrefetch || speedBps < cfg.highSpeedEnterBps) {
            release(player);
            return;
        }

        ServerWorld world = player.getServerWorld();
        if (world == null) {
            release(player);
            return;
        }

        Corridor c = STATES.computeIfAbsent(id, k -> new Corridor());
        if (c.world != world) {
            // 换维度：旧世界的票据留着自然过期，新世界重新开始
            c.issued.clear();
            c.world = world;
        }

        // 方向：载具速度向量 -> 每 tick 位移 -> 沿用上一次
        double dirX = 0.0;
        double dirZ = 0.0;
        var vehicle = player.getVehicle();
        Vec3d v = vehicle == null ? null : vehicle.getVelocity();
        if (v != null && Math.hypot(v.x, v.z) > 1.0E-4) {
            double len = Math.hypot(v.x, v.z);
            dirX = v.x / len;
            dirZ = v.z / len;
        } else if (c.hasLastPos) {
            double dx = player.getX() - c.lastX;
            double dz = player.getZ() - c.lastZ;
            double len = Math.hypot(dx, dz);
            if (len > 1.0E-4) {
                dirX = dx / len;
                dirZ = dz / len;
            }
        }
        if (dirX == 0.0 && dirZ == 0.0) {
            dirX = c.dirX;
            dirZ = c.dirZ;
        }
        c.hasLastPos = true;
        c.lastX = player.getX();
        c.lastZ = player.getZ();
        c.dirX = dirX;
        c.dirZ = dirZ;

        double aheadMeters = Math.min(Math.max(0.0, speedBps) * cfg.corridorLookaheadSeconds,
                cfg.corridorMaxAheadChunks * 16.0);
        int aheadChunks = (int) Math.ceil(aheadMeters / 16.0);
        if (aheadChunks < 1) aheadChunks = 1;
        if (aheadChunks > cfg.corridorMaxAheadChunks) aheadChunks = cfg.corridorMaxAheadChunks;

        int width = Math.max(1, cfg.corridorWidthChunks) | 1; // 强制奇数（含中线）
        int half = width / 2;
        double perpX = -dirZ;
        double perpZ = dirX;

        int curX = player.getChunkPos().x;
        int curZ = player.getChunkPos().z;

        Set<Long> want = new HashSet<>((aheadChunks * width + 8) * 2);
        want.add(ChunkPos.toLong(curX, curZ));
        for (int k = 1; k <= aheadChunks; k++) {
            int bcx = floorChunk(player.getX() + dirX * k * 16.0);
            int bcz = floorChunk(player.getZ() + dirZ * k * 16.0);
            for (int j = -half; j <= half; j++) {
                int cx = bcx + (int) Math.round(perpX * j);
                int cz = bcz + (int) Math.round(perpZ * j);
                want.add(ChunkPos.toLong(cx, cz));
            }
        }

        ServerChunkManager scm = world.getChunkManager();
        int added = 0;
        for (long pos : want) {
            if (c.issued.add(pos)) {
                scm.addTicket(CORRIDOR, new ChunkPos(pos), TICKET_LEVEL, pos);
                added++;
            }
        }
        int removed = 0;
        var it = c.issued.iterator();
        while (it.hasNext()) {
            long pos = it.next();
            if (!want.contains(pos)) {
                scm.removeTicket(CORRIDOR, new ChunkPos(pos), TICKET_LEVEL, pos);
                it.remove();
                removed++;
            }
        }
        c.totalAdded += added;
        c.totalRemoved += removed;

        if (--c.logCooldown <= 0) {
            c.logCooldown = LOG_INTERVAL;
            System.out.println("[VSC][预取] 走廊=" + c.issued.size() + " 列"
                    + " (前方 " + aheadChunks + " 列 × 宽 " + width + ")"
                    + " 速度=" + fmt(speedBps) + " blk/s"
                    + " 本段 +" + added + "/-" + removed
                    + " 累计 +" + c.totalAdded + "/-" + c.totalRemoved);
        }
    }

    /** 停止某玩家的预取并撤掉票据（离线 / 降速 / 关闭配置时调用） */
    public static void release(ServerPlayerEntity player) {
        drop(player.getUuid());
    }

    /** 按 UUID 撤掉票据（玩家已离线也能用，世界还在时有效） */
    public static void drop(UUID id) {
        Corridor c = STATES.remove(id);
        if (c == null) return;
        doRelease(c);
    }

    /** 服务器停止：世界即将卸载，只清状态不动票据（票据随世界一起消失） */
    public static void onServerStopped() {
        STATES.clear();
    }

    private static void doRelease(Corridor c) {
        if (c.world == null || c.issued.isEmpty()) return;
        ServerChunkManager scm = c.world.getChunkManager();
        int n = c.issued.size();
        for (long pos : c.issued) {
            scm.removeTicket(CORRIDOR, new ChunkPos(pos), TICKET_LEVEL, pos);
        }
        c.issued.clear();
        System.out.println("[VSC][预取] 停止，释放 " + n + " 张票据"
                + " (累计 +" + c.totalAdded + "/-" + c.totalRemoved + ")");
    }

    /** 当前某个玩家的走廊票据数（给 HUD / 日志用） */
    public static int corridorSize(UUID id) {
        Corridor c = STATES.get(id);
        return c == null ? 0 : c.issued.size();
    }

    private static int floorChunk(double blockCoord) {
        return (int) Math.floor(blockCoord / 16.0);
    }

    private static String fmt(double v) {
        return String.format("%.1f", v);
    }
}
