package com.dorosz.dropzone.client.gui;

import static com.dorosz.dropzone.client.gui.GuiTheme.drawPanelBorder;

import java.util.Locale;
import java.util.function.DoubleConsumer;

import javax.annotation.Nullable;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.client.ChatDisplayConfig;
import com.dorosz.dropzone.client.InteractionStyleSync;
import com.dorosz.dropzone.interaction.InteractionStyle;
import com.dorosz.dropzone.client.healthbar.HealthBarConfig;
import com.dorosz.dropzone.client.overlay.OverShaderPacks;
import com.dorosz.dropzone.client.healthbar.HealthBarDisplay;
import com.dorosz.dropzone.compat.KnownModIds;
import com.dorosz.dropzone.entity.Attentiveness;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.network.SetAttentivenessPayload;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.config.ModConfigs;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.network.PacketDistributor;

public final class ChatConfigScreen extends DialogScreen {
    private static final int PANEL_WIDTH = 280;
    private static final int PANEL_PADDING = 14;
    private static final int TITLE_HEIGHT = 20;
    private static final int ROW_HEIGHT = 20;
    private static final int ROW_GAP = 6;
    private static final int PANEL_FILL_COLOR = 0xF0101010;

    private final Screen parent;
    @Nullable
    private final CompanionEntity attentivenessCompanion;
    private CanvasLayout.Panel panel = new CanvasLayout.Panel(0, 0, 0, 0);

    public ChatConfigScreen(Screen parent) {
        this(parent, null);
    }

    public ChatConfigScreen(Screen parent, @Nullable CompanionEntity attentivenessCompanion) {
        super(Component.translatable("dropzone.screen.chat_config.title"));
        this.parent = parent;
        this.attentivenessCompanion = attentivenessCompanion;
    }

    @Override
    protected void init() {
        this.rebuild();
    }

    private int rowCount() {
        int rows = 4;
        rows += this.showsTheEpicFightSwitches() ? 2 : 0;
        rows += 1;
        rows += ChatDisplayConfig.EVENT_BARKS_ENABLED.get() ? 2 : 1;
        rows += ChatDisplayConfig.MEMORY_CALLBACKS_ENABLED.get() ? 2 : 1;
        rows += ChatDisplayConfig.BANTER_ENABLED.get() ? 2 : 1;
        rows += 3;
        rows += 1;
        return rows;
    }

    private boolean showsTheEpicFightSwitches() {
        return Dropzone.integrations().isActive(KnownModIds.EPIC_FIGHT);
    }

    private boolean showsAttentiveness() {
        return this.attentivenessCompanion != null && ChatDisplayConfig.NOTICING_ENABLED.get();
    }

    private int attentivenessExtraHeight(int innerWidth) {
        if (!this.showsAttentiveness()) {
            return 0;
        }
        Component description = attentivenessDescription(this.attentivenessCompanion.getAttentiveness());
        return ROW_GAP + ROW_HEIGHT + ROW_GAP + WrappedTextRow.heightFor(description, innerWidth);
    }

    private int desiredHeight() {
        int rows = this.rowCount();
        return PANEL_PADDING * 2 + TITLE_HEIGHT + rows * ROW_HEIGHT + (rows - 1) * ROW_GAP
                + this.attentivenessExtraHeight(PANEL_WIDTH - PANEL_PADDING * 2);
    }

