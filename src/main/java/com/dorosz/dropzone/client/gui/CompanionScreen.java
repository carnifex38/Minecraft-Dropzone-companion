package com.dorosz.dropzone.client.gui;

import java.util.List;
import java.util.Optional;
import java.util.function.IntConsumer;

import com.dorosz.dropzone.client.skin.SkinLibrary;
import com.dorosz.dropzone.entity.CombatProfile;
import com.dorosz.dropzone.entity.CombatStance;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionMode;
import com.dorosz.dropzone.entity.HomeDuty;
import com.dorosz.dropzone.entity.TetherDistance;
import com.dorosz.dropzone.network.OpenCompanionInventoryPayload;
import com.dorosz.dropzone.network.ReleaseCompanionPayload;
import com.dorosz.dropzone.network.RequestDismissalPayload;
import com.dorosz.dropzone.network.SetCombatProfilePayload;
import com.dorosz.dropzone.network.SetCombatStancePayload;
import com.dorosz.dropzone.network.SetCompanionModePayload;
import com.dorosz.dropzone.network.SetCompanionNamePayload;
import com.dorosz.dropzone.network.SetCompanionSkinPayload;
import com.dorosz.dropzone.client.debug.HomeRadiusDebugState;
import com.dorosz.dropzone.network.SetHomeDutyPayload;
import com.dorosz.dropzone.network.SetLanternEnabledPayload;
import com.dorosz.dropzone.network.SetHomeRadiusPayload;
import com.dorosz.dropzone.network.SetTetherDistancePayload;
import com.dorosz.dropzone.network.SetWanderRadiusPayload;
import com.dorosz.dropzone.network.StartChestAssignmentPayload;
import com.dorosz.dropzone.network.StartHomeAssignmentPayload;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.network.PacketDistributor;

public class CompanionScreen extends Screen {
    private enum Tab {
        CHAT("Chat"),
        BEHAVIOR("Behavior"),
        INVENTORY("Inventory"),
        HOME_BASE("Home Base"),
        CUSTOMIZE("Customize");

        final Component label;

        Tab(String label) {
            this.label = Component.literal(label);
        }
    }

    private record ModeOption(CompanionMode mode, Component label) {}

    private record StanceOption(CombatStance stance, Component label) {}

    private record ProfileOption(CombatProfile profile, Component label) {}

    private record DutyOption(HomeDuty duty, Component label) {}

    private record TetherDistanceOption(TetherDistance value, Component label) {}

    private static final List<ModeOption> MODE_OPTIONS = List.of(
            new ModeOption(CompanionMode.FOLLOW, Component.literal("Follow")),
            new ModeOption(CompanionMode.STAY, Component.literal("Stay")),
            new ModeOption(CompanionMode.WANDER, Component.literal("Wander"))
    );

    private static final List<StanceOption> STANCE_OPTIONS = List.of(
            new StanceOption(CombatStance.PASSIVE, Component.literal("Passive")),
            new StanceOption(CombatStance.DEFENSIVE, Component.literal("Defensive")),
            new StanceOption(CombatStance.REACTIVE, Component.literal("Reactive")),
            new StanceOption(CombatStance.AGGRESSIVE, Component.literal("Aggressive"))
    );

    private static final List<ProfileOption> PROFILE_OPTIONS = List.of(
            new ProfileOption(CombatProfile.MELEE, Component.literal("Pure Melee")),
            new ProfileOption(CombatProfile.RANGED, Component.literal("Pure Ranged")),
            new ProfileOption(CombatProfile.ADAPTIVE, Component.literal("Adaptive")),
            new ProfileOption(CombatProfile.MELEE_FIRST, Component.literal("Melee-First Hybrid"))
    );

    private static final List<DutyOption> DUTY_OPTIONS = List.of(
            new DutyOption(HomeDuty.DEFEND_HOME, Component.literal("Defend Home")),
            new DutyOption(HomeDuty.CROP_FARMING, Component.literal("Crop Farming")),
            new DutyOption(HomeDuty.ANIMAL_GATHERING, Component.literal("Animal Gathering"))
    );

    private static final List<TetherDistanceOption> TETHER_DISTANCE_OPTIONS = List.of(
            new TetherDistanceOption(TetherDistance.DEFAULT, Component.literal("Default (12 blocks)")),
            new TetherDistanceOption(TetherDistance.LARGE, Component.literal("Large (32 blocks)")),
            new TetherDistanceOption(TetherDistance.MAX, Component.literal("Max (64 blocks)"))
    );

