package com.vsc;

import com.vsc.client.VscClient;
import com.vsc.client.VscHud;
import com.vsc.client.VscKeys;
import com.vsc.client.VscState;
import com.vsc.net.VscNetworking;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 载具调速（Vehicle Speed Control）
 * 目标版本：Minecraft 1.21.1 + Fabric 0.19.5
 */
public class VehicleSpeedControl implements ModInitializer {

    public static final Logger LOGGER = LoggerFactory.getLogger("vehiclespeedcontrol");

    @Override
    public void onInitialize() {
        VscConfig.load(FabricLoader.getInstance().getConfigDir());

        // 服务端 + 客户端共用的 payload 类型注册
        VscNetworking.register();

        // 高速移动模式：服务端每 tick 测速，自动压/恢复视距
        HighSpeedManager.register();

        // 玩家退出时清掉其状态，避免内存泄漏
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            VehicleSpeed.PLAYER_PERCENT.clear();
            HighSpeedManager.clear();
        });

        LOGGER.info("[VSC] 服务端侧已初始化");
    }

    /** 客户端入口（fabric.mod.json 的 client entrypoint 会调用） */
    public static class Client implements ClientModInitializer {
        @Override
        public void onInitializeClient() {
            VscState.bind(FabricLoader.getInstance().getConfigDir());

            // 触发 VscKeys 静态初始化 —— KeyBinding 必须在此刻注册，
            // 等到 CLIENT_STARTED 就太晚了（GameOptions 已初始化，无法再注册）。
            VscKeys.touch();

            VscClient.init();
            VscHud.init();

            // 滚轮回调必须在 GLFW 窗口创建之后注册，
            // 否则 GLFW context 为 null 会直接 NPE 崩溃。
            net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents.CLIENT_STARTED
                    .register(client -> VscKeys.installScrollCallback());

            LOGGER.info("[VSC] 客户端侧已初始化");
        }
    }
}
