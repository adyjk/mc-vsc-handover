package com.vsc;

import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.vehicle.AbstractMinecartEntity;
import net.minecraft.entity.vehicle.BoatEntity;
import net.minecraft.entity.passive.AbstractHorseEntity;
import net.minecraft.util.math.Vec3d;

/**
 * 载具调速核心 —— 根据百分比倍率修改载具的速度。
 *
 * 策略（按优先级）：
 *   1. 矿车  → 覆写 getMaxSpeed() 返回值（这是矿车速度的硬上限）
 *   2. 船    → 修改 updateVelocity 后的速度向量
 *   3. 生物  → 修改 MovementSpeed 属性（马/驴等）
 *   4. 兜底  → 直接缩放速度向量（模组载具）
 *
 * 注意：所有修改都发生在服务端权威侧，客户端只负责发包。
 */
public final class VehicleSpeed {

    private VehicleSpeed() {}

    /** 当前生效的百分比（100 = 原速） */
    public static final java.util.Map<java.util.UUID, Integer> PLAYER_PERCENT =
            new java.util.concurrent.ConcurrentHashMap<>();

    /** 服务端侧：某玩家的载具当前应使用的倍率 */
    public static float multiplierFor(PlayerEntity player) {
        Integer p = PLAYER_PERCENT.get(player.getUuid());
        if (p == null) return 1.0f;
        return p / 100.0f;
    }

    public static int percentFor(java.util.UUID uuid) {
        return PLAYER_PERCENT.getOrDefault(uuid, VscConfig.get().defaultPercent);
    }

    public static void setPercent(java.util.UUID uuid, int percent) {
        PLAYER_PERCENT.put(uuid, VscConfig.get().clamp(percent));
    }

    /**
     * 通用：缩放实体速度向量。
     * @return 是否成功修改
     */
    public static boolean scaleVelocity(Entity entity, float mul) {
        if (mul == 1.0f) return false;
        Vec3d v = entity.getVelocity();
        if (v.lengthSquared() < 1.0E-7) return false;
        entity.setVelocity(v.multiply(mul));
        return true;
    }

    /** 诊断：记录被调速的载具类型（只记一次，避免刷屏） */
    private static final java.util.Set<String> DEBUG_LOGGED = java.util.concurrent.ConcurrentHashMap.newKeySet();

    public static void debugVehicle(Entity e, float mul) {
        if (mul == 1.0f) return;
        String key = e.getType().getUntranslatedName() + "|" + (int) mul;
        if (DEBUG_LOGGED.add(key)) {
            System.out.println("[VSC] 调速目标: " + e.getType().getUntranslatedName()
                    + "  倍率=" + mul + "  速度=" + String.format("%.2f", e.getVelocity().length())
                    + "  载具类型=" + e.getType().getClass().getSimpleName());
        }
    }

    /** 诊断：记录 Cobblemon 精灵的调速 */
    public static void debugPokemon(Object pokemon, float mul, double baseSpeed) {
        String key = "pokemon|" + (int) mul;
        if (DEBUG_LOGGED.add(key)) {
            System.out.println("[VSC] 精灵调速: 倍率=" + mul
                    + "  原SPEED属性=" + String.format("%.3f", baseSpeed)
                    + "  新值=" + String.format("%.3f", baseSpeed * mul));
        }
    }

    /** 判断是否是玩家正在乘坐的载具，并取其倍率 */
    public static float multiplierForVehicle(Entity vehicle) {
        if (vehicle == null) return 1.0f;
        for (var p : vehicle.getPassengerList()) {
            if (p instanceof PlayerEntity pe) {
                return multiplierFor(pe);
            }
        }
        return 1.0f;
    }

    // ---- 各载具类型的处理 ----

    public static boolean isMinecart(Entity e) {
        return e instanceof AbstractMinecartEntity;
    }

    public static boolean isBoat(Entity e) {
        return e instanceof BoatEntity;
    }

    public static boolean isHorse(Entity e) {
        return e instanceof AbstractHorseEntity;
    }

    public static boolean isLivingMount(Entity e) {
        return e instanceof LivingEntity;
    }
}
