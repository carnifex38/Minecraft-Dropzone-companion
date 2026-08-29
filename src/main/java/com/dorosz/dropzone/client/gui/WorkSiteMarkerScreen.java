package com.dorosz.dropzone.client.gui;

import java.util.function.Consumer;

import com.dorosz.dropzone.attachment.WorkSiteMarkerData;
import com.dorosz.dropzone.attachment.WorkSiteMarkerData.MiningStrategy;
import com.dorosz.dropzone.client.debug.MiningPatternPreviewState;
import com.dorosz.dropzone.network.OpenWorkSiteMarkerPayload;
import com.dorosz.dropzone.network.SetWorkSiteMarkerRulesPayload;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

public final class WorkSiteMarkerScreen extends Screen {
    private static final int ROW_HEIGHT = 22;
    private static final int ROW_GAP = 6;
    private static final int WIDTH = 220;

    // Caving exists in MiningStrategy for future work but MiningJobBehavior has no distinct implementation for
    // it yet - it silently runs Strip-mining logic for anything that isn't Branch/Quarry. Until that changes,
    // only offer the strategies that actually behave the way their name says.
    private static final MiningStrategy[] IMPLEMENTED_STRATEGIES = {MiningStrategy.STRIP, MiningStrategy.BRANCH, MiningStrategy.QUARRY};

    private static final int[] BORE_WIDTH_STEPS = {1, 2, 3};
    private static final int[] BORE_HEIGHT_STEPS = {2, 3, 4};
    private static final int[] TOTAL_BRANCHES_STEPS = {1, 2, 3, 4, 6, 8};
    private static final int[] BRANCH_FLOORS_STEPS = {1, 2, 3, 4};
    private static final int LABEL_WIDTH = 96;

    private final BlockPos pos;
    private MiningStrategy strategy;
    private int boreWidth;
    private int boreHeight;
    private int maxDistance;
    private boolean invertDirection;
    private int totalBranches;
    private int branchFloors;
    private int branchLength;
    private int quarryDepth;
    private boolean previewArmed;

    private WorkSiteMarkerScreen(OpenWorkSiteMarkerPayload payload) {
        super(Component.literal("Work Site Marker"));
        this.pos = payload.pos();
        this.strategy = payload.strategy();
        this.boreWidth = payload.boreWidth();
        this.boreHeight = payload.boreHeight();
        this.maxDistance = payload.maxDistance();
        this.invertDirection = payload.invertDirection();
        this.totalBranches = payload.totalBranches();
        this.branchFloors = payload.branchFloors();
        this.branchLength = payload.branchLength();
        this.quarryDepth = payload.quarryDepth();
        this.previewArmed = MiningPatternPreviewState.isActiveFor(this.pos);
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
        int y = this.height / 2 - 110;

        this.addRenderableWidget(Button.builder(Component.literal("Strategy: " + this.strategy.name()), b -> this.cycleStrategy())
                .bounds(x, y, WIDTH, ROW_HEIGHT).build());
        y += ROW_HEIGHT + ROW_GAP;

        boolean isQuarry = this.strategy == MiningStrategy.QUARRY;
        this.addRenderableWidget(Button.builder(
                Component.literal((isQuarry ? "Width: " : "Bore Width: ") + this.boreWidth), b -> this.cycleBoreWidth()
        ).bounds(x, y, WIDTH, ROW_HEIGHT).build());
        y += ROW_HEIGHT + ROW_GAP;

        // Bore Height has no effect on a Quarry - its layers are always exactly 1 block tall, an open pit rather
        // than a tunnel with headroom - so it is hidden rather than shown doing nothing.
        if (!isQuarry) {
            this.addRenderableWidget(Button.builder(Component.literal("Bore Height: " + this.boreHeight), b -> this.cycleBoreHeight())
                    .bounds(x, y, WIDTH, ROW_HEIGHT).build());
            y += ROW_HEIGHT + ROW_GAP;
        }

        y = this.addLengthField(x, y, isQuarry ? "Length:" : "Max Distance:", this.maxDistance, this::onMaxDistanceChanged);

        this.addRenderableWidget(Button.builder(
                Component.literal("Direction: " + (this.invertDirection ? "Inverted" : "Normal")), b -> this.toggleDirection()
        ).bounds(x, y, WIDTH, ROW_HEIGHT).build());
        y += ROW_HEIGHT + ROW_GAP;

        if (this.strategy == MiningStrategy.BRANCH) {
            this.addRenderableWidget(
                    Button.builder(Component.literal("Total Branches: " + this.totalBranches), b -> this.cycleTotalBranches())
                            .bounds(x, y, WIDTH, ROW_HEIGHT).build()
            );
            y += ROW_HEIGHT + ROW_GAP;

            this.addRenderableWidget(Button.builder(Component.literal("Floors: " + this.branchFloors), b -> this.cycleBranchFloors())
                    .bounds(x, y, WIDTH, ROW_HEIGHT).build());
            y += ROW_HEIGHT + ROW_GAP;

            y = this.addLengthField(x, y, "Branch Length:", this.branchLength, this::onBranchLengthChanged);
        }

        if (isQuarry) {
            y = this.addLengthField(x, y, "Depth:", this.quarryDepth, this::onQuarryDepthChanged);
        }

        this.addRenderableWidget(Button.builder(Component.literal(this.previewLabel()), b -> this.togglePreview())
                .bounds(x, y, WIDTH, ROW_HEIGHT).build());
        y += ROW_HEIGHT + ROW_GAP;

        this.addRenderableWidget(Button.builder(Component.literal("Done"), b -> this.onClose())
                .bounds(x, y, WIDTH, ROW_HEIGHT).build());
    }

