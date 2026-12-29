package com.vsc.client;

import com.vsc.VscConfig;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.Element;
import net.minecraft.client.gui.Selectable;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.gui.widget.ElementListWidget;
import net.minecraft.client.gui.widget.SliderWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.MathHelper;

import java.util.List;
import java.util.function.IntConsumer;
import java.util.function.Consumer;

/**
 * VSC 配置界面（在「模组菜单 → Vehicle Speed Control → 配置」打开）。
 *
 * 纯原版控件实现，不依赖 Cloth Config 等额外库：
 * 左侧是选项名，右侧是滑块 / 开关 / 循环按钮；点「完成」才写盘生效，点「取消」丢弃改动。
 */
public class VscConfigScreen extends Screen {

    private static final int CTRL_W = 150;
    private static final String[] HUD_POS_NAMES = { "左上", "右上", "左下", "右下" };

    private final Screen parent;
    private VscConfig cfg;
    private RowList list;

    public VscConfigScreen(Screen parent) {
        super(Text.literal("载具调速 VSC 配置"));
        this.parent = parent;
        this.cfg = VscConfig.get().copy();
    }

    @Override
    protected void init() {
        this.list = new RowList(this.client, this.width, this.height - 78, 32, 24);
        this.addDrawableChild(this.list);

        // ---- 速度百分比 ----
        addSlider("速度上限 (%)", cfg.maxPercent, 100, 10000, 100, "", v -> cfg.maxPercent = v);
        addSlider("速度下限 (%)", cfg.minPercent, 10, 1000, 10, "", v -> cfg.minPercent = v);
        addSlider("普通步进 (%)", cfg.stepPercent, 1, 100, 1, "", v -> cfg.stepPercent = v);
        addSlider("精细步进 (%)", cfg.fineStepPercent, 1, 10, 1, "", v -> cfg.fineStepPercent = v);
        addSlider("默认速度 (%)", cfg.defaultPercent, 10, 5000, 10, "", v -> cfg.defaultPercent = v);
        addCycle("HUD 位置", MathHelper.clamp(cfg.hudPosition, 0, 3), HUD_POS_NAMES, v -> cfg.hudPosition = v);
        addToggle("显示 HUD", cfg.showHud, v -> cfg.showHud = v);
        addToggle("HUD 显示格/秒", cfg.showBlocksPerSecond, v -> cfg.showBlocksPerSecond = v);

        // ---- 高速移动模式 ----
        addToggle("高速移动模式", cfg.highSpeedMode, v -> cfg.highSpeedMode = v);
        addSlider("进入阈值 (格/秒)", (int) Math.round(cfg.highSpeedEnterBps), 10, 600, 5, " 格/秒",
                v -> cfg.highSpeedEnterBps = v);
        addSlider("退出阈值 (格/秒)", (int) Math.round(cfg.highSpeedExitBps), 0, 600, 5, " 格/秒",
                v -> cfg.highSpeedExitBps = v);
        addSlider("进入保持 (tick)", cfg.highSpeedHoldTicks, 1, 100, 1, " tick", v -> cfg.highSpeedHoldTicks = v);
        addSlider("退出保持 (tick)", cfg.highSpeedExitHoldTicks, 1, 100, 1, " tick",
                v -> cfg.highSpeedExitHoldTicks = v);
        addSlider("高速时视距", cfg.fastViewDistance, 2, 16, 1, "", v -> cfg.fastViewDistance = v);
        addToggle("高速 HUD 提示", cfg.showHighSpeedHud, v -> cfg.showHighSpeedHud = v);

        // ---- 前方走廊预取 ----
        addToggle("前方区块预取", cfg.corridorPrefetch, v -> cfg.corridorPrefetch = v);
        addSlider("预取提前量 (秒)", (int) Math.round(cfg.corridorLookaheadSeconds), 1, 10, 1, " 秒",
                v -> cfg.corridorLookaheadSeconds = v);
        addSlider("预取走廊宽度 (列)", cfg.corridorWidthChunks, 1, 9, 2, " 列", v -> cfg.corridorWidthChunks = v);
        addSlider("预取最远 (列)", cfg.corridorMaxAheadChunks, 8, 128, 8, " 列", v -> cfg.corridorMaxAheadChunks = v);

        // ---- 底部按钮 ----
        int by = this.height - 28;
        addDrawableChild(ButtonWidget.builder(Text.literal("恢复默认"), b -> {
            this.cfg = new VscConfig();
            this.clearAndInit();
        }).dimensions(this.width / 2 - 155, by, 100, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("取消"), b -> this.close())
                .dimensions(this.width / 2 - 50, by, 100, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("完成").formatted(Formatting.GREEN), b -> this.saveAndClose())
                .dimensions(this.width / 2 + 55, by, 100, 20).build());
    }

    private void addSlider(String label, int value, int min, int max, int step, String unit, IntConsumer setter) {
        addRow(label, new IntSlider(0, 0, CTRL_W, 20, value, min, max, step, unit, setter));
    }