    private static final int TAB_BUTTON_WIDTH = 80;
    private static final int TAB_BUTTON_HEIGHT = 20;
    private static final int TAB_BAR_Y = 20;

    private static final int CONTENT_TOP = TAB_BAR_Y + 30;

    private static final int BUTTON_WIDTH = 150;
    private static final int BUTTON_HEIGHT = 20;
    private static final int BUTTON_SPACING = 4;

    private static final int GROUP_SPACING = 16;

    private static final int HEADER_HEIGHT = 16;

    private static final int COLUMN_GAP = 20;

    private static final int CUSTOMIZE_GAP = 24;
    private static final int CUSTOMIZE_LEFT_WIDTH = 190;
    private static final int CUSTOMIZE_BOTTOM_MARGIN = 20;
    private static final int SEARCH_HEIGHT = 18;
    private static final int REFRESH_BUTTON_WIDTH = 60;

    private static final int CUSTOMIZE_GRID_MIN_HEIGHT = 62;

    private static final int CUSTOMIZE_PREVIEW_MIN_SIZE = 70;
    private static final int CUSTOMIZE_PREVIEW_MAX_SIZE = 220;

    private static final int CUSTOMIZE_NAME_SECTION_HEIGHT = HEADER_HEIGHT + BUTTON_HEIGHT + BUTTON_SPACING + BUTTON_HEIGHT;

    private final CompanionEntity companion;

    private Tab activeTab = Tab.BEHAVIOR;

    private boolean releaseArmed;

    private SkinPickerGrid skinPickerGrid;
    private EditBox renameBox;
    private boolean skinsScanned;

    private float previewRotation;

    public CompanionScreen(CompanionEntity companion) {
        super(Component.literal("Companion"));
        this.companion = companion;
    }

    @Override
    protected void init() {
        this.rebuild();
    }

    private void rebuild() {
        this.clearWidgets();
        this.skinPickerGrid = null;
        this.renameBox = null;
        this.buildTabBar();
        if (this.activeTab == Tab.BEHAVIOR) {
            this.buildBehaviorTab();
        } else if (this.activeTab == Tab.HOME_BASE) {
            this.buildHomeBaseTab();
        } else if (this.activeTab == Tab.CUSTOMIZE) {
            this.buildCustomizeTab();
        }

    }

    private void buildTabBar() {
        Tab[] tabs = Tab.values();
        int totalWidth = tabs.length * TAB_BUTTON_WIDTH;
        int startX = this.width / 2 - totalWidth / 2;

        for (int i = 0; i < tabs.length; i++) {
            Tab tab = tabs[i];
            boolean isActive = tab == this.activeTab;
            Component label = isActive ? tab.label.copy().withStyle(ChatFormatting.UNDERLINE) : tab.label;
            Button button = Button.builder(label, b -> this.selectTab(tab))
                    .bounds(startX + i * TAB_BUTTON_WIDTH, TAB_BAR_Y, TAB_BUTTON_WIDTH, TAB_BUTTON_HEIGHT)
                    .build();

            button.active = !isActive;
            this.addRenderableWidget(button);
        }
    }

    private void selectTab(Tab tab) {
        if (tab == Tab.INVENTORY) {

            PacketDistributor.sendToServer(new OpenCompanionInventoryPayload(this.companion.getId()));
            return;
        }
        this.activeTab = tab;
        this.releaseArmed = false;
        this.rebuild();
    }

