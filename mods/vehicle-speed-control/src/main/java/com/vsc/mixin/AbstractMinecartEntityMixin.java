package com.vsc.mixin;

import com.vsc.VehicleSpeed;
import net.minecraft.entity.vehicle.AbstractMinecartEntity;
import net.minecraft.entity.vehicle.MinecartEntity;
import net.minecraft.server.world.ServerWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 矿车调速 —— 覆写 getMaxSpeed()。
 *
 * 矿车的 getMaxSpeed() 返回其速度硬上限（普通矿车 0.4，动力矿车 0.4 等）。
 * 乘上倍率即可让矿车整体加速，且完全走原版移动逻辑（推箱子、弯道减速都保留）。
 */
@Mixin(AbstractMinecartEntity.class)
public abstract class AbstractMinecartEntityMixin {

    @Inject(method = "getMaxSpeed", at = @At("RETURN"), cancellable = true)
    private void vsc$scaleMaxSpeed(CallbackInfoReturnable<Double> cir) {
        AbstractMinecartEntity self = (AbstractMinecartEntity) (Object) this;

        // 只在服务端生效（载具移动是服务端权威）
        if (!(self.getWorld() instanceof ServerWorld)) return;

        float mul = VehicleSpeed.multiplierForVehicle(self);
        if (mul == 1.0f) return;

        double base = cir.getReturnValue();
        // 动力矿车（TNT/箱子/漏斗）本身速度不同，按各自 base 缩放即可
        cir.setReturnValue(base * mul);
    }
}
