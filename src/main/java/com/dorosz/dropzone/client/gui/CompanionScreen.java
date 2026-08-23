package com.dorosz.dropzone.client.gui;

import java.util.List;
import java.util.Optional;
import java.util.function.IntConsumer;

import com.dorosz.dropzone.entity.CombatProfile;
import com.dorosz.dropzone.entity.CombatStance;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionMode;
import com.dorosz.dropzone.entity.HomeDuty;
import com.dorosz.dropzone.network.OpenCompanionInventoryPayload;
import com.dorosz.dropzone.network.RequestDismissalPayload;
import com.dorosz.dropzone.network.SetCombatProfilePayload;
import com.dorosz.dropzone.network.SetCombatStancePayload;
import com.dorosz.dropzone.network.SetCompanionModePayload;
import com.dorosz.dropzone.client.debug.HomeRadiusDebugState;
import com.dorosz.dropzone.network.SetHomeDutyPayload;
import com.dorosz.dropzone.network.SetHomeRadiusPayload;
import com.dorosz.dropzone.network.StartChestAssignmentPayload;
import com.dorosz.dropzone.network.StartHomeAssignmentPayload;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The top-level interaction "dialogue" for a tamed companion - a small tab bar (Chat / Behavior
 * / Inventory / Home Base) with per-tab content below it. Replaces the old CompanionModeScreen,
 * which was just the Behavior tab's content with no tab bar around it at all - as the number of
 * things a player can do with a companion grows (chat/dialogue, a real inventory, a home base),
 * a flat button list doesn't scale, so this exists ahead of actually needing it.
 *
 * BEHAVIOR (mode + stance selection), INVENTORY (opens the real drag-and-drop equipment screen,
 * CompanionInventoryScreen - a genuine vanilla container menu, not a pane within this screen),
 * and HOME_BASE (M1 of the Home Base &amp; Companion Management System - see buildHomeBaseTab()'s
 * own doc comment) are wired up. CHAT is still a deliberately unassigned placeholder tab - Peter
 * asked for the structure to exist before there's content for it. Adding real content later is
 * "replace the placeholder branch in rebuild()/render() with real widgets," not a screen
 * rewrite - same flexible-skeleton spirit the original mode-only screen documented for itself.
 */
public class CompanionScreen extends Screen {
    private enum Tab {
        CHAT("Chat"),
        BEHAVIOR("Behavior"),
        INVENTORY("Inventory"),
        HOME_BASE("Home Base");

        final Component label;

        Tab(String label) {
            this.label = Component.literal(label);
        }
    }

    private record ModeOption(CompanionMode mode, Component label) {}

    private record StanceOption(CombatStance stance, Component label) {}

    private record ProfileOption(CombatProfile profile, Component label) {}

    private record DutyOption(HomeDuty duty, Component label) {}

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

    private static final int TAB_BUTTON_WIDTH = 80;
    private static final int TAB_BUTTON_HEIGHT = 20;
    private static final int TAB_BAR_Y = 20;
    /** Where per-tab content starts, below the title + tab bar. */
    private static final int CONTENT_TOP = TAB_BAR_Y + 30;

    private static final int BUTTON_WIDTH = 150;
    private static final int BUTTON_HEIGHT = 20;
    private static final int BUTTON_SPACING = 4;
    /** Extra vertical gap between the mode group and the stance group, so the two groups read
     *  as visually distinct sections rather than one long list. */
    private static final int GROUP_SPACING = 16;
    /** Vertical room reserved above each group for its header label. */
    private static final int HEADER_HEIGHT = 16;
    /** Horizontal gap between the left column (Mode+Stance, stacked) and the right column
     *  (Profile). Mode+Stance stacked already fill the screen's vertical room on their own
     *  (confirmed - Peter reported Profile wasn't visible/reachable when it was stacked as a
     *  third group below Stance, off the bottom of the screen), so Profile gets its own column
     *  instead of a third stacked tier - top-aligned with Mode rather than pushed further down. */
    private static final int COLUMN_GAP = 20;

    private final CompanionEntity companion;
    /** BEHAVIOR is the only functional tab right now, so it opens there directly. */
    private Tab activeTab = Tab.BEHAVIOR;

    public CompanionScreen(CompanionEntity companion) {
        super(Component.literal("Companion"));
        this.companion = companion;
    }

    @Override
    protected void init() {
        this.rebuild();
    }

