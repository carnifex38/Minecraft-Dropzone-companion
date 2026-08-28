package com.dorosz.dropzone.client.gui;

import com.dorosz.dropzone.attachment.WorkSiteMarkerData.MiningStrategy;
import com.dorosz.dropzone.network.OpenWorkSiteMarkerPayload;
import com.dorosz.dropzone.network.SetWorkSiteMarkerRulesPayload;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

public final class WorkSiteMarkerScreen extends Screen {
    private static final int ROW_HEIGHT = 22;
    private static final int ROW_GAP = 6;
    private static final int WIDTH = 220;

    private static final int[] BORE_WIDTH_STEPS = {1, 2, 3};
    private static final int[] BORE_HEIGHT_STEPS = {2, 3, 4};
    private static final int[] MAX_DISTANCE_STEPS = {16, 32, 64, 128};

    private final BlockPos pos;
    private MiningStrategy strategy;
    private int boreWidth;
    private int boreHeight;
    private int maxDistance;

    private WorkSiteMarkerScreen(OpenWorkSiteMarkerPayload payload) {
        super(Component.literal("Work Site Marker"));
        this.pos = payload.pos();
        this.strategy = payload.strategy();
        this.boreWidth = payload.boreWidth();
        this.boreHeight = payload.boreHeight();
        this.maxDistance = payload.maxDistance();
    }

    public static void open(OpenWorkSiteMarkerPayload payload) {
        Minecraft.getInstance().setScreen(new WorkSiteMarkerScreen(payload));
    }

    @Override
    protected void init() {
        this.rebuild();
    }

    private void rebuild() {
        this.clearWidgets();
        int x = (this.width - WIDTH) / 2;
        int y = this.height / 2 - 90;

        this.addRenderableWidget(Button.builder(Component.literal("Strategy: " + this.strategy.name()), b -> this.cycleStrategy())
                .bounds(x, y, WIDTH, ROW_HEIGHT).build());
        y += ROW_HEIGHT + ROW_GAP;

        this.addRenderableWidget(Button.builder(Component.literal("Bore Width: " + this.boreWidth), b -> this.cycleBoreWidth())
                .bounds(x, y, WIDTH, ROW_HEIGHT).build());
        y += ROW_HEIGHT + ROW_GAP;

        this.addRenderableWidget(Button.builder(Component.literal("Bore Height: " + this.boreHeight), b -> this.cycleBoreHeight())
                .bounds(x, y, WIDTH, ROW_HEIGHT).build());
        y += ROW_HEIGHT + ROW_GAP;

        this.addRenderableWidget(Button.builder(Component.literal("Max Distance: " + this.maxDistance), b -> this.cycleMaxDistance())
                .bounds(x, y, WIDTH, ROW_HEIGHT).build());
        y += ROW_HEIGHT + ROW_GAP;

        this.addRenderableWidget(Button.builder(Component.literal("Done"), b -> this.onClose())
                .bounds(x, y, WIDTH, ROW_HEIGHT).build());
    }

    private void cycleStrategy() {
        MiningStrategy[] values = MiningStrategy.values();
        this.strategy = values[(this.strategy.ordinal() + 1) % values.length];
        this.sendUpdate();
        this.rebuild();
    }

    private void cycleBoreWidth() {
        this.boreWidth = nextStep(BORE_WIDTH_STEPS, this.boreWidth);
        this.sendUpdate();
        this.rebuild();
    }

    private void cycleBoreHeight() {
        this.boreHeight = nextStep(BORE_HEIGHT_STEPS, this.boreHeight);
        this.sendUpdate();
        this.rebuild();
    }

    private void cycleMaxDistance() {
        this.maxDistance = nextStep(MAX_DISTANCE_STEPS, this.maxDistance);
        this.sendUpdate();
        this.rebuild();
    }

    private static int nextStep(int[] steps, int current) {
        for (int i = 0; i < steps.length; i++) {
            if (steps[i] == current) {
                return steps[(i + 1) % steps.length];
            }
        }
        return steps[0];
    }

    private void sendUpdate() {
        PacketDistributor.sendToServer(
                new SetWorkSiteMarkerRulesPayload(this.pos, this.strategy, this.boreWidth, this.boreHeight, this.maxDistance)
        );
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