    @Override
    protected void rebuild() {
        this.resetWidgets();
        this.panel = CanvasLayout.dialog(this.width, this.height, PANEL_WIDTH, this.desiredHeight());

        int x = this.panel.left() + PANEL_PADDING;
        int w = this.panel.width() - PANEL_PADDING * 2;
        int bodyTop = this.panel.top() + PANEL_PADDING + TITLE_HEIGHT;
        int footerY = this.panel.bottom() - PANEL_PADDING - ROW_HEIGHT;
        int bodyRows = this.rowCount() - 1;
        this.layoutBody(x, bodyTop, w, footerY - ROW_GAP - bodyTop,
                bodyRows * ROW_HEIGHT + (bodyRows - 1) * ROW_GAP + this.attentivenessExtraHeight(w));
        int y = bodyTop - this.bodyScrollPixels();

        y = this.addInteractionStyleRow(x, y, w);
        y = this.addHealthBarRow(x, y, w);
        if (this.showsTheEpicFightSwitches()) {
            y = this.addDisplaySwitchRow(x, y, w, "dropzone.screen.chat_config.epic_fight_target_outline",
                    HealthBarConfig.EPIC_FIGHT_TARGET_OUTLINE_ON_OWN_COMPANIONS);
            y = this.addDisplaySwitchRow(x, y, w, "dropzone.screen.chat_config.epic_fight_stamina_strip",
                    HealthBarConfig.EPIC_FIGHT_STAMINA_STRIP);
        }
        y = this.addOverShaderPacksRow(x, y, w);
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
        if (this.showsAttentiveness()) {
            this.addAttentivenessRows(x, y, w);
        }

        int half = (w - ROW_GAP) / 2;
        Button serverSettings = this.addRenderableWidget(
                Button.builder(Component.translatable("dropzone.screen.chat_config.server_settings"), b -> this.openServerSettings())
                        .bounds(x, footerY, half, ROW_HEIGHT).build());
        Component whyNot = this.whyServerSettingsCannotBeEdited();
        if (whyNot != null) {
            serverSettings.active = false;
            serverSettings.setTooltip(Tooltip.create(whyNot));
        }
        this.addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> this.onClose())
                .bounds(x + w - half, footerY, half, ROW_HEIGHT).build());
    }

    @Nullable
    private static ModConfig serverSettingsFile() {
        for (ModConfig config : ModConfigs.getConfigSet(ModConfig.Type.SERVER)) {
            if (config.getModId().equals(Dropzone.MODID)) {
                return config;
            }
        }
        return null;
    }

    @Nullable
    private Component whyServerSettingsCannotBeEdited() {
        ModConfig file = serverSettingsFile();
        if (file == null || !((ModConfigSpec) file.getSpec()).isLoaded()) {
            return ConfigurationScreen.TOOLTIP_CANNOT_EDIT_NOT_LOADED;
        }
        if (this.minecraft.getCurrentServer() != null && !this.minecraft.isSingleplayer()) {
            return ConfigurationScreen.TOOLTIP_CANNOT_EDIT_THIS_WHILE_ONLINE;
        }
        if (this.minecraft.hasSingleplayerServer() && this.minecraft.getSingleplayerServer().isPublished()) {
            return ConfigurationScreen.TOOLTIP_CANNOT_EDIT_THIS_WHILE_OPEN_TO_LAN;
        }
        return null;
    }

    private void openServerSettings() {
        ModConfig file = serverSettingsFile();
        if (file != null && this.whyServerSettingsCannotBeEdited() == null) {
            this.minecraft.setScreen(new ConfigurationScreen.ConfigurationSectionScreen(
                    this, ModConfig.Type.SERVER, file, Component.translatable("dropzone.configuration.section.dropzone.server.toml.title")));
        }
    }

    private int addToggle(int x, int y, int w, String labelKey, ModConfigSpec.BooleanValue value) {
        this.addBodyWidget(new ToggleRow(x, y, w, ROW_HEIGHT, Component.translatable(labelKey), value.get(), on -> {
            value.set(on);
            value.save();
            this.applyAndRebuild();
        }));
        return y + ROW_HEIGHT + ROW_GAP;
    }

    private int addInteractionStyleRow(int x, int y, int w) {
        InteractionStyle current = ChatDisplayConfig.INTERACTION_STYLE.get();
        this.addBodyWidget(new FieldRow(x, y, w, ROW_HEIGHT,
                Component.translatable("dropzone.screen.chat_config.interaction_style"),
                Component.translatable(current.translationKey(), Component.keybind("key.sneak")), () -> {
                    ChatDisplayConfig.INTERACTION_STYLE.set(current.next());
                    ChatDisplayConfig.INTERACTION_STYLE.save();
                    InteractionStyleSync.tellTheServer();
                    this.rebuild();
                }));
        return y + ROW_HEIGHT + ROW_GAP;
    }

    private int addHealthBarRow(int x, int y, int w) {
        HealthBarDisplay current = HealthBarConfig.DISPLAY.get();
        this.addBodyWidget(new FieldRow(x, y, w, ROW_HEIGHT,
                Component.translatable("dropzone.screen.chat_config.health_bars"),
                Component.translatable(current.translationKey()), () -> this.selectHealthBarDisplay(current.next())));
        return y + ROW_HEIGHT + ROW_GAP;
    }

    private int addOverShaderPacksRow(int x, int y, int w) {
        OverShaderPacks current = HealthBarConfig.OVER_SHADER_PACKS.get();
        this.addBodyWidget(new FieldRow(x, y, w, ROW_HEIGHT,
                Component.translatable("dropzone.screen.chat_config.draw_over_shaders"),
                Component.translatable(current.translationKey()), () -> {
                    HealthBarConfig.OVER_SHADER_PACKS.set(current.next());
                    HealthBarConfig.OVER_SHADER_PACKS.save();
                    this.rebuild();
                }));
        return y + ROW_HEIGHT + ROW_GAP;
    }

    private int addDisplaySwitchRow(int x, int y, int w, String labelKey, ModConfigSpec.BooleanValue shown) {
        this.addBodyWidget(new ToggleRow(x, y, w, ROW_HEIGHT, Component.translatable(labelKey), shown.get(), on -> {
            shown.set(on);
            shown.save();
            this.rebuild();
        }));
        return y + ROW_HEIGHT + ROW_GAP;
    }

    private void selectHealthBarDisplay(HealthBarDisplay display) {
        HealthBarConfig.DISPLAY.set(display);
        HealthBarConfig.DISPLAY.save();
        this.rebuild();
    }

    private void addAttentivenessRows(int x, int y, int w) {
        Attentiveness current = this.attentivenessCompanion.getAttentiveness();
        Attentiveness next = Attentiveness.values()[(current.ordinal() + 1) % Attentiveness.values().length];
        this.addBodyWidget(new FieldRow(x, y, w, ROW_HEIGHT,
                Component.translatable("dropzone.screen.chat_config.attentiveness", this.attentivenessCompanion.getDisplayName()),
                attentivenessLabel(current), () -> this.selectAttentiveness(next)));
        this.addBodyWidget(new WrappedTextRow(x, y + ROW_HEIGHT + ROW_GAP, w, attentivenessDescription(current)));
    }

    private void selectAttentiveness(Attentiveness attentiveness) {
        this.attentivenessCompanion.setAttentiveness(attentiveness);
        PacketDistributor.sendToServer(new SetAttentivenessPayload(this.attentivenessCompanion.getId(), attentiveness));
        this.rebuild();
    }

    private static Component attentivenessLabel(Attentiveness attentiveness) {
        return Component.translatable("dropzone.attentiveness." + attentiveness.name().toLowerCase(Locale.ROOT));
    }

    private static Component attentivenessDescription(Attentiveness attentiveness) {
        return Component.translatable("dropzone.attentiveness." + attentiveness.name().toLowerCase(Locale.ROOT) + ".description");
    }

    private int addCategory(int x, int y, int w, String labelKey, ModConfigSpec.BooleanValue enabled, ModConfigSpec.DoubleValue frequency) {
        y = this.addToggle(x, y, w, labelKey, enabled);
        if (enabled.get()) {
            this.addBodyWidget(new PercentSlider(x, y, w, ROW_HEIGHT,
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
    public void renderBackground(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(guiGraphics, mouseX, mouseY, partialTick);
        guiGraphics.fill(this.panel.left(), this.panel.top(), this.panel.right(), this.panel.bottom(), PANEL_FILL_COLOR);
        drawPanelBorder(guiGraphics, this.panel.left(), this.panel.top(), this.panel.right(), this.panel.bottom());
        guiGraphics.drawCenteredString(this.font, this.title, this.panel.left() + this.panel.width() / 2, this.panel.top() + PANEL_PADDING, 0xFFFFFFFF);
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        super.render(guiGraphics, mouseX, mouseY, partialTick);
        this.renderBody(guiGraphics, mouseX, mouseY, partialTick);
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
