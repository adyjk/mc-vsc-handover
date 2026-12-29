package com.vsc.mixin.client;

import com.vsc.client.VscKeys;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.Mouse;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 不劫持原版滚轮：只在「游戏内（无打开界面）+ 骑乘中 + 按住 Ctrl」时
 * 把滚轮交给 VSC 调速度并取消原版处理；其余情况全部放行原版。
 *
 * 旧实现用 GLFW.glfwSetScrollCallback 直接覆盖了 Minecraft 的滚轮回调，
 * 导致原版切物品栏槽位、GUI 滚动等全部收不到滚轮事件。
 */
@Mixin(Mouse.class)
public abstract class MouseScrollMixin {

    @Inject(method = "onMouseScroll", at = @At("HEAD"), cancellable = true)
    private void vsc$captureRideSpeedScroll(long window, double horizontal, double vertical, CallbackInfo ci) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.player == null) return;
        if (window != client.getWindow().getHandle()) return;
        // 打开任意界面（背包/聊天/模组配置页等）时完全交给原版滚轮
        if (client.currentScreen != null) return;
        // 没骑乘不拦截：原版切物品栏槽位照常工作
        if (client.player.getVehicle() == null) return;
        // 没按 Ctrl 不拦截：原版切物品栏槽位照常工作
        if (!VscKeys.isCtrlHeld()) return;

        VscKeys.addWheel(vertical);
        ci.cancel();
    }
}