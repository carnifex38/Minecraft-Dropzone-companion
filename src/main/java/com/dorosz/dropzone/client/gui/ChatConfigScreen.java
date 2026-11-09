package com.dorosz.dropzone.client.gui;

import static com.dorosz.dropzone.client.gui.GuiTheme.drawPanelBorder;

import java.util.function.DoubleConsumer;

import com.dorosz.dropzone.client.ChatDisplayConfig;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.common.ModConfigSpec;

public final class ChatConfigScreen extends Screen {
    private static final int PANEL_WIDTH = 280;
    private static final int PANEL_PADDING = 14;
    private static final int TITLE_HEIGHT = 20;
    private static final int ROW_HEIGHT = 20;
    private static final int ROW_GAP = 6;
    private static final int PANEL_FILL_COLOR = 0xF0101010;

    private final Screen parent;

    public ChatConfigScreen(Screen parent) {
        super(Component.translatable("dropzone.screen.chat_config.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        this.rebuild();
    }

    private int panelLeft() {
        return (this.width - PANEL_WIDTH) / 2;
    }

    private int panelTop() {
        return Math.max(24, (this.height - this.panelHeight()) / 2);
    }

    private int panelHeight() {
        int rows = 2;
        rows += ChatDisplayConfig.EVENT_BARKS_ENABLED.get() ? 2 : 1;
        rows += ChatDisplayConfig.MEMORY_CALLBACKS_ENABLED.get() ? 2 : 1;
        rows += ChatDisplayConfig.BANTER_ENABLED.get() ? 2 : 1;
        rows += 3;
        rows += 1;
        return PANEL_PADDING * 2 + TITLE_HEIGHT + rows * ROW_HEIGHT + (rows - 1) * ROW_GAP;
    }

    private void rebuild() {
        this.clearWidgets();

        int x = this.panelLeft() + PANEL_PADDING;
        int w = PANEL_WIDTH - PANEL_PADDING * 2;
        int y = this.panelTop() + PANEL_PADDING + TITLE_HEIGHT;

        y = this.addToggle(x, y, w, "dropzone.screen.chat_config.master", ChatDisplayConfig.MASTER_ENABLED);
        y = this.addToggle(x, y, w, "dropzone.screen.chat_config.bubble", ChatDisplayConfig.BUBBLE_ENABLED);

        y = this.addCategory(x, y, w, "dropzone.screen.chat_config.event_barks",
                ChatDisplayConfig.EVENT_BARKS_ENABLED, ChatDisplayConfig.EVENT_BARKS_FREQUENCY);
        y = this.addCategory(x, y, w, "dropzone.screen.chat_config.memory_callbacks",
                ChatDisplayConfig.MEMORY_CALLBACKS_ENABLED, ChatDisplayConfig.MEMORY_CALLBACKS_FREQUENCY);
        y = this.addCategory(x, y, w, "dropzone.screen.chat_config.banter",
                ChatDisplayConfig.BANTER_ENABLED, ChatDisplayConfig.BANTER_FREQUENCY);

        y = this.addToggle(x, y, w, "dropzone.screen.chat_config.chat_responses", ChatDisplayConfig.CHAT_RESPONSES_ENABLED);
        y = this.addToggle(x, y, w, "dropzone.screen.chat_config.command_acknowledgments", ChatDisplayConfig.COMMAND_ACKNOWLEDGMENTS_ENABLED);
        y = this.addToggle(x, y, w, "dropzone.screen.chat_config.noticing", ChatDisplayConfig.NOTICING_ENABLED);

        this.addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> this.onClose())
                .bounds(x, y, w, ROW_HEIGHT).build());
    }

    private int addToggle(int x, int y, int w, String labelKey, ModConfigSpec.BooleanValue value) {
        this.addRenderableWidget(new ToggleRow(x, y, w, ROW_HEIGHT, Component.translatable(labelKey), value.get(), on -> {
            value.set(on);
            value.save();
            this.applyAndRebuild();
        }));
        return y + ROW_HEIGHT + ROW_GAP;
    }

    private int addCategory(int x, int y, int w, String labelKey, ModConfigSpec.BooleanValue enabled, ModConfigSpec.DoubleValue frequency) {
        y = this.addToggle(x, y, w, labelKey, enabled);
        if (enabled.get()) {
            this.addRenderableWidget(new PercentSlider(x, y, w, ROW_HEIGHT,
                    "dropzone.screen.chat_config.frequency", frequency.get(), value -> {
                frequency.set(value);
                frequency.save();
                this.applyAndRebuild();
            }));
            y += ROW_HEIGHT + ROW_GAP;
        }
        return y;
    }

    private void applyAndRebuild() {
        ChatDisplayConfig.sendToServer();
        this.rebuild();
    }

    @Override
    public void onClose() {
        this.minecraft.setScreen(this.parent);
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        int left = this.panelLeft();
        int top = this.panelTop();
        int right = left + PANEL_WIDTH;
        int bottom = top + this.panelHeight();
        guiGraphics.fill(left, top, right, bottom, PANEL_FILL_COLOR);
        drawPanelBorder(guiGraphics, left, top, right, bottom);
        guiGraphics.drawCenteredString(this.font, this.title, left + PANEL_WIDTH / 2, top + PANEL_PADDING, 0xFFFFFFFF);

        super.render(guiGraphics, mouseX, mouseY, partialTick);
    }

    private static final class PercentSlider extends AbstractSliderButton {
        private final String title;
        private final DoubleConsumer onChange;

        PercentSlider(int x, int y, int w, int h, String title, double initialFraction, DoubleConsumer onChange) {
            super(x, y, w, h, Component.empty(), Mth.clamp(initialFraction, 0.0, 1.0));
            this.title = title;
            this.onChange = onChange;
            this.updateMessage();
        }

        @Override
        protected void updateMessage() {
            int percent = (int) Math.round(this.value * 100.0);
            this.setMessage(Component.translatable("dropzone.slider.value",
                    Component.translatable(this.title), Component.literal(percent + "%")));
        }

        @Override
        protected void applyValue() {
            this.onChange.accept(this.value);
        }
    }
}
