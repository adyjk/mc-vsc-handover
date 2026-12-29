package com.vsc.mixin;

import com.vsc.VehicleSpeed;
import net.minecraft.entity.vehicle.BoatEntity;
import net.minecraft.server.world.ServerWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 船调速 —— 在 updateVelocity() 之后缩放速度向量。
 *
 * 船没有 getMaxSpeed() 这类硬上限字段，它的移动完全由 updateVelocity() 计算，
 * 所以在方法返回后按倍率放大速度向量是最直接的做法。
 */
@Mixin(BoatEntity.class)
public abstract class BoatEntityMixin {

    @Inject(method = "updateVelocity", at = @At("TAIL"))
    private void vsc$scaleBoatVelocity(CallbackInfo ci) {
        BoatEntity self = (BoatEntity) (Object) this;

        if (!(self.getWorld() instanceof ServerWorld)) return;

        float mul = VehicleSpeed.multiplierForVehicle(self);
        if (mul == 1.0f) return;

        // 只在船确实在动时缩放，避免静止时被噪声推动
        if (self.getVelocity().lengthSquared() > 1.0E-7) {
            VehicleSpeed.scaleVelocity(self, mul);
        }
    }
}
