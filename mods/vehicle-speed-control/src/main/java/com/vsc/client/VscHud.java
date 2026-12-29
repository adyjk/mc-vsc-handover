package com.vsc.client;

import com.vsc.VscConfig;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

/**
 * HUD —— 骑乘时显示当前速度百分比。
 */
public final class VscHud {

    public static void init() {
        HudRenderCallback.EVENT.register((DrawContext ctx, RenderTickCounter counter) -> {
            VscConfig cfg = VscConfig.get();
            if (!cfg.showHud) return;

            MinecraftClient mc = MinecraftClient.getInstance();
            if (mc.player == null) return;

            boolean riding = mc.player.getVehicle() != null;
            if (!riding) return;

            int pct = VscClient.getPercent();
            Text txt = Text.literal("Speed: " + pct + "%")
                    .formatted(pct == 100 ? Formatting.WHITE
                            : (pct > 100 ? Formatting.GREEN : Formatting.YELLOW));

            int x = 4;
            int y = 4;
            int textW = mc.textRenderer.getWidth(txt);
            switch (cfg.hudPosition) {
                case 1 -> { x = ctx.getScaledWindowWidth() - textW - 4; y = 4; }
                case 2 -> { x = 4; y = ctx.getScaledWindowHeight() - 20; }
                case 3 -> { x = ctx.getScaledWindowWidth() - textW - 4;
                            y = ctx.getScaledWindowHeight() - 20; }
                default -> { x = 4; y = 4; }
            }
            ctx.drawText(mc.textRenderer, txt, x, y, 0xFFFFFFFF, true);

            // 显示实际速度（格/秒）
            if (cfg.showBlocksPerSecond) {
                var v = mc.player.getVehicle();
                if (v != null) {
                    double sp = v.getVelocity().length() * 20.0;   // 格/秒
                    Text s2 = Text.literal(String.format("%.1f blk/s", sp))
                            .formatted(Formatting.DARK_GRAY);
                    ctx.drawText(mc.textRenderer, s2, x, y + 10, 0xFFFFFFFF, true);
                }
            }

            // 高速模式提示
            if (cfg.showHighSpeedHud && VscHighSpeed.isActive()) {
                Text hs = Text.literal("高速模式 视距 " + clampViewDistance(VscHighSpeed.getFastViewDistance()))
                        .formatted(Formatting.RED);
                ctx.drawText(mc.textRenderer, hs, x, y + 20, 0xFFFFFFFF, true);
            }
        });
    }

    private static int clampViewDistance(int v) {
        return Math.max(2, Math.min(32, v));
    }
}
