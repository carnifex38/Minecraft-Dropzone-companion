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

/**
 * The top-level interaction "dialogue" for a tamed companion - a small tab bar (Chat / Behavior
 * / Inventory / Home Base) with per-tab content below it. Replaces the old CompanionModeScreen,
 * which was just the Behavior tab's content with no tab bar around it at all - as the number of
 * things a player can do with a companion grows (chat/dialogue, a real inventory, a home base),
 * a flat button list doesn't scale, so this exists ahead of actually needing it.
 *
 * BEHAVIOR (mode + stance selection), INVENTORY (opens the real drag-and-drop equipment screen,
 * CompanionInventoryScreen - a genuine vanilla container menu, not a pane within this screen),
 * HOME_BASE (M1 of the Home Base &amp; Companion Management System - see buildHomeBaseTab()'s
 * own doc comment), and CUSTOMIZE (skin picker + model variant + rename - see
 * buildCustomizeTab()'s own doc comment) are wired up. CHAT is still a deliberately unassigned
 * placeholder tab - Peter asked for the structure to exist before there's content for it. Adding
 * real content later is "replace the placeholder branch in rebuild()/render() with real
 * widgets," not a screen rewrite - same flexible-skeleton spirit the original mode-only screen
 * documented for itself.
 */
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

    // Labels show the real block count (unlike Mode/Stance/Profile's bare names) - "Default"/
    // "Large"/"Max" alone say nothing concrete about what's actually being chosen.
    private static final List<TetherDistanceOption> TETHER_DISTANCE_OPTIONS = List.of(
            new TetherDistanceOption(TetherDistance.DEFAULT, Component.literal("Default (12 blocks)")),
            new TetherDistanceOption(TetherDistance.LARGE, Component.literal("Large (32 blocks)")),
            new TetherDistanceOption(TetherDistance.MAX, Component.literal("Max (64 blocks)"))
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

    /** CUSTOMIZE tab layout - a wider, taller tab than the others (a scrollable grid + a large
     *  live preview, per Peter's own reference image), so it gets its own constants rather than
     *  reusing leftColumnX()/rightColumnX()/BUTTON_WIDTH (those are tuned for a stack of 150px-
     *  wide option buttons, too narrow for a skin gallery or a big 3D preview). */
    private static final int CUSTOMIZE_GAP = 24;
    private static final int CUSTOMIZE_LEFT_WIDTH = 190;
    private static final int CUSTOMIZE_BOTTOM_MARGIN = 20;
    private static final int SEARCH_HEIGHT = 18;
    private static final int REFRESH_BUTTON_WIDTH = 60;
    /** Floor on the grid's own height so a very short window (this screen sizes itself to the
     *  full game window, not a fixed container size) never hands SkinPickerGrid a negative or
     *  zero height. */
    private static final int CUSTOMIZE_GRID_MIN_HEIGHT = 62;
    /** Bounds on the big preview panel's own size - see customizePreviewSize()'s own doc comment
     *  for why this is computed from the actual available room rather than a single fixed
     *  constant (Peter's own "goes off screen" report: at a high GUI Scale setting this.height
     *  can be quite small, and a fixed 150px preview plus the rename controls below it could
     *  overflow past the bottom of the screen entirely). */
    private static final int CUSTOMIZE_PREVIEW_MIN_SIZE = 70;
    private static final int CUSTOMIZE_PREVIEW_MAX_SIZE = 220;
    /** Vertical room the "Name" label + input box + "Rename" button always need below the big
     *  preview, regardless of how big the preview itself ends up. */
    private static final int CUSTOMIZE_NAME_SECTION_HEIGHT = HEADER_HEIGHT + BUTTON_HEIGHT + BUTTON_SPACING + BUTTON_HEIGHT;

    private final CompanionEntity companion;
    /** Behavior is the most common control surface, so the screen opens there directly. */
    private Tab activeTab = Tab.BEHAVIOR;
    /** Two-click arm/confirm gate for "Release Companion" - Peter's own explicit ask, given how
     *  hard this is to undo (once someone else claims or kills the released companion, it's
     *  gone). Purely client-local UI state, reset on tab switch (see selectTab()) so leaving and
     *  coming back to the Behavior tab doesn't leave a stale "confirm" button armed and waiting. */
    private boolean releaseArmed;

    /** CUSTOMIZE tab widgets - held so render()'s own big-preview branch and the search/rename
     *  handlers can reach them without re-walking this.children(). Null outside that tab (or
     *  before init() first runs), matching this screen's own established "recompute per-tab
     *  widgets in rebuild(), read them back from render()" shape used for the other tabs. */
    private SkinPickerGrid skinPickerGrid;
    private EditBox renameBox;
    /** Degrees the big preview panel's own live rotation has advanced - a separate counter from
     *  SkinPickerGrid's own (each widget/panel spins independently, matching the "many different
     *  candidate skins visible at once" framing - there's no reason they'd need to stay in sync). */
    private float previewRotation;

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
        // Profile and Tether Distance are both top-aligned with Mode, not stacked below
        // something else - see COLUMN_GAP's own doc comment for why (Profile ran off the bottom
        // of the screen the one time it was tried as a third stacked tier).
        int profileStartY = modeStartY;
        int tetherStartY = modeStartY;
        // Wander Radius stacks below PROFILE (middle column), not below Stance in the left
        // column - Peter's own report after the left column briefly grew to 8 rows: content was
        // running off the bottom of the screen at his GUI Scale. The left column (Mode+Stance,
        // 7 rows) is what already bounded this tab's height before Tether Distance/Bounded
        // Wander existed, and the middle column (Profile alone, 4 rows) has real spare room -
        // exactly the same "spare room below a shorter group" reasoning Release Companion's own
        // placement already established, just applied to a different column this time.
        int wanderRadiusStartY = nextGroupStartY(profileStartY, PROFILE_OPTIONS.size());

        CompanionMode currentMode = this.companion.getMode();
        for (int i = 0; i < MODE_OPTIONS.size(); i++) {
            ModeOption option = MODE_OPTIONS.get(i);
            boolean isCurrent = option.mode() == currentMode;
            Component label = isCurrent ? option.label().copy().append(" (current)") : option.label();

            // Deliberately NOT disabled when isCurrent: re-selecting the active mode still sends
            // the packet, which re-runs setMode()'s side effects (e.g. re-syncing isOrderedToSit,
            // or re-capturing a fresh Wander anchor - see setMode()'s own doc comment) and lets a
            // player "kick" a stuck companion back into gear without needing to pick a different
            // mode first. Same reasoning applies to the stance/profile/tether buttons below.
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

        // Bounded Wander - see wanderRadiusStartY's own comment above for why this moved to the
        // middle column. Reuses the exact same min/max range Home Radius already uses - see
        // RadiusSlider's own doc comment and DATA_WANDER_RADIUS's for why.
        this.addRenderableWidget(new RadiusSlider(
                middleX, wanderRadiusStartY, columnWidth, BUTTON_HEIGHT,
                CompanionEntity.MIN_HOME_RADIUS, CompanionEntity.MAX_HOME_RADIUS,
                this.companion.getWanderRadius(), this::setWanderRadius
        ));

        // Tether Distance - its own 3rd column (behaviorColumnX(2)/behaviorColumnWidth(), which
        // shrink ALL THREE columns uniformly, together, whenever the full 490px-wide 3-column
        // layout doesn't fit at the player's current GUI Scale - see behaviorColumnWidth()'s own
        // doc comment. An earlier version only shrank/slid this 3rd column while leaving the
        // other two at a fixed width; Peter's own report: that made the layout look
        // "squished together" and uneven once shrinking actually kicked in) rather than stacked
        // under Profile, which would have pushed Release/Lantern below it. Release Companion and
        // the Lantern toggle live here too (moved from the middle column) so it stays
        // Profile(+Wander Radius)-only.
        for (int i = 0; i < TETHER_DISTANCE_OPTIONS.size(); i++) {
            TetherDistanceOption option = TETHER_DISTANCE_OPTIONS.get(i);
            boolean isCurrent = option.value() == this.companion.getTetherDistance();
            Component label = isCurrent ? option.label().copy().append(" (current)") : option.label();

            Button button = Button.builder(label, b -> this.selectTetherDistance(option.value()))
                    .bounds(rightX, tetherStartY + i * (BUTTON_HEIGHT + BUTTON_SPACING), columnWidth, BUTTON_HEIGHT)
                    .build();
            this.addRenderableWidget(button);
        }

        // No separate header drawn for the Release/Lantern group - matches the Home Base tab's
        // own "Return to Home" precedent (also positioned via nextGroupStartY, also headerless).
        int releaseStartY = nextGroupStartY(tetherStartY, TETHER_DISTANCE_OPTIONS.size());
        Component releaseLabel = Component.literal(this.releaseArmed ? "Click again to confirm!" : "Release Companion");
        Button releaseButton = Button.builder(releaseLabel, b -> this.releaseCompanion())
                .bounds(rightX, releaseStartY, columnWidth, BUTTON_HEIGHT)
                .build();
        this.addRenderableWidget(releaseButton);

        // Lantern Behavior - a general behavior setting (works in any Mode, not Home-specific),
        // so it lives here rather than alongside the Home Base tab's own duties. Stacked directly
        // below Release Companion. Label mirrors the Home Base tab's own duty-toggle convention.
        boolean lanternEnabled = this.companion.isLanternEnabled();
        Component lanternLabel = Component.literal("Use Lantern: " + (lanternEnabled ? "ON" : "OFF"));
        Button lanternButton = Button.builder(lanternLabel, b -> this.toggleLantern(!lanternEnabled))
                .bounds(rightX, releaseStartY + BUTTON_HEIGHT + BUTTON_SPACING, columnWidth, BUTTON_HEIGHT)
                .build();
        this.addRenderableWidget(lanternButton);
    }

    private void toggleLantern(boolean enabled) {
        PacketDistributor.sendToServer(new SetLanternEnabledPayload(this.companion.getId(), enabled));
        this.rebuild();
    }

    /** First click just arms the confirm step (a rebuild() refreshes the label in place, no
     *  packet sent yet - see releaseArmed's own doc comment for why this needs to be a real
     *  two-step gate). The second, confirming click is the one real "send + close" one-shot
     *  command - same shape as every other irreversible action in this screen
     *  (assignChest()/setHome()/returnHome()). */
    private void releaseCompanion() {
        if (!this.releaseArmed) {
            this.releaseArmed = true;
            this.rebuild();
            return;
        }
        PacketDistributor.sendToServer(new ReleaseCompanionPayload(this.companion.getId()));
        this.onClose();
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

    /** Companion Customization - Peter's own spec, from a reference image (NameMC-style skin
     *  gallery): LEFT a scrollable, searchable grid of skin thumbnails (SkinPickerGrid - see its
     *  own doc comment), RIGHT a much larger dedicated live preview of the actual companion (drawn
     *  directly in render() below, not a widget, since it always reflects this.companion itself
     *  rather than a candidate) plus a rename field. SkinLibrary.scan() runs once per tab
     *  (re)build - matches SkinLibrary's own "lazy, tab-open-triggered" scan timing doc comment -
     *  and again on an explicit "Refresh" click (refreshSkins()) so a newly-dropped file shows up
     *  without leaving the tab or restarting the game. */
    private void buildCustomizeTab() {
        SkinLibrary.scan();

        int top = CONTENT_TOP + HEADER_HEIGHT;
        int leftX = this.width / 2 - CUSTOMIZE_GAP / 2 - CUSTOMIZE_LEFT_WIDTH;
        int rightX = this.width / 2 + CUSTOMIZE_GAP / 2;
        int searchWidth = CUSTOMIZE_LEFT_WIDTH - REFRESH_BUTTON_WIDTH - BUTTON_SPACING;

        EditBox searchBox = new EditBox(this.font, leftX, top, searchWidth, SEARCH_HEIGHT, Component.literal("Search"));
        searchBox.setMaxLength(64);
        searchBox.setHint(Component.literal("Search skins..."));
        // The grid itself is built below, after this box - captured by reference in the
        // responder so a later grid rebuild (there isn't one today, but matches the defensive
        // null-check shape used elsewhere in this file) can never NPE.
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

        // Right column - the big live preview itself is drawn directly in render() below (it
        // always shows the real companion, not a pickable candidate, so it needs no widget of its
        // own); the rename controls sit below the reserved preview area.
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
        // No rebuild() here, deliberately - see SkinPickerGrid's own doc comment for why both the
        // grid's highlight and the big preview panel read the companion's current skin id live,
        // every frame, off the server-synced value rather than needing a client-side refresh.
        PacketDistributor.sendToServer(new SetCompanionSkinPayload(this.companion.getId(), skinId));
    }

    private void renameCompanion() {
        PacketDistributor.sendToServer(new SetCompanionNamePayload(this.companion.getId(), this.renameBox.getValue()));
    }

    /** Purely client-side re-scan. Deliberately NOT a full rebuild() - SkinPickerGrid already
     *  re-reads SkinLibrary.entries() fresh on every one of its own render calls (no caching), so
     *  a bare re-scan alone is enough for a newly-dropped file to appear on the very next frame,
     *  with zero disruption to whatever the player has already typed into the search/rename
     *  boxes (a rebuild() would silently discard both). */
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

    /** Floor on a Behavior-tab column's own width - still reads clearly at this size, matching
     *  the same "floor so it never hits zero/negative" defensiveness
     *  CUSTOMIZE_GRID_MIN_HEIGHT/CUSTOMIZE_PREVIEW_MIN_SIZE already established for the Customize
     *  tab's own high-GUI-Scale fix. */
    private static final int BEHAVIOR_COLUMN_MIN_WIDTH = 110;
    /** Kept clear on both sides of the whole 3-column block. */
    private static final int BEHAVIOR_SIDE_MARGIN = 10;
    /** Floor on the gap between adjacent Behavior-tab columns. */
    private static final int BEHAVIOR_MIN_GAP = 8;

    /** Width shared by ALL THREE of the Behavior tab's columns (Mode/Stance, Profile/Wander
     *  Radius, Tether Distance/Release/Lantern) - normally the standard BUTTON_WIDTH, the same
     *  every other tab in this screen uses, but shrinks uniformly once 3 full-width columns plus
     *  their gaps genuinely don't fit the player's current GUI Scale.
     *
     *  An earlier version only shrank/repositioned the 3rd column while leaving the first two at
     *  a fixed BUTTON_WIDTH - Peter's own report once that shrinking actually kicked in: the
     *  result looked "squished together," uneven columns with an uneven gap between them, rather
     *  than a page that had genuinely adapted. Shrinking (and, in behaviorColumnX(), re-centering)
     *  all three together keeps the same visual rhythm - equal columns, equal gaps - at every
     *  window size, the same "the whole layout adapts as one unit" spirit customizePreviewSize()
     *  already established for the Customize tab. This screen only computes it for the BEHAVIOR
     *  tab - leftColumnX()/rightColumnX() (shared with the Home Base tab's own separate, working
     *  layout) stay completely unchanged. */
    private int behaviorColumnWidth() {
        int available = this.width - 2 * BEHAVIOR_SIDE_MARGIN - 2 * BEHAVIOR_MIN_GAP;
        return Mth.clamp(available / 3, BEHAVIOR_COLUMN_MIN_WIDTH, BUTTON_WIDTH);
    }

    /** The gap between adjacent Behavior-tab columns - the normal COLUMN_GAP whenever there's
     *  room for it at the current behaviorColumnWidth(), shrinking down to BEHAVIOR_MIN_GAP only
     *  once even the floor-width columns need it to fit. */
    private int behaviorColumnGap() {
        int columnWidth = this.behaviorColumnWidth();
        int available = this.width - 2 * BEHAVIOR_SIDE_MARGIN - 3 * columnWidth;
        return Mth.clamp(available / 2, BEHAVIOR_MIN_GAP, COLUMN_GAP);
    }

    /** X position of one of the Behavior tab's 3 columns (index 0/1/2, left to right) - the whole
     *  3-column block is centered on the window regardless of how wide behaviorColumnWidth()/
     *  behaviorColumnGap() end up, so shrinking never leaves the block looking off-center. */
    private int behaviorColumnX(int index) {
        int columnWidth = this.behaviorColumnWidth();
        int gap = this.behaviorColumnGap();
        int totalWidth = 3 * columnWidth + 2 * gap;
        int startX = this.width / 2 - totalWidth / 2;
        return startX + index * (columnWidth + gap);
    }

    /** How big the CUSTOMIZE tab's big live preview panel gets, given how much vertical room is
     *  actually available below it for the rename controls - clamped between a floor (still
     *  recognizably a body) and a ceiling (no point growing huge on an enormous window). Called
     *  from both buildCustomizeTab() and render() so the two stay in agreement, the same
     *  "recompute per-tab layout identically in both places" shape the other tabs already use,
     *  just factored into one shared method here since the formula itself is more than a
     *  one-line literal. */
    private int customizePreviewSize() {
        int top = CONTENT_TOP + HEADER_HEIGHT;
        int available = this.height - CUSTOMIZE_BOTTOM_MARGIN - top - GROUP_SPACING - CUSTOMIZE_NAME_SECTION_HEIGHT;
        return Mth.clamp(available, CUSTOMIZE_PREVIEW_MIN_SIZE, CUSTOMIZE_PREVIEW_MAX_SIZE);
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

    private void selectTetherDistance(TetherDistance tetherDistance) {
        PacketDistributor.sendToServer(new SetTetherDistancePayload(this.companion.getId(), tetherDistance));
        this.rebuild();
    }

    private void setWanderRadius(int radius) {
        PacketDistributor.sendToServer(new SetWanderRadiusPayload(this.companion.getId(), radius));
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
            int columnWidth = this.behaviorColumnWidth();
            int leftCenterX = this.behaviorColumnX(0) + columnWidth / 2;
            int middleCenterX = this.behaviorColumnX(1) + columnWidth / 2;
            int rightCenterX = this.behaviorColumnX(2) + columnWidth / 2;
            int modeStartY = CONTENT_TOP + HEADER_HEIGHT;
            int stanceStartY = nextGroupStartY(modeStartY, MODE_OPTIONS.size());
            int profileStartY = modeStartY;
            int tetherStartY = modeStartY;
            // Matches buildBehaviorTab()'s own placement exactly - see wanderRadiusStartY's own
            // doc comment there for why this stacks below Profile (middle column) rather than
            // below Stance (left column).
            int wanderRadiusStartY = nextGroupStartY(profileStartY, PROFILE_OPTIONS.size());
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

    /** Home Base Foundation (M1) - no slider precedent existed anywhere in this codebase before
     *  this (confirmed via exhaustive grep during planning), so this extends real vanilla
     *  AbstractSliderButton directly (verified against its real decompiled source during
     *  planning: `value` is a protected double in [0,1], updateMessage()/applyValue() are the
     *  two abstract hooks it requires - applyValue() fires on every drag-tick/keyboard-nudge
     *  value change, not just on release). A plain constructor-injected callback rather than an
     *  inner-class reference back to CompanionScreen - keeps this a self-contained static class,
     *  matching the *Option records above already being outer-class-independent too. Sends the
     *  right payload on every value change (via the callback), matching real vanilla options
     *  sliders' own "apply immediately" convention rather than batching/debouncing.
     *
     *  Generalized from an original HomeRadiusSlider (min/max were hardcoded references to
     *  CompanionEntity.MIN_HOME_RADIUS/MAX_HOME_RADIUS) once Bounded Wander's own Wander Radius
     *  slider became a second real consumer - the same "generalize once a second real need
     *  appears" precedent this project already followed for HomePositioning/VariantGatedLayer. */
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
