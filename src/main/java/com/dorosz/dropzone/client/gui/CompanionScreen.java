package com.dorosz.dropzone.client.gui;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.Predicate;

import javax.annotation.Nullable;

import com.dorosz.dropzone.ai.fishing.CompanionOpportunisticFishingGoal;
import com.dorosz.dropzone.ai.mining.CompanionMiningController;
import com.dorosz.dropzone.ai.woodcutting.CompanionWoodCuttingController;
import com.dorosz.dropzone.client.debug.HomeRadiusDebugState;
import com.dorosz.dropzone.client.debug.WorkRadiusDebugState;
import com.dorosz.dropzone.client.skin.SkinLibrary;
import com.dorosz.dropzone.entity.CombatProfile;
import com.dorosz.dropzone.entity.CombatStance;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionMode;
import com.dorosz.dropzone.entity.HomeDuty;
import com.dorosz.dropzone.entity.TetherDistance;
import com.dorosz.dropzone.entity.WorkJob;
import com.dorosz.dropzone.entity.WorkJobSettings;
import com.dorosz.dropzone.network.OpenCompanionInventoryPayload;
import com.dorosz.dropzone.network.ReleaseCompanionPayload;
import com.dorosz.dropzone.network.RequestDismissalPayload;
import com.dorosz.dropzone.network.SetAllWorkJobsEnabledPayload;
import com.dorosz.dropzone.network.SetCombatProfilePayload;
import com.dorosz.dropzone.network.SetCombatStancePayload;
import com.dorosz.dropzone.network.SetCompanionModePayload;
import com.dorosz.dropzone.network.SetCompanionNamePayload;
import com.dorosz.dropzone.network.SetCompanionSkinPayload;
import com.dorosz.dropzone.network.SetHomeDutyPayload;
import com.dorosz.dropzone.network.SetHomeRadiusPayload;
import com.dorosz.dropzone.network.SetWorkRadiusPayload;
import com.dorosz.dropzone.network.SetBreaksEnabledPayload;
import com.dorosz.dropzone.network.SetBreakDurationPayload;
import com.dorosz.dropzone.network.SetJobTimerPayload;
import com.dorosz.dropzone.network.SetLanternEnabledPayload;
import com.dorosz.dropzone.network.SetTetherDistancePayload;
import com.dorosz.dropzone.network.SetWanderRadiusPayload;
import com.dorosz.dropzone.network.SetWorkJobEnabledPayload;
import com.dorosz.dropzone.network.SetWorkJobTierPayload;
import com.dorosz.dropzone.network.SetWorkJobFieldPayload;
import com.dorosz.dropzone.network.SetWorkJobItemPayload;
import com.dorosz.dropzone.network.SetWorkJobSliderPayload;
import com.dorosz.dropzone.network.SetWorkJobTaskTogglePayload;
import com.dorosz.dropzone.network.StartChestAssignmentPayload;
import com.dorosz.dropzone.network.StartHomeAssignmentPayload;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.network.PacketDistributor;

public class CompanionScreen extends Screen {
    private enum Tab {
        BEHAVIOR("Behavior", Items.COMPASS),
        INVENTORY("Inventory", Items.CHEST),
        HOME_BASE("Home Base", Items.RED_BED),
        WORK("Work", Items.CRAFTING_TABLE),
        CUSTOMIZE("Customize", Items.NAME_TAG);

        final Component label;
        final Item icon;

        Tab(String label, Item icon) {
            this.label = Component.literal(label);
            this.icon = icon;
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
            new DutyOption(HomeDuty.DEFEND_HOME, Component.literal("Defend Home"))
    );

    private static final List<TetherDistanceOption> TETHER_DISTANCE_OPTIONS = List.of(
            new TetherDistanceOption(TetherDistance.DEFAULT, Component.literal("Default (12 blocks)")),
            new TetherDistanceOption(TetherDistance.LARGE, Component.literal("Large (32 blocks)")),
            new TetherDistanceOption(TetherDistance.MAX, Component.literal("Max (64 blocks)"))
    );

    private record WorkFieldDef(String label, List<String> optionLabels) {}

    private record WorkSliderDef(String label, int[] steps, String unit) {}

    private record WorkChipGroupDef(String label, ItemCategory category, boolean blacklist, int accentColor) {}

    private record WorkToggleDef(String label, boolean defaultOn) {}

    private record WorkCategoryDef(
            WorkJob job, String label, Item icon,
            WorkFieldDef field, List<WorkSliderDef> sliders, List<WorkToggleDef> taskToggles, List<WorkChipGroupDef> chipGroups,
            @Nullable String hint
    ) {}

    private enum ItemCategory {
        ORES(tag("ores")),
        CROPS(tag("crops")),
        FOODS(tag("foods")),
        LOGS(item -> item.builtInRegistryHolder().is(ItemTags.LOGS)),
        ALL_ITEMS(item -> true);

        private final Predicate<Item> matcher;

        ItemCategory(Predicate<Item> matcher) {
            this.matcher = matcher;
        }

        List<Item> candidates() {
            List<Item> result = new ArrayList<>();
            for (Item item : BuiltInRegistries.ITEM) {
                if (item != Items.AIR && this.matcher.test(item)) {
                    result.add(item);
                }
            }
            result.sort(Comparator.comparing(item -> item.getDefaultInstance().getHoverName().getString()));
            return result;
        }

        private static Predicate<Item> tag(String path) {
            TagKey<Item> key = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", path));
            return item -> item.builtInRegistryHolder().is(key);
        }
    }

    private static final WorkFieldDef AUTO_MANUAL_FIELD = new WorkFieldDef("Mode", List.of("Auto", "Manual"));

    private static final List<WorkCategoryDef> WORK_CATEGORIES = List.of(
            new WorkCategoryDef(
                    WorkJob.MINING, "Mining", Items.IRON_PICKAXE,
                    new WorkFieldDef("Mining Type", List.of("Scout")),
                    List.of(new WorkSliderDef("Search Radius", CompanionMiningController.SEARCH_RADIUS_STEPS, "blocks")),
                    List.of(new WorkToggleDef("Free-Roam Mining", true)),
                    List.of(
                            new WorkChipGroupDef("White List Ores", ItemCategory.ORES, false, ACCENT_COLOR()),
                            new WorkChipGroupDef("Black List Ores", ItemCategory.ORES, true, DANGER_COLOR())
                    ),
                    null
            ),
            new WorkCategoryDef(
                    WorkJob.FISHING, "Fishing", Items.FISHING_ROD,
                    AUTO_MANUAL_FIELD,
                    List.of(new WorkSliderDef("Idle Radius", CompanionOpportunisticFishingGoal.IDLE_RADIUS_STEPS, "blocks")),
                    List.of(),
                    List.of(),
                    "Requires 3x3 open water, minimum"
            ),
            new WorkCategoryDef(
                    WorkJob.FARMING, "Farming", Items.WHEAT,
                    AUTO_MANUAL_FIELD,
                    List.of(new WorkSliderDef("Field Radius", new int[]{8, 16, 24, 32}, "blocks")),
                    List.of(),
                    List.of(
                            new WorkChipGroupDef("White List Crops", ItemCategory.CROPS, false, ACCENT_COLOR()),
                            new WorkChipGroupDef("Black List Crops", ItemCategory.CROPS, true, DANGER_COLOR())
                    ),
                    null
            ),
            new WorkCategoryDef(
                    WorkJob.HUSBANDRY, "Husbandry", Items.EGG,
                    AUTO_MANUAL_FIELD,
                    List.of(
                            new WorkSliderDef("Slaughter Threshold", new int[]{4, 6, 8, 10, 12}, "adults")
                    ),
                    List.of(
                            new WorkToggleDef("Collect Milk", true), new WorkToggleDef("Shear Wool", true), new WorkToggleDef("Collect Eggs", true),
                            new WorkToggleDef("Auto-Slaughter Surplus", true), new WorkToggleDef("Breed Animals", true)
                    ),
                    List.of(),
                    null
            ),
            new WorkCategoryDef(
                    WorkJob.WOOD_CUTTING, "Wood Cutting", Items.IRON_AXE,
                    AUTO_MANUAL_FIELD,
                    List.of(new WorkSliderDef("Search Radius", CompanionWoodCuttingController.SEARCH_RADIUS_STEPS, "blocks")),
                    List.of(new WorkToggleDef("Free-Roam Wood Cutting", false)),
                    List.of(
                            new WorkChipGroupDef("White List Trees", ItemCategory.LOGS, false, ACCENT_COLOR()),
                            new WorkChipGroupDef("Black List Trees", ItemCategory.LOGS, true, DANGER_COLOR())
                    ),
                    null
            ),
            new WorkCategoryDef(
                    WorkJob.COOKING, "Cooking", Items.FURNACE,
                    AUTO_MANUAL_FIELD,
                    List.of(new WorkSliderDef("Stock Threshold", new int[]{4, 8, 16, 32}, "items")),
                    List.of(),
                    List.of(new WorkChipGroupDef("White List Recipes", ItemCategory.FOODS, false, ACCENT_COLOR())),
                    null
            ),
            new WorkCategoryDef(
                    WorkJob.CRAFTING, "Crafting", Items.ANVIL,
                    AUTO_MANUAL_FIELD,
                    List.of(new WorkSliderDef("Restock Threshold", new int[]{4, 8, 16, 32}, "items")),
                    List.of(),
                    List.of(new WorkChipGroupDef("White List Items", ItemCategory.ALL_ITEMS, false, ACCENT_COLOR())),
                    null
            )
    );

    private static WorkCategoryDef defFor(WorkJob job) {
        for (WorkCategoryDef def : WORK_CATEGORIES) {
            if (def.job() == job) {
                return def;
            }
        }
        throw new IllegalStateException("No WorkCategoryDef for " + job);
    }

    private static int ACCENT_COLOR() {
        return 0xFF4FD1A5;
    }

    private static int DANGER_COLOR() {
        return 0xFFE2574C;
    }

    private static final class WorkCategoryState {
        final WorkCategoryDef def;
        final boolean enabled;
        final int fieldOptionIndex;
        final int[] sliderIndices;
        final boolean[] taskToggleStates;
        final List<Set<ResourceLocation>> chipSelections = new ArrayList<>();

