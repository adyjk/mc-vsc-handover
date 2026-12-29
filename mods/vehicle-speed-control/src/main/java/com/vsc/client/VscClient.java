package com.vsc.client;

import com.vsc.VehicleSpeed;
import com.vsc.VscConfig;
import com.vsc.net.VscNetworking;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import org.lwjgl.glfw.GLFW;

/**
 * 客户端交互 —— 滚轮 + 按键调节速度百分比。
 *
 * 操作：
 *   骑乘中 + Ctrl + 滚轮        → ±stepPercent（默认 10%）
 *   骑乘中 + Ctrl + Shift + 滚轮 → ±fineStepPercent（默认 1%）
 *   R（骑乘中）                 → 重置回 100%
 *
 * 状态记忆：每个玩家最后设定的百分比存客户端配置（按 UUID），下次上任意载具沿用。
 */
public final class VscClient {

    /** 当前百分比（客户端本地状态） */
    private static int currentPercent = VscConfig.get().defaultPercent;

    /** 上一帧是否在骑乘 */
    private static boolean wasRiding = false;

    /** 骑乘状态变化时用于提示 */
    private static String lastRideHint = "";

    public static int getPercent() {
        return currentPercent;
    }

    public static void setPercent(int p) {
        int clamped = VscConfig.get().clamp(p);
        if (clamped == currentPercent) return;
        currentPercent = clamped;
        VscState.save(currentPercent);
        // 发给服务端
        try {
            ClientPlayNetworking.send(new VscNetworking.SetPercentPayload(currentPercent));
            System.out.println("[VSC] 发送百分比: " + currentPercent + "%");
        } catch (Throwable t) {
            System.out.println("[VSC] 发送失败: " + t.getClass().getSimpleName() + " - " + t.getMessage());
        }
    }

    public static void init() {
        // 载入记忆的百分比
        currentPercent = VscState.load();

        // 高速模式：接收服务端开关通知，并注册离开世界/关游戏时恢复视距
        VscHighSpeed.init();

        // 定格观测：记录“脚下区块未到位”的次数与时长，供高速飞行对比
        VscFreezeWatch.init();
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.registerGlobalReceiver(
                VscNetworking.HighSpeedPayload.ID,
                (payload, context) -> context.client().execute(() ->
                        VscHighSpeed.onState(payload.active(), payload.viewDistance())));

        // 注意：Payload 类型注册已在 VscNetworking.register()（主入口）完成，
        // 客户端与集成服务端共用同一个 JVM，重复注册会抛异常。
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.registerGlobalReceiver(
                VscNetworking.SyncPercentPayload.ID,
                (payload, context) -> {
                    context.client().execute(() -> {
                        // 服务端确认的值为准
                        currentPercent = VscConfig.get().clamp(payload.percent());
                    });
                });

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            boolean riding = client.player != null && client.player.getVehicle() != null;

            // 骑乘状态变化
            if (riding != wasRiding) {
                if (riding) {
                    // 刚上载具：发送当前百分比让服务端生效
                    ClientPlayNetworking.send(new VscNetworking.SetPercentPayload(currentPercent));
                    lastRideHint = "载具调速 " + currentPercent + "%";
                } else {
                    lastRideHint = "";
                }
                wasRiding = riding;
            }

            // 重置键
            while (VscKeys.RESET.wasPressed()) {
                setPercent(100);
                lastRideHint = "已重置 100%";
            }

            // 滚轮：必须骑乘中 + 按住 Ctrl 才生效
            if (riding && VscKeys.isCtrlHeld()) {
                double wheel = VscKeys.consumeWheel();
                if (wheel != 0) {
                    boolean fine = VscKeys.isShiftHeld();
                    int step = fine ? VscConfig.get().fineStepPercent : VscConfig.get().stepPercent;
                    // 一次滚轮可能有多个 notch，逐个应用
                    int notches = (int) Math.round(Math.abs(wheel));
                    int dir = wheel > 0 ? 1 : -1;
                    for (int i = 0; i < notches; i++) {
                        setPercent(currentPercent + dir * step);
                    }
                    lastRideHint = "载具调速 " + currentPercent + "%";
                    System.out.println("[VSC] 滚轮调节 -> " + currentPercent + "%");
                }
            } else {
                // 没骑乘或没按 Ctrl 时清掉累积的滚轮，防止误触发
                VscKeys.consumeWheel();
            }
        });
    }

    public static String getRideHint() {
        return lastRideHint;
    }
}