    private void buildBehaviorTab() {
        int leftX = this.behaviorColumnX(0);
        int middleX = this.behaviorColumnX(1);
        int rightX = this.behaviorColumnX(2);
        int columnWidth = this.behaviorColumnWidth();
        int modeStartY = CONTENT_TOP + HEADER_HEIGHT;
        int stanceStartY = nextGroupStartY(modeStartY, MODE_OPTIONS.size());

        int profileStartY = modeStartY;
        int tetherStartY = modeStartY;

        int wanderRadiusStartY = nextGroupStartY(profileStartY, PROFILE_OPTIONS.size());

        CompanionMode currentMode = this.companion.getMode();
        for (int i = 0; i < MODE_OPTIONS.size(); i++) {
            ModeOption option = MODE_OPTIONS.get(i);
            boolean isCurrent = option.mode() == currentMode;
            Component label = isCurrent ? option.label().copy().append(" (current)") : option.label();

            Button button = Button.builder(label, b -> this.selectMode(option.mode()))
                    .bounds(leftX, modeStartY + i * (BUTTON_HEIGHT + BUTTON_SPACING), columnWidth, BUTTON_HEIGHT)
                    .build();
            this.addRenderableWidget(button);
        }

        CombatStance currentStance = this.companion.getStance();
        for (int i = 0; i < STANCE_OPTIONS.size(); i++) {
            StanceOption option = STANCE_OPTIONS.get(i);
            boolean isCurrent = option.stance() == currentStance;
            Component label = isCurrent ? option.label().copy().append(" (current)") : option.label();

            Button button = Button.builder(label, b -> this.selectStance(option.stance()))
                    .bounds(leftX, stanceStartY + i * (BUTTON_HEIGHT + BUTTON_SPACING), columnWidth, BUTTON_HEIGHT)
                    .build();
            this.addRenderableWidget(button);
        }

        CombatProfile currentProfile = this.companion.getProfile();
        for (int i = 0; i < PROFILE_OPTIONS.size(); i++) {
            ProfileOption option = PROFILE_OPTIONS.get(i);
            boolean isCurrent = option.profile() == currentProfile;
            Component label = isCurrent ? option.label().copy().append(" (current)") : option.label();

            Button button = Button.builder(label, b -> this.selectProfile(option.profile()))
                    .bounds(middleX, profileStartY + i * (BUTTON_HEIGHT + BUTTON_SPACING), columnWidth, BUTTON_HEIGHT)
                    .build();
            this.addRenderableWidget(button);
        }

        this.addRenderableWidget(new RadiusSlider(
                middleX, wanderRadiusStartY, columnWidth, BUTTON_HEIGHT,
                CompanionEntity.MIN_HOME_RADIUS, CompanionEntity.MAX_HOME_RADIUS,
                this.companion.getWanderRadius(), this::setWanderRadius
        ));

        for (int i = 0; i < TETHER_DISTANCE_OPTIONS.size(); i++) {
            TetherDistanceOption option = TETHER_DISTANCE_OPTIONS.get(i);
            boolean isCurrent = option.value() == this.companion.getTetherDistance();
            Component label = isCurrent ? option.label().copy().append(" (current)") : option.label();

            Button button = Button.builder(label, b -> this.selectTetherDistance(option.value()))
                    .bounds(rightX, tetherStartY + i * (BUTTON_HEIGHT + BUTTON_SPACING), columnWidth, BUTTON_HEIGHT)
                    .build();
            this.addRenderableWidget(button);
        }

        int releaseStartY = nextGroupStartY(tetherStartY, TETHER_DISTANCE_OPTIONS.size());
        Component releaseLabel = Component.literal(this.releaseArmed ? "Click again to confirm!" : "Release Companion");
        Button releaseButton = Button.builder(releaseLabel, b -> this.releaseCompanion())
                .bounds(rightX, releaseStartY, columnWidth, BUTTON_HEIGHT)
                .build();
        this.addRenderableWidget(releaseButton);

        boolean lanternEnabled = this.companion.isLanternEnabled();
        Component lanternLabel = Component.literal("Use Lantern: " + (lanternEnabled ? "ON" : "OFF"));
        Button lanternButton = Button.builder(lanternLabel, b -> this.toggleLantern(!lanternEnabled))
                .bounds(rightX, releaseStartY + BUTTON_HEIGHT + BUTTON_SPACING, columnWidth, BUTTON_HEIGHT)
                .build();
        this.addRenderableWidget(lanternButton);
    }

    private void toggleLantern(boolean enabled) {
        this.companion.setLanternEnabled(enabled);
        PacketDistributor.sendToServer(new SetLanternEnabledPayload(this.companion.getId(), enabled));
        this.rebuild();
    }

    private void releaseCompanion() {
        if (!this.releaseArmed) {
            this.releaseArmed = true;
            this.rebuild();
            return;
        }
        PacketDistributor.sendToServer(new ReleaseCompanionPayload(this.companion.getId()));
        this.onClose();
    }