        WorkCategoryState(CompanionEntity companion, WorkCategoryDef def) {
            this.def = def;
            this.enabled = companion.isJobEnabled(def.job());
            WorkJobSettings settings = companion.getWorkJobSettings(def.job());
            this.fieldOptionIndex = Mth.clamp(settings.fieldIndex(), 0, def.field().optionLabels().size() - 1);
            this.sliderIndices = padSliders(settings.sliderIndices(), def.sliders());
            this.taskToggleStates = padToggles(settings.taskToggles(), def.taskToggles());
            for (WorkChipGroupDef group : def.chipGroups()) {
                this.chipSelections.add(group.blacklist()
                        ? companion.getWorkJobBlacklist(def.job())
                        : companion.getWorkJobWhitelist(def.job()));
            }
        }

        private static int[] padSliders(int[] source, List<WorkSliderDef> sliders) {
            int[] result = new int[sliders.size()];
            for (int i = 0; i < result.length; i++) {
                result[i] = i < source.length ? source[i] : sliders.get(i).steps().length / 2;
            }
            return result;
        }

        private static boolean[] padToggles(boolean[] source, List<WorkToggleDef> toggles) {
            boolean[] result = new boolean[toggles.size()];
            for (int i = 0; i < result.length; i++) {
                result[i] = i < source.length ? source[i] : toggles.get(i).defaultOn();
            }
            return result;
        }
    }

    private static final int SIDE_MARGIN = 10;
    private static final int TITLE_Y = 12;
    private static final int CONTENT_TOP = 34;
    private static final int BOTTOM_MARGIN = 10;
    private static final int COLUMN_GAP = 10;
    private static final int MAX_PANEL_HEIGHT = 360;

    private static final int NAV_RAIL_MAX = 132;
    private static final int NAV_RAIL_MIN = 98;
    private static final int NAV_ROW_HEIGHT = 24;
    private static final int NAV_ROW_GAP = 4;
    private static final int NAV_ICON_SIZE = 16;

    private static final int WORK_LIST_MAX = 150;
    private static final int WORK_LIST_MIN = 112;
    private static final int WORK_ROW_HEIGHT = 22;
    private static final int WORK_ROW_GAP = 4;
    private static final int WORK_LIST_PADDING_X = 8;
    private static final int WORK_LIST_TOP_PADDING = 10;

    private static final int CARD_TARGET_MIN_WIDTH = 240;
    private static final int CARD_ABS_MIN_WIDTH = 170;
    private static final int CARD_MAX_WIDTH = 360;
    private static final int CARD_PADDING = 14;
    private static final int CARD_BG = 0xCC141414;
    private static final int CARD_BORDER = 0xFF3A3A3A;
    private static final int SCROLLBAR_WIDTH = 3;
    private static final double SCROLL_STEP = 16.0;

    private static final int ROW_HEIGHT = 20;
    private static final int ROW_GAP = 6;
    private static final int TITLE_ROW_HEIGHT = 16;
    private static final int SLIDER_HEIGHT = 30;

    private static final int CUSTOMIZE_GAP = 24;
    private static final int CUSTOMIZE_LEFT_WIDTH = 190;
    private static final int CUSTOMIZE_RIGHT_WIDTH = 180;
    private static final int SEARCH_HEIGHT = 18;
    private static final int REFRESH_BUTTON_WIDTH = 60;
    private static final int CUSTOMIZE_GRID_MIN_HEIGHT = 62;
    private static final int CUSTOMIZE_PREVIEW_MIN_SIZE = 70;
    private static final int CUSTOMIZE_PREVIEW_MAX_SIZE = 220;
    private static final int CUSTOMIZE_NAME_SECTION_HEIGHT = TITLE_ROW_HEIGHT + ROW_HEIGHT + ROW_GAP + ROW_HEIGHT;

    private final CompanionEntity companion;

    private Tab activeTab = Tab.BEHAVIOR;

    private boolean releaseArmed;

    private SkinPickerGrid skinPickerGrid;
    private EditBox renameBox;
    private boolean skinsScanned;

    private WorkJob selectedWorkJob = WorkJob.MINING;

    private record ItemPickerTarget(WorkCategoryDef def, int groupIndex) {}

    private ItemPickerTarget itemPicker;
    private String itemPickerFilter = "";
    private ItemCandidateGrid itemCandidateGrid;

    private record FieldPickerContext(String title, List<Component> optionLabels, int currentIndex, IntConsumer onPick) {}

    private FieldPickerContext fieldPicker;

    private int layoutRailWidth = NAV_RAIL_MAX;
    private int layoutWorkListWidth = WORK_LIST_MAX;
    private int layoutCardWidth = CARD_TARGET_MIN_WIDTH;
    private int layoutClusterX = SIDE_MARGIN;
    private int layoutPanelTop = CONTENT_TOP;
    private int layoutPanelBottom = CONTENT_TOP + MAX_PANEL_HEIGHT;

    private final List<AbstractWidget> cardWidgets = new ArrayList<>();
    private double cardScrollOffset;
    private int cardContentHeight;
    private int cardMaxScroll;

    private final List<AbstractWidget> workListWidgets = new ArrayList<>();
    private double workListScrollOffset;
    private int workListContentHeight;
    private int workListMaxScroll;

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
        this.cardWidgets.clear();
        this.workListWidgets.clear();
        this.skinPickerGrid = null;
        this.itemCandidateGrid = null;
        this.renameBox = null;
        this.recomputeLayout();
        this.buildNavRail();

        if (this.activeTab == Tab.WORK) {
            this.buildWorkJobList();
        }

        int naturalStartY = this.cardTop() + CARD_PADDING;
        int finalY = naturalStartY;
        if (this.fieldPicker != null) {
            finalY = this.buildFieldPickerCard(this.fieldPicker);
        } else if (this.activeTab == Tab.BEHAVIOR) {
            finalY = this.buildBehaviorCard();
        } else if (this.activeTab == Tab.HOME_BASE) {
            finalY = this.buildHomeBaseCard();
        } else if (this.activeTab == Tab.WORK) {
            finalY = this.buildWorkCard();
        } else if (this.activeTab == Tab.CUSTOMIZE) {
            this.buildCustomizeCard();
        }
        this.finalizeCardScrolling(naturalStartY, finalY);
    }

    private void recomputeLayout() {
        boolean workVisible = this.activeTab == Tab.WORK;
        int rail = NAV_RAIL_MAX;
        int workList = workVisible ? WORK_LIST_MAX : 0;
        int gapCount = workVisible ? 2 : 1;
        int fixed = 2 * SIDE_MARGIN + rail + workList + gapCount * COLUMN_GAP;
        int available = this.width - fixed;

        if (available < CARD_TARGET_MIN_WIDTH) {
            int deficit = CARD_TARGET_MIN_WIDTH - available;
            int railShrink = Math.min(deficit, NAV_RAIL_MAX - NAV_RAIL_MIN);
            rail -= railShrink;
            deficit -= railShrink;
            if (workVisible && deficit > 0) {
                int workShrink = Math.min(deficit, WORK_LIST_MAX - WORK_LIST_MIN);
                workList -= workShrink;
                deficit -= workShrink;
            }
            fixed = 2 * SIDE_MARGIN + rail + workList + gapCount * COLUMN_GAP;
            available = this.width - fixed;
        }

        this.layoutRailWidth = rail;
        this.layoutWorkListWidth = workList;
        this.layoutCardWidth = Mth.clamp(available, CARD_ABS_MIN_WIDTH, CARD_MAX_WIDTH);

        int contentWidth = this.activeTab == Tab.CUSTOMIZE
                ? rail + COLUMN_GAP + CUSTOMIZE_LEFT_WIDTH + CUSTOMIZE_GAP + CUSTOMIZE_RIGHT_WIDTH
                : rail + gapCount * COLUMN_GAP + workList + this.layoutCardWidth;
        this.layoutClusterX = Math.max(SIDE_MARGIN, (this.width - contentWidth) / 2);

        int availableHeight = this.height - CONTENT_TOP - BOTTOM_MARGIN;
        int panelHeight = Math.min(availableHeight, MAX_PANEL_HEIGHT);
        this.layoutPanelTop = CONTENT_TOP + Math.max(0, (availableHeight - panelHeight) / 2);
        this.layoutPanelBottom = this.layoutPanelTop + panelHeight;
    }

    private int railX() {
        return this.layoutClusterX;
    }

    private int railWidth() {
        return this.layoutRailWidth;
    }

    private int contentAreaX() {
        return this.railX() + this.railWidth() + COLUMN_GAP;
    }

    private int workListX() {
        return this.contentAreaX();
    }

    private int workListWidth() {
        return this.layoutWorkListWidth;
    }

    private int cardX() {
        return this.activeTab == Tab.WORK
                ? this.workListX() + this.workListWidth() + COLUMN_GAP
                : this.contentAreaX();
    }

    private int cardWidth() {
        return this.layoutCardWidth;
    }

    private int cardTop() {
        return this.layoutPanelTop;
    }

    private int cardBottom() {
        return this.layoutPanelBottom;
    }

    private boolean isOverCard(double mouseX, double mouseY) {
        return mouseX >= this.cardX() && mouseX < this.cardX() + this.cardWidth()
                && mouseY >= this.cardTop() && mouseY < this.cardBottom();
    }

    private boolean isOverWorkListColumn(double mouseX, double mouseY) {
        return mouseX >= this.workListX() && mouseX < this.workListX() + this.workListWidth()
                && mouseY >= this.cardTop() && mouseY < this.cardBottom();
    }

    private void finalizeCardScrolling(int naturalStartY, int finalYAtCurrentScroll) {
        if (this.cardWidgets.isEmpty()) {
            this.cardContentHeight = 0;
            this.cardMaxScroll = 0;
            return;
        }
        int naturalHeight = finalYAtCurrentScroll - naturalStartY + (int) Math.round(this.cardScrollOffset);
        int visibleHeight = this.cardBottom() - CARD_PADDING - naturalStartY;
        this.cardContentHeight = naturalHeight;
        this.cardMaxScroll = Math.max(0, naturalHeight - visibleHeight);
        double clamped = Mth.clamp(this.cardScrollOffset, 0, this.cardMaxScroll);
        if (clamped != this.cardScrollOffset) {
            this.cardScrollOffset = clamped;
        }
    }

    private void buildNavRail() {
        int x = this.railX();
        int y = this.cardTop();
        for (Tab tab : Tab.values()) {
            boolean active = tab == this.activeTab;
            this.addRenderableWidget(new NavRailButton(
                    x, y, this.railWidth(), NAV_ROW_HEIGHT, tab.label, tab.icon, active, () -> this.selectTab(tab)
            ));
            y += NAV_ROW_HEIGHT + NAV_ROW_GAP;
        }
    }

