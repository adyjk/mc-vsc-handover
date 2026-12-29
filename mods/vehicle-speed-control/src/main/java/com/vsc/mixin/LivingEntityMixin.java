package com.vsc.mixin;

import com.vsc.VehicleSpeed;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.server.world.ServerWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 坐骑调速（马 / 驴 / 骡 / 骆驼 / 猪 等所有可骑乘生物）。
 *
 * 做法：在生物 tick 之后，若玩家正骑着它，就把它的速度向量按倍率放大。
 *
 * 为什么不用改 MovementSpeed 属性：
 *   属性对生物是共享的（同一只生物所有玩家共享），会互相干扰；
 *   而"按玩家分别调速"是本模组的需求（每个玩家记住自己的百分比）。
 *   所以走"按乘客查找对应玩家倍率"的路子，天然支持多人独立设置。
 */
@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {

    @Inject(method = "tick", at = @At("TAIL"))
    private void vsc$scaleMountVelocity(CallbackInfo ci) {
        LivingEntity self = (LivingEntity) (Object) this;

        if (!(self.getWorld() instanceof ServerWorld)) return;
        // 只有活着的、且不是玩家自己
        if (self.isDead() || self.isPlayer()) return;
        // 没有乘客就不处理
        if (self.getPassengerList().isEmpty()) return;

        float mul = VehicleSpeed.multiplierForVehicle(self);
        if (mul == 1.0f) return;

        // 玩家自己在骑自己的时候不要缩放
        for (var p : self.getPassengerList()) {
            if (p instanceof net.minecraft.entity.player.PlayerEntity pe) {
                // 玩家本人是载具乘客 → 缩放
                break;
            }
        }

        if (self.getVelocity().lengthSquared() > 1.0E-7) {
            VehicleSpeed.debugVehicle(self, mul);
            VehicleSpeed.scaleVelocity(self, mul);
        }
    }
}
