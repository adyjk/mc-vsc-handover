package com.vsc.mixin;

import com.vsc.VehicleSpeed;
import net.minecraft.entity.Entity;
import net.minecraft.server.world.ServerWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 通用移动倍率钩子 —— 注入 Entity.getVelocityMultiplier()。
 *
 * 这是原版专门留给"实体移动速度倍率"的钩子：
 *   Entity.move() / travel() 里会用它来缩放位移，
 *   所以覆写它比"事后缩放速度向量"更根本、更可靠 ——
 *   无论载具用的是什么移动逻辑（宝可梦飞行、模组飞船、矿车、划船），
 *   只要最终走了原版的移动流程，就都会被加速。
 *
 * 相比"缩放 velocity"的优点：
 *   · 不会被载具自己下一 tick 的自校正逻辑抵消
 *   · 不会产生能量爆炸式的加速（速度是线性倍增）
 *   · 保持原版碰撞、摩擦、边界判定
 */
@Mixin(Entity.class)
public abstract class EntityVelocityMultiplierMixin {

    @Inject(method = "getVelocityMultiplier", at = @At("RETURN"), cancellable = true)
    private void vsc$scaleVelocityMultiplier(CallbackInfoReturnable<Float> cir) {
        Entity self = (Entity) (Object) this;

        // 服务端权威
        if (!(self.getWorld() instanceof ServerWorld)) return;
        if (self.isPlayer()) return;
        if (self.getPassengerList().isEmpty()) return;

        float mul = VehicleSpeed.multiplierForVehicle(self);
        if (mul == 1.0f) return;

        // 覆写返回值：原版倍率 × 我们的百分比倍率
        cir.setReturnValue(cir.getReturnValue() * mul);
    }
}
