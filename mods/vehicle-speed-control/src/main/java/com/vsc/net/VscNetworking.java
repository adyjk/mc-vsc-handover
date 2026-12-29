package com.vsc.net;

import com.vsc.VehicleSpeed;
import com.vsc.VscConfig;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;

/**
 * 网络同步 —— 客户端把百分比变更发给服务端。
 *
 * 通道：vehiclespeedcontrol:set_percent
 *
 * 采用 Fabric API 4.x 的 CustomPayload 体系：
 *   · 服务端注册 PayloadTypeRegistry.playC2S()
 *   · 客户端注册 PayloadTypeRegistry.playS2C()（回执）
 */
public final class VscNetworking {

    // ---------- C2S：设置百分比 ----------
    public record SetPercentPayload(int percent) implements CustomPayload {
        public static final CustomPayload.Id<SetPercentPayload> ID =
                new CustomPayload.Id<>(Identifier.of(VscConfig.MOD_ID, "set_percent"));

        public static final PacketCodec<RegistryByteBuf, SetPercentPayload> CODEC =
                PacketCodec.tuple(
                        PacketCodecs.VAR_INT, SetPercentPayload::percent,
                        SetPercentPayload::new);

        @Override
        public CustomPayload.Id<SetPercentPayload> getId() {
            return ID;
        }
    }

    // ---------- S2C：回执当前百分比 ----------
    public record SyncPercentPayload(int percent) implements CustomPayload {
        public static final CustomPayload.Id<SyncPercentPayload> ID =
                new CustomPayload.Id<>(Identifier.of(VscConfig.MOD_ID, "sync_percent"));

        public static final PacketCodec<RegistryByteBuf, SyncPercentPayload> CODEC =
                PacketCodec.tuple(
                        PacketCodecs.VAR_INT, SyncPercentPayload::percent,
                        SyncPercentPayload::new);

        @Override
        public CustomPayload.Id<SyncPercentPayload> getId() {
            return ID;
        }
    }

    // ---------- S2C：高速模式开关 ----------
    public record HighSpeedPayload(boolean active, int viewDistance) implements CustomPayload {
        public static final CustomPayload.Id<HighSpeedPayload> ID =
                new CustomPayload.Id<>(Identifier.of(VscConfig.MOD_ID, "high_speed"));

        public static final PacketCodec<RegistryByteBuf, HighSpeedPayload> CODEC =
                PacketCodec.tuple(
                        PacketCodecs.BOOL, HighSpeedPayload::active,
                        PacketCodecs.VAR_INT, HighSpeedPayload::viewDistance,
                        HighSpeedPayload::new);

        @Override
        public CustomPayload.Id<HighSpeedPayload> getId() {
            return ID;
        }
    }

    public static void register() {
        // 类型注册必须在处理器的注册之前
        PayloadTypeRegistry.playC2S().register(SetPercentPayload.ID, SetPercentPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(SyncPercentPayload.ID, SyncPercentPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(HighSpeedPayload.ID, HighSpeedPayload.CODEC);

        ServerPlayNetworking.registerGlobalReceiver(SetPercentPayload.ID,
                (payload, context) -> {
                    context.server().execute(() -> {
                        ServerPlayerEntity player = context.player();
                        VehicleSpeed.setPercent(player.getUuid(), payload.percent());
                        System.out.println("[VSC] 服务端收到: 玩家=" + player.getName()
                                + " 百分比=" + VehicleSpeed.percentFor(player.getUuid()) + "%");
                        // 回执给该玩家，确认为准
                        syncTo(player, VehicleSpeed.percentFor(player.getUuid()));
                    });
                });
    }

    /** 把当前百分比同步给指定玩家 */
    public static void syncTo(ServerPlayerEntity player, int percent) {
        ServerPlayNetworking.send(player, new SyncPercentPayload(percent));
    }

    /** 通知客户端进入/退出高速模式 */
    public static void sendHighSpeed(ServerPlayerEntity player, boolean active, int viewDistance) {
        try {
            ServerPlayNetworking.send(player, new HighSpeedPayload(active, viewDistance));
        } catch (Throwable t) {
            System.out.println("[VSC][高速模式] 发送通知失败: " + t);
        }
    }
}
