package com.vsc.client;

import com.vsc.VscConfig;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

/**
 * 按键与滚轮处理。
 *
 * KeyBinding 必须在 mod 初始化阶段注册：Fabric 的 KeyBindingRegistryImpl
 * 会在 GameOptions 初始化后拒绝再次注册。
 *
 * 滚轮不再用 GLFW.glfwSetScrollCallback 覆盖原版回调（那会把原版滚轮整个吞掉，
 * 物品栏切槽/界面滚动全部失效）。改为在客户端 Mixin
 * {@code MouseScrollMixin} 里拦截 Mouse.onMouseScroll：
 * 只有「在游戏内 + 骑乘中 + 按住 Ctrl」时才记入这里的 pendingWheel 并取消原版处理，
 * 其它情况完全放行原版滚轮。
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

    /** 触发本类静态初始化（在 mod 初始化阶段调用，确保 KeyBinding 及时注册） */
    public static void touch() {
        // 访问静态字段即触发 <clinit>
        if (RESET == null) {
            throw new IllegalStateException("unreachable");
        }
    }

    /** 由 MouseScrollMixin 在「骑乘中 + 按住 Ctrl」时调用，记下滚轮量 */
    public static void addWheel(double yOffset) {
        pendingWheel += yOffset;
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