    private void addToggle(String label, boolean initial, Consumer<Boolean> setter) {
        boolean[] state = { initial };
        ButtonWidget btn = ButtonWidget.builder(onOff(state[0]), b -> {
            state[0] = !state[0];
            b.setMessage(onOff(state[0]));
            setter.accept(state[0]);
        }).dimensions(0, 0, CTRL_W, 20).build();
        addRow(label, btn);
    }

    private void addCycle(String label, int initialIdx, String[] names, IntConsumer setter) {
        int[] idx = { initialIdx };
        ButtonWidget btn = ButtonWidget.builder(Text.literal(names[idx[0]]), b -> {
            idx[0] = (idx[0] + 1) % names.length;
            b.setMessage(Text.literal(names[idx[0]]));
            setter.accept(idx[0]);
        }).dimensions(0, 0, CTRL_W, 20).build();
        addRow(label, btn);
    }

    private static Text onOff(boolean b) {
        return Text.literal(b ? "开" : "关").formatted(b ? Formatting.GREEN : Formatting.RED);
    }

    private void addRow(String label, ClickableWidget widget) {
        this.list.addRow(new RowEntry(label, widget));
    }

    private void saveAndClose() {
        // 校验并写盘（validate 会把 退出阈值 > 进入阈值 自动夹回）
        VscConfig.replace(this.cfg);
        // 当前百分比若超出新的上下限，立刻夹回并同步服务端
        VscClient.setPercent(VscClient.getPercent());
        System.out.println("[VSC] 配置界面已保存");
        this.close();
    }

    @Override
    public void close() {
        if (this.client != null) this.client.setScreen(this.parent);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        context.drawCenteredTextWithShadow(this.textRenderer, this.title, this.width / 2, 12, 0xFFFFFF);
        context.drawCenteredTextWithShadow(this.textRenderer,
                Text.literal("滚轮可滚动 · 点「完成」保存并立即生效（退出阈值不能高于进入阈值，超出会自动压回）")
                        .formatted(Formatting.GRAY),
                this.width / 2, this.height - 40, 0xA0A0A0);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (this.list.mouseClicked(mouseX, mouseY, button)) return true;
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (this.list.mouseReleased(mouseX, mouseY, button)) return true;
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dx, double dy) {
        if (this.list.mouseDragged(mouseX, mouseY, button, dx, dy)) return true;
        return super.mouseDragged(mouseX, mouseY, button, dx, dy);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (this.list.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount)) return true;
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    // ---------------- 列表 ----------------

    private final class RowList extends ElementListWidget<RowEntry> {
        RowList(net.minecraft.client.MinecraftClient client, int width, int height, int y, int itemHeight) {
            super(client, width, height, y, itemHeight);
        }

        void addRow(RowEntry entry) {
            addEntry(entry);
        }

        @Override
        public int getRowWidth() {
            return Math.min(440, VscConfigScreen.this.width - 40);
        }

        @Override
        protected int getScrollbarX() {
            int right = (VscConfigScreen.this.width + getRowWidth()) / 2 + 6;
            return Math.min(right, VscConfigScreen.this.width - 8);
        }
    }

    private final class RowEntry extends ElementListWidget.Entry<RowEntry> {
        private final String label;
        private final ClickableWidget widget;

        RowEntry(String label, ClickableWidget widget) {
            this.label = label;
            this.widget = widget;
        }

        @Override
        public void render(DrawContext context, int index, int y, int x, int entryWidth, int entryHeight,
                           int mouseX, int mouseY, boolean hovered, float tickDelta) {
            context.drawText(VscConfigScreen.this.textRenderer, Text.literal(label),
                    x, y + (entryHeight - 8) / 2, 0xE0E0E0, true);
            widget.setX(x + entryWidth - widget.getWidth());
            widget.setY(y + (entryHeight - widget.getHeight()) / 2);
            widget.render(context, mouseX, mouseY, tickDelta);
        }

        @Override
        public List<? extends Element> children() {
            return List.of(widget);
        }

        @Override
        public List<? extends Selectable> selectableChildren() {
            return List.of(widget);
        }
    }

    // ---------------- 整数滑块 ----------------

    private static final class IntSlider extends SliderWidget {
        private final int min;
        private final int max;
        private final int step;
        private final String unit;
        private final IntConsumer setter;

        IntSlider(int x, int y, int width, int height, int initial, int min, int max, int step,
                  String unit, IntConsumer setter) {
            super(x, y, width, height, Text.empty(), normalize(initial, min, max));
            this.min = min;
            this.max = max;
            this.step = Math.max(1, step);
            this.unit = unit;
            this.setter = setter;
            updateMessage();
        }

        private static double normalize(int v, int min, int max) {
            if (max <= min) return 0.0;
            return MathHelper.clamp((double) (v - min) / (double) (max - min), 0.0, 1.0);
        }

        private int current() {
            double raw = min + value * (max - min);
            int snapped = (int) (Math.round(raw / (double) step) * step);
            return MathHelper.clamp(snapped, min, max);
        }

        @Override
        protected void updateMessage() {
            setMessage(Text.literal(current() + unit));
        }

        @Override
        protected void applyValue() {
            setter.accept(current());
        }
    }
}