    private void selectTab(Tab tab) {
        if (tab == Tab.INVENTORY) {
            PacketDistributor.sendToServer(new OpenCompanionInventoryPayload(this.companion.getId()));
            return;
        }
        this.activeTab = tab;
        this.releaseArmed = false;
        this.cardScrollOffset = 0;
        this.itemPicker = null;
        this.fieldPicker = null;
        this.rebuild();
    }

    private static <T> T currentOf(List<T> options, Predicate<T> matches) {
        for (T option : options) {
            if (matches.test(option)) {
                return option;
            }
        }
        return options.get(0);
    }

    private static <T> int indexOfCurrent(List<T> options, Predicate<T> matches) {
        for (int i = 0; i < options.size(); i++) {
            if (matches.test(options.get(i))) {
                return i;
            }
        }
        return 0;
    }

    private AbstractWidget addCardWidget(AbstractWidget widget) {
        this.addWidget(widget);
        this.cardWidgets.add(widget);
        return widget;
    }

    private AbstractWidget addWorkListWidget(AbstractWidget widget) {
        this.addWidget(widget);
        this.workListWidgets.add(widget);
        return widget;
    }

    private int addFieldRow(int x, int y, int w, String label, Component value, Runnable onClick) {
        this.addCardWidget(new FieldRow(x, y, w, ROW_HEIGHT, Component.literal(label), value, onClick));
        return y + ROW_HEIGHT + ROW_GAP;
    }

    private int addToggleRow(int x, int y, int w, String label, boolean on, Consumer<Boolean> onToggle) {
        this.addCardWidget(new ToggleRow(x, y, w, ROW_HEIGHT, Component.literal(label), on, onToggle));
        return y + ROW_HEIGHT + ROW_GAP;
    }

    private int addSectionLabel(int x, int y, int w, String text) {
        this.addCardWidget(new SectionLabel(x, y, w, Component.literal(text)));
        return y + TITLE_ROW_HEIGHT;
    }