    /** Re-lays-out every widget from scratch for the current tab/state - called on open, on
     *  tab switch, and after picking a mode/stance so the "(current)" label updates live. */
    private void rebuild() {
        this.clearWidgets();
        this.buildTabBar();
        if (this.activeTab == Tab.BEHAVIOR) {
            this.buildBehaviorTab();
        } else if (this.activeTab == Tab.HOME_BASE) {
            this.buildHomeBaseTab();
        }
        // CHAT/INVENTORY: no widgets yet, just the "Coming soon" text drawn in render() below.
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
            // The active tab's own button doesn't need to be clickable (re-selecting it would
            // be a no-op rebuild anyway) - greying it out makes which tab is open unambiguous
            // at a glance, on top of the underline.
            button.active = !isActive;
            this.addRenderableWidget(button);
        }
    }

    private void selectTab(Tab tab) {
        if (tab == Tab.INVENTORY) {
            // Real container menu, not a pane switch - opening it is server-authoritative (see
            // Dropzone's OpenCompanionInventoryPayload handler), and the server's response
            // (ClientboundOpenScreenPacket, handled by vanilla's own MenuScreens machinery)
            // will replace this screen with CompanionInventoryScreen directly - matching how
            // right-clicking a horse jumps straight into its own inventory screen, no
            // intermediate step. Deliberately doesn't touch activeTab/rebuild() here since
            // this screen is about to be torn down anyway.
            PacketDistributor.sendToServer(new OpenCompanionInventoryPayload(this.companion.getId()));
            return;
        }
        this.activeTab = tab;
        this.rebuild();
    }

    private void buildBehaviorTab() {
        int leftX = this.leftColumnX();
        int rightX = this.rightColumnX();
        int modeStartY = CONTENT_TOP + HEADER_HEIGHT;
        int stanceStartY = nextGroupStartY(modeStartY, MODE_OPTIONS.size());
        // Top-aligned with Mode, not stacked below Stance - see COLUMN_GAP's own doc comment.
        int profileStartY = modeStartY;

        CompanionMode currentMode = this.companion.getMode();
        for (int i = 0; i < MODE_OPTIONS.size(); i++) {
            ModeOption option = MODE_OPTIONS.get(i);
            boolean isCurrent = option.mode() == currentMode;
            Component label = isCurrent ? option.label().copy().append(" (current)") : option.label();

            // Deliberately NOT disabled when isCurrent: re-selecting the active mode still sends
            // the packet, which re-runs setMode()'s side effects (e.g. re-syncing isOrderedToSit)
            // and lets a player "kick" a stuck companion back into gear without needing to pick
            // a different mode first. Same reasoning applies to the stance/profile buttons below.
            Button button = Button.builder(label, b -> this.selectMode(option.mode()))
                    .bounds(leftX, modeStartY + i * (BUTTON_HEIGHT + BUTTON_SPACING), BUTTON_WIDTH, BUTTON_HEIGHT)
                    .build();
            this.addRenderableWidget(button);
        }

        CombatStance currentStance = this.companion.getStance();
        for (int i = 0; i < STANCE_OPTIONS.size(); i++) {
            StanceOption option = STANCE_OPTIONS.get(i);
            boolean isCurrent = option.stance() == currentStance;
            Component label = isCurrent ? option.label().copy().append(" (current)") : option.label();

            Button button = Button.builder(label, b -> this.selectStance(option.stance()))
                    .bounds(leftX, stanceStartY + i * (BUTTON_HEIGHT + BUTTON_SPACING), BUTTON_WIDTH, BUTTON_HEIGHT)
                    .build();
            this.addRenderableWidget(button);
        }

        CombatProfile currentProfile = this.companion.getProfile();
        for (int i = 0; i < PROFILE_OPTIONS.size(); i++) {
            ProfileOption option = PROFILE_OPTIONS.get(i);
            boolean isCurrent = option.profile() == currentProfile;
            Component label = isCurrent ? option.label().copy().append(" (current)") : option.label();

            Button button = Button.builder(label, b -> this.selectProfile(option.profile()))
                    .bounds(rightX, profileStartY + i * (BUTTON_HEIGHT + BUTTON_SPACING), BUTTON_WIDTH, BUTTON_HEIGHT)
                    .build();
            this.addRenderableWidget(button);
        }
    }

    /** Home Base Foundation (M1), refined per Peter's own follow-up ask: "Set Home" now works
     *  the same shift-right-click way "Assign Base Chest" always has (see setHome()'s own doc
     *  comment), and a new client-only "Show Home Radius" toggle was added - see
     *  HomeRadiusDebugState's own doc comment. Two-column layout for the same real reason
     *  BEHAVIOR already uses one (see COLUMN_GAP's own doc comment - Peter reported a third
     *  stacked group running off the bottom of the screen) - this tab has six groups' worth of
     *  content, more than BEHAVIOR's two, so a single column risks the same overflow. LEFT:
     *  Home/Chest/Radius/Show-Radius (4 single-widget groups). RIGHT: Duties (3 toggle buttons)
     *  + the disabled Dismissal placeholder (4 widgets total) - balances both columns at 4
     *  widgets each. */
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

        this.addRenderableWidget(new HomeRadiusSlider(
                leftX, radiusStartY, BUTTON_WIDTH, BUTTON_HEIGHT, this.companion.getHomeRadius(), this::setRadius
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

        // M2 (Smart Dismissal) - real now. Disabled without a home set (same "don't ship a dead
        // click" reasoning already applied elsewhere in this tab) rather than a "coming soon"
        // placeholder - CompanionDismissalGoal's own server-side canUse() gates on this exact
        // same condition too, this is just the client-side reflection of it.
        boolean hasHome = this.companion.getHomePos().isPresent();
        Button returnHomeButton = Button.builder(Component.literal("Return to Home"), b -> this.returnHome())
                .bounds(rightX, dismissStartY, BUTTON_WIDTH, BUTTON_HEIGHT)
                .build();
        returnHomeButton.active = hasHome;
        this.addRenderableWidget(returnHomeButton);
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

    /** Where the NEXT stacked group's rows start, given the previous group's own start Y and
     *  option count - used to stack Stance below Mode within the left column. */
    private static int nextGroupStartY(int previousGroupStartY, int previousGroupOptionCount) {
        return previousGroupStartY + (groupHeight(previousGroupOptionCount) - HEADER_HEIGHT) + GROUP_SPACING + HEADER_HEIGHT;
    }

    /** X position of the left column (Mode, then Stance stacked below it). */
    private int leftColumnX() {
        return this.width / 2 - COLUMN_GAP / 2 - BUTTON_WIDTH;
    }

    /** X position of the right column (Profile alone - see COLUMN_GAP's own doc comment for
     *  why it's a separate column rather than a third stacked group). */
    private int rightColumnX() {
        return this.width / 2 + COLUMN_GAP / 2;
    }

    private void selectMode(CompanionMode mode) {
        PacketDistributor.sendToServer(new SetCompanionModePayload(this.companion.getId(), mode));
        // Rebuild in place instead of closing (the old single-purpose screen closed here) - with
        // a persistent tab bar now, closing the whole dialogue just to confirm a mode change
        // would mean reopening it to get back to, say, the Inventory tab later. The packet is
        // still sent unconditionally either way, so the "kick a stuck companion" behavior above
        // is unaffected - only whether the screen stays open changed.
        this.rebuild();
    }

    private void selectStance(CombatStance stance) {
        PacketDistributor.sendToServer(new SetCombatStancePayload(this.companion.getId(), stance));
        this.rebuild();
    }

    private void selectProfile(CombatProfile profile) {
        PacketDistributor.sendToServer(new SetCombatProfilePayload(this.companion.getId(), profile));
        this.rebuild();
    }

    /** Works the same shift-right-click way assignChest() always has, per Peter's own follow-up
     *  ask - no longer an instant capture of the companion's own current position. Mirrors
     *  assignChest()'s exact shape (send the "start" payload, then close locally - the server
     *  round-trip for closing a pure client-side Screen isn't needed) on purpose. */
    private void setHome() {
        PacketDistributor.sendToServer(new StartHomeAssignmentPayload(this.companion.getId()));
        this.onClose();
    }

    private void assignChest() {
        PacketDistributor.sendToServer(new StartChestAssignmentPayload(this.companion.getId()));
        // Pure client-side Screen (no server-authoritative menu backing it, unlike Inventory) -
        // closing it locally is enough, no round-trip needed. Matches Peter's own spec step 1
        // ("Close the companion GUI immediately") exactly.
        this.onClose();
    }

    private void setRadius(int radius) {
        PacketDistributor.sendToServer(new SetHomeRadiusPayload(this.companion.getId(), radius));
    }

    private void toggleDuty(HomeDuty duty, boolean enabled) {
        PacketDistributor.sendToServer(new SetHomeDutyPayload(this.companion.getId(), duty, enabled));
        this.rebuild();
    }

    /** Purely client-side - no packet at all. HomePos/HomeRadius are already real synced entity
     *  data (M1), so HomeRadiusDebugRenderer can draw directly off the already-loaded
     *  CompanionEntity with nothing new to transmit - see that class's own doc comment. */
    private void toggleRadiusVisibility() {
        HomeRadiusDebugState.toggle(this.companion.getId());
        this.rebuild();
    }

    /** M2 (Smart Dismissal) - a one-shot command, not an ongoing setting, so this mirrors
     *  assignChest()/setHome()'s own "send + close" shape rather than Mode/Stance/Profile's
     *  "send + rebuild in place." */
    private void returnHome() {
        PacketDistributor.sendToServer(new RequestDismissalPayload(this.companion.getId()));
        this.onClose();
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        super.render(guiGraphics, mouseX, mouseY, partialTick);
        guiGraphics.drawCenteredString(this.font, this.title, this.width / 2, TAB_BAR_Y - 16, 0xFFFFFF);

        if (this.activeTab == Tab.BEHAVIOR) {
            int leftCenterX = this.leftColumnX() + BUTTON_WIDTH / 2;
            int rightCenterX = this.rightColumnX() + BUTTON_WIDTH / 2;
            int modeStartY = CONTENT_TOP + HEADER_HEIGHT;
            int stanceStartY = nextGroupStartY(modeStartY, MODE_OPTIONS.size());
            int profileStartY = modeStartY;
            // MODE_OPTIONS only lists FOLLOW/STAY/WANDER (HOME isn't player-selectable yet - see
            // CompanionMode's own doc comment), so a companion currently stationed at home would
            // otherwise show all three buttons unhighlighted with no indication why - the same
            // honest-UI gap the hidden stationedAtHome flag caused before HOME became a real
            // mode. Label the header itself instead of adding a 4th button for a mode nothing
            // lets a player pick directly yet.
            Component modeHeader = this.companion.getMode() == CompanionMode.HOME
                    ? Component.literal("Mode (Home - stationed at base)")
                    : Component.literal("Mode");
            guiGraphics.drawCenteredString(this.font, modeHeader, leftCenterX, modeStartY - HEADER_HEIGHT, 0xFFFFFF);
            guiGraphics.drawCenteredString(this.font, Component.literal("Stance"), leftCenterX, stanceStartY - HEADER_HEIGHT, 0xFFFFFF);
            guiGraphics.drawCenteredString(this.font, Component.literal("Profile"), rightCenterX, profileStartY - HEADER_HEIGHT, 0xFFFFFF);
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

    /** Home Base Foundation (M1) - no slider precedent existed anywhere in this codebase before
     *  this (confirmed via exhaustive grep during planning), so this extends real vanilla
     *  AbstractSliderButton directly (verified against its real decompiled source during
     *  planning: `value` is a protected double in [0,1], updateMessage()/applyValue() are the
     *  two abstract hooks it requires - applyValue() fires on every drag-tick/keyboard-nudge
     *  value change, not just on release). A plain constructor-injected callback rather than an
     *  inner-class reference back to CompanionScreen - keeps this a self-contained static class,
     *  matching the *Option records above already being outer-class-independent too. Sends
     *  SetHomeRadiusPayload on every value change (via the callback), matching real vanilla
     *  options sliders' own "apply immediately" convention rather than batching/debouncing. */
    private static class HomeRadiusSlider extends AbstractSliderButton {
        private static final int RADIUS_SPAN = CompanionEntity.MAX_HOME_RADIUS - CompanionEntity.MIN_HOME_RADIUS;

        private final IntConsumer onChange;

        HomeRadiusSlider(int x, int y, int width, int height, int initialRadius, IntConsumer onChange) {
            super(x, y, width, height, Component.empty(), toSliderValue(initialRadius));
            this.onChange = onChange;
            this.updateMessage();
        }

        private static double toSliderValue(int radius) {
            int clamped = Mth.clamp(radius, CompanionEntity.MIN_HOME_RADIUS, CompanionEntity.MAX_HOME_RADIUS);
            return (double) (clamped - CompanionEntity.MIN_HOME_RADIUS) / RADIUS_SPAN;
        }

        private int currentRadius() {
            return CompanionEntity.MIN_HOME_RADIUS + (int) Math.round(this.value * RADIUS_SPAN);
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
