package com.vsc.mixin;

import com.vsc.VehicleSpeed;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Cobblemon 宝可梦（精灵）骑乘调速 —— 通过反射实现，避免硬依赖 Cobblemon。
 *
 * 背景：Cobblemon 的精灵飞行**不走** Entity.velocity，也不走 LivingEntity.travel()，
 *       而是由 FlyBehaviour AI 通过 MoLang 表达式驱动，
 *       速度值统一走 PokemonEntity.getRideStat(RidingStat, RidingStyle, double, double)。
 *
 * 所以对精灵必须改 RidingStat.SPEED 属性，而不是缩放速度向量。
 *
 * 本类用「字符串名 + 反射」定位目标方法，
 * 这样即使没装 Cobblemon 也不会 NoClassDefFoundError（由 MixinPlugin 控制是否加载）。
 */
@Mixin(targets = "com.cobblemon.mod.common.entity.pokemon.PokemonEntity", remap = false)
public abstract class PokemonEntityMixin {

    /** com.cobblemon.mod.common.api.riding.stats.RidingStat.SPEED 的枚举名 */
    private static final String SPEED_STAT = "SPEED";

    @Inject(method = "getRideStat", at = @At("RETURN"), cancellable = true)
    private void vsc$scalePokemonSpeed(
            @Coerce Object stat,
            @Coerce Object style,
            double defaultValue,
            double otherValue,
            CallbackInfoReturnable<Double> cir) {

        // 只放大速度属性（stat 是枚举，比较名字避免类型依赖）
        if (stat == null || !SPEED_STAT.equals(stat.toString())) return;

        Object self = this;

        // 找出正在骑乘这只精灵的玩家
        PlayerEntity rider = null;
        if (self instanceof net.minecraft.entity.Entity ent) {
            for (var p : ent.getPassengerList()) {
                if (p instanceof PlayerEntity pe) {
                    rider = pe;
                    break;
                }
            }
        }
        if (rider == null) return;

        float mul = VehicleSpeed.multiplierFor(rider);
        if (mul == 1.0f) return;

        double base = cir.getReturnValue();
        if (base <= 0) return;

        cir.setReturnValue(base * mul);
        VehicleSpeed.debugPokemon(self, mul, base);
    }
}
