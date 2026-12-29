package com.vsc.client;

import com.vsc.VscConfig;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

/**
 * 按键与滚轮处理。
 *
 * ⚠ 两类注册，时机不同，务必分清：
 *
 * 1. **KeyBinding 必须在 mod 初始化阶段注册**（onInitializeClient 里）。
 *    Fabric 的 KeyBindingRegistryImpl 会在 GameOptions 初始化后拒绝再次注册，
 *    抛 "GameOptions has already been initialised"。
 *    → 所以 RESET 字段用静态初始化，在本类首次加载时注册。
 *
 * 2. **GLFW scroll callback 必须在 GLFW 窗口创建之后注册**。
 *    在 mod 初始化阶段调用 GLFW.glfwSetScrollCallback 会因为 context 为 null
 *    抛 NullPointerException，直接导致游戏启动崩溃。
 *    → 所以延迟到 ClientLifecycleEvents.CLIENT_STARTED。
 */
public final class VscKeys {

    /** 重置为 100%（静态初始化时注册，时机正确） */
    public static final KeyBinding RESET = KeyBindingHelper.registerKeyBinding(
            new KeyBinding(
                    "key.vehiclespeedcontrol.reset",
                    InputUtil.Type.KEYSYM,
                    GLFW.GLFW_KEY_R,
                    "key.categories.vehiclespeedcontrol"
            ));

    private static double pendingWheel = 0;
    private static boolean callbackInstalled = false;

    /** 触发本类静态初始化（在 mod 初始化阶段调用，确保 KeyBinding 及时注册） */
    public static void touch() {
        // 访问静态字段即触发 <clinit>
        if (RESET == null) {
            throw new IllegalStateException("unreachable");
        }
    }

    /** 由 ClientLifecycleEvents.CLIENT_STARTED 调用（此时 GLFW 窗口已存在） */
    public static void installScrollCallback() {
        if (callbackInstalled) return;
        long window = GLFW.glfwGetCurrentContext();
        if (window == 0) {
            System.out.println("[VSC] 滚轮回调未安装：GLFW context 为 0");
            return;
        }
        try {
            GLFW.glfwSetScrollCallback(window, (win, xOffset, yOffset) -> {
                pendingWheel += yOffset;
            });
            callbackInstalled = true;
            System.out.println("[VSC] 滚轮回调已注册 (window=" + window + ")");
        } catch (Throwable t) {
            System.out.println("[VSC] 滚轮回调注册失败: " + t.getClass().getSimpleName() + " - " + t.getMessage());
        }
    }

    public static boolean isCtrlHeld() {
        long window = GLFW.glfwGetCurrentContext();
        if (window == 0) return false;
        return GLFW.glfwGetKey(window, GLFW.GLFW_KEY_LEFT_CONTROL) == GLFW.GLFW_PRESS
                || GLFW.glfwGetKey(window, GLFW.GLFW_KEY_RIGHT_CONTROL) == GLFW.GLFW_PRESS;
    }

    public static boolean isShiftHeld() {
        long window = GLFW.glfwGetCurrentContext();
        if (window == 0) return false;
        return GLFW.glfwGetKey(window, GLFW.GLFW_KEY_LEFT_SHIFT) == GLFW.GLFW_PRESS
                || GLFW.glfwGetKey(window, GLFW.GLFW_KEY_RIGHT_SHIFT) == GLFW.GLFW_PRESS;
    }

    /** 取出并清空累积的滚轮量 */
    public static double consumeWheel() {
        double w = pendingWheel;
        pendingWheel = 0;
        return w;
    }
}
