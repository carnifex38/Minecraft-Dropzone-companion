package com.dorosz.dropzone.client.gui;

import java.util.List;

import com.dorosz.dropzone.entity.CombatProfile;
import com.dorosz.dropzone.entity.CombatStance;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionMode;
import com.dorosz.dropzone.network.OpenCompanionInventoryPayload;
import com.dorosz.dropzone.network.SetCombatProfilePayload;
import com.dorosz.dropzone.network.SetCombatStancePayload;
import com.dorosz.dropzone.network.SetCompanionModePayload;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The top-level interaction "dialogue" for a tamed companion - a small tab bar (Chat / Behavior
 * / Inventory) with per-tab content below it. Replaces the old CompanionModeScreen, which was
 * just the Behavior tab's content with no tab bar around it at all - as the number of things a
 * player can do with a companion grows (chat/dialogue, a real inventory), a flat button list
 * doesn't scale, so this exists ahead of actually needing it.
 *
 * BEHAVIOR (mode + stance selection) and INVENTORY (opens the real drag-and-drop equipment
 * screen, CompanionInventoryScreen - a genuine vanilla container menu, not a pane within this
 * screen) are wired up. CHAT is still a deliberately unassigned placeholder tab - Peter asked
 * for the structure to exist before there's content for it. Adding real content later is
 * "replace the placeholder branch in rebuild()/render() with real widgets," not a screen
 * rewrite - same flexible-skeleton spirit the original mode-only screen documented for itself.
 */
public class CompanionScreen extends Screen {
    private enum Tab {
        CHAT("Chat"),
        BEHAVIOR("Behavior"),
        INVENTORY("Inventory");

        final Component label;

        Tab(String label) {
            this.label = Component.literal(label);
        }
    }

    private record ModeOption(CompanionMode mode, Component label) {}

    private record StanceOption(CombatStance stance, Component label) {}

    private record ProfileOption(CombatProfile profile, Component label) {}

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
            guiGraphics.drawCenteredString(this.font, Component.literal("Mode"), leftCenterX, modeStartY - HEADER_HEIGHT, 0xFFFFFF);
            guiGraphics.drawCenteredString(this.font, Component.literal("Stance"), leftCenterX, stanceStartY - HEADER_HEIGHT, 0xFFFFFF);
            guiGraphics.drawCenteredString(this.font, Component.literal("Profile"), rightCenterX, profileStartY - HEADER_HEIGHT, 0xFFFFFF);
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
}
