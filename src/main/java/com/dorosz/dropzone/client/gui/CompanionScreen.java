package com.dorosz.dropzone.client.gui;

import java.util.List;

import com.dorosz.dropzone.entity.CombatStance;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionMode;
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
 * Only BEHAVIOR is wired to anything right now (mode + stance selection). CHAT and INVENTORY
 * are deliberately unassigned placeholder tabs - Peter asked for the structure to exist before
 * there's content for either. Adding real content later is "replace the placeholder branch in
 * rebuild()/render() with real widgets," not a screen rewrite - same flexible-skeleton spirit
 * the original mode-only screen documented for itself.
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
        this.activeTab = tab;
        this.rebuild();
    }

    private void buildBehaviorTab() {
        int modeGroupHeight = groupHeight(MODE_OPTIONS.size());
        int modeStartY = CONTENT_TOP + HEADER_HEIGHT;
        int stanceStartY = modeStartY + (modeGroupHeight - HEADER_HEIGHT) + GROUP_SPACING + HEADER_HEIGHT;

        CompanionMode currentMode = this.companion.getMode();
        for (int i = 0; i < MODE_OPTIONS.size(); i++) {
            ModeOption option = MODE_OPTIONS.get(i);
            boolean isCurrent = option.mode() == currentMode;
            Component label = isCurrent ? option.label().copy().append(" (current)") : option.label();

            // Deliberately NOT disabled when isCurrent: re-selecting the active mode still sends
            // the packet, which re-runs setMode()'s side effects (e.g. re-syncing isOrderedToSit)
            // and lets a player "kick" a stuck companion back into gear without needing to pick
            // a different mode first. Same reasoning applies to the stance buttons below.
            Button button = Button.builder(label, b -> this.selectMode(option.mode()))
                    .bounds(this.width / 2 - BUTTON_WIDTH / 2, modeStartY + i * (BUTTON_HEIGHT + BUTTON_SPACING), BUTTON_WIDTH, BUTTON_HEIGHT)
                    .build();
            this.addRenderableWidget(button);
        }

        CombatStance currentStance = this.companion.getStance();
        for (int i = 0; i < STANCE_OPTIONS.size(); i++) {
            StanceOption option = STANCE_OPTIONS.get(i);
            boolean isCurrent = option.stance() == currentStance;
            Component label = isCurrent ? option.label().copy().append(" (current)") : option.label();

            Button button = Button.builder(label, b -> this.selectStance(option.stance()))
                    .bounds(this.width / 2 - BUTTON_WIDTH / 2, stanceStartY + i * (BUTTON_HEIGHT + BUTTON_SPACING), BUTTON_WIDTH, BUTTON_HEIGHT)
                    .build();
            this.addRenderableWidget(button);
        }
    }

    private static int groupHeight(int optionCount) {
        return HEADER_HEIGHT + optionCount * (BUTTON_HEIGHT + BUTTON_SPACING) - BUTTON_SPACING;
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

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        super.render(guiGraphics, mouseX, mouseY, partialTick);
        guiGraphics.drawCenteredString(this.font, this.title, this.width / 2, TAB_BAR_Y - 16, 0xFFFFFF);

        if (this.activeTab == Tab.BEHAVIOR) {
            int modeGroupHeight = groupHeight(MODE_OPTIONS.size());
            int modeStartY = CONTENT_TOP + HEADER_HEIGHT;
            int stanceStartY = modeStartY + (modeGroupHeight - HEADER_HEIGHT) + GROUP_SPACING + HEADER_HEIGHT;
            guiGraphics.drawCenteredString(this.font, Component.literal("Mode"), this.width / 2, modeStartY - HEADER_HEIGHT, 0xFFFFFF);
            guiGraphics.drawCenteredString(this.font, Component.literal("Stance"), this.width / 2, stanceStartY - HEADER_HEIGHT, 0xFFFFFF);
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