    private int buildBehaviorCard() {
        int x = this.cardX() + CARD_PADDING;
        int w = this.cardWidth() - CARD_PADDING * 2;
        int y = this.cardTop() + CARD_PADDING - (int) Math.round(this.cardScrollOffset);

        y = this.addSectionLabel(x, y, w, "Behavior");

        CompanionMode mode = this.companion.getMode();
        int modeIndex = mode == CompanionMode.HOME ? -1 : indexOfCurrent(MODE_OPTIONS, o -> o.mode() == mode);
        String modeLabel = mode == CompanionMode.HOME ? "Mode (Home)" : "Mode";
        Component modeValue = mode == CompanionMode.HOME ? Component.literal("Home") : MODE_OPTIONS.get(modeIndex).label();
        y = this.addFieldRow(x, y, w, modeLabel, modeValue, () -> this.openFieldPicker(
                modeLabel, MODE_OPTIONS.stream().map(ModeOption::label).toList(), modeIndex,
                picked -> this.selectMode(MODE_OPTIONS.get(picked).mode())
        ));

        CombatStance stance = this.companion.getStance();
        int stanceIndex = indexOfCurrent(STANCE_OPTIONS, o -> o.stance() == stance);
        y = this.addFieldRow(x, y, w, "Stance", STANCE_OPTIONS.get(stanceIndex).label(), () -> this.openFieldPicker(
                "Stance", STANCE_OPTIONS.stream().map(StanceOption::label).toList(), stanceIndex,
                picked -> this.selectStance(STANCE_OPTIONS.get(picked).stance())
        ));

        CombatProfile profile = this.companion.getProfile();
        int profileIndex = indexOfCurrent(PROFILE_OPTIONS, o -> o.profile() == profile);
        y = this.addFieldRow(x, y, w, "Profile", PROFILE_OPTIONS.get(profileIndex).label(), () -> this.openFieldPicker(
                "Profile", PROFILE_OPTIONS.stream().map(ProfileOption::label).toList(), profileIndex,
                picked -> this.selectProfile(PROFILE_OPTIONS.get(picked).profile())
        ));

        this.addCardWidget(new RadiusSlider(
                x, y, w, SLIDER_HEIGHT, "Wander Radius",
                CompanionEntity.MIN_HOME_RADIUS, CompanionEntity.MAX_HOME_RADIUS,
                this.companion.getWanderRadius(), this::setWanderRadius
        ));
        y += SLIDER_HEIGHT + ROW_GAP;

        TetherDistance tether = this.companion.getTetherDistance();
        this.addCardWidget(new StepSlider<>(
                x, y, w, SLIDER_HEIGHT, "Tether Distance",
                TETHER_DISTANCE_OPTIONS.stream().map(TetherDistanceOption::value).toList(),
                TETHER_DISTANCE_OPTIONS.stream().map(TetherDistanceOption::label).toList(),
                tether, this::selectTetherDistance
        ));
        y += SLIDER_HEIGHT + ROW_GAP;

        boolean lanternEnabled = this.companion.isLanternEnabled();
        y = this.addToggleRow(x, y, w, "Use Lantern", lanternEnabled, this::toggleLantern);

        Component releaseLabel = Component.literal(this.releaseArmed ? "Click again to confirm!" : "Release Companion");
        this.addCardWidget(new ConfirmButton(x, y, w, ROW_HEIGHT, releaseLabel, this.releaseArmed, this::releaseCompanion));
        y += ROW_HEIGHT;
        return y;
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

    private int buildHomeBaseCard() {
        int x = this.cardX() + CARD_PADDING;
        int w = this.cardWidth() - CARD_PADDING * 2;
        int y = this.cardTop() + CARD_PADDING - (int) Math.round(this.cardScrollOffset);

        y = this.addSectionLabel(x, y, w, "Home Base");

        this.addCardWidget(new SectionLabel(x, y, w, positionStatus("Home", this.companion.getHomePos())));
        y += 12;
        Button setHomeButton = Button.builder(Component.literal("Set Home"), b -> this.setHome())
                .bounds(x, y, w, ROW_HEIGHT)
                .build();
        this.addCardWidget(setHomeButton);
        y += ROW_HEIGHT + ROW_GAP;

        this.addCardWidget(new SectionLabel(x, y, w, positionStatus("Base Chest", this.companion.getHomeChestPos())));
        y += 12;
        Button assignChestButton = Button.builder(Component.literal("Assign Base Chest"), b -> this.assignChest())
                .bounds(x, y, w, ROW_HEIGHT)
                .build();
        this.addCardWidget(assignChestButton);
        y += ROW_HEIGHT + ROW_GAP;

        this.addCardWidget(new RadiusSlider(
                x, y, w, SLIDER_HEIGHT, "Home Radius",
                CompanionEntity.MIN_HOME_RADIUS, CompanionEntity.MAX_HOME_RADIUS,
                this.companion.getHomeRadius(), this::setRadius
        ));
        y += SLIDER_HEIGHT + ROW_GAP;

        this.addCardWidget(new RadiusSlider(
                x, y, w, SLIDER_HEIGHT, "Work Radius",
                CompanionEntity.MIN_WORK_RADIUS, CompanionEntity.MAX_WORK_RADIUS,
                this.companion.getWorkRadius(), this::setWorkRadius
        ));
        y += SLIDER_HEIGHT + ROW_GAP;

        boolean showingRadius = HomeRadiusDebugState.isVisible(this.companion.getId());
        y = this.addToggleRow(x, y, w, "Show Home Radius", showingRadius, enabled -> this.toggleRadiusVisibility());

        boolean showingWorkRadius = WorkRadiusDebugState.isVisible(this.companion.getId());
        y = this.addToggleRow(x, y, w, "Show Work Radius", showingWorkRadius, enabled -> this.toggleWorkRadiusVisibility());

        y = this.addSectionLabel(x, y, w, "Duties");
        for (DutyOption option : DUTY_OPTIONS) {
            boolean enabled = this.companion.isDutyEnabled(option.duty());
            y = this.addToggleRow(x, y, w, option.label().getString(), enabled, on -> this.toggleDuty(option.duty(), on));
        }

        boolean hasHome = this.companion.getHomePos().isPresent();
        Button returnHomeButton = Button.builder(Component.literal("Return to Home"), b -> this.returnHome())
                .bounds(x, y, w, ROW_HEIGHT)
                .build();
        returnHomeButton.active = hasHome;
        this.addCardWidget(returnHomeButton);
        y += ROW_HEIGHT;
        return y;
    }

    private int workListRowsTop() {
        return this.cardTop() + WORK_LIST_TOP_PADDING + TITLE_ROW_HEIGHT - (int) Math.round(this.workListScrollOffset);
    }

    private void buildWorkJobList() {
        int x = this.workListX() + WORK_LIST_PADDING_X;
        int w = this.workListWidth() - 2 * WORK_LIST_PADDING_X;
        int naturalStartY = this.cardTop() + WORK_LIST_TOP_PADDING;

        this.addWorkListWidget(new SectionLabel(
                x, naturalStartY - (int) Math.round(this.workListScrollOffset), w, Component.literal("Job Priorities")
        ));
        int y = this.workListRowsTop();

        for (WorkJob job : WorkJob.values()) {
            WorkCategoryDef def = defFor(job);
            boolean enabled = this.companion.isJobEnabled(job);
            boolean active = job == this.selectedWorkJob;
            this.addWorkListWidget(new WorkJobRow(
                    x, y, w, WORK_ROW_HEIGHT, Component.literal(def.label()), def.icon(), enabled, active,
                    this.companion.getJobTier(job),
                    on -> this.toggleWorkJobEnabled(job, on),
                    tier -> this.setWorkJobTier(job, tier),
                    () -> this.selectWorkCategory(job)
            ));
            y += WORK_ROW_HEIGHT + WORK_ROW_GAP;
        }

        int buttonWidth = (w - ROW_GAP) / 2;
        Button enableAllButton = Button.builder(Component.literal("Enable All"), b -> this.setAllJobsEnabled(true))
                .bounds(x, y, buttonWidth, ROW_HEIGHT)
                .build();
        this.addWorkListWidget(enableAllButton);
        Button disableAllButton = Button.builder(Component.literal("Disable All"), b -> this.setAllJobsEnabled(false))
                .bounds(x + buttonWidth + ROW_GAP, y, buttonWidth, ROW_HEIGHT)
                .build();
        this.addWorkListWidget(disableAllButton);
        y += ROW_HEIGHT + ROW_GAP;

        this.addWorkListWidget(new BreakStatusLabel(x, y, w, this.companion));
        y += BREAK_STATUS_HEIGHT + ROW_GAP;

        this.addWorkListWidget(new ToggleRow(
                x, y, w, ROW_HEIGHT, Component.literal("Take Breaks"),
                this.companion.isBreaksEnabled(), this::setBreaksEnabled
        ));
        y += ROW_HEIGHT + ROW_GAP;

        List<Integer> breakSteps = new ArrayList<>();
        for (int ticks = CompanionEntity.MIN_BREAK_DURATION_TICKS; ticks <= CompanionEntity.MAX_BREAK_DURATION_TICKS; ticks += CompanionEntity.BREAK_DURATION_STEP_TICKS) {
            breakSteps.add(ticks);
        }
        List<Component> breakStepLabels = breakSteps.stream().<Component>map(t -> Component.literal(formatBreakDuration(t))).toList();
        this.addWorkListWidget(new StepSlider<>(
                x, y, w, SLIDER_HEIGHT, "Break Duration", breakSteps, breakStepLabels,
                this.companion.getBreakDurationTicks(), this::setBreakDurationTicks
        ));
        y += SLIDER_HEIGHT + ROW_GAP;

        List<Integer> jobTimerSteps = new ArrayList<>();
        for (int ticks : CompanionEntity.JOB_TIMER_STEP_TICKS) {
            jobTimerSteps.add(ticks);
        }
        List<Component> jobTimerLabels = jobTimerSteps.stream().<Component>map(t -> Component.literal(formatJobTimer(t))).toList();
        this.addWorkListWidget(new StepSlider<>(
                x, y, w, SLIDER_HEIGHT, "Job Timer", jobTimerSteps, jobTimerLabels,
                this.companion.getJobTimerTicks(), this::setJobTimerTicks
        ));
        y += SLIDER_HEIGHT;

        this.finalizeWorkListScrolling(naturalStartY, y);
    }

    private void finalizeWorkListScrolling(int naturalStartY, int finalYAtCurrentScroll) {
        if (this.workListWidgets.isEmpty()) {
            this.workListContentHeight = 0;
            this.workListMaxScroll = 0;
            return;
        }
        int naturalHeight = finalYAtCurrentScroll - naturalStartY + (int) Math.round(this.workListScrollOffset);
        int visibleHeight = this.cardBottom() - WORK_LIST_TOP_PADDING - naturalStartY;
        this.workListContentHeight = naturalHeight;
        this.workListMaxScroll = Math.max(0, naturalHeight - visibleHeight);
        this.workListScrollOffset = Mth.clamp(this.workListScrollOffset, 0, this.workListMaxScroll);
    }

    private static String formatJobTimer(int ticks) {
        return (ticks / 1200) + " min";
    }

    private void setJobTimerTicks(int ticks) {
        this.companion.setJobTimerTicks(ticks);
        PacketDistributor.sendToServer(new SetJobTimerPayload(this.companion.getId(), ticks));
    }

    private static final int BREAK_STATUS_HEIGHT = 10;

    private static String formatBreakDuration(int ticks) {
        int totalSeconds = ticks / 20;
        int minutes = totalSeconds / 60;
        int seconds = totalSeconds % 60;
        if (minutes == 0) {
            return seconds + "s";
        }
        if (seconds == 0) {
            return minutes + " min";
        }
        return minutes + " min " + seconds + "s";
    }

    private void setBreaksEnabled(boolean enabled) {
        this.companion.setBreaksEnabled(enabled);
        PacketDistributor.sendToServer(new SetBreaksEnabledPayload(this.companion.getId(), enabled));
        this.rebuild();
    }

    private void setBreakDurationTicks(int ticks) {
        this.companion.setBreakDurationTicks(ticks);
        PacketDistributor.sendToServer(new SetBreakDurationPayload(this.companion.getId(), ticks));
    }

    private static final class BreakStatusLabel extends AbstractWidget {
        private final CompanionEntity companion;

        BreakStatusLabel(int x, int y, int w, CompanionEntity companion) {
            super(x, y, w, BREAK_STATUS_HEIGHT, Component.empty());
            this.companion = companion;
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            if (!this.companion.isOnBreak()) {
                return;
            }
            long remainingTicks = this.companion.getBreakEndsAtTick() - this.companion.level().getGameTime();
            int remainingSeconds = (int) Math.max(0, Math.ceil(remainingTicks / 20.0));
            Component text = Component.literal("On break - " + formatBreakDuration(remainingSeconds * 20) + " remaining");
            g.drawString(Minecraft.getInstance().font, text, this.getX(), this.getY(), ACCENT_COLOR(), false);
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            return false;
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput narrationElementOutput) {}
    }

    private void toggleWorkJobEnabled(WorkJob job, boolean enabled) {
        this.companion.setJobEnabled(job, enabled);
        PacketDistributor.sendToServer(new SetWorkJobEnabledPayload(this.companion.getId(), job, enabled));
        this.rebuild();
    }

    private void setWorkJobTier(WorkJob job, int tier) {
        this.companion.setJobTier(job, tier);
        PacketDistributor.sendToServer(new SetWorkJobTierPayload(this.companion.getId(), job, this.companion.getJobTier(job)));
        this.rebuild();
    }

    private void setAllJobsEnabled(boolean enabled) {
        this.companion.setAllJobsEnabled(enabled);
        PacketDistributor.sendToServer(new SetAllWorkJobsEnabledPayload(this.companion.getId(), enabled));
        this.rebuild();
    }

    private void selectWorkCategory(WorkJob job) {
        this.selectedWorkJob = job;
        this.cardScrollOffset = 0;
        this.itemPicker = null;
        this.fieldPicker = null;
        this.rebuild();
    }

    private void setWorkField(WorkCategoryDef def, WorkCategoryState state, int optionIndex) {
        WorkJobSettings updated = new WorkJobSettings(optionIndex, state.sliderIndices, state.taskToggleStates);
        this.companion.setWorkJobSettings(def.job(), updated);
        PacketDistributor.sendToServer(new SetWorkJobFieldPayload(this.companion.getId(), def.job(), optionIndex));
        this.rebuild();
    }

    private void setWorkSliderIndex(WorkCategoryDef def, WorkCategoryState state, int sliderIndex, int stepIndex) {
        int[] sliderIndices = state.sliderIndices.clone();
        sliderIndices[sliderIndex] = stepIndex;
        WorkJobSettings updated = new WorkJobSettings(state.fieldOptionIndex, sliderIndices, state.taskToggleStates);
        this.companion.setWorkJobSettings(def.job(), updated);
        PacketDistributor.sendToServer(new SetWorkJobSliderPayload(this.companion.getId(), def.job(), sliderIndex, stepIndex));
    }

    private void setWorkTaskToggle(WorkCategoryDef def, WorkCategoryState state, int toggleIndex, boolean on) {
        boolean[] taskToggles = state.taskToggleStates.clone();
        taskToggles[toggleIndex] = on;
        WorkJobSettings updated = new WorkJobSettings(state.fieldOptionIndex, state.sliderIndices, taskToggles);
        this.companion.setWorkJobSettings(def.job(), updated);
        PacketDistributor.sendToServer(new SetWorkJobTaskTogglePayload(this.companion.getId(), def.job(), toggleIndex, on));
        this.rebuild();
    }

    private void openFieldPicker(String title, List<Component> optionLabels, int currentIndex, IntConsumer onPick) {
        this.fieldPicker = new FieldPickerContext(title, optionLabels, currentIndex, onPick);
        this.itemPicker = null;
        this.cardScrollOffset = 0;
        this.rebuild();
    }

    private void closeFieldPicker() {
        this.fieldPicker = null;
        this.cardScrollOffset = 0;
        this.rebuild();
    }

    private int buildFieldPickerCard(FieldPickerContext context) {
        int x = this.cardX() + CARD_PADDING;
        int w = this.cardWidth() - CARD_PADDING * 2;
        int y = this.cardTop() + CARD_PADDING - (int) Math.round(this.cardScrollOffset);

        y = this.addSectionLabel(x, y, w, "Select " + context.title());

        for (int i = 0; i < context.optionLabels().size(); i++) {
            boolean current = i == context.currentIndex();
            int picked = i;
            this.addCardWidget(new DropdownOptionRow(x, y, w, ROW_HEIGHT, context.optionLabels().get(i), current, () -> {
                context.onPick().accept(picked);
                this.closeFieldPicker();
            }));
            y += ROW_HEIGHT + ROW_GAP;
        }

        Button cancelButton = Button.builder(Component.literal("Cancel"), b -> this.closeFieldPicker())
                .bounds(x, y, w, ROW_HEIGHT)
                .build();
        this.addCardWidget(cancelButton);
        y += ROW_HEIGHT;
        return y;
    }

    private void openItemPicker(WorkCategoryDef def, int groupIndex) {
        this.itemPicker = new ItemPickerTarget(def, groupIndex);
        this.fieldPicker = null;
        this.itemPickerFilter = "";
        this.cardScrollOffset = 0;
        this.rebuild();
    }

    private void closeItemPicker() {
        this.itemPicker = null;
        this.cardScrollOffset = 0;
        this.rebuild();
    }

    private void pickWorkItem(Item item) {
        if (this.itemPicker == null) {
            return;
        }
        WorkChipGroupDef group = this.itemPicker.def().chipGroups().get(this.itemPicker.groupIndex());
        WorkJob job = this.itemPicker.def().job();
        Set<ResourceLocation> current = new LinkedHashSet<>(
                group.blacklist() ? this.companion.getWorkJobBlacklist(job) : this.companion.getWorkJobWhitelist(job)
        );
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
        current.add(id);
        if (group.blacklist()) {
            this.companion.setWorkJobBlacklist(job, current);
        } else {
            this.companion.setWorkJobWhitelist(job, current);
        }
        PacketDistributor.sendToServer(new SetWorkJobItemPayload(this.companion.getId(), job, group.blacklist(), id, true));
        this.closeItemPicker();
    }

    private void removeWorkItem(WorkCategoryDef def, int groupIndex, Item item) {
        WorkChipGroupDef group = def.chipGroups().get(groupIndex);
        WorkJob job = def.job();
        Set<ResourceLocation> current = new LinkedHashSet<>(
                group.blacklist() ? this.companion.getWorkJobBlacklist(job) : this.companion.getWorkJobWhitelist(job)
        );
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
        current.remove(id);
        if (group.blacklist()) {
            this.companion.setWorkJobBlacklist(job, current);
        } else {
            this.companion.setWorkJobWhitelist(job, current);
        }
        PacketDistributor.sendToServer(new SetWorkJobItemPayload(this.companion.getId(), job, group.blacklist(), id, false));
        this.rebuild();
    }

    private int buildWorkCard() {
        WorkCategoryDef def = defFor(this.selectedWorkJob);
        if (this.itemPicker != null && this.itemPicker.def() == def) {
            return this.buildItemPickerCard(this.itemPicker);
        }
        WorkCategoryState state = new WorkCategoryState(this.companion, def);

        int x = this.cardX() + CARD_PADDING;
        int w = this.cardWidth() - CARD_PADDING * 2;
        int y = this.cardTop() + CARD_PADDING - (int) Math.round(this.cardScrollOffset);

        y = this.addSectionLabel(x, y, w, "Work · " + def.label());

        List<String> fieldLabels = def.field().optionLabels();
        Component fieldValue = Component.literal(fieldLabels.get(state.fieldOptionIndex));
        List<Component> fieldOptionComponents = fieldLabels.stream().<Component>map(Component::literal).toList();
        y = this.addFieldRow(x, y, w, def.field().label(), fieldValue, () -> this.openFieldPicker(
                def.field().label(), fieldOptionComponents, state.fieldOptionIndex, picked -> this.setWorkField(def, state, picked)
        ));

        if (def.hint() != null) {
            y = this.addSectionLabel(x, y, w, def.hint());
        }

        for (int sliderIndex = 0; sliderIndex < def.sliders().size(); sliderIndex++) {
            WorkSliderDef sliderDef = def.sliders().get(sliderIndex);
            List<Integer> steps = new ArrayList<>();
            for (int step : sliderDef.steps()) {
                steps.add(step);
            }
            List<Component> stepLabels = steps.stream().<Component>map(v -> Component.literal(v + " " + sliderDef.unit())).toList();
            int currentSliderIndex = sliderIndex;
            this.addCardWidget(new StepSlider<>(
                    x, y, w, SLIDER_HEIGHT, sliderDef.label(), steps, stepLabels,
                    steps.get(state.sliderIndices[sliderIndex]),
                    picked -> this.setWorkSliderIndex(def, state, currentSliderIndex, steps.indexOf(picked))
            ));
            y += SLIDER_HEIGHT + ROW_GAP;
        }

        for (int toggleIndex = 0; toggleIndex < def.taskToggles().size(); toggleIndex++) {
            String label = def.taskToggles().get(toggleIndex).label();
            boolean on = state.taskToggleStates[toggleIndex];
            int currentToggleIndex = toggleIndex;
            y = this.addToggleRow(x, y, w, label, on, value -> this.setWorkTaskToggle(def, state, currentToggleIndex, value));
        }

        for (int groupIndex = 0; groupIndex < def.chipGroups().size(); groupIndex++) {
            WorkChipGroupDef group = def.chipGroups().get(groupIndex);
            y = this.addItemSelectionGroup(x, y, w, group, def, state, groupIndex);
        }
        return y;
    }

    private int addItemSelectionGroup(int x, int y, int w, WorkChipGroupDef group, WorkCategoryDef def, WorkCategoryState state, int groupIndex) {
        y = this.addSectionLabel(x, y, w, group.label());

        int cellSize = 40;
        int cellGap = 4;
        int cols = Math.max(1, (w + cellGap) / (cellSize + cellGap));

        Set<ResourceLocation> selected = state.chipSelections.get(groupIndex);
        List<Item> selectedItems = new ArrayList<>();
        for (ResourceLocation id : selected) {
            Item item = BuiltInRegistries.ITEM.get(id);
            if (item != Items.AIR) {
                selectedItems.add(item);
            }
        }

        int rowX = x;
        int rowY = y;
        int col = 0;
        for (Item item : selectedItems) {
            this.addCardWidget(new ItemSlotCell(
                    rowX, rowY, cellSize, item, () -> this.removeWorkItem(def, groupIndex, item)
            ));
            col++;
            rowX += cellSize + cellGap;
            if (col >= cols) {
                col = 0;
                rowX = x;
                rowY += cellSize + cellGap;
            }
        }
        this.addCardWidget(new ItemSlotCell(rowX, rowY, cellSize, null, () -> this.openItemPicker(def, groupIndex)));

        return rowY + cellSize + ROW_GAP;
    }

    private int buildItemPickerCard(ItemPickerTarget target) {
        WorkChipGroupDef group = target.def().chipGroups().get(target.groupIndex());
        WorkJob job = target.def().job();

        int x = this.cardX() + CARD_PADDING;
        int w = this.cardWidth() - CARD_PADDING * 2;
        int y = this.cardTop() + CARD_PADDING - (int) Math.round(this.cardScrollOffset);

        y = this.addSectionLabel(x, y, w, "Add to " + group.label());

        EditBox search = new EditBox(this.font, x, y, w, SEARCH_HEIGHT, Component.literal("Search"));
        search.setMaxLength(64);
        search.setHint(Component.literal("Search items..."));
        search.setValue(this.itemPickerFilter);
        search.setResponder(query -> {
            this.itemPickerFilter = query;
            if (this.itemCandidateGrid != null) {
                this.itemCandidateGrid.setFilter(query);
            }
        });
        this.addCardWidget(search);
        y += SEARCH_HEIGHT + ROW_GAP;

        Set<ResourceLocation> selected = group.blacklist() ? this.companion.getWorkJobBlacklist(job) : this.companion.getWorkJobWhitelist(job);
        List<Item> available = new ArrayList<>();
        for (Item item : group.category().candidates()) {
            if (!selected.contains(BuiltInRegistries.ITEM.getKey(item))) {
                available.add(item);
            }
        }

        int gridBottom = this.cardBottom() - CARD_PADDING - ROW_GAP - ROW_HEIGHT;
        int gridHeight = Math.max(40, gridBottom - y);
        this.itemCandidateGrid = new ItemCandidateGrid(x, y, w, gridHeight, available, this::pickWorkItem);
        this.itemCandidateGrid.setFilter(this.itemPickerFilter);
        this.addCardWidget(this.itemCandidateGrid);
        y += gridHeight + ROW_GAP;

        Button cancelButton = Button.builder(Component.literal("Cancel"), b -> this.closeItemPicker())
                .bounds(x, y, w, ROW_HEIGHT)
                .build();
        this.addCardWidget(cancelButton);
        y += ROW_HEIGHT;
        return y;
    }

    private int customizeLeftX() {
        return this.contentAreaX();
    }

    private int customizeRightX() {
        return this.customizeLeftX() + CUSTOMIZE_LEFT_WIDTH + CUSTOMIZE_GAP;
    }

    private void buildCustomizeCard() {
        if (!this.skinsScanned) {
            SkinLibrary.scan();
            this.skinsScanned = true;
        }

        int top = this.cardTop() + CARD_PADDING;
        int leftX = this.customizeLeftX();
        int rightX = this.customizeRightX();
        int searchWidth = CUSTOMIZE_LEFT_WIDTH - REFRESH_BUTTON_WIDTH - ROW_GAP;

        this.addRenderableWidget(new SectionLabel(leftX, top - 12, CUSTOMIZE_LEFT_WIDTH, Component.literal("Skins")));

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
                .bounds(leftX + searchWidth + ROW_GAP, top, REFRESH_BUTTON_WIDTH, SEARCH_HEIGHT)
                .build();
        this.addRenderableWidget(refreshButton);

        int gridTop = top + SEARCH_HEIGHT + ROW_GAP;
        int gridBottom = this.cardBottom();
        this.skinPickerGrid = new SkinPickerGrid(
                leftX, gridTop, CUSTOMIZE_LEFT_WIDTH, Math.max(CUSTOMIZE_GRID_MIN_HEIGHT, gridBottom - gridTop),
                this.companion::getSkinId, this::pickSkin
        );
        this.addRenderableWidget(this.skinPickerGrid);

        int previewSize = this.customizePreviewSize();
        int previewX = rightX + (CUSTOMIZE_RIGHT_WIDTH - previewSize) / 2;
        this.addRenderableWidget(new EntityPreviewPanel(previewX, top, previewSize, this.companion));

        int renameTop = top + previewSize + ROW_GAP + TITLE_ROW_HEIGHT;
        this.addRenderableWidget(new SectionLabel(rightX, renameTop - TITLE_ROW_HEIGHT, CUSTOMIZE_RIGHT_WIDTH, Component.literal("Name")));
        this.renameBox = new EditBox(this.font, rightX, renameTop, CUSTOMIZE_RIGHT_WIDTH, ROW_HEIGHT, Component.literal("Name"));
        this.renameBox.setMaxLength(CompanionEntity.MAX_NAME_LENGTH);
        Component existingName = this.companion.getCustomName();
        this.renameBox.setValue(existingName != null ? existingName.getString() : "");
        this.renameBox.setHint(Component.literal("Companion name"));
        this.addRenderableWidget(this.renameBox);

        Button renameButton = Button.builder(Component.literal("Rename"), b -> this.renameCompanion())
                .bounds(rightX, renameTop + ROW_HEIGHT + ROW_GAP, CUSTOMIZE_RIGHT_WIDTH, ROW_HEIGHT)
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

    private int customizePreviewSize() {
        int top = this.cardTop() + CARD_PADDING;
        int available = this.cardBottom() - top - ROW_GAP - CUSTOMIZE_NAME_SECTION_HEIGHT;
        return Mth.clamp(available, CUSTOMIZE_PREVIEW_MIN_SIZE, Math.min(CUSTOMIZE_PREVIEW_MAX_SIZE, CUSTOMIZE_RIGHT_WIDTH));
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

    private void setWorkRadius(int radius) {
        this.companion.setWorkRadius(radius);
        PacketDistributor.sendToServer(new SetWorkRadiusPayload(this.companion.getId(), radius));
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

    private void toggleWorkRadiusVisibility() {
        WorkRadiusDebugState.toggle(this.companion.getId());
        this.rebuild();
    }

    private void returnHome() {
        PacketDistributor.sendToServer(new RequestDismissalPayload(this.companion.getId()));
        this.onClose();
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (!this.cardWidgets.isEmpty() && this.cardMaxScroll > 0 && this.isOverCard(mouseX, mouseY)) {
            this.cardScrollOffset = Mth.clamp(this.cardScrollOffset - scrollY * SCROLL_STEP, 0, this.cardMaxScroll);
            this.rebuild();
            return true;
        }
        if (this.activeTab == Tab.WORK && !this.workListWidgets.isEmpty() && this.workListMaxScroll > 0
                && this.isOverWorkListColumn(mouseX, mouseY)) {
            this.workListScrollOffset = Mth.clamp(this.workListScrollOffset - scrollY * SCROLL_STEP, 0, this.workListMaxScroll);
            this.rebuild();
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        this.renderWorkListBackground(guiGraphics);
        super.render(guiGraphics, mouseX, mouseY, partialTick);
        this.renderWorkListWidgets(guiGraphics, mouseX, mouseY, partialTick);
        this.renderWorkListBorder(guiGraphics);
        this.renderCardBackgrounds(guiGraphics);
        this.renderCardWidgets(guiGraphics, mouseX, mouseY, partialTick);
        guiGraphics.drawCenteredString(this.font, this.companion.getDisplayName(), this.width / 2, TITLE_Y, 0xFFFFFF);
        this.renderWorkListTooltips(guiGraphics, mouseX, mouseY);
    }

    private void renderWorkListTooltips(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        if (this.activeTab != Tab.WORK || mouseY < this.cardTop() || mouseY >= this.cardBottom()) {
            return;
        }
        for (AbstractWidget widget : this.workListWidgets) {
            if (widget instanceof WorkJobRow row && row.isTierBadgeHovered(mouseX, mouseY)) {
                guiGraphics.renderTooltip(this.font, row.tierTooltip(), Optional.empty(), mouseX, mouseY);
                return;
            }
        }
    }

    private void renderWorkListWidgets(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        if (this.activeTab != Tab.WORK || this.workListWidgets.isEmpty()) {
            return;
        }
        int x1 = this.workListX();
        int y1 = this.cardTop();
        int x2 = x1 + this.workListWidth();
        int y2 = this.cardBottom();
        guiGraphics.enableScissor(x1, y1, x2, y2);
        for (AbstractWidget widget : this.workListWidgets) {
            widget.render(guiGraphics, mouseX, mouseY, partialTick);
        }
        guiGraphics.disableScissor();

        if (this.workListMaxScroll > 0) {
            int trackX = x2 - SCROLLBAR_WIDTH - 2;
            int trackY1 = y1 + 2;
            int trackY2 = y2 - 2;
            guiGraphics.fill(trackX, trackY1, trackX + SCROLLBAR_WIDTH, trackY2, 0x33FFFFFF);
            int trackHeight = trackY2 - trackY1;
            int visibleHeight = y2 - WORK_LIST_TOP_PADDING - (y1 + WORK_LIST_TOP_PADDING);
            int handleHeight = Math.max(12, (int) ((double) visibleHeight / this.workListContentHeight * trackHeight));
            int handleY = trackY1 + (int) ((trackHeight - handleHeight) * (this.workListScrollOffset / this.workListMaxScroll));
            guiGraphics.fill(trackX, handleY, trackX + SCROLLBAR_WIDTH, handleY + handleHeight, ACCENT_COLOR());
        }
    }

    private void renderCardWidgets(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        if (this.cardWidgets.isEmpty()) {
            return;
        }
        int x1 = this.cardX();
        int y1 = this.cardTop();
        int x2 = x1 + this.cardWidth();
        int y2 = this.cardBottom();
        guiGraphics.enableScissor(x1, y1, x2, y2);
        for (AbstractWidget widget : this.cardWidgets) {
            widget.render(guiGraphics, mouseX, mouseY, partialTick);
        }
        guiGraphics.disableScissor();

        if (this.cardMaxScroll > 0) {
            int trackX = x2 - SCROLLBAR_WIDTH - 2;
            int trackY1 = y1 + 2;
            int trackY2 = y2 - 2;
            guiGraphics.fill(trackX, trackY1, trackX + SCROLLBAR_WIDTH, trackY2, 0x33FFFFFF);
            int trackHeight = trackY2 - trackY1;
            int visibleHeight = y2 - CARD_PADDING - (y1 + CARD_PADDING);
            int handleHeight = Math.max(12, (int) ((double) visibleHeight / this.cardContentHeight * trackHeight));
            int handleY = trackY1 + (int) ((trackHeight - handleHeight) * (this.cardScrollOffset / this.cardMaxScroll));
            guiGraphics.fill(trackX, handleY, trackX + SCROLLBAR_WIDTH, handleY + handleHeight, ACCENT_COLOR());
        }
    }

    private void renderWorkListBackground(GuiGraphics guiGraphics) {
        if (this.activeTab != Tab.WORK) {
            return;
        }
        drawPanelFill(guiGraphics, this.workListX(), this.cardTop(), this.workListX() + this.workListWidth(), this.cardBottom());
    }

    private void renderWorkListBorder(GuiGraphics guiGraphics) {
        if (this.activeTab != Tab.WORK) {
            return;
        }
        drawPanelBorder(guiGraphics, this.workListX(), this.cardTop(), this.workListX() + this.workListWidth(), this.cardBottom());
    }

    private void renderCardBackgrounds(GuiGraphics guiGraphics) {
        if (this.activeTab == Tab.CUSTOMIZE) {
            int leftX = this.customizeLeftX();
            int top = this.cardTop() + CARD_PADDING;
            drawPanel(guiGraphics, leftX - 4, top - 4, leftX + CUSTOMIZE_LEFT_WIDTH + 4, this.cardBottom() + 4);
            int rightX = this.customizeRightX();
            int previewSize = this.customizePreviewSize();
            drawPanel(guiGraphics, rightX - 4, top - 4, rightX + CUSTOMIZE_RIGHT_WIDTH + 4, top + previewSize + ROW_GAP + CUSTOMIZE_NAME_SECTION_HEIGHT + 4);
            return;
        }
        drawPanel(guiGraphics, this.cardX(), this.cardTop(), this.cardX() + this.cardWidth(), this.cardBottom());
    }

    private static void drawPanel(GuiGraphics guiGraphics, int x1, int y1, int x2, int y2) {
        drawPanelFill(guiGraphics, x1, y1, x2, y2);
        drawPanelBorder(guiGraphics, x1, y1, x2, y2);
    }

    private static void drawPanelFill(GuiGraphics guiGraphics, int x1, int y1, int x2, int y2) {
        guiGraphics.fill(x1, y1, x2, y2, CARD_BG);
    }

    private static void drawPanelBorder(GuiGraphics guiGraphics, int x1, int y1, int x2, int y2) {
        guiGraphics.fill(x1, y1, x2, y1 + 1, CARD_BORDER);
        guiGraphics.fill(x1, y2 - 1, x2, y2, CARD_BORDER);
        guiGraphics.fill(x1, y1, x1 + 1, y2, CARD_BORDER);
        guiGraphics.fill(x2 - 1, y1, x2, y2, CARD_BORDER);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    public static void open(CompanionEntity companion) {
        Minecraft.getInstance().setScreen(new CompanionScreen(companion));
    }

    private static void drawTrack(GuiGraphics g, int x, int y, int w, double fraction) {
        g.fill(x, y, x + w, y + 2, 0x33FFFFFF);
        int fillEndX = x + (int) Math.round(w * fraction);
        g.fill(x, y, fillEndX, y + 2, ACCENT_COLOR());
    }

    private static int centeredTextY(int boxY, int boxHeight, int textHeight) {
        return boxY + Math.round((boxHeight - textHeight) / 2.0F);
    }

    private static final class NavRailButton extends AbstractWidget {
        private final Item icon;
        private final boolean active;
        private final Runnable onClick;

        NavRailButton(int x, int y, int width, int height, Component label, Item icon, boolean active, Runnable onClick) {
            super(x, y, width, height, label);
            this.icon = icon;
            this.active = active;
            this.onClick = onClick;
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            if (this.active) {
                g.fill(this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height, 0x334FD1A5);
                g.fill(this.getX(), this.getY(), this.getX() + 2, this.getY() + this.height, ACCENT_COLOR());
            } else if (this.isHovered) {
                g.fill(this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height, 0x1AFFFFFF);
            }

            int iconX = this.getX() + 6;
            int iconY = this.getY() + (this.height - NAV_ICON_SIZE) / 2;
            g.renderItem(new ItemStack(this.icon), iconX, iconY);

            Font font = Minecraft.getInstance().font;
            int textX = iconX + NAV_ICON_SIZE + 8;
            int textY = centeredTextY(this.getY(), this.height, font.lineHeight);
            g.drawString(font, this.getMessage(), textX, textY, this.active ? 0xFFFFFFFF : 0xFFCCCCCC, false);
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            if (this.active || !this.isMouseOver(mouseX, mouseY) || button != 0) {
                return false;
            }
            this.onClick.run();
            return true;
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput narrationElementOutput) {
            narrationElementOutput.add(NarratedElementType.TITLE, this.getMessage());
        }
    }

    private static final class SectionLabel extends AbstractWidget {
        SectionLabel(int x, int y, int w, Component text) {
            super(x, y, w, 10, text);
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            g.drawString(Minecraft.getInstance().font, this.getMessage(), this.getX(), this.getY(), 0xB3FFFFFF, false);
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

    private static final class FieldRow extends AbstractWidget {
        private final Component value;
        private final Runnable onClick;

        FieldRow(int x, int y, int w, int h, Component label, Component value, Runnable onClick) {
            super(x, y, w, h, label);
            this.value = value;
            this.onClick = onClick;
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            g.fill(this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height, this.isHovered ? 0x24FFFFFF : 0x14FFFFFF);
            Font font = Minecraft.getInstance().font;
            int textY = centeredTextY(this.getY(), this.height, font.lineHeight);
            g.drawString(font, this.getMessage(), this.getX() + 6, textY, 0xB3FFFFFF, false);

            Component arrow = Component.literal(">");
            int arrowWidth = font.width(arrow);
            int arrowX = this.getX() + this.width - 6 - arrowWidth;
            g.drawString(font, arrow, arrowX, textY, 0x80FFFFFF, false);
            int valueWidth = font.width(this.value);
            g.drawString(font, this.value, arrowX - 6 - valueWidth, textY, 0xFFFFFFFF, false);
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            if (button != 0 || !this.isMouseOver(mouseX, mouseY)) {
                return false;
            }
            this.onClick.run();
            return true;
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput narrationElementOutput) {
            narrationElementOutput.add(NarratedElementType.TITLE, this.getMessage());
        }
    }

    private static final class ConfirmButton extends AbstractWidget {
        private final boolean armed;
        private final Runnable onClick;

        ConfirmButton(int x, int y, int w, int h, Component label, boolean armed, Runnable onClick) {
            super(x, y, w, h, label);
            this.armed = armed;
            this.onClick = onClick;
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            int bg = this.armed
                    ? (this.isHovered ? 0xFFEB6656 : DANGER_COLOR())
                    : (this.isHovered ? 0xFFA0A0A0 : 0xFF8B8B8B);
            g.fill(this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height, bg);
            Font font = Minecraft.getInstance().font;
            g.drawCenteredString(font, this.getMessage(), this.getX() + this.width / 2, centeredTextY(this.getY(), this.height, font.lineHeight), 0xFFFFFFFF);
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            if (button != 0 || !this.isMouseOver(mouseX, mouseY)) {
                return false;
            }
            this.onClick.run();
            return true;
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput narrationElementOutput) {
            narrationElementOutput.add(NarratedElementType.TITLE, this.getMessage());
        }
    }

    private static final class DropdownOptionRow extends AbstractWidget {
        private final boolean current;
        private final Runnable onClick;

        DropdownOptionRow(int x, int y, int w, int h, Component label, boolean current, Runnable onClick) {
            super(x, y, w, h, label);
            this.current = current;
            this.onClick = onClick;
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            int bg = this.current ? 0x334FD1A5 : (this.isHovered ? 0x24FFFFFF : 0x14FFFFFF);
            g.fill(this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height, bg);
            if (this.current) {
                g.fill(this.getX(), this.getY(), this.getX() + 2, this.getY() + this.height, ACCENT_COLOR());
            }
            Font font = Minecraft.getInstance().font;
            int textY = centeredTextY(this.getY(), this.height, font.lineHeight);
            g.drawString(font, this.getMessage(), this.getX() + 8, textY, this.current ? 0xFFFFFFFF : 0xD9FFFFFF, false);
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            if (button != 0 || !this.isMouseOver(mouseX, mouseY)) {
                return false;
            }
            this.onClick.run();
            return true;
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput narrationElementOutput) {
            narrationElementOutput.add(NarratedElementType.TITLE, this.getMessage());
        }
    }

    private static final class ToggleRow extends AbstractWidget {
        private final boolean on;
        private final Consumer<Boolean> onToggle;

        ToggleRow(int x, int y, int w, int h, Component label, boolean on, Consumer<Boolean> onToggle) {
            super(x, y, w, h, label);
            this.on = on;
            this.onToggle = onToggle;
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            g.fill(this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height, this.isHovered ? 0x24FFFFFF : 0x14FFFFFF);
            Font font = Minecraft.getInstance().font;
            int textY = centeredTextY(this.getY(), this.height, font.lineHeight);
            g.drawString(font, this.getMessage(), this.getX() + 6, textY, 0xD9FFFFFF, false);

            int switchWidth = 26;
            int switchHeight = 12;
            int switchX = this.getX() + this.width - 6 - switchWidth;
            int switchY = this.getY() + (this.height - switchHeight) / 2;
            g.fill(switchX, switchY, switchX + switchWidth, switchY + switchHeight, this.on ? ACCENT_COLOR() : 0x4DFFFFFF);
            int knobSize = switchHeight - 4;
            int knobX = this.on ? switchX + switchWidth - knobSize - 2 : switchX + 2;
            g.fill(knobX, switchY + 2, knobX + knobSize, switchY + 2 + knobSize, 0xFFFFFFFF);
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            if (button != 0 || !this.isMouseOver(mouseX, mouseY)) {
                return false;
            }
            this.onToggle.accept(!this.on);
            return true;
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput narrationElementOutput) {
            narrationElementOutput.add(NarratedElementType.TITLE, this.getMessage());
        }
    }

    private static void drawDashedBorder(GuiGraphics g, int x, int y, int size, int color) {
        drawDashedBorder(g, x, y, size, size, color);
    }

    private static void drawDashedBorder(GuiGraphics g, int x, int y, int w, int h, int color) {
        int dash = 3;
        int step = dash + 2;
        for (int i = 0; i < w; i += step) {
            int len = Math.min(dash, w - i);
            g.fill(x + i, y, x + i + len, y + 1, color);
            g.fill(x + i, y + h - 1, x + i + len, y + h, color);
        }
        for (int i = 0; i < h; i += step) {
            int len = Math.min(dash, h - i);
            g.fill(x, y + i, x + 1, y + i + len, color);
            g.fill(x + w - 1, y + i, x + w, y + i + len, color);
        }
    }

    private static final class ItemSlotCell extends AbstractWidget {
        private final Item item;
        private final Runnable onClick;

        ItemSlotCell(int x, int y, int size, Item item, Runnable onClick) {
            super(x, y, size, size, item != null ? item.getDefaultInstance().getHoverName() : Component.literal("Add item"));
            this.item = item;
            this.onClick = onClick;
            this.setTooltip(Tooltip.create(this.getMessage()));
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            int boxSize = this.width;
            Font font = Minecraft.getInstance().font;
            if (this.item != null) {
                int border = this.isHovered ? 0xFFAAAAAA : 0xFF555555;
                g.fill(this.getX(), this.getY(), this.getX() + boxSize, this.getY() + boxSize, border);
                g.fill(this.getX() + 1, this.getY() + 1, this.getX() + boxSize - 1, this.getY() + boxSize - 1, 0xFF1E1E1E);
                int iconX = this.getX() + (boxSize - 16) / 2;
                int iconY = this.getY() + (boxSize - 16) / 2;
                g.renderItem(new ItemStack(this.item), iconX, iconY);
                g.fill(this.getX() + boxSize - 7, this.getY(), this.getX() + boxSize, this.getY() + 7, 0xCCE2574C);
            } else {
                int color = this.isHovered ? ACCENT_COLOR() : 0x66FFFFFF;
                drawDashedBorder(g, this.getX(), this.getY(), boxSize, color);
                g.drawCenteredString(font, Component.literal("+"), this.getX() + boxSize / 2, this.getY() + boxSize / 2 - font.lineHeight / 2, color);
            }
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            if (button != 0 || !this.isMouseOver(mouseX, mouseY)) {
                return false;
            }
            this.onClick.run();
            return true;
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput narrationElementOutput) {
            narrationElementOutput.add(NarratedElementType.TITLE, this.getMessage());
        }
    }

    private static final class ItemCandidateGrid extends AbstractWidget {
        private static final int CELL_WIDTH = 64;
        private static final int CELL_HEIGHT = 34;

        private final List<Item> allItems;
        private final Consumer<Item> onPick;
        private List<Item> visible;
        private String filter = "";
        private String lastFilterApplied;
        private double scrollOffset;

        ItemCandidateGrid(int x, int y, int w, int h, List<Item> items, Consumer<Item> onPick) {
            super(x, y, w, h, Component.literal("Items"));
            this.allItems = items;
            this.visible = items;
            this.onPick = onPick;
        }

        void setFilter(String filter) {
            this.filter = filter == null ? "" : filter.toLowerCase(Locale.ROOT);
        }

        private int columns() {
            return Math.max(1, this.width / CELL_WIDTH);
        }

        private List<Item> filtered() {
            if (this.filter.isEmpty()) {
                return this.allItems;
            }
            List<Item> result = new ArrayList<>();
            for (Item item : this.allItems) {
                if (item.getDefaultInstance().getHoverName().getString().toLowerCase(Locale.ROOT).contains(this.filter)) {
                    result.add(item);
                }
            }
            return result;
        }

        private int maxScroll(int columns) {
            int rows = (this.visible.size() + columns - 1) / columns;
            int contentHeight = rows * CELL_HEIGHT;
            return Math.max(0, contentHeight - this.height);
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            if (!this.filter.equals(this.lastFilterApplied)) {
                this.visible = this.filtered();
                this.lastFilterApplied = this.filter;
            }

            g.fill(this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height, 0x33000000);

            Font font = Minecraft.getInstance().font;
            if (this.visible.isEmpty()) {
                g.drawWordWrap(font, Component.literal("No matches"), this.getX() + 4, this.getY() + 4, this.width - 8, 0xAAAAAA);
                return;
            }

            int columns = this.columns();
            this.scrollOffset = Mth.clamp(this.scrollOffset, 0, this.maxScroll(columns));

            g.enableScissor(this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height);
            for (int i = 0; i < this.visible.size(); i++) {
                int col = i % columns;
                int row = i / columns;
                int cellX = this.getX() + col * CELL_WIDTH;
                int cellY = this.getY() + row * CELL_HEIGHT - (int) this.scrollOffset;
                if (cellY + CELL_HEIGHT < this.getY() || cellY > this.getY() + this.height) {
                    continue;
                }
                Item item = this.visible.get(i);
                boolean hovered = mouseX >= cellX && mouseX < cellX + CELL_WIDTH && mouseY >= cellY && mouseY < cellY + CELL_HEIGHT;
                if (hovered) {
                    g.fill(cellX, cellY, cellX + CELL_WIDTH, cellY + CELL_HEIGHT, 0x33FFFFFF);
                }
                g.renderItem(new ItemStack(item), cellX + 4, cellY + 4);
                String name = item.getDefaultInstance().getHoverName().getString();
                int maxWidth = CELL_WIDTH - 22;
                String label = font.width(name) <= maxWidth ? name : font.plainSubstrByWidth(name, maxWidth - font.width("...")) + "...";
                g.drawString(font, Component.literal(label), cellX + 22, cellY + 8, 0xFFFFFFFF, false);
            }
            g.disableScissor();
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            if (button != 0 || !this.isMouseOver(mouseX, mouseY)) {
                return false;
            }
            int columns = this.columns();
            for (int i = 0; i < this.visible.size(); i++) {
                int col = i % columns;
                int row = i / columns;
                int cellX = this.getX() + col * CELL_WIDTH;
                int cellY = this.getY() + row * CELL_HEIGHT - (int) this.scrollOffset;
                if (mouseX >= cellX && mouseX < cellX + CELL_WIDTH && mouseY >= cellY && mouseY < cellY + CELL_HEIGHT) {
                    this.onPick.accept(this.visible.get(i));
                    return true;
                }
            }
            return true;
        }

        @Override
        public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
            if (!this.isMouseOver(mouseX, mouseY)) {
                return false;
            }
            this.scrollOffset = Mth.clamp(this.scrollOffset - scrollY * (CELL_HEIGHT / 2.0), 0, this.maxScroll(this.columns()));
            return true;
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput narrationElementOutput) {
            narrationElementOutput.add(NarratedElementType.TITLE, Component.literal("Item picker"));
        }
    }

    private static final class WorkJobRow extends AbstractWidget {
        private static final int ICON_INSET = 4;
        private static final int TIER_BADGE_WIDTH = 14;
        private static final int TIER_BADGE_HEIGHT = 12;
        private static final int TIER_BADGE_GAP_TO_DOT = 6;

        private final Item icon;
        private final boolean enabled;
        private final boolean active;
        private final int tier;
        private final Consumer<Boolean> onToggleEnabled;
        private final IntConsumer onSetTier;
        private final Runnable onSelect;

        WorkJobRow(
                int x, int y, int w, int h, Component label, Item icon, boolean enabled, boolean active, int tier,
                Consumer<Boolean> onToggleEnabled, IntConsumer onSetTier, Runnable onSelect
        ) {
            super(x, y, w, h, label);
            this.icon = icon;
            this.enabled = enabled;
            this.active = active;
            this.tier = tier;
            this.onToggleEnabled = onToggleEnabled;
            this.onSetTier = onSetTier;
            this.onSelect = onSelect;
        }

        private int dotX() {
            return this.getX() + this.width - 14;
        }

        private int dotSize() {
            return 8;
        }

        static int tierBadgeX(int rowX, int rowWidth) {
            return rowX + rowWidth - 14 - TIER_BADGE_GAP_TO_DOT - TIER_BADGE_WIDTH;
        }

        private int tierBadgeY() {
            return this.getY() + (this.height - TIER_BADGE_HEIGHT) / 2;
        }

        boolean isTierBadgeHovered(double mouseX, double mouseY) {
            int badgeX = tierBadgeX(this.getX(), this.width);
            int badgeY = this.tierBadgeY();
            return mouseX >= badgeX && mouseX < badgeX + TIER_BADGE_WIDTH
                    && mouseY >= badgeY && mouseY < badgeY + TIER_BADGE_HEIGHT;
        }

        List<Component> tierTooltip() {
            return List.of(
                    Component.literal("Priority tier " + this.tier + " (1 runs first, 4 last)"),
                    Component.literal("Left click: more urgent. Right click: less urgent."),
                    Component.literal("Equal tiers take turns, longest-waiting job first.")
            );
        }

        static void drawTierBadge(GuiGraphics g, int badgeX, int rowY, int rowHeight, int tier, boolean enabled, boolean hovered) {
            int badgeY = rowY + (rowHeight - TIER_BADGE_HEIGHT) / 2;
            int accent = ACCENT_COLOR() & 0x00FFFFFF;
            int border = hovered ? 0xCCFFFFFF : 0x33FFFFFF;
            int fill;
            int textColor;
            if (!enabled) {
                fill = 0x1AFFFFFF;
                textColor = 0xFFAAAAAA;
            } else if (tier == 1) {
                fill = accent | 0xFF000000;
                textColor = 0xFF1E1E1E;
            } else if (tier == 2) {
                fill = accent | 0x80000000;
                textColor = 0xFFFFFFFF;
            } else if (tier == 3) {
                fill = 0x33FFFFFF;
                textColor = 0xFFFFFFFF;
            } else {
                fill = 0x1AFFFFFF;
                textColor = 0xFFAAAAAA;
            }
            g.fill(badgeX, badgeY, badgeX + TIER_BADGE_WIDTH, badgeY + TIER_BADGE_HEIGHT, fill);
            g.fill(badgeX, badgeY, badgeX + TIER_BADGE_WIDTH, badgeY + 1, border);
            g.fill(badgeX, badgeY + TIER_BADGE_HEIGHT - 1, badgeX + TIER_BADGE_WIDTH, badgeY + TIER_BADGE_HEIGHT, border);
            g.fill(badgeX, badgeY, badgeX + 1, badgeY + TIER_BADGE_HEIGHT, border);
            g.fill(badgeX + TIER_BADGE_WIDTH - 1, badgeY, badgeX + TIER_BADGE_WIDTH, badgeY + TIER_BADGE_HEIGHT, border);
            Font font = Minecraft.getInstance().font;
            String label = Integer.toString(tier);
            int textX = badgeX + (TIER_BADGE_WIDTH - font.width(label)) / 2;
            int textY = centeredTextY(badgeY, TIER_BADGE_HEIGHT, font.lineHeight);
            g.drawString(font, label, textX, textY, textColor, false);
        }

        private int cycledTier(int direction) {
            int span = CompanionEntity.MAX_JOB_TIER - CompanionEntity.MIN_JOB_TIER + 1;
            int index = Math.floorMod(this.tier - CompanionEntity.MIN_JOB_TIER + direction, span);
            return CompanionEntity.MIN_JOB_TIER + index;
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            int bg;
            int border;
            if (this.active) {
                bg = 0x334FD1A5;
                border = ACCENT_COLOR();
            } else if (!this.enabled) {
                bg = 0x26E2574C;
                border = 0x80E2574C;
            } else {
                bg = this.isHovered ? 0x1FFFFFFF : 0x14FFFFFF;
                border = 0x33FFFFFF;
            }
            g.fill(this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height, bg);
            g.fill(this.getX(), this.getY(), this.getX() + this.width, this.getY() + 1, border);
            g.fill(this.getX(), this.getY() + this.height - 1, this.getX() + this.width, this.getY() + this.height, border);

            int iconX = this.getX() + ICON_INSET;
            int iconY = this.getY() + (this.height - 16) / 2;
            g.renderItem(new ItemStack(this.icon), iconX, iconY);

            Font font = Minecraft.getInstance().font;
            int textX = iconX + 18;
            int textY = centeredTextY(this.getY(), this.height, font.lineHeight);
            g.drawString(font, this.getMessage(), textX, textY, this.enabled ? 0xFFFFFFFF : 0xFFAAAAAA, false);

            int dotX = this.dotX();
            int dotY = this.getY() + (this.height - this.dotSize()) / 2;
            g.fill(dotX, dotY, dotX + this.dotSize(), dotY + this.dotSize(), this.enabled ? ACCENT_COLOR() : 0x66FFFFFF);

            drawTierBadge(g, tierBadgeX(this.getX(), this.width), this.getY(), this.height, this.tier, this.enabled, this.isTierBadgeHovered(mouseX, mouseY));
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            if (!this.isMouseOver(mouseX, mouseY)) {
                return false;
            }
            if (this.isTierBadgeHovered(mouseX, mouseY) && (button == 0 || button == 1)) {
                this.onSetTier.accept(this.cycledTier(button == 0 ? -1 : 1));
                return true;
            }
            if (button != 0) {
                return false;
            }
            int dotX = this.dotX();
            int dotY = this.getY() + (this.height - this.dotSize()) / 2;
            if (mouseX >= dotX && mouseX < dotX + this.dotSize() && mouseY >= dotY && mouseY < dotY + this.dotSize()) {
                this.onToggleEnabled.accept(!this.enabled);
                return true;
            }
            this.onSelect.run();
            return true;
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput narrationElementOutput) {
            narrationElementOutput.add(NarratedElementType.TITLE, this.getMessage());
        }
    }

    private static final class EntityPreviewPanel extends AbstractWidget {
        private final CompanionEntity companion;
        private float rotation;

        EntityPreviewPanel(int x, int y, int size, CompanionEntity companion) {
            super(x, y, size, size, Component.literal("Preview"));
            this.companion = companion;
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            g.fill(this.getX() - 1, this.getY() - 1, this.getX() + this.width + 1, this.getY() + this.height + 1, 0xFF555555);
            g.fill(this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height, 0xFF1E1E1E);
            this.rotation = (this.rotation + 0.5F) % 360.0F;
            EntityPreviewRenderer.renderRotating(
                    g, this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height, 0.0F, this.rotation, this.companion
            );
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

    private static final class RadiusSlider extends AbstractSliderButton {
        private final String title;
        private final int minRadius;
        private final int radiusSpan;
        private final IntConsumer onChange;

        RadiusSlider(int x, int y, int width, int height, String title, int minRadius, int maxRadius, int initialRadius, IntConsumer onChange) {
            super(x, y, width, height, Component.empty(), toSliderValue(minRadius, maxRadius, initialRadius));
            this.title = title;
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
            this.setMessage(Component.literal(this.title + ": " + this.currentRadius() + " blocks"));
        }

        @Override
        protected void applyValue() {
            this.onChange.accept(this.currentRadius());
        }

        @Override
        public void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            g.drawCenteredString(Minecraft.getInstance().font, this.getMessage(), this.getX() + this.width / 2, this.getY(), 0xFFFFFF);
            int trackY = this.getY() + 20;
            drawTrack(g, this.getX(), trackY, this.width, this.value);
            int knobX = this.getX() + (int) Math.round(this.width * this.value);
            g.fill(knobX - 3, trackY - 3, knobX + 3, trackY + 5, ACCENT_COLOR());
        }
    }

    private static final class StepSlider<T> extends AbstractSliderButton {
        private final List<T> steps;
        private final List<Component> stepLabels;
        private final String title;
        private final Consumer<T> onChange;

        StepSlider(int x, int y, int w, int h, String title, List<T> steps, List<Component> stepLabels, T initial, Consumer<T> onChange) {
            super(x, y, w, h, Component.empty(), toSliderValue(steps, initial));
            this.steps = steps;
            this.stepLabels = stepLabels;
            this.title = title;
            this.onChange = onChange;
            this.updateMessage();
        }

        private static <T> double toSliderValue(List<T> steps, T initial) {
            int idx = steps.indexOf(initial);
            if (idx < 0) {
                idx = 0;
            }
            return steps.size() <= 1 ? 0.0 : (double) idx / (steps.size() - 1);
        }

        private int currentIndex() {
            if (this.steps.size() <= 1) {
                return 0;
            }
            return Mth.clamp((int) Math.round(this.value * (this.steps.size() - 1)), 0, this.steps.size() - 1);
        }

        @Override
        protected void updateMessage() {
            this.setMessage(Component.literal(this.title + ": ").append(this.stepLabels.get(this.currentIndex())));
        }

        @Override
        protected void applyValue() {
            this.onChange.accept(this.steps.get(this.currentIndex()));
        }

        @Override
        public void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            g.drawCenteredString(Minecraft.getInstance().font, this.getMessage(), this.getX() + this.width / 2, this.getY(), 0xFFFFFF);
            int trackY = this.getY() + 20;
            drawTrack(g, this.getX(), trackY, this.width, this.value);
            int currentIndex = this.currentIndex();
            int stepCount = this.steps.size();
            for (int i = 0; i < stepCount; i++) {
                int tickX = stepCount <= 1 ? this.getX() : this.getX() + Mth.floor((double) i / (stepCount - 1) * this.width);
                boolean isCurrent = i == currentIndex;
                int size = isCurrent ? 6 : 4;
                int color = isCurrent ? ACCENT_COLOR() : 0x4DFFFFFF;
                g.fill(tickX - size / 2, trackY + 1 - size / 2, tickX + size / 2, trackY + 1 + size / 2, color);
            }
        }
    }
}