    private void buildHomeBaseTab() {
        int leftX = this.leftColumnX();
        int rightX = this.rightColumnX();
        int homeStartY = CONTENT_TOP + HEADER_HEIGHT;
        int chestStartY = nextGroupStartY(homeStartY, 1);
        int radiusStartY = nextGroupStartY(chestStartY, 1);
        int showRadiusStartY = nextGroupStartY(radiusStartY, 1);
        int dutiesStartY = CONTENT_TOP + HEADER_HEIGHT;
        int dismissStartY = nextGroupStartY(dutiesStartY, DUTY_OPTIONS.size());

        Button setHomeButton = Button.builder(Component.literal("Set Home"), b -> this.setHome())
                .bounds(leftX, homeStartY, BUTTON_WIDTH, BUTTON_HEIGHT)
                .build();
        this.addRenderableWidget(setHomeButton);

        Button assignChestButton = Button.builder(Component.literal("Assign Base Chest"), b -> this.assignChest())
                .bounds(leftX, chestStartY, BUTTON_WIDTH, BUTTON_HEIGHT)
                .build();
        this.addRenderableWidget(assignChestButton);

        this.addRenderableWidget(new RadiusSlider(
                leftX, radiusStartY, BUTTON_WIDTH, BUTTON_HEIGHT,
                CompanionEntity.MIN_HOME_RADIUS, CompanionEntity.MAX_HOME_RADIUS,
                this.companion.getHomeRadius(), this::setRadius
        ));

        boolean showingRadius = HomeRadiusDebugState.isVisible(this.companion.getId());
        Button showRadiusButton = Button.builder(
                Component.literal("Show Home Radius: " + (showingRadius ? "ON" : "OFF")), b -> this.toggleRadiusVisibility()
        ).bounds(leftX, showRadiusStartY, BUTTON_WIDTH, BUTTON_HEIGHT).build();
        this.addRenderableWidget(showRadiusButton);

        for (int i = 0; i < DUTY_OPTIONS.size(); i++) {
            DutyOption option = DUTY_OPTIONS.get(i);
            boolean enabled = this.companion.isDutyEnabled(option.duty());
            Component label = option.label().copy().append(enabled ? ": ON" : ": OFF");
            Button button = Button.builder(label, b -> this.toggleDuty(option.duty(), !enabled))
                    .bounds(rightX, dutiesStartY + i * (BUTTON_HEIGHT + BUTTON_SPACING), BUTTON_WIDTH, BUTTON_HEIGHT)
                    .build();
            this.addRenderableWidget(button);
        }

        boolean hasHome = this.companion.getHomePos().isPresent();
        Button returnHomeButton = Button.builder(Component.literal("Return to Home"), b -> this.returnHome())
                .bounds(rightX, dismissStartY, BUTTON_WIDTH, BUTTON_HEIGHT)
                .build();
        returnHomeButton.active = hasHome;
        this.addRenderableWidget(returnHomeButton);
    }

