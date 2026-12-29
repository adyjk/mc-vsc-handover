package com.vsc.mixin;

import com.vsc.VehicleSpeed;
import net.minecraft.entity.Entity;
import net.minecraft.server.world.ServerWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 兜底调速 —— 覆盖所有其他 Entity（包括各类模组载具：飞机、飞船、列车等）。
 *
 * 做法：在 Entity.tick() 之后，若玩家正骑着它且当前倍率 ≠ 100%，
 *       就按倍率缩放它的速度向量。
 *
 * 这一层保证"任何能骑的 Entity 都能调速"——
 * 即便某个模组载具用了完全自定义的移动逻辑，
 * 至少它的运动向量会被通用地放大，不会因为识别不了而崩溃。
 */
@Mixin(Entity.class)
public abstract class EntityMixin {

    @Inject(method = "tick", at = @At("TAIL"))
    private void vsc$scaleGenericVehicleVelocity(CallbackInfo ci) {
        Entity self = (Entity) (Object) this;

        // 服务端权威
        if (!(self.getWorld() instanceof ServerWorld)) return;
        if (self.isPlayer()) return;
        if (self.getPassengerList().isEmpty()) return;

        float mul = VehicleSpeed.multiplierForVehicle(self);
        if (mul == 1.0f) return;

        if (self.getVelocity().lengthSquared() > 1.0E-7) {
            VehicleSpeed.debugVehicle(self, mul);
            VehicleSpeed.scaleVelocity(self, mul);
        }
    }
}