    private int addLengthField(int x, int y, String label, int value, Consumer<String> onChange) {
        this.addRenderableWidget(new Label(x, y + (ROW_HEIGHT - 8) / 2, LABEL_WIDTH, Component.literal(label)));
        EditBox box = new EditBox(this.font, x + LABEL_WIDTH, y, WIDTH - LABEL_WIDTH, ROW_HEIGHT, Component.literal(label));
        box.setFilter(s -> s.isEmpty() || s.chars().allMatch(Character::isDigit));
        box.setMaxLength(9);
        box.setValue(Integer.toString(value));
        box.setResponder(onChange);
        this.addRenderableWidget(box);
        return y + ROW_HEIGHT + ROW_GAP;
    }

    private void onMaxDistanceChanged(String text) {
        try {
            int value = Integer.parseInt(text.trim());
            if (value > 0) {
                this.maxDistance = value;
                this.sendUpdate();
                this.syncPreview();
            }
        } catch (NumberFormatException ignored) {
            // leave the last valid value in place while the player is still typing or has cleared the field
        }
    }

    private void onBranchLengthChanged(String text) {
        try {
            int value = Integer.parseInt(text.trim());
            if (value > 0) {
                this.branchLength = value;
                this.sendUpdate();
                this.syncPreview();
            }
        } catch (NumberFormatException ignored) {
            // leave the last valid value in place while the player is still typing or has cleared the field
        }
    }

    private void onQuarryDepthChanged(String text) {
        try {
            int value = Integer.parseInt(text.trim());
            if (value > 0) {
                this.quarryDepth = value;
                this.sendUpdate();
                this.syncPreview();
            }
        } catch (NumberFormatException ignored) {
            // leave the last valid value in place while the player is still typing or has cleared the field
        }
    }

    private boolean previewSupported() {
        for (MiningStrategy implemented : IMPLEMENTED_STRATEGIES) {
            if (implemented == this.strategy) {
                return true;
            }
        }
        return false;
    }

    private String previewLabel() {
        if (!this.previewSupported()) {
            return "Preview Pattern: unavailable (Strip/Branch/Quarry only)";
        }
        return "Preview Pattern: " + (this.previewArmed ? "ON" : "OFF");
    }

    private void togglePreview() {
        if (!this.previewSupported()) {
            return;
        }
        this.previewArmed = !this.previewArmed;
        this.syncPreview();
        this.rebuild();
    }

    private void syncPreview() {
        if (this.previewArmed && this.previewSupported()) {
            MiningPatternPreviewState.set(this.pos, this.currentRules());
        } else {
            MiningPatternPreviewState.clear();
        }
    }

    private WorkSiteMarkerData.MiningRules currentRules() {
        return new WorkSiteMarkerData.MiningRules(
                this.strategy, this.boreWidth, this.boreHeight, this.maxDistance, this.invertDirection,
                this.totalBranches, this.branchFloors, this.branchLength, this.quarryDepth
        );
    }

    private void toggleDirection() {
        this.invertDirection = !this.invertDirection;
        this.sendUpdate();
        this.syncPreview();
        this.rebuild();
    }

    private void cycleStrategy() {
        int currentIndex = -1;
        for (int i = 0; i < IMPLEMENTED_STRATEGIES.length; i++) {
            if (IMPLEMENTED_STRATEGIES[i] == this.strategy) {
                currentIndex = i;
                break;
            }
        }
        // currentIndex stays -1 for a marker saved with an unimplemented strategy from before this gate existed;
        // (-1 + 1) % length wraps to index 0, moving it onto the first real strategy instead of getting stuck.
        this.strategy = IMPLEMENTED_STRATEGIES[(currentIndex + 1) % IMPLEMENTED_STRATEGIES.length];
        this.sendUpdate();
        this.syncPreview();
        this.rebuild();
    }

    private void cycleBoreWidth() {
        this.boreWidth = nextStep(BORE_WIDTH_STEPS, this.boreWidth);
        this.sendUpdate();
        this.syncPreview();
        this.rebuild();
    }

    private void cycleBoreHeight() {
        this.boreHeight = nextStep(BORE_HEIGHT_STEPS, this.boreHeight);
        this.sendUpdate();
        this.syncPreview();
        this.rebuild();
    }

    private void cycleTotalBranches() {
        this.totalBranches = nextStep(TOTAL_BRANCHES_STEPS, this.totalBranches);
        this.sendUpdate();
        this.syncPreview();
        this.rebuild();
    }

    private void cycleBranchFloors() {
        this.branchFloors = nextStep(BRANCH_FLOORS_STEPS, this.branchFloors);
        this.sendUpdate();
        this.syncPreview();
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
                new SetWorkSiteMarkerRulesPayload(
                        this.pos, this.strategy, this.boreWidth, this.boreHeight, this.maxDistance, this.invertDirection,
                        this.totalBranches, this.branchFloors, this.branchLength, this.quarryDepth
                )
        );
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private static final class Label extends AbstractWidget {
        Label(int x, int y, int w, Component text) {
            super(x, y, w, 10, text);
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            g.drawString(Minecraft.getInstance().font, this.getMessage(), this.getX(), this.getY(), 0xFFFFFF, false);
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            return false;
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput narrationElementOutput) {
            narrationElementOutput.add(NarratedElementType.TITLE, this.getMessage());
        }
    }
}