    private void buildCustomizeTab() {
        if (!this.skinsScanned) {
            SkinLibrary.scan();
            this.skinsScanned = true;
        }

        int top = CONTENT_TOP + HEADER_HEIGHT;
        int leftX = this.width / 2 - CUSTOMIZE_GAP / 2 - CUSTOMIZE_LEFT_WIDTH;
        int rightX = this.width / 2 + CUSTOMIZE_GAP / 2;
        int searchWidth = CUSTOMIZE_LEFT_WIDTH - REFRESH_BUTTON_WIDTH - BUTTON_SPACING;

        EditBox searchBox = new EditBox(this.font, leftX, top, searchWidth, SEARCH_HEIGHT, Component.literal("Search"));
        searchBox.setMaxLength(64);
        searchBox.setHint(Component.literal("Search skins..."));

        searchBox.setResponder(query -> {
            if (this.skinPickerGrid != null) {
                this.skinPickerGrid.setFilter(query);
            }
        });
        this.addRenderableWidget(searchBox);

        Button refreshButton = Button.builder(Component.literal("Refresh"), b -> this.refreshSkins())
                .bounds(leftX + searchWidth + BUTTON_SPACING, top, REFRESH_BUTTON_WIDTH, SEARCH_HEIGHT)
                .build();
        this.addRenderableWidget(refreshButton);

        int gridTop = top + SEARCH_HEIGHT + BUTTON_SPACING;
        int gridBottom = this.height - CUSTOMIZE_BOTTOM_MARGIN;
        this.skinPickerGrid = new SkinPickerGrid(
                leftX, gridTop, CUSTOMIZE_LEFT_WIDTH, Math.max(CUSTOMIZE_GRID_MIN_HEIGHT, gridBottom - gridTop),
                this.companion::getSkinId, this::pickSkin
        );
        this.addRenderableWidget(this.skinPickerGrid);

        int renameLabelY = top + this.customizePreviewSize() + GROUP_SPACING;
        this.renameBox = new EditBox(this.font, rightX, renameLabelY + HEADER_HEIGHT, BUTTON_WIDTH, BUTTON_HEIGHT, Component.literal("Name"));
        this.renameBox.setMaxLength(CompanionEntity.MAX_NAME_LENGTH);
        Component existingName = this.companion.getCustomName();
        this.renameBox.setValue(existingName != null ? existingName.getString() : "");
        this.renameBox.setHint(Component.literal("Companion name"));
        this.addRenderableWidget(this.renameBox);

        Button renameButton = Button.builder(Component.literal("Rename"), b -> this.renameCompanion())
                .bounds(rightX, renameLabelY + HEADER_HEIGHT + BUTTON_HEIGHT + BUTTON_SPACING, BUTTON_WIDTH, BUTTON_HEIGHT)
                .build();
        this.addRenderableWidget(renameButton);
    }

    private void pickSkin(String skinId) {
        this.companion.setSkinId(skinId);
        PacketDistributor.sendToServer(new SetCompanionSkinPayload(this.companion.getId(), skinId));
    }

    private void renameCompanion() {
        String name = this.renameBox.getValue().trim();
        this.companion.setCustomName(name.isEmpty() ? null : Component.literal(name));
        this.companion.setCustomNameVisible(!name.isEmpty());
        PacketDistributor.sendToServer(new SetCompanionNamePayload(this.companion.getId(), name));
    }

    private void refreshSkins() {
        SkinLibrary.scan();
    }

    private static Component positionStatus(String label, Optional<BlockPos> pos) {
        if (pos.isEmpty()) {
            return Component.literal(label + ": not set");
        }
        BlockPos p = pos.get();
        return Component.literal(label + ": " + p.getX() + ", " + p.getY() + ", " + p.getZ());
    }

    private static int groupHeight(int optionCount) {
        return HEADER_HEIGHT + optionCount * (BUTTON_HEIGHT + BUTTON_SPACING) - BUTTON_SPACING;
    }

    private static int nextGroupStartY(int previousGroupStartY, int previousGroupOptionCount) {
        return previousGroupStartY + (groupHeight(previousGroupOptionCount) - HEADER_HEIGHT) + GROUP_SPACING + HEADER_HEIGHT;
    }

    private int leftColumnX() {
        return this.width / 2 - COLUMN_GAP / 2 - BUTTON_WIDTH;
    }

    private int rightColumnX() {
        return this.width / 2 + COLUMN_GAP / 2;
    }

    private static final int BEHAVIOR_COLUMN_MIN_WIDTH = 110;

    private static final int BEHAVIOR_SIDE_MARGIN = 10;

    private static final int BEHAVIOR_MIN_GAP = 8;

    private int behaviorColumnWidth() {
        int available = this.width - 2 * BEHAVIOR_SIDE_MARGIN - 2 * BEHAVIOR_MIN_GAP;
        return Mth.clamp(available / 3, BEHAVIOR_COLUMN_MIN_WIDTH, BUTTON_WIDTH);
    }

    private int behaviorColumnGap() {
        int columnWidth = this.behaviorColumnWidth();
        int available = this.width - 2 * BEHAVIOR_SIDE_MARGIN - 3 * columnWidth;
        return Mth.clamp(available / 2, BEHAVIOR_MIN_GAP, COLUMN_GAP);
    }

    private int behaviorColumnX(int index) {
        int columnWidth = this.behaviorColumnWidth();
        int gap = this.behaviorColumnGap();
        int totalWidth = 3 * columnWidth + 2 * gap;
        int startX = this.width / 2 - totalWidth / 2;
        return startX + index * (columnWidth + gap);
    }

