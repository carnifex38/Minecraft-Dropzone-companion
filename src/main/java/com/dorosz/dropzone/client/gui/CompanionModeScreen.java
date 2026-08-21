package com.dorosz.dropzone.client.gui;

import java.util.List;

import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionMode;
import com.dorosz.dropzone.network.SetCompanionModePayload;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The interaction "dialogue" for picking a companion behavior. Deliberately just a flat list
 * of buttons built from a small ordered array, not one bespoke layout per option - adding a
 * mode later (GUARD) is a one-line addition to OPTIONS plus a new CompanionMode constant, not
 * a UI rewrite. This is the functional skeleton Peter asked for ("make sure this is flexible");
 * reskinning it into a fuller conversation/portrait UI later doesn't need to touch how modes
 * are read, stored, or applied.
 */
public class CompanionModeScreen extends Screen {
    private record Option(CompanionMode mode, Component label) {}

    private static final List<Option> OPTIONS = List.of(
            new Option(CompanionMode.FOLLOW, Component.literal("Follow")),
            new Option(CompanionMode.STAY, Component.literal("Stay")),
            new Option(CompanionMode.WANDER, Component.literal("Wander"))
    );

    private static final int BUTTON_WIDTH = 150;
    private static final int BUTTON_HEIGHT = 20;
    private static final int BUTTON_SPACING = 4;

    private final CompanionEntity companion;

    public CompanionModeScreen(CompanionEntity companion) {
        super(Component.literal("Companion"));
        this.companion = companion;
    }

    @Override
    protected void init() {
        super.init();
        int totalHeight = OPTIONS.size() * (BUTTON_HEIGHT + BUTTON_SPACING) - BUTTON_SPACING;
        int startY = (this.height - totalHeight) / 2;
        CompanionMode currentMode = this.companion.getMode();

        for (int i = 0; i < OPTIONS.size(); i++) {
            Option option = OPTIONS.get(i);
            boolean isCurrent = option.mode() == currentMode;
            Component label = isCurrent ? option.label().copy().append(" (current)") : option.label();

            // Deliberately NOT disabled when isCurrent: re-selecting the active mode still sends
            // the packet, which re-runs setMode()'s side effects (e.g. re-syncing isOrderedToSit)
            // and lets a player "kick" a stuck companion back into gear without needing to pick
            // a different mode first.
            Button button = Button.builder(label, b -> this.selectMode(option.mode()))
                    .bounds(this.width / 2 - BUTTON_WIDTH / 2, startY + i * (BUTTON_HEIGHT + BUTTON_SPACING), BUTTON_WIDTH, BUTTON_HEIGHT)
                    .build();
            this.addRenderableWidget(button);
        }
    }

    private void selectMode(CompanionMode mode) {
        PacketDistributor.sendToServer(new SetCompanionModePayload(this.companion.getId(), mode));
        this.onClose();
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        super.render(guiGraphics, mouseX, mouseY, partialTick);
        int totalHeight = OPTIONS.size() * (BUTTON_HEIGHT + BUTTON_SPACING) - BUTTON_SPACING;
        int startY = (this.height - totalHeight) / 2;
        guiGraphics.drawCenteredString(this.font, this.title, this.width / 2, startY - 20, 0xFFFFFF);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    public static void open(CompanionEntity companion) {
        Minecraft.getInstance().setScreen(new CompanionModeScreen(companion));
    }
}