    private int customizePreviewSize() {
        int top = CONTENT_TOP + HEADER_HEIGHT;
        int available = this.height - CUSTOMIZE_BOTTOM_MARGIN - top - GROUP_SPACING - CUSTOMIZE_NAME_SECTION_HEIGHT;
        return Mth.clamp(available, CUSTOMIZE_PREVIEW_MIN_SIZE, CUSTOMIZE_PREVIEW_MAX_SIZE);
    }

    private void selectMode(CompanionMode mode) {
        this.companion.setMode(mode);
        PacketDistributor.sendToServer(new SetCompanionModePayload(this.companion.getId(), mode));

        this.rebuild();
    }

    private void selectStance(CombatStance stance) {
        this.companion.setStance(stance);
        PacketDistributor.sendToServer(new SetCombatStancePayload(this.companion.getId(), stance));
        this.rebuild();
    }

    private void selectProfile(CombatProfile profile) {
        this.companion.setProfile(profile);
        PacketDistributor.sendToServer(new SetCombatProfilePayload(this.companion.getId(), profile));
        this.rebuild();
    }

    private void selectTetherDistance(TetherDistance tetherDistance) {
        this.companion.setTetherDistance(tetherDistance);
        PacketDistributor.sendToServer(new SetTetherDistancePayload(this.companion.getId(), tetherDistance));
        this.rebuild();
    }

    private void setWanderRadius(int radius) {
        this.companion.setWanderRadius(radius);
        PacketDistributor.sendToServer(new SetWanderRadiusPayload(this.companion.getId(), radius));
    }

    private void setHome() {
        PacketDistributor.sendToServer(new StartHomeAssignmentPayload(this.companion.getId()));
        this.onClose();
    }

    private void assignChest() {
        PacketDistributor.sendToServer(new StartChestAssignmentPayload(this.companion.getId()));

        this.onClose();
    }

    private void setRadius(int radius) {
        this.companion.setHomeRadius(radius);
        PacketDistributor.sendToServer(new SetHomeRadiusPayload(this.companion.getId(), radius));
    }

    private void toggleDuty(HomeDuty duty, boolean enabled) {
        this.companion.setDutyEnabled(duty, enabled);
        PacketDistributor.sendToServer(new SetHomeDutyPayload(this.companion.getId(), duty, enabled));
        this.rebuild();
    }

    private void toggleRadiusVisibility() {
        HomeRadiusDebugState.toggle(this.companion.getId());
        this.rebuild();
    }

    private void returnHome() {
        PacketDistributor.sendToServer(new RequestDismissalPayload(this.companion.getId()));
        this.onClose();
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        super.render(guiGraphics, mouseX, mouseY, partialTick);
        guiGraphics.drawCenteredString(this.font, this.title, this.width / 2, TAB_BAR_Y - 16, 0xFFFFFF);

        if (this.activeTab == Tab.BEHAVIOR) {
            int columnWidth = this.behaviorColumnWidth();
            int leftCenterX = this.behaviorColumnX(0) + columnWidth / 2;
            int middleCenterX = this.behaviorColumnX(1) + columnWidth / 2;
            int rightCenterX = this.behaviorColumnX(2) + columnWidth / 2;
            int modeStartY = CONTENT_TOP + HEADER_HEIGHT;
            int stanceStartY = nextGroupStartY(modeStartY, MODE_OPTIONS.size());
            int profileStartY = modeStartY;
            int tetherStartY = modeStartY;

            int wanderRadiusStartY = nextGroupStartY(profileStartY, PROFILE_OPTIONS.size());

            Component modeHeader = this.companion.getMode() == CompanionMode.HOME
                    ? Component.literal("Mode (Home - stationed at base)")
                    : Component.literal("Mode");
            guiGraphics.drawCenteredString(this.font, modeHeader, leftCenterX, modeStartY - HEADER_HEIGHT, 0xFFFFFF);
            guiGraphics.drawCenteredString(this.font, Component.literal("Stance"), leftCenterX, stanceStartY - HEADER_HEIGHT, 0xFFFFFF);
            guiGraphics.drawCenteredString(this.font, Component.literal("Profile"), middleCenterX, profileStartY - HEADER_HEIGHT, 0xFFFFFF);
            guiGraphics.drawCenteredString(this.font, Component.literal("Wander Radius"), middleCenterX, wanderRadiusStartY - HEADER_HEIGHT, 0xFFFFFF);
            guiGraphics.drawCenteredString(this.font, Component.literal("Tether Distance"), rightCenterX, tetherStartY - HEADER_HEIGHT, 0xFFFFFF);
        } else if (this.activeTab == Tab.HOME_BASE) {
            int leftCenterX = this.leftColumnX() + BUTTON_WIDTH / 2;
            int rightCenterX = this.rightColumnX() + BUTTON_WIDTH / 2;
            int homeStartY = CONTENT_TOP + HEADER_HEIGHT;
            int chestStartY = nextGroupStartY(homeStartY, 1);
            int radiusStartY = nextGroupStartY(chestStartY, 1);
            int dutiesStartY = CONTENT_TOP + HEADER_HEIGHT;
            guiGraphics.drawCenteredString(
                    this.font, positionStatus("Home", this.companion.getHomePos()), leftCenterX, homeStartY - HEADER_HEIGHT, 0xFFFFFF
            );
            guiGraphics.drawCenteredString(
                    this.font, positionStatus("Base Chest", this.companion.getHomeChestPos()), leftCenterX, chestStartY - HEADER_HEIGHT, 0xFFFFFF
            );
            guiGraphics.drawCenteredString(this.font, Component.literal("Home Radius"), leftCenterX, radiusStartY - HEADER_HEIGHT, 0xFFFFFF);
            guiGraphics.drawCenteredString(this.font, Component.literal("Duties"), rightCenterX, dutiesStartY - HEADER_HEIGHT, 0xFFFFFF);
        } else if (this.activeTab == Tab.CUSTOMIZE) {
            int top = CONTENT_TOP + HEADER_HEIGHT;
            int leftX = this.width / 2 - CUSTOMIZE_GAP / 2 - CUSTOMIZE_LEFT_WIDTH;
            int rightX = this.width / 2 + CUSTOMIZE_GAP / 2;

            guiGraphics.drawCenteredString(this.font, Component.literal("Skins"), leftX + CUSTOMIZE_LEFT_WIDTH / 2, CONTENT_TOP, 0xFFFFFF);

            int previewSize = this.customizePreviewSize();
            int previewX2 = rightX + previewSize;
            int previewY2 = top + previewSize;
            guiGraphics.fill(rightX - 1, top - 1, previewX2 + 1, previewY2 + 1, 0xFF555555);
            guiGraphics.fill(rightX, top, previewX2, previewY2, 0xFF1E1E1E);
            this.previewRotation = (this.previewRotation + 0.5F) % 360.0F;
            EntityPreviewRenderer.renderRotating(
                    guiGraphics, rightX, top, previewX2, previewY2, 0.0F, this.previewRotation, this.companion
            );

            guiGraphics.drawCenteredString(
                    this.font, Component.literal("Name"), rightX + BUTTON_WIDTH / 2, top + previewSize + GROUP_SPACING, 0xFFFFFF
            );
        } else {
            guiGraphics.drawCenteredString(this.font, Component.literal("Coming soon"), this.width / 2, CONTENT_TOP + 20, 0xAAAAAA);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    public static void open(CompanionEntity companion) {
        Minecraft.getInstance().setScreen(new CompanionScreen(companion));
    }

    private static class RadiusSlider extends AbstractSliderButton {
        private final int minRadius;
        private final int radiusSpan;
        private final IntConsumer onChange;

        RadiusSlider(int x, int y, int width, int height, int minRadius, int maxRadius, int initialRadius, IntConsumer onChange) {
            super(x, y, width, height, Component.empty(), toSliderValue(minRadius, maxRadius, initialRadius));
            this.minRadius = minRadius;
            this.radiusSpan = maxRadius - minRadius;
            this.onChange = onChange;
            this.updateMessage();
        }

        private static double toSliderValue(int minRadius, int maxRadius, int radius) {
            int clamped = Mth.clamp(radius, minRadius, maxRadius);
            return (double) (clamped - minRadius) / (maxRadius - minRadius);
        }

        private int currentRadius() {
            return this.minRadius + (int) Math.round(this.value * this.radiusSpan);
        }

        @Override
        protected void updateMessage() {
            this.setMessage(Component.literal("Radius: " + this.currentRadius() + " blocks"));
        }

        @Override
        protected void applyValue() {
            this.onChange.accept(this.currentRadius());
        }
    }
}
