package com.dorosz.dropzone.client.gui;

import com.dorosz.dropzone.config.DropzoneServerConfig;
import static com.dorosz.dropzone.client.gui.GuiTheme.ACCENT_COLOR;
import static com.dorosz.dropzone.client.gui.GuiTheme.centeredTextY;
import static com.dorosz.dropzone.client.gui.GuiTheme.drawPanel;
import static com.dorosz.dropzone.client.gui.GuiTheme.drawPanelBorder;
import static com.dorosz.dropzone.client.gui.GuiTheme.drawPanelFill;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.Predicate;

import javax.annotation.Nullable;

import com.dorosz.dropzone.ai.fishing.CompanionOpportunisticFishingGoal;
import com.dorosz.dropzone.ai.mining.CompanionMiningController;
import com.dorosz.dropzone.ai.mining.CompanionOpportunisticMiningGoal;
import com.dorosz.dropzone.ai.woodcutting.CompanionWoodCuttingController;
import com.dorosz.dropzone.client.growth.GrowthClientView;
import com.dorosz.dropzone.client.debug.HomeRadiusDebugState;
import com.dorosz.dropzone.client.debug.WorkRadiusDebugState;
import com.dorosz.dropzone.client.skin.SkinLibrary;
import com.dorosz.dropzone.entity.CombatProfile;
import com.dorosz.dropzone.entity.CombatStance;
import com.dorosz.dropzone.entity.LowHealthResponse;
import com.dorosz.dropzone.entity.CompanionCombat;
import com.dorosz.dropzone.entity.DodgeStyle;
import com.dorosz.dropzone.entity.CompanionPassive;
import com.dorosz.dropzone.entity.GuardStyle;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionInfoPanelEvent;
import com.dorosz.dropzone.entity.CompanionMode;
import com.dorosz.dropzone.entity.CompanionSpells;
import com.dorosz.dropzone.entity.HomeDuty;
import com.dorosz.dropzone.entity.FoodAtHand;
import com.dorosz.dropzone.entity.TetherDistance;
import com.dorosz.dropzone.entity.WorkJob;
import com.dorosz.dropzone.entity.WorkJobSettings;
import com.dorosz.dropzone.growth.network.GrowthDefinitionsPayload;
import com.dorosz.dropzone.growth.network.GrowthDefinitionsSink;
import com.dorosz.dropzone.growth.network.GrowthStatePayload;
import com.dorosz.dropzone.growth.network.GrowthStateSink;
import com.dorosz.dropzone.growth.network.RequestGrowthStatePayload;
import com.dorosz.dropzone.social.FoodTastes;
import com.dorosz.dropzone.social.GiftAffinity;
import com.dorosz.dropzone.social.GiftCategory;
import com.dorosz.dropzone.social.RelationshipTier;
import com.dorosz.dropzone.network.CompanionScreenPresencePayload;
import com.dorosz.dropzone.network.OpenCompanionInventoryPayload;
import com.dorosz.dropzone.network.PersonalityRosterPayload;
import com.dorosz.dropzone.network.PersonalityRosterSink;
import com.dorosz.dropzone.network.SetCompanionBioPayload;
import com.dorosz.dropzone.network.SetCompanionPersonalityPayload;
import com.dorosz.dropzone.network.ReleaseCompanionPayload;
import com.dorosz.dropzone.network.RequestDismissalPayload;
import com.dorosz.dropzone.network.SetAllWorkJobsEnabledPayload;
import com.dorosz.dropzone.network.SetCombatProfilePayload;
import com.dorosz.dropzone.network.SetCombatStancePayload;
import com.dorosz.dropzone.network.SetLowHealthResponsePayload;
import com.dorosz.dropzone.network.SetDodgeStylePayload;
import com.dorosz.dropzone.network.SetGuardStylePayload;
import com.dorosz.dropzone.network.SetPassivePayload;
import com.dorosz.dropzone.network.SetCompanionModePayload;
import com.dorosz.dropzone.network.SetCompanionNamePayload;
import com.dorosz.dropzone.network.SetCompanionSkinPayload;
import com.dorosz.dropzone.network.SetCompanionSkinUrlPayload;
import com.dorosz.dropzone.network.SetSkinUrlSlimPayload;
import com.dorosz.dropzone.network.SetHomeDutyPayload;
import com.dorosz.dropzone.network.SetHomeRadiusPayload;
import com.dorosz.dropzone.network.SetWorkRadiusPayload;
import com.dorosz.dropzone.network.SetBreaksEnabledPayload;
import com.dorosz.dropzone.network.SetSparsOnItsOwnPayload;
import com.dorosz.dropzone.network.SetBreakDurationPayload;
import com.dorosz.dropzone.network.SetJobTimerPayload;
import com.dorosz.dropzone.network.SetLanternEnabledPayload;
import com.dorosz.dropzone.network.SetFoodAtHandPayload;
import com.dorosz.dropzone.network.SetTetherDistancePayload;
import com.dorosz.dropzone.network.SetWanderRadiusPayload;
import com.dorosz.dropzone.network.SetWorkJobEnabledPayload;
import com.dorosz.dropzone.network.SetWorkJobTierPayload;
import com.dorosz.dropzone.network.SetWorkJobFieldPayload;
import com.dorosz.dropzone.network.SetWorkJobItemPayload;
import com.dorosz.dropzone.network.SetWorkJobSliderPayload;
import com.dorosz.dropzone.network.SetWorkJobTaskTogglePayload;
import com.dorosz.dropzone.network.StartHomeAssignmentPayload;
import com.dorosz.dropzone.worksite.ModWorkSiteItems;
import com.dorosz.dropzone.worksite.WorkSiteGuide;
import com.dorosz.dropzone.ranger.ModRangerItems;
import com.dorosz.dropzone.sparring.SparringRecord;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Checkbox;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.MultiLineEditBox;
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
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;

public class CompanionScreen extends Screen {
    enum Tab {
        BEHAVIOR("dropzone.screen.tab.behavior", Items.COMPASS),
        GROWTH("dropzone.screen.tab.growth", Items.EXPERIENCE_BOTTLE),
        INVENTORY("dropzone.screen.tab.inventory", Items.CHEST),
        HOME_BASE("dropzone.screen.tab.home_base", Items.RED_BED),
        WORK("dropzone.screen.tab.work", Items.CRAFTING_TABLE),
        CUSTOMIZE("dropzone.screen.tab.customize", Items.NAME_TAG),
        INFO("dropzone.screen.tab.info", Items.WRITTEN_BOOK);

        final Component label;
        final Item icon;

        Tab(String labelKey, Item icon) {
            this.label = Component.translatable(labelKey);
            this.icon = icon;
        }
    }

    private record ModeOption(CompanionMode mode, Component label) {}

    private CompanionMode shownMode;

    private record StanceOption(CombatStance stance, Component label) {}

    private record LowHealthOption(LowHealthResponse response, Component label) {}

    private record DodgeOption(DodgeStyle style, Component label) {}

    private record GuardOption(GuardStyle style, Component label) {}

    private record ProfileOption(CombatProfile profile, Component label) {}

    private record DutyOption(HomeDuty duty, Component label) {}

    private record HintTarget(AbstractWidget widget, BehaviorHintPanel.Content content) {}

    private record ChoiceEntry(Component label, boolean selected, boolean pickable, Runnable onPick, BehaviorHintPanel.Content hint) {}

    private enum ScrollingChoices {
        PROFILES,
        PASSIVES
    }

    private record ChoiceSection(Component number, Component subtitle, List<ChoiceEntry> entries, int firstVisible, ScrollingChoices scrolledAs) {}

    private record ChoiceScrollRegion(
            int boxLeft, int boxTop, int boxRight, int boxBottom, int trackX, int trackTop, int trackHeight, int optionCount, ScrollingChoices choices) {}

    private record TetherDistanceOption(TetherDistance value, Component label) {}

    private record FoodAtHandOption(FoodAtHand value, Component label) {}

    private record BehaviorToggle(String labelKey, BehaviorHints.Setting setting, boolean on, Consumer<Boolean> onToggle) {}

    private static final List<ModeOption> MODE_OPTIONS = List.of(
            new ModeOption(CompanionMode.FOLLOW, Component.translatable("dropzone.mode.follow")),
            new ModeOption(CompanionMode.STAY, Component.translatable("dropzone.mode.stay")),
            new ModeOption(CompanionMode.WANDER, Component.translatable("dropzone.mode.wander"))
    );

    private static final List<StanceOption> STANCE_OPTIONS = List.of(
            new StanceOption(CombatStance.PASSIVE, Component.translatable("dropzone.stance.passive")),
            new StanceOption(CombatStance.DEFENSIVE, Component.translatable("dropzone.stance.defensive")),
            new StanceOption(CombatStance.REACTIVE, Component.translatable("dropzone.stance.reactive")),
            new StanceOption(CombatStance.AGGRESSIVE, Component.translatable("dropzone.stance.aggressive"))
    );

    private static final List<LowHealthOption> LOW_HEALTH_OPTIONS = List.of(
            new LowHealthOption(LowHealthResponse.RETREAT_TO_HEAL, Component.translatable("dropzone.low_health.retreat_to_heal")),
            new LowHealthOption(LowHealthResponse.ALWAYS_RETREAT, Component.translatable("dropzone.low_health.always_retreat")),
            new LowHealthOption(LowHealthResponse.STAND_GROUND, Component.translatable("dropzone.low_health.stand_ground"))
    );

    private static final List<DodgeOption> DODGE_OPTIONS = List.of(
            new DodgeOption(DodgeStyle.NONE, Component.translatable("dropzone.dodge.none")),
            new DodgeOption(DodgeStyle.STEP, Component.translatable("dropzone.dodge.step")),
            new DodgeOption(DodgeStyle.ROLL, Component.translatable("dropzone.dodge.roll"))
    );

    private static final List<GuardOption> GUARD_OPTIONS = List.of(
            new GuardOption(GuardStyle.NONE, Component.translatable("dropzone.guard.none")),
            new GuardOption(GuardStyle.GUARD, Component.translatable("dropzone.guard.guard")),
            new GuardOption(GuardStyle.PARRYING, Component.translatable("dropzone.guard.parrying")),
            new GuardOption(GuardStyle.IMPACT_GUARD, Component.translatable("dropzone.guard.impact_guard"))
    );

    private static final List<ProfileOption> PROFILE_OPTIONS = List.of(
            new ProfileOption(CombatProfile.MELEE, Component.translatable("dropzone.profile.melee")),
            new ProfileOption(CombatProfile.RANGED, Component.translatable("dropzone.profile.ranged")),
            new ProfileOption(CombatProfile.ADAPTIVE, Component.translatable("dropzone.profile.adaptive")),
            new ProfileOption(CombatProfile.MELEE_FIRST, Component.translatable("dropzone.profile.melee_first")),
            new ProfileOption(CombatProfile.RANGER, Component.translatable("dropzone.profile.ranger"))
    );

    private static final List<ProfileOption> SPELL_PROFILE_OPTIONS = List.of(
            new ProfileOption(CombatProfile.SPELLCASTER, Component.translatable("dropzone.profile.spellcaster")),
            new ProfileOption(CombatProfile.CLERIC, Component.translatable("dropzone.profile.cleric")),
            new ProfileOption(CombatProfile.PALADIN, Component.translatable("dropzone.profile.paladin")),
            new ProfileOption(CombatProfile.MYSTIC_KNIGHT, Component.translatable("dropzone.profile.mystic_knight"))
    );

    private static final List<DutyOption> DUTY_OPTIONS = List.of(
            new DutyOption(HomeDuty.DEFEND_HOME, Component.translatable("dropzone.duty.defend_home"))
    );

    private static final List<TetherDistanceOption> TETHER_DISTANCE_OPTIONS = List.of(
            new TetherDistanceOption(TetherDistance.DEFAULT, Component.translatable("dropzone.tether.default")),
            new TetherDistanceOption(TetherDistance.LARGE, Component.translatable("dropzone.tether.large")),
            new TetherDistanceOption(TetherDistance.MAX, Component.translatable("dropzone.tether.max"))
    );
    private static final List<FoodAtHandOption> FOOD_AT_HAND_OPTIONS = java.util.Arrays.stream(FoodAtHand.values())
            .map(value -> new FoodAtHandOption(
                    value,
                    value == FoodAtHand.OFF
                            ? Component.translatable("dropzone.food_at_hand.off")
                            : Component.translatable("dropzone.food_at_hand.count", value.items())
            ))
            .toList();

    private record WorkFieldDef(String label, List<String> optionLabels) {}

    private record WorkSliderDef(String label, int[] steps, String unit) {}

    private record WorkChipGroupDef(String label, ItemCategory category, boolean blacklist) {}

    private record WorkToggleDef(String label) {}

    private record WorkCategoryDef(
            WorkJob job, String label, Item icon,
            @Nullable WorkFieldDef field, List<WorkSliderDef> sliders, List<WorkToggleDef> taskToggles, List<WorkChipGroupDef> chipGroups,
            @Nullable String hint
    ) {}

    private enum ItemCategory {
        ORES(tag("ores")),
        CROPS(tag("crops")),
        LOGS(item -> item.builtInRegistryHolder().is(ItemTags.LOGS));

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

    private static final WorkFieldDef AUTO_MANUAL_FIELD = new WorkFieldDef(
            "dropzone.screen.behavior.mode_label", List.of("dropzone.work_option.auto", "dropzone.work_option.manual")
    );

    private static final Map<WorkJob, String> JOB_OFF_NOTICES = Map.of(
            WorkJob.MINING, "dropzone.work_notice.mining_off",
            WorkJob.FISHING, "dropzone.work_notice.fishing_off"
    );

    private static final List<WorkCategoryDef> WORK_CATEGORIES = List.of(
            new WorkCategoryDef(
                    WorkJob.MINING, "dropzone.job.mining", Items.IRON_PICKAXE,
                    new WorkFieldDef("dropzone.work_field.mining_type", List.of("dropzone.work_option.scout")),
                    List.of(
                            new WorkSliderDef("dropzone.slider.search_radius", CompanionMiningController.SEARCH_RADIUS_STEPS, "dropzone.unit.blocks"),
                            new WorkSliderDef("dropzone.slider.following_range", CompanionOpportunisticMiningGoal.RANGE_STEPS, "dropzone.unit.blocks")
                    ),
                    List.of(
                            new WorkToggleDef("dropzone.work_toggle.free_roam_mining"),
                            new WorkToggleDef("dropzone.work_toggle.mine_while_following")
                    ),
                    List.of(
                            new WorkChipGroupDef("dropzone.chip_group.white_ores", ItemCategory.ORES, false),
                            new WorkChipGroupDef("dropzone.chip_group.black_ores", ItemCategory.ORES, true)
                    ),
                    "dropzone.work_hint.mining"
            ),
            new WorkCategoryDef(
                    WorkJob.FISHING, "dropzone.job.fishing", Items.FISHING_ROD,
                    null,
                    List.of(new WorkSliderDef("dropzone.slider.idle_radius", CompanionOpportunisticFishingGoal.IDLE_RADIUS_STEPS, "dropzone.unit.blocks")),
                    List.of(new WorkToggleDef("dropzone.work_toggle.fish_while_following")),
                    List.of(),
                    "dropzone.work_hint.fishing"
            ),
            new WorkCategoryDef(
                    WorkJob.FARMING, "dropzone.job.farming", Items.WHEAT,
                    AUTO_MANUAL_FIELD,
                    List.of(new WorkSliderDef("dropzone.slider.field_radius", new int[]{8, 16, 24, 32}, "dropzone.unit.blocks")),
                    List.of(),
                    List.of(
                            new WorkChipGroupDef("dropzone.chip_group.white_crops", ItemCategory.CROPS, false),
                            new WorkChipGroupDef("dropzone.chip_group.black_crops", ItemCategory.CROPS, true)
                    ),
                    null
            ),
            new WorkCategoryDef(
                    WorkJob.HUSBANDRY, "dropzone.job.husbandry", Items.EGG,
                    AUTO_MANUAL_FIELD,
                    List.of(
                            new WorkSliderDef("dropzone.slider.slaughter_threshold", new int[]{4, 6, 8, 10, 12}, "dropzone.unit.adults")
                    ),
                    List.of(
                            new WorkToggleDef("dropzone.work_toggle.collect_milk"), new WorkToggleDef("dropzone.work_toggle.shear_wool"),
                            new WorkToggleDef("dropzone.work_toggle.collect_eggs"),
                            new WorkToggleDef("dropzone.work_toggle.auto_slaughter"), new WorkToggleDef("dropzone.work_toggle.breed_animals")
                    ),
                    List.of(),
                    null
            ),
            new WorkCategoryDef(
                    WorkJob.WOOD_CUTTING, "dropzone.job.wood_cutting", Items.IRON_AXE,
                    AUTO_MANUAL_FIELD,
                    List.of(new WorkSliderDef("dropzone.slider.search_radius", CompanionWoodCuttingController.SEARCH_RADIUS_STEPS, "dropzone.unit.blocks")),
                    List.of(new WorkToggleDef("dropzone.work_toggle.free_roam_wood_cutting")),
                    List.of(
                            new WorkChipGroupDef("dropzone.chip_group.white_trees", ItemCategory.LOGS, false),
                            new WorkChipGroupDef("dropzone.chip_group.black_trees", ItemCategory.LOGS, true)
                    ),
                    null
            ),
            new WorkCategoryDef(
                    WorkJob.COOKING, "dropzone.job.cooking", Items.SMOKER,
                    AUTO_MANUAL_FIELD,
                    List.of(),
                    List.of(),
                    List.of(),
                    null
            ),
            new WorkCategoryDef(
                    WorkJob.SMELTING, "dropzone.job.smelting", Items.BLAST_FURNACE,
                    AUTO_MANUAL_FIELD,
                    List.of(),
                    List.of(),
                    List.of(),
                    null
            ),
            new WorkCategoryDef(
                    WorkJob.CRAFTING, "dropzone.job.crafting", Items.CRAFTING_TABLE,
                    AUTO_MANUAL_FIELD,
                    List.of(),
                    List.of(),
                    List.of(),
                    null
            ),
            new WorkCategoryDef(
                    WorkJob.COURIER, "dropzone.job.courier", Items.CHEST_MINECART,
                    AUTO_MANUAL_FIELD,
                    List.of(),
                    List.of(new WorkToggleDef("dropzone.work_toggle.collect_site_chests")),
                    List.of(),
                    "dropzone.work_hint.courier"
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

    private static final class WorkCategoryState {
        final int fieldOptionIndex;
        final int[] sliderIndices;
        final boolean[] taskToggleStates;
        final List<Set<ResourceLocation>> chipSelections = new ArrayList<>();

        WorkCategoryState(CompanionEntity companion, WorkCategoryDef def) {
            WorkJobSettings settings = companion.getWorkJobSettings(def.job());
            this.fieldOptionIndex = def.field() == null ? 0 : Mth.clamp(settings.fieldIndex(), 0, def.field().optionLabels().size() - 1);
            this.sliderIndices = padSliders(settings.sliderIndices(), def.sliders());
            this.taskToggleStates = padToggles(settings.taskToggles(), def.job(), def.taskToggles());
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

        private static boolean[] padToggles(boolean[] source, WorkJob job, List<WorkToggleDef> toggles) {
            boolean[] result = new boolean[toggles.size()];
            for (int i = 0; i < result.length; i++) {
                result[i] = i < source.length ? source[i] : job.defaultTaskToggle(i);
            }
            return result;
        }
    }

    private static final int NAV_ROW_HEIGHT = CanvasLayout.NAV_ROW_HEIGHT;
    private static final int NAV_ROW_GAP = CanvasLayout.NAV_ROW_GAP;
    private static final int NAV_ICON_SIZE = 16;
    private static final int GROWTH_REFRESH_TICKS = 40;

    private static final int WORK_ROW_HEIGHT = 22;
    private static final int WORK_ROW_GAP = 4;
    private static final int WORK_LIST_PADDING_X = 8;
    private static final int WORK_LIST_TOP_PADDING = 10;

    private static final int CARD_PADDING = 14;
    private static final int SCROLLBAR_WIDTH = 3;
    private static final double SCROLL_STEP = 16.0;

    private static final int ROW_HEIGHT = 20;
    private static final int ROW_GAP = 6;
    private static final int TITLE_ROW_HEIGHT = 16;
    private static final int SLIDER_HEIGHT = 30;
    private static final int CHOICE_SECTION_GAP = 10;

    private static final int SEARCH_HEIGHT = 18;
    private static final int REFRESH_BUTTON_WIDTH = 60;
    private static final int CUSTOMIZE_GRID_MIN_HEIGHT = 62;
    private static final int CUSTOMIZE_PREVIEW_MIN_SIZE = 70;
    private static final int CUSTOMIZE_TIGHT_PREVIEW_MIN_SIZE = 48;
    private static final int CUSTOMIZE_PREVIEW_MAX_SIZE = 220;
    private static final int CUSTOMIZE_NAME_SECTION_HEIGHT = TITLE_ROW_HEIGHT + ROW_HEIGHT + ROW_GAP + ROW_HEIGHT;
    private static final int CUSTOMIZE_SKIN_URL_SECTION_HEIGHT = ROW_GAP + TITLE_ROW_HEIGHT + ROW_HEIGHT + ROW_GAP + ROW_HEIGHT;
    private static final int SKIN_URL_CHECKBOX_WIDTH = 90;
    private static final int SKIN_URL_APPLY_MIN_WIDTH = 60;
    private static final int EDIT_BOX_TEXT_INSET = 8;

    private final CompanionEntity companion;

    private Tab activeTab;

    private boolean releaseArmed;

    private SkinPickerGrid skinPickerGrid;
    private EditBox renameBox;
    private EditBox skinUrlBox;
    private MultiLineEditBox bioEditBox;
    private ScrollableTextBox bioDisplay;
    private boolean bioEditing;
    private boolean skinsScanned;

    private WorkJob selectedWorkJob = WorkJob.MINING;
    private boolean showingWorkSiteGuide;
    private boolean showingControlsGuide;
    private boolean showingSparringGuide;

    private record ItemPickerTarget(WorkCategoryDef def, int groupIndex) {}

    private ItemPickerTarget itemPicker;
    private String itemPickerFilter = "";
    private ItemCandidateGrid<Item> itemCandidateGrid;

    private record FieldPickerContext(String title, List<Component> optionLabels, int currentIndex, IntConsumer onPick, @Nullable List<Component> optionTooltips) {}

    private FieldPickerContext fieldPicker;

    private CanvasLayout.Cluster layout = CanvasLayout.cluster(
            CanvasLayout.COMFORTABLE_WIDTH, CanvasLayout.COMFORTABLE_HEIGHT, CanvasLayout.ContentKind.CARD
    );

    private final List<AbstractWidget> cardWidgets = new ArrayList<>();
    private double cardScrollOffset;
    private int cardContentHeight;
    private int cardMaxScroll;
    private int cardViewportTop;
    private int cardContentTop;
    private final List<AbstractWidget> pinnedCardWidgets = new ArrayList<>();
    private final List<HintTarget> behaviorHintTargets = new ArrayList<>();
    private BehaviorHintPanel behaviorHintPanel;
    private CompanionPreviewFigure portraitFigure;
    private float behaviorTextScale = 1.0F;
    private BehaviorHintPanel.Content behaviorOverview;
    private int profileFirstVisible = -1;
    private int passiveFirstVisible = -1;
    private final List<ChoiceScrollRegion> choiceScrolls = new ArrayList<>();
    private ScrollingChoices choicesBeingDragged;

    private final GrowthTabPanel growthPanel;
    private Optional<GrowthClientView.Snapshot> growthSnapshot = Optional.empty();
    private GrowthDefinitionsPayload shownGrowthDefinitions;
    private GrowthStatePayload shownGrowthState;
    private int growthRefreshCountdown = GROWTH_REFRESH_TICKS;

    private final List<AbstractWidget> workListWidgets = new ArrayList<>();
    private double workListScrollOffset;
    private int workListContentHeight;
    private int workListMaxScroll;

    private CompanionScreen(CompanionEntity companion, Tab startingTab) {
        super(Component.translatable("dropzone.screen.companion.title"));
        this.companion = companion;
        this.activeTab = startingTab;
        this.growthPanel = new GrowthTabPanel(companion, this::rebuild);
        this.showingWorkSiteGuide = !hasAnyWorkJobEnabled(companion);
    }

    private static boolean hasAnyWorkJobEnabled(CompanionEntity companion) {
        for (WorkJob job : WorkJob.values()) {
            if (companion.isJobEnabled(job)) {
                return true;
            }
        }
        return false;
    }

    @Override
    protected void init() {
        this.rebuild();
    }

    @Override
    public void tick() {
        super.tick();
        if (this.companion.getMode() != this.shownMode || this.growthNeedsRebuild()) {
            this.rebuild();
        }
        if (GrowthClientView.tabAvailable() && --this.growthRefreshCountdown <= 0) {
            this.growthRefreshCountdown = GROWTH_REFRESH_TICKS;
            requestGrowthState(this.companion);
        }
    }

    private boolean growthNeedsRebuild() {
        if (GrowthDefinitionsSink.get().orElse(null) != this.shownGrowthDefinitions) {
            return true;
        }
        GrowthStatePayload state = GrowthStateSink.get(this.companion.getId()).orElse(null);
        if (state == this.shownGrowthState) {
            return false;
        }
        if (this.activeTab == Tab.GROWTH) {
            return true;
        }
        Optional<GrowthClientView.Snapshot> latest = GrowthClientView.snapshot(this.companion);
        boolean badgeChanged = GrowthClientView.picksWaiting(latest) != GrowthClientView.picksWaiting(this.growthSnapshot);
        this.shownGrowthState = state;
        this.growthSnapshot = latest;
        return badgeChanged;
    }

    private List<Tab> visibleTabs() {
        List<Tab> tabs = new ArrayList<>();
        boolean growthAvailable = GrowthClientView.tabAvailable();
        for (Tab tab : Tab.values()) {
            if (tab != Tab.GROWTH || growthAvailable) {
                tabs.add(tab);
            }
        }
        return tabs;
    }

    private CompanionPreviewFigure portraitFigure() {
        if (this.portraitFigure == null) {
            this.portraitFigure = new CompanionPreviewFigure();
        }
        return this.portraitFigure;
    }

    private void rebuild() {
        this.shownMode = this.companion.getMode();
        this.clearWidgets();
        this.cardWidgets.clear();
        this.pinnedCardWidgets.clear();
        this.behaviorHintTargets.clear();
        this.behaviorHintPanel = null;
        this.behaviorOverview = null;
        this.choiceScrolls.clear();
        this.workListWidgets.clear();
        this.skinPickerGrid = null;
        this.itemCandidateGrid = null;
        this.renameBox = null;
        this.skinUrlBox = null;
        this.bioEditBox = null;
        this.bioDisplay = null;
        this.shownGrowthDefinitions = GrowthDefinitionsSink.get().orElse(null);
        this.shownGrowthState = GrowthStateSink.get(this.companion.getId()).orElse(null);
        this.growthSnapshot = GrowthClientView.tabAvailable() ? GrowthClientView.snapshot(this.companion) : Optional.empty();
        if (!this.visibleTabs().contains(this.activeTab)) {
            this.activeTab = Tab.BEHAVIOR;
        }
        this.recomputeLayout();
        this.buildNavRail();

        if (this.activeTab == Tab.WORK) {
            this.buildWorkJobList();
        }

        this.cardViewportTop = this.cardTop();
        this.cardContentTop = this.cardTop() + CARD_PADDING;
        int finalY = this.cardContentTop;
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
        } else if (this.activeTab == Tab.INFO) {
            finalY = this.buildInfoCard();
        } else if (this.activeTab == Tab.GROWTH) {
            finalY = this.buildGrowthCard();
        }
        this.finalizeCardScrolling(this.cardContentTop, finalY);
    }

    private int buildGrowthCard() {
        int x = this.cardX() + CARD_PADDING;
        int w = this.cardWidth() - CARD_PADDING * 2;
        float textScale = ScaledText.currentScale();
        if (this.growthSnapshot.isPresent()) {
            int panelY = this.cardTop() + CARD_PADDING;
            boolean compact = CanvasLayout.compactHintPanel(this.cardBottom() - this.cardTop());
            int previewSize = CanvasLayout.hintPreviewSize(w, compact, BehaviorHintPanel.heightFor(compact, textScale));
            BehaviorHintPanel.Content overview = this.growthPanel.overview(
                    this.companion.getDisplayName(), this.growthSnapshot.get(), compact, BehaviorHintPanel.textWidthFor(w, previewSize), textScale
            );
            BehaviorHintPanel panel = new BehaviorHintPanel(x, panelY, w, compact, previewSize, textScale, overview);
            this.addPinnedCardWidget(panel);
            if (previewSize > 0) {
                this.addPinnedCardWidget(new StillPortraitPanel(
                        x + BehaviorHintPanel.PADDING, panelY + (panel.getHeight() - previewSize) / 2, previewSize, this.companion, this.portraitFigure()
                ));
            }
            this.cardViewportTop = panelY + panel.getHeight() + CanvasLayout.HINT_PANEL_GAP;
            this.cardContentTop = this.cardViewportTop;
        }
        int y = this.cardContentTop - (int) Math.round(this.cardScrollOffset);
        return this.growthPanel.build(x, y, w, textScale, this.growthSnapshot, this::addCardWidget);
    }

    private void recomputeLayout() {
        this.layout = CanvasLayout.cluster(this.width, this.height, this.layoutKind());
    }

    private CanvasLayout.ContentKind layoutKind() {
        return switch (this.activeTab) {
            case BEHAVIOR -> CanvasLayout.ContentKind.BEHAVIOR;
            case WORK -> CanvasLayout.ContentKind.WORK;
            case CUSTOMIZE -> CanvasLayout.ContentKind.CUSTOMIZE;
            default -> CanvasLayout.ContentKind.CARD;
        };
    }

    private int railX() {
        return this.layout.railX();
    }

    private int railWidth() {
        return this.layout.railWidth();
    }

    private int workListX() {
        return this.layout.workListX();
    }

    private int workListWidth() {
        return this.layout.workListWidth();
    }

    private int cardX() {
        return this.layout.cardX();
    }

    private int cardWidth() {
        return this.layout.cardWidth();
    }

    private int cardTop() {
        return this.layout.panelTop();
    }

    private int cardBottom() {
        return this.layout.panelBottom();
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
        int growthBadge = GrowthClientView.picksWaiting(this.growthSnapshot);
        for (Tab tab : this.visibleTabs()) {
            boolean active = tab == this.activeTab;
            int badge = tab == Tab.GROWTH ? growthBadge : 0;
            this.addRenderableWidget(new NavRailButton(
                    x, y, this.railWidth(), NAV_ROW_HEIGHT, tab.label, tab.icon, active, this.layout.rail().showsLabels(), badge, () -> this.selectTab(tab)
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
        this.growthPanel.disarm();
        this.cardScrollOffset = 0;
        this.profileFirstVisible = -1;
        this.passiveFirstVisible = -1;
        this.itemPicker = null;
        this.fieldPicker = null;
        this.bioEditing = false;
        this.showingControlsGuide = false;
        this.showingSparringGuide = false;
        this.rebuild();
    }

    private static List<ProfileOption> profileOptions() {
        if (!CompanionSpells.isPresent()) {
            return PROFILE_OPTIONS;
        }
        List<ProfileOption> options = new ArrayList<>(PROFILE_OPTIONS);
        options.addAll(SPELL_PROFILE_OPTIONS);
        return options;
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

    private AbstractWidget addPinnedCardWidget(AbstractWidget widget) {
        this.addWidget(widget);
        this.pinnedCardWidgets.add(widget);
        return widget;
    }

    private AbstractWidget addWorkListWidget(AbstractWidget widget) {
        this.addWidget(widget);
        this.workListWidgets.add(widget);
        return widget;
    }

    private int addFieldRow(int x, int y, int w, String labelKey, Component value, Runnable onClick) {
        return this.addFieldRow(x, y, w, Component.translatable(labelKey), value, onClick);
    }

    private int addFieldRow(int x, int y, int w, Component label, Component value, Runnable onClick) {
        this.addCardWidget(new FieldRow(x, y, w, ROW_HEIGHT, label, value, onClick));
        return y + ROW_HEIGHT + ROW_GAP;
    }

    private int addToggleRow(int x, int y, int w, String labelKey, boolean on, Consumer<Boolean> onToggle) {
        return this.addToggleRow(x, y, w, Component.translatable(labelKey), on, onToggle);
    }

    private int addToggleRow(int x, int y, int w, Component label, boolean on, Consumer<Boolean> onToggle) {
        this.addCardWidget(new ToggleRow(x, y, w, ROW_HEIGHT, label, on, onToggle));
        return y + ROW_HEIGHT + ROW_GAP;
    }

    private int addToggleGrid(int x, int y, int w, List<BehaviorToggle> toggles) {
        int widestLabel = toggles.stream()
                .mapToInt(toggle -> this.font.width(Component.translatable(toggle.labelKey())))
                .max()
                .orElse(0);
        int columns = Math.min(toggles.size(), CanvasLayout.toggleColumns(w, widestLabel));
        for (int i = 0; i < toggles.size(); i++) {
            BehaviorToggle toggle = toggles.get(i);
            int column = i % columns;
            Component label = Component.translatable(toggle.labelKey());
            this.addCardWidget(new ToggleRow(
                    CanvasLayout.toggleColumnX(x, w, columns, column), y, CanvasLayout.toggleCellWidth(w, columns, column),
                    ROW_HEIGHT, label, toggle.on(), toggle.onToggle()
            ));
            this.hintLastCardWidget(toggle.setting(), label);
            if (column == columns - 1 || i == toggles.size() - 1) {
                y += ROW_HEIGHT + ROW_GAP;
            }
        }
        return y;
    }

    private int addSectionLabel(int x, int y, int w, String textKey) {
        return this.addSectionLabel(x, y, w, Component.translatable(textKey));
    }

    private int addSectionLabel(int x, int y, int w, Component text) {
        this.addCardWidget(new SectionLabel(x, y, w, text));
        return y + TITLE_ROW_HEIGHT;
    }

    private int addInfoRow(int x, int y, int w, String labelKey, Component value) {
        return this.addInfoRow(x, y, w, Component.translatable(labelKey), value, 0xFFFFFFFF);
    }

    private int addInfoRow(int x, int y, int w, Component label, Component value, int valueColor) {
        this.addCardWidget(new InfoRow(x, y, w, ROW_HEIGHT, label, value, valueColor));
        return y + ROW_HEIGHT + ROW_GAP;
    }

    private int addWrappedTextRow(int x, int y, int w, Component text) {
        WrappedTextRow row = new WrappedTextRow(x, y, w, text);
        this.addCardWidget(row);
        return y + row.getHeight() + ROW_GAP;
    }

    private int buildBehaviorCard() {
        int x = this.cardX() + CARD_PADDING;
        int w = this.cardWidth() - CARD_PADDING * 2;
        int panelY = this.cardTop() + CARD_PADDING;
        Component name = this.companion.getDisplayName();

        CompanionMode mode = this.companion.getMode();
        CombatStance stance = this.companion.getStance();
        LowHealthResponse lowHealthResponse = this.companion.getLowHealthResponse();
        CombatProfile profile = this.companion.getProfile();
        List<ProfileOption> profileOptions = profileOptions();
        int profileIndex = indexOfCurrent(profileOptions, o -> o.profile() == profile);
        Component modeLabel = mode == CompanionMode.HOME
                ? Component.translatable("dropzone.mode.home")
                : MODE_OPTIONS.get(indexOfCurrent(MODE_OPTIONS, o -> o.mode() == mode)).label();
        Component stanceLabel = STANCE_OPTIONS.get(indexOfCurrent(STANCE_OPTIONS, o -> o.stance() == stance)).label();
        Component lowHealthLabel = LOW_HEALTH_OPTIONS.get(indexOfCurrent(LOW_HEALTH_OPTIONS, o -> o.response() == lowHealthResponse)).label();
        Component profileLabel = profileOptions.get(profileIndex).label();

        boolean compact = CanvasLayout.compactHintPanel(this.cardBottom() - this.cardTop());
        float textScale = ScaledText.currentScale();
        this.behaviorTextScale = textScale;
        int previewSize = CanvasLayout.hintPreviewSize(w, compact, BehaviorHintPanel.heightFor(compact, textScale));
        BehaviorHintPanel.Content overview = this.behaviorOverview(
                name, mode, stance, lowHealthResponse, stanceLabel, modeLabel, profileLabel, lowHealthLabel,
                compact, BehaviorHintPanel.textWidthFor(w, previewSize), textScale
        );
        BehaviorHintPanel panel = new BehaviorHintPanel(x, panelY, w, compact, previewSize, textScale, overview);
        this.addPinnedCardWidget(panel);
        if (previewSize > 0) {
            this.addPinnedCardWidget(new StillPortraitPanel(
                    x + BehaviorHintPanel.PADDING, panelY + (panel.getHeight() - previewSize) / 2, previewSize, this.companion, this.portraitFigure()
            ));
        }
        this.behaviorHintPanel = panel;
        this.behaviorOverview = overview;
        this.cardViewportTop = panelY + panel.getHeight() + CanvasLayout.HINT_PANEL_GAP;
        this.cardContentTop = this.cardViewportTop;
        int y = this.cardContentTop - (int) Math.round(this.cardScrollOffset);

        Component modeGroup = Component.translatable("dropzone.screen.behavior.mode_label");
        List<ChoiceEntry> modeEntries = new ArrayList<>();
        for (ModeOption option : MODE_OPTIONS) {
            modeEntries.add(new ChoiceEntry(
                    option.label(), option.mode() == mode, true, () -> this.selectMode(option.mode()),
                    this.optionHint(BehaviorHints.MODE, option.mode(), option.label(), modeGroup)
            ));
        }
        Component homeLabel = Component.translatable("dropzone.mode.home");
        boolean atHome = mode == CompanionMode.HOME;
        boolean hasHome = this.companion.getHomePos().isPresent();
        modeEntries.add(new ChoiceEntry(
                homeLabel, atHome, !atHome && hasHome, this::returnHome,
                atHome || hasHome
                        ? this.optionHint(BehaviorHints.MODE, CompanionMode.HOME, homeLabel, modeGroup)
                        : new BehaviorHintPanel.Content(
                                Component.translatable("dropzone.screen.behavior.hint_title", homeLabel),
                                Component.translatable(BehaviorHints.HOME_NEEDS_A_HOME_KEY),
                                List.of(modeGroup)
                        )
        ));

        Component stanceGroup = Component.translatable("dropzone.screen.behavior.stance_label");
        List<ChoiceEntry> stanceEntries = new ArrayList<>();
        for (StanceOption option : STANCE_OPTIONS) {
            stanceEntries.add(new ChoiceEntry(
                    option.label(), option.stance() == stance, true, () -> this.selectStance(option.stance()),
                    this.optionHint(BehaviorHints.STANCE, option.stance(), option.label(), stanceGroup)
            ));
        }

        Component lowHealthGroup = Component.translatable("dropzone.screen.behavior.low_health_label");
        List<ChoiceEntry> lowHealthEntries = new ArrayList<>();
        for (LowHealthOption option : LOW_HEALTH_OPTIONS) {
            lowHealthEntries.add(new ChoiceEntry(
                    option.label(), option.response() == lowHealthResponse, true, () -> this.selectLowHealthResponse(option.response()),
                    this.optionHint(BehaviorHints.LOW_HEALTH, option.response(), option.label(), lowHealthGroup)
            ));
        }

        Component profileGroup = Component.translatable("dropzone.screen.behavior.profile_label");
        List<ChoiceEntry> profileEntries = new ArrayList<>();
        for (int i = 0; i < profileOptions.size(); i++) {
            ProfileOption option = profileOptions.get(i);
            profileEntries.add(new ChoiceEntry(
                    option.label(), i == profileIndex, true, () -> this.selectProfile(option.profile()),
                    this.optionHint(BehaviorHints.PROFILE, option.profile(), option.label(), profileGroup)
            ));
        }

        this.profileFirstVisible = this.profileFirstVisible < 0
                ? CanvasLayout.firstVisibleChoiceShowing(profileIndex, profileEntries.size())
                : CanvasLayout.clampFirstVisibleChoice(this.profileFirstVisible, profileEntries.size());
        List<ChoiceSection> sections = new ArrayList<>(List.of(
                new ChoiceSection(Component.translatable("dropzone.screen.behavior.section.mode"),
                        Component.translatable("dropzone.screen.behavior.section.mode.subtitle"), modeEntries, 0, null),
                new ChoiceSection(Component.translatable("dropzone.screen.behavior.section.stance"),
                        Component.translatable("dropzone.screen.behavior.section.stance.subtitle"), stanceEntries, 0, null),
                new ChoiceSection(Component.translatable("dropzone.screen.behavior.section.low_health"),
                        Component.translatable("dropzone.screen.behavior.section.low_health.subtitle"), lowHealthEntries, 0, null),
                new ChoiceSection(Component.translatable("dropzone.screen.behavior.section.profile"),
                        Component.translatable("dropzone.screen.behavior.section.profile.subtitle"),
                        profileEntries, this.profileFirstVisible, ScrollingChoices.PROFILES)
        ));
        if (CompanionCombat.integration().offersDodgeAndGuardStyles()) {
            sections.add(this.dodgeSection());
            sections.add(this.guardSection());
            sections.add(this.passiveSection());
        }
        int columns = CanvasLayout.choiceColumns(w, textScale);
        int columnWidth = CanvasLayout.choiceColumnWidth(w, columns);
        int lineHeight = ScaledText.lineHeight(textScale);
        int subtitleLines = 1;
        for (ChoiceSection section : sections) {
            int needed = ScaledText.lineCount(this.font, section.subtitle(), columnWidth, textScale);
            subtitleLines = Math.max(subtitleLines, Math.min(ChoiceBox.MAX_SUBTITLE_LINES, needed));
        }
        for (int first = 0; first < sections.size(); first += columns) {
            int boxHeight = 0;
            for (int column = 0; column < columns && first + column < sections.size(); column++) {
                int options = CanvasLayout.visibleChoiceOptions(sections.get(first + column).entries().size());
                boxHeight = Math.max(boxHeight, CanvasLayout.choiceBoxHeight(options, lineHeight));
            }
            for (int column = 0; column < columns && first + column < sections.size(); column++) {
                int sectionX = x + column * (columnWidth + CanvasLayout.CHOICE_COLUMN_GAP);
                this.addChoiceSection(sectionX, y, columnWidth, boxHeight, subtitleLines, sections.get(first + column));
            }
            y += CanvasLayout.choiceBoxHeadingHeight(lineHeight, subtitleLines) + boxHeight + CHOICE_SECTION_GAP;
        }

        y = this.addSpellRows(x, y, w, profile);
        y = this.addRangerRows(x, y, w, profile);

        y = this.addSectionLabel(x, y, w, "dropzone.screen.behavior.other_settings");

        this.addCardWidget(new RadiusSlider(
                x, y, w, SLIDER_HEIGHT, "dropzone.screen.behavior.wander_radius",
                CompanionEntity.MIN_HOME_RADIUS, DropzoneServerConfig.largestHomeRadius(),
                this.companion.getWanderRadius(), this::setWanderRadius
        ));
        this.hintLastCardWidget(BehaviorHints.Setting.WANDER_RADIUS, Component.translatable("dropzone.screen.behavior.wander_radius"));
        y += SLIDER_HEIGHT + ROW_GAP;

        TetherDistance tether = this.companion.getTetherDistance();
        this.addCardWidget(new StepSlider<>(
                x, y, w, SLIDER_HEIGHT, "dropzone.screen.behavior.tether_distance",
                TETHER_DISTANCE_OPTIONS.stream().map(TetherDistanceOption::value).toList(),
                TETHER_DISTANCE_OPTIONS.stream().map(TetherDistanceOption::label).toList(),
                tether, this::selectTetherDistance
        ));
        this.hintLastCardWidget(BehaviorHints.Setting.TETHER_DISTANCE, Component.translatable("dropzone.screen.behavior.tether_distance"));
        y += SLIDER_HEIGHT + ROW_GAP;

        this.addCardWidget(new StepSlider<>(
                x, y, w, SLIDER_HEIGHT, "dropzone.screen.behavior.food_at_hand",
                FOOD_AT_HAND_OPTIONS.stream().map(FoodAtHandOption::value).toList(),
                FOOD_AT_HAND_OPTIONS.stream().map(FoodAtHandOption::label).toList(),
                this.companion.getFoodAtHand(), this::selectFoodAtHand
        ));
        this.hintLastCardWidget(BehaviorHints.Setting.FOOD_AT_HAND, Component.translatable("dropzone.screen.behavior.food_at_hand"));
        y += SLIDER_HEIGHT + ROW_GAP;

        y = this.addToggleGrid(x, y, w, List.of(
                new BehaviorToggle("dropzone.screen.behavior.use_lantern", BehaviorHints.Setting.USE_LANTERN,
                        this.companion.isLanternEnabled(), this::toggleLantern)
        ));

        y = this.addFieldRow(x, y, w, "dropzone.screen.behavior.allies_and_enemies", Component.empty(),
                () -> PlayerRelationsScreen.open(this, this.companion));
        this.hintLastCardWidget(BehaviorHints.Setting.ALLIES_AND_ENEMIES, Component.translatable("dropzone.screen.behavior.allies_and_enemies"));
        y = this.addFieldRow(x, y, w, "dropzone.screen.behavior.chat_settings", Component.empty(),
                () -> this.minecraft.setScreen(new ChatConfigScreen(this, viewerIsCreative() ? this.companion : null)));
        this.hintLastCardWidget(BehaviorHints.Setting.CHAT_SETTINGS, Component.translatable("dropzone.screen.behavior.chat_settings"));

        Component releaseLabel = Component.translatable(this.releaseArmed ? "dropzone.screen.behavior.release_confirm" : "dropzone.screen.behavior.release");
        this.addCardWidget(new ConfirmButton(x, y, w, ROW_HEIGHT, releaseLabel, this.releaseArmed, this::releaseCompanion));
        this.hintLastCardWidget(BehaviorHints.Setting.RELEASE, Component.translatable("dropzone.screen.behavior.release"));
        y += ROW_HEIGHT;
        return y;
    }

    private void addChoiceSection(int x, int y, int w, int boxHeight, int subtitleLines, ChoiceSection section) {
        float textScale = this.behaviorTextScale;
        int lineHeight = ScaledText.lineHeight(textScale);
        int headingHeight = CanvasLayout.choiceBoxHeadingHeight(lineHeight, subtitleLines);
        this.addCardWidget(new ChoiceBox(x, y, w, headingHeight + boxHeight, section.number(), section.subtitle(), subtitleLines, textScale));
        List<ChoiceEntry> entries = section.entries();
        int visible = CanvasLayout.visibleChoiceOptions(entries.size());
        int firstVisible = CanvasLayout.clampFirstVisibleChoice(section.firstVisible(), entries.size());
        boolean scrolls = entries.size() > visible;
        int innerX = x + CanvasLayout.CHOICE_BOX_PADDING;
        int innerWidth = w - 2 * CanvasLayout.CHOICE_BOX_PADDING;
        int contentTop = y + headingHeight + CanvasLayout.CHOICE_BOX_PADDING;
        int contentY = contentTop;
        int optionHeight = CanvasLayout.choiceOptionHeight(lineHeight);
        for (int i = firstVisible; i < firstVisible + visible; i++) {
            ChoiceEntry entry = entries.get(i);
            ChoiceButton button = new ChoiceButton(
                    innerX, contentY, innerWidth, optionHeight, entry.label(), entry.selected(), entry.pickable(), textScale, entry.onPick()
            );
            this.addCardWidget(button);
            this.behaviorHintTargets.add(new HintTarget(button, entry.hint()));
            contentY += optionHeight + CanvasLayout.CHOICE_OPTION_GAP;
        }
        if (scrolls && section.scrolledAs() != null) {
            int trackX = x + w - CanvasLayout.CHOICE_SCROLLBAR_WIDTH - 1;
            int trackHeight = contentY - CanvasLayout.CHOICE_OPTION_GAP - contentTop;
            this.addCardWidget(new ChoiceScrollBar(trackX, contentTop, trackHeight, entries.size(), firstVisible));
            this.choiceScrolls.add(new ChoiceScrollRegion(
                    x, y + headingHeight, x + w, y + headingHeight + boxHeight, trackX, contentTop, trackHeight, entries.size(), section.scrolledAs()
            ));
        }
    }

    private ChoiceScrollRegion choiceScrollAt(double mouseX, double mouseY, boolean trackOnly) {
        if (mouseY < this.cardViewportTop || mouseY >= this.cardBottom()) {
            return null;
        }
        for (ChoiceScrollRegion region : this.choiceScrolls) {
            boolean over = trackOnly
                    ? mouseX >= region.trackX() - 1 && mouseX < region.boxRight()
                            && mouseY >= region.trackTop() && mouseY < region.trackTop() + region.trackHeight()
                    : mouseX >= region.boxLeft() && mouseX < region.boxRight() && mouseY >= region.boxTop() && mouseY < region.boxBottom();
            if (over) {
                return region;
            }
        }
        return null;
    }

    private ChoiceScrollRegion choiceScrollOf(ScrollingChoices choices) {
        for (ChoiceScrollRegion region : this.choiceScrolls) {
            if (region.choices() == choices) {
                return region;
            }
        }
        return null;
    }

    private int firstVisibleOf(ScrollingChoices choices) {
        return choices == ScrollingChoices.PASSIVES ? this.passiveFirstVisible : this.profileFirstVisible;
    }

    private void showChoicesFrom(ChoiceScrollRegion region, int first) {
        int clamped = CanvasLayout.clampFirstVisibleChoice(first, region.optionCount());
        if (clamped == this.firstVisibleOf(region.choices())) {
            return;
        }
        if (region.choices() == ScrollingChoices.PASSIVES) {
            this.passiveFirstVisible = clamped;
        } else {
            this.profileFirstVisible = clamped;
        }
        this.rebuild();
    }

    private void dragChoicesTo(double mouseY) {
        ChoiceScrollRegion region = this.choicesBeingDragged == null ? null : this.choiceScrollOf(this.choicesBeingDragged);
        if (region != null) {
            this.showChoicesFrom(
                    region, CanvasLayout.firstVisibleChoiceForThumbCentre(mouseY, region.trackTop(), region.trackHeight(), region.optionCount()));
        }
    }

    private BehaviorHintPanel.Content optionHint(String group, Enum<?> value, Component optionLabel, Component groupLabel) {
        return new BehaviorHintPanel.Content(
                Component.translatable("dropzone.screen.behavior.hint_title", optionLabel),
                Component.translatable(BehaviorHints.optionKey(group, value)),
                List.of(groupLabel)
        );
    }

    private void hintLastCardWidget(BehaviorHints.Setting setting, Component settingName) {
        AbstractWidget widget = this.cardWidgets.get(this.cardWidgets.size() - 1);
        this.behaviorHintTargets.add(new HintTarget(widget, new BehaviorHintPanel.Content(
                Component.translatable("dropzone.screen.behavior.hint_title", settingName),
                Component.translatable(setting.key()),
                List.of(Component.translatable("dropzone.screen.behavior.other_settings"))
        )));
    }

    private BehaviorHintPanel.Content behaviorOverview(
            Component name, CompanionMode mode, CombatStance stance, LowHealthResponse lowHealthResponse,
            Component stanceLabel, Component modeLabel, Component profileLabel, Component lowHealthLabel,
            boolean compact, int textWidth, float textScale
    ) {
        Component title = Component.translatable(
                "dropzone.screen.behavior.overview_title", stanceLabel, Component.translatable(BehaviorHints.nounKey(mode))
        );
        Component modeClause = Component.translatable(BehaviorHints.overviewModeKey(mode), name);
        Component stanceClause = Component.translatable(BehaviorHints.overviewStanceKey(stance));
        Component text = !compact && ScaledText.unitsFor(textWidth, textScale) >= BehaviorHintPanel.FULL_OVERVIEW_MIN_TEXT_WIDTH
                ? Component.translatable(
                        "dropzone.screen.behavior.overview.text", modeClause, stanceClause,
                        Component.translatable(BehaviorHints.overviewLowHealthKey(lowHealthResponse), name)
                )
                : Component.translatable("dropzone.screen.behavior.overview.text_short", modeClause, stanceClause);
        List<Component> chips = List.of(
                this.chip("dropzone.screen.behavior.mode_label", modeLabel),
                this.chip("dropzone.screen.behavior.profile_label", profileLabel),
                this.chip("dropzone.screen.behavior.low_health_label", lowHealthLabel)
        );
        if (!BehaviorHintPanel.chipsFit(this.font, chips, textWidth, textScale)) {
            chips = List.of(modeLabel, profileLabel, lowHealthLabel);
        }
        return new BehaviorHintPanel.Content(title, text, chips);
    }

    private Component chip(String groupKey, Component value) {
        return Component.translatable("dropzone.screen.behavior.chip", Component.translatable(groupKey), value);
    }

    private int addSpellRows(int x, int y, int w, CombatProfile profile) {
        if (!profile.castsSpells()) {
            return y;
        }
        List<Component> rows = SpellListText.rows(this.companion, profile);
        if (rows.isEmpty()) {
            return y;
        }
        y = this.addSectionLabel(x, y, w, SpellListText.title(profile));
        for (Component row : rows) {
            y = this.addWrappedTextRow(x, y, w, row);
        }
        return y;
    }

    private int addRangerRows(int x, int y, int w, CombatProfile profile) {
        if (profile != CombatProfile.RANGER) {
            return y;
        }
        y = this.addSectionLabel(x, y, w, "dropzone.screen.behavior.ranger_title");
        y = this.addGuideRow(x, y, w, Items.PAPER, Component.translatable("dropzone.screen.behavior.ranger_recipe"));
        y = this.addGuideRow(x, y, w, ModRangerItems.ANIMAL_TAG.get(), Component.translatable("dropzone.screen.behavior.ranger_register"));
        return this.addGuideRow(x, y, w, ModRangerItems.ANIMAL_TAG.get(), Component.translatable("dropzone.screen.behavior.ranger_slot"));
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

        y = this.addSectionLabel(x, y, w, "dropzone.screen.home_base.title");

        this.addCardWidget(new SectionLabel(x, y, w, positionStatus(
                Component.translatable("dropzone.screen.home_base.home_label"), this.companion.getHomePos()
        )));
        y += 12;
        Button setHomeButton = Button.builder(Component.translatable("dropzone.screen.home_base.set_home"), b -> this.setHome())
                .bounds(x, y, w, ROW_HEIGHT)
                .build();
        this.addCardWidget(setHomeButton);
        y += ROW_HEIGHT + ROW_GAP;

        this.addCardWidget(new RadiusSlider(
                x, y, w, SLIDER_HEIGHT, "dropzone.screen.home_base.home_radius",
                CompanionEntity.MIN_HOME_RADIUS, DropzoneServerConfig.largestHomeRadius(),
                this.companion.getHomeRadius(), this::setRadius
        ));
        y += SLIDER_HEIGHT + ROW_GAP;

        this.addCardWidget(new RadiusSlider(
                x, y, w, SLIDER_HEIGHT, "dropzone.screen.home_base.work_radius",
                CompanionEntity.MIN_WORK_RADIUS, DropzoneServerConfig.largestWorkRadius(),
                this.companion.getWorkRadius(), this::setWorkRadius
        ));
        y += SLIDER_HEIGHT + ROW_GAP;

        boolean showingRadius = HomeRadiusDebugState.isVisible(this.companion.getId());
        y = this.addToggleRow(x, y, w, "dropzone.screen.home_base.show_home_radius", showingRadius, enabled -> this.toggleRadiusVisibility());

        boolean showingWorkRadius = WorkRadiusDebugState.isVisible(this.companion.getId());
        y = this.addToggleRow(x, y, w, "dropzone.screen.home_base.show_work_radius", showingWorkRadius, enabled -> this.toggleWorkRadiusVisibility());

        y = this.addSectionLabel(x, y, w, "dropzone.screen.home_base.duties_title");
        for (DutyOption option : DUTY_OPTIONS) {
            boolean enabled = this.companion.isDutyEnabled(option.duty());
            y = this.addToggleRow(x, y, w, option.label(), enabled, on -> this.toggleDuty(option.duty(), on));
        }

        boolean hasHome = this.companion.getHomePos().isPresent();
        Button returnHomeButton = Button.builder(Component.translatable("dropzone.screen.home_base.return_home"), b -> this.returnHome())
                .bounds(x, y, w, ROW_HEIGHT)
                .build();
        returnHomeButton.active = hasHome;
        this.addCardWidget(returnHomeButton);
        y += ROW_HEIGHT;
        return y;
    }

    private void buildWorkJobList() {
        int x = this.workListX() + WORK_LIST_PADDING_X;
        int w = this.workListWidth() - 2 * WORK_LIST_PADDING_X;
        int naturalStartY = this.cardTop() + WORK_LIST_TOP_PADDING;
        int y = naturalStartY - (int) Math.round(this.workListScrollOffset);

        this.addWorkListWidget(new WorkSiteGuideListRow(
                x, y, w, WORK_ROW_HEIGHT, Component.translatable(WorkSiteGuide.TITLE_KEY), ModWorkSiteItems.WORK_SITE_MARKER.get(),
                this.showingWorkSiteGuide, this::openWorkSiteGuide
        ));
        y += WORK_ROW_HEIGHT + WORK_ROW_GAP;

        this.addWorkListWidget(new SectionLabel(x, y, w, Component.translatable("dropzone.screen.work.job_priorities")));
        y += TITLE_ROW_HEIGHT;

        for (WorkJob job : WorkJob.values()) {
            WorkCategoryDef def = defFor(job);
            boolean enabled = this.companion.isJobEnabled(job);
            boolean active = !this.showingWorkSiteGuide && job == this.selectedWorkJob;
            this.addWorkListWidget(new WorkJobRow(
                    x, y, w, WORK_ROW_HEIGHT, Component.translatable(def.label()), def.icon(), enabled, active,
                    this.companion.getJobTier(job),
                    on -> this.toggleWorkJobEnabled(job, on),
                    tier -> this.setWorkJobTier(job, tier),
                    () -> this.selectWorkCategory(job)
            ));
            y += WORK_ROW_HEIGHT + WORK_ROW_GAP;
        }

        int buttonWidth = (w - ROW_GAP) / 2;
        Button enableAllButton = Button.builder(Component.translatable("dropzone.screen.work.enable_all"), b -> this.setAllJobsEnabled(true))
                .bounds(x, y, buttonWidth, ROW_HEIGHT)
                .build();
        this.addWorkListWidget(enableAllButton);
        Button disableAllButton = Button.builder(Component.translatable("dropzone.screen.work.disable_all"), b -> this.setAllJobsEnabled(false))
                .bounds(x + buttonWidth + ROW_GAP, y, buttonWidth, ROW_HEIGHT)
                .build();
        this.addWorkListWidget(disableAllButton);
        y += ROW_HEIGHT + ROW_GAP;

        this.addWorkListWidget(new BreakStatusLabel(x, y, w, this.companion));
        y += BREAK_STATUS_HEIGHT + ROW_GAP;

        this.addWorkListWidget(new ToggleRow(
                x, y, w, ROW_HEIGHT, Component.translatable("dropzone.screen.work.take_breaks"),
                this.companion.isBreaksEnabled(), this::setBreaksEnabled
        ));
        y += ROW_HEIGHT + ROW_GAP;

        this.addWorkListWidget(new ToggleRow(
                x, y, w, ROW_HEIGHT, Component.translatable("dropzone.screen.work.spars_on_its_own"),
                this.companion.sparsOnItsOwn(), this::setSparsOnItsOwn
        ));
        y += ROW_HEIGHT + ROW_GAP;

        List<Integer> breakSteps = new ArrayList<>();
        for (int ticks = CompanionEntity.MIN_BREAK_DURATION_TICKS; ticks <= CompanionEntity.MAX_BREAK_DURATION_TICKS; ticks += CompanionEntity.BREAK_DURATION_STEP_TICKS) {
            breakSteps.add(ticks);
        }
        List<Component> breakStepLabels = breakSteps.stream().map(CompanionScreen::formatBreakDuration).toList();
        this.addWorkListWidget(new StepSlider<>(
                x, y, w, SLIDER_HEIGHT, "dropzone.screen.work.break_duration", breakSteps, breakStepLabels,
                this.companion.getBreakDurationTicks(), this::setBreakDurationTicks
        ));
        y += SLIDER_HEIGHT + ROW_GAP;

        List<Integer> jobTimerSteps = new ArrayList<>();
        for (int ticks : CompanionEntity.JOB_TIMER_STEP_TICKS) {
            jobTimerSteps.add(ticks);
        }
        List<Component> jobTimerLabels = jobTimerSteps.stream().map(CompanionScreen::formatJobTimer).toList();
        this.addWorkListWidget(new StepSlider<>(
                x, y, w, SLIDER_HEIGHT, "dropzone.screen.work.job_timer", jobTimerSteps, jobTimerLabels,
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

    private static Component formatJobTimer(int ticks) {
        return Component.translatable("dropzone.unit.minutes_short", ticks / 1200);
    }

    private void setJobTimerTicks(int ticks) {
        this.companion.setJobTimerTicks(ticks);
        PacketDistributor.sendToServer(new SetJobTimerPayload(this.companion.getId(), ticks));
    }

    private static final int BREAK_STATUS_HEIGHT = 10;

    private static Component formatBreakDuration(int ticks) {
        int totalSeconds = ticks / 20;
        int minutes = totalSeconds / 60;
        int seconds = totalSeconds % 60;
        if (minutes == 0) {
            return Component.translatable("dropzone.unit.seconds_short", seconds);
        }
        if (seconds == 0) {
            return Component.translatable("dropzone.unit.minutes_short", minutes);
        }
        return Component.translatable("dropzone.unit.minutes_seconds_short", minutes, seconds);
    }

    private void setSparsOnItsOwn(boolean allowed) {
        this.companion.setSparsOnItsOwn(allowed);
        PacketDistributor.sendToServer(new SetSparsOnItsOwnPayload(this.companion.getId(), allowed));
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
            Component text = Component.translatable("dropzone.status.on_break", formatBreakDuration(remainingSeconds * 20));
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
        this.showingWorkSiteGuide = false;
        this.cardScrollOffset = 0;
        this.itemPicker = null;
        this.fieldPicker = null;
        this.rebuild();
    }

    private void openWorkSiteGuide() {
        this.showingWorkSiteGuide = true;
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
        this.openFieldPicker(title, optionLabels, currentIndex, onPick, null);
    }

    private void openFieldPicker(
            String title, List<Component> optionLabels, int currentIndex, IntConsumer onPick, @Nullable List<Component> optionTooltips
    ) {
        this.fieldPicker = new FieldPickerContext(title, optionLabels, currentIndex, onPick, optionTooltips);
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

        y = this.addSectionLabel(x, y, w, Component.translatable("dropzone.screen.field_picker.select_title", Component.translatable(context.title())));

        for (int i = 0; i < context.optionLabels().size(); i++) {
            boolean current = i == context.currentIndex();
            int picked = i;
            DropdownOptionRow row = new DropdownOptionRow(x, y, w, ROW_HEIGHT, context.optionLabels().get(i), current, () -> {
                context.onPick().accept(picked);
                this.closeFieldPicker();
            });
            Component tooltip = context.optionTooltips() == null ? null : context.optionTooltips().get(i);
            if (tooltip != null) {
                row.setTooltip(Tooltip.create(tooltip));
            }
            this.addCardWidget(row);
            y += ROW_HEIGHT + ROW_GAP;
        }

        Button cancelButton = Button.builder(Component.translatable("gui.cancel"), b -> this.closeFieldPicker())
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

    private int buildWorkSiteGuideCard() {
        int x = this.cardX() + CARD_PADDING;
        int w = this.cardWidth() - CARD_PADDING * 2;
        int y = this.cardTop() + CARD_PADDING - (int) Math.round(this.cardScrollOffset);

        y = this.addSectionLabel(x, y, w, WorkSiteGuide.TITLE_KEY);
        y = this.addWrappedTextRow(x, y, w, Component.translatable(WorkSiteGuide.INTRO_KEY));
        for (WorkSiteGuide.Section section : WorkSiteGuide.sections()) {
            y = this.addSectionLabel(x, y + ROW_GAP, w, section.titleKey());
            for (WorkSiteGuide.Step step : section.steps()) {
                y = this.addGuideStepRow(x, y, w, step);
            }
        }
        return y;
    }

    private int addGuideStepRow(int x, int y, int w, WorkSiteGuide.Step step) {
        Item icon = BuiltInRegistries.ITEM.get(ResourceLocation.parse(step.iconItemId()));
        Component text = Component.translatable(step.text().key(), step.text().arguments().toArray());
        return this.addGuideRow(x, y, w, icon, text);
    }

    private int addGuideRow(int x, int y, int w, Item icon, Component text) {
        GuideStepRow row = new GuideStepRow(x, y, w, icon, text);
        this.addCardWidget(row);
        return y + row.getHeight() + ROW_GAP;
    }

    private int buildWorkCard() {
        if (this.showingWorkSiteGuide) {
            return this.buildWorkSiteGuideCard();
        }
        WorkCategoryDef def = defFor(this.selectedWorkJob);
        if (this.itemPicker != null && this.itemPicker.def() == def) {
            return this.buildItemPickerCard(this.itemPicker);
        }
        WorkCategoryState state = new WorkCategoryState(this.companion, def);

        int x = this.cardX() + CARD_PADDING;
        int w = this.cardWidth() - CARD_PADDING * 2;
        int y = this.cardTop() + CARD_PADDING - (int) Math.round(this.cardScrollOffset);

        y = this.addSectionLabel(x, y, w, Component.translatable("dropzone.screen.work.category_title", Component.translatable(def.label())));
        if (def.job() == WorkJob.CRAFTING) {
            y = this.addWrappedTextRow(x, y, w, Component.translatable("dropzone.screen.work.crafting_bills_1"));
            return this.addWrappedTextRow(x, y, w, Component.translatable("dropzone.screen.work.crafting_bills_2"));
        }
        if (def.job() == WorkJob.COOKING) {
            y = this.addWrappedTextRow(x, y, w, Component.translatable("dropzone.screen.work.cooking_bills_1"));
            return this.addWrappedTextRow(x, y, w, Component.translatable("dropzone.screen.work.station_bills_2"));
        }
        if (def.job() == WorkJob.SMELTING) {
            y = this.addWrappedTextRow(x, y, w, Component.translatable("dropzone.screen.work.smelting_bills_1"));
            return this.addWrappedTextRow(x, y, w, Component.translatable("dropzone.screen.work.station_bills_2"));
        }

        WorkFieldDef fieldDef = def.field();
        if (fieldDef != null) {
            List<String> fieldLabels = fieldDef.optionLabels();
            Component fieldValue = Component.translatable(fieldLabels.get(state.fieldOptionIndex));
            List<Component> fieldOptionComponents = fieldLabels.stream().<Component>map(Component::translatable).toList();
            y = this.addFieldRow(x, y, w, fieldDef.label(), fieldValue, () -> this.openFieldPicker(
                    fieldDef.label(), fieldOptionComponents, state.fieldOptionIndex, picked -> this.setWorkField(def, state, picked)
            ));
        }

        if (def.hint() != null) {
            y = this.addWrappedTextRow(x, y, w, Component.translatable(def.hint()));
        }
        String jobOffNotice = JOB_OFF_NOTICES.get(def.job());
        if (jobOffNotice != null && !this.companion.isJobEnabled(def.job())) {
            y = this.addWrappedTextRow(x, y, w, Component.translatable(jobOffNotice).withStyle(ChatFormatting.GOLD));
        }

        for (int sliderIndex = 0; sliderIndex < def.sliders().size(); sliderIndex++) {
            WorkSliderDef sliderDef = def.sliders().get(sliderIndex);
            List<Integer> steps = new ArrayList<>();
            for (int step : sliderDef.steps()) {
                steps.add(step);
            }
            List<Component> stepLabels = steps.stream().<Component>map(v -> Component.translatable(sliderDef.unit(), v)).toList();
            int currentSliderIndex = sliderIndex;
            this.addCardWidget(new StepSlider<>(
                    x, y, w, SLIDER_HEIGHT, sliderDef.label(), steps, stepLabels,
                    steps.get(state.sliderIndices[sliderIndex]),
                    picked -> this.setWorkSliderIndex(def, state, currentSliderIndex, steps.indexOf(picked))
            ));
            y += SLIDER_HEIGHT + ROW_GAP;
        }

        for (int toggleIndex = 0; toggleIndex < def.taskToggles().size(); toggleIndex++) {
            String labelKey = def.taskToggles().get(toggleIndex).label();
            boolean on = state.taskToggleStates[toggleIndex];
            int currentToggleIndex = toggleIndex;
            y = this.addToggleRow(x, y, w, labelKey, on, value -> this.setWorkTaskToggle(def, state, currentToggleIndex, value));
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

        y = this.addSectionLabel(x, y, w, Component.translatable("dropzone.screen.work.add_to_group", Component.translatable(group.label())));
        y = this.addItemSearchBox(x, y, w);

        Set<ResourceLocation> selected = group.blacklist() ? this.companion.getWorkJobBlacklist(job) : this.companion.getWorkJobWhitelist(job);
        List<Item> available = new ArrayList<>();
        for (Item item : group.category().candidates()) {
            if (!selected.contains(BuiltInRegistries.ITEM.getKey(item))) {
                available.add(item);
            }
        }

        int gridBottom = this.cardBottom() - CARD_PADDING - ROW_GAP - ROW_HEIGHT;
        int gridHeight = Math.max(40, gridBottom - y);
        this.itemCandidateGrid = ItemCandidateGrid.ofItems(x, y, w, gridHeight, available, this::pickWorkItem);
        this.itemCandidateGrid.setFilter(this.itemPickerFilter);
        this.addCardWidget(this.itemCandidateGrid);
        y += gridHeight + ROW_GAP;

        Button cancelButton = Button.builder(Component.translatable("gui.cancel"), b -> this.closeItemPicker())
                .bounds(x, y, w, ROW_HEIGHT)
                .build();
        this.addCardWidget(cancelButton);
        y += ROW_HEIGHT;
        return y;
    }

    private int addItemSearchBox(int x, int y, int w) {
        EditBox search = new EditBox(this.font, x, y, w, SEARCH_HEIGHT, Component.translatable("dropzone.screen.item_picker.search"));
        search.setMaxLength(64);
        search.setHint(Component.translatable("dropzone.screen.item_picker.search_hint"));
        search.setValue(this.itemPickerFilter);
        search.setResponder(query -> {
            this.itemPickerFilter = query;
            if (this.itemCandidateGrid != null) {
                this.itemCandidateGrid.setFilter(query);
            }
        });
        this.addCardWidget(search);
        return y + SEARCH_HEIGHT + ROW_GAP;
    }

    private int customizeLeftX() {
        return this.layout.customizeLeftX();
    }

    private int customizeLeftWidth() {
        return this.layout.customizeLeftWidth();
    }

    private int customizeRightX() {
        return this.layout.customizeRightX();
    }

    private int customizeRightWidth() {
        return this.layout.customizeRightWidth();
    }

    private Component clippedHint(String translationKey, int boxWidth) {
        return GuiText.clip(this.font, Component.translatable(translationKey), boxWidth - EDIT_BOX_TEXT_INSET);
    }

    private void buildCustomizeCard() {
        if (!this.skinsScanned) {
            SkinLibrary.scan();
            this.skinsScanned = true;
        }

        int top = this.cardTop() + CARD_PADDING;
        int leftX = this.customizeLeftX();
        int leftWidth = this.customizeLeftWidth();
        int rightX = this.customizeRightX();
        int rightWidth = this.customizeRightWidth();
        int refreshWidth = Math.min(REFRESH_BUTTON_WIDTH, leftWidth / 3);
        int searchWidth = leftWidth - refreshWidth - ROW_GAP;

        this.addRenderableWidget(new SectionLabel(leftX, top - 12, leftWidth, Component.translatable("dropzone.screen.customize.skins_title")));

        EditBox searchBox = new EditBox(this.font, leftX, top, searchWidth, SEARCH_HEIGHT, Component.translatable("dropzone.screen.item_picker.search"));
        searchBox.setMaxLength(64);
        searchBox.setHint(this.clippedHint("dropzone.screen.skin_picker.search_hint", searchWidth));
        searchBox.setResponder(query -> {
            if (this.skinPickerGrid != null) {
                this.skinPickerGrid.setFilter(query);
            }
        });
        this.addRenderableWidget(searchBox);

        Button refreshButton = Button.builder(Component.translatable("dropzone.screen.customize.refresh"), b -> this.refreshSkins())
                .bounds(leftX + searchWidth + ROW_GAP, top, refreshWidth, SEARCH_HEIGHT)
                .build();
        this.addRenderableWidget(refreshButton);

        int gridTop = top + SEARCH_HEIGHT + ROW_GAP;
        int gridBottom = this.cardBottom();
        this.skinPickerGrid = new SkinPickerGrid(
                leftX, gridTop, leftWidth, Math.max(CUSTOMIZE_GRID_MIN_HEIGHT, gridBottom - gridTop),
                this.companion::getSkinId, this::pickSkin
        );
        this.addRenderableWidget(this.skinPickerGrid);

        int previewSize = this.customizePreviewSize();
        int previewX = rightX + (rightWidth - previewSize) / 2;
        this.addRenderableWidget(new SpinningPortraitPanel(previewX, top, previewSize, this.companion));

        int renameTop = top + previewSize + ROW_GAP + TITLE_ROW_HEIGHT;
        this.addRenderableWidget(new SectionLabel(rightX, renameTop - TITLE_ROW_HEIGHT, rightWidth, Component.translatable("dropzone.screen.customize.name_title")));
        this.renameBox = new EditBox(this.font, rightX, renameTop, rightWidth, ROW_HEIGHT, Component.translatable("dropzone.screen.customize.name_title"));
        this.renameBox.setMaxLength(CompanionEntity.MAX_NAME_LENGTH);
        Component existingName = this.companion.getCustomName();
        this.renameBox.setValue(existingName != null ? existingName.getString() : "");
        this.renameBox.setHint(this.clippedHint("dropzone.screen.customize.name_hint", rightWidth));
        this.addRenderableWidget(this.renameBox);

        Button renameButton = Button.builder(Component.translatable("dropzone.screen.customize.rename"), b -> this.renameCompanion())
                .bounds(rightX, renameTop + ROW_HEIGHT + ROW_GAP, rightWidth, ROW_HEIGHT)
                .build();
        this.addRenderableWidget(renameButton);

        int urlTop = renameTop + ROW_HEIGHT + ROW_GAP + ROW_HEIGHT + ROW_GAP + TITLE_ROW_HEIGHT;
        this.addRenderableWidget(new SectionLabel(rightX, urlTop - TITLE_ROW_HEIGHT, rightWidth, Component.translatable("dropzone.screen.customize.skin_url_title")));
        this.skinUrlBox = new EditBox(this.font, rightX, urlTop, rightWidth, ROW_HEIGHT, Component.translatable("dropzone.screen.customize.skin_url_title"));
        this.skinUrlBox.setMaxLength(CompanionEntity.MAX_SKIN_URL_LENGTH);
        this.skinUrlBox.setValue(this.companion.getSkinUrl());
        this.skinUrlBox.setHint(this.clippedHint("dropzone.screen.customize.skin_url_hint", rightWidth));
        this.addRenderableWidget(this.skinUrlBox);

        int urlControlsTop = urlTop + ROW_HEIGHT + ROW_GAP;
        int slimWidth = rightWidth >= SKIN_URL_CHECKBOX_WIDTH + ROW_GAP + SKIN_URL_APPLY_MIN_WIDTH
                ? SKIN_URL_CHECKBOX_WIDTH
                : (rightWidth - ROW_GAP) / 2;
        Checkbox slimCheckbox = Checkbox.builder(Component.translatable("dropzone.screen.customize.slim"), this.font)
                .pos(rightX, urlControlsTop)
                .selected(this.companion.isSkinUrlSlim())
                .maxWidth(slimWidth)
                .onValueChange((checkbox, value) -> this.setSkinUrlSlim(value))
                .build();
        this.addRenderableWidget(slimCheckbox);

        Button applySkinUrlButton = Button.builder(Component.translatable("dropzone.screen.customize.apply"), b -> this.applySkinUrl())
                .bounds(rightX + slimWidth + ROW_GAP, urlControlsTop, rightWidth - slimWidth - ROW_GAP, ROW_HEIGHT)
                .build();
        this.addRenderableWidget(applySkinUrlButton);
    }

    private static final int LIKES_HEADER_COLOR = GuiTheme.ACCENT_COLOR();
    private static final int DISLIKES_HEADER_COLOR = GuiTheme.DANGER_COLOR();
    private static final int GIFT_ROW_HEIGHT = 24;
    private static final int BIO_DISPLAY_HEIGHT = 64;
    private static final int VANILLA_EDIT_BOX_COUNTER_OFFSET = 4;

    private int buildInfoCard() {
        int x = this.cardX() + CARD_PADDING;
        int w = this.cardWidth() - CARD_PADDING * 2;
        int y = this.cardTop() + CARD_PADDING - (int) Math.round(this.cardScrollOffset);

        if (this.showingControlsGuide) {
            return this.buildControlsGuideCard(x, y, w);
        }
        if (this.showingSparringGuide) {
            return this.buildSparringGuideCard(x, y, w);
        }

        y = this.addSectionLabel(x, y, w, "dropzone.screen.info.title");

        this.addCardWidget(new WorkSiteGuideListRow(
                x, y, w, WORK_ROW_HEIGHT, Component.translatable(ControlsGuide.TITLE_KEY), Items.KNOWLEDGE_BOOK,
                false, this::openControlsGuide
        ));
        y += WORK_ROW_HEIGHT + ROW_GAP;

        this.addCardWidget(new WorkSiteGuideListRow(
                x, y, w, WORK_ROW_HEIGHT, Component.translatable(SparringGuide.TITLE_KEY), guideIcon(SparringGuide.ICON_ITEM_ID),
                false, () -> this.showSparringGuide(true)
        ));
        y += WORK_ROW_HEIGHT + ROW_GAP;

        y = this.buildPersonalityRow(x, y, w);

        y = this.addInfoRow(x, y, w, "dropzone.screen.info.relationship", relationshipTierDisplayName(this.companion.getDisplayedRelationshipTier()));

        double attackStrength = this.companion.getAttributeValue(Attributes.ATTACK_DAMAGE);
        y = this.addInfoRow(x, y, w, "dropzone.screen.info.attack_strength", Component.literal(String.format("%.1f", attackStrength)));

        int defense = this.companion.getArmorValue();
        y = this.addInfoRow(x, y, w, "dropzone.screen.info.defense", Component.literal(Integer.toString(defense)));

        SparringRecord sparringRecord = this.companion.getSparringRecord();
        if (!sparringRecord.isEmpty()) {
            y = this.addInfoRow(x, y, w, "dropzone.screen.info.sparring", Component.translatable(
                    "dropzone.screen.info.sparring.value", sparringRecord.wins(), sparringRecord.losses(), sparringRecord.draws()));
            y = this.addInfoRow(x, y, w, "dropzone.screen.info.sparring_streak", Component.translatable(
                    "dropzone.screen.info.sparring_streak.value", sparringRecord.streak(), sparringRecord.bestStreak()));
        }

        Map<GiftCategory, GiftAffinity> affinities = this.companion.getDisplayableGiftAffinities();
        List<GiftPreferenceRow.Chip> likes = new ArrayList<>();
        List<GiftPreferenceRow.Chip> dislikes = new ArrayList<>();
        FoodTastes<Item> foodTastes = this.companion.foodTastes();
        foodTastes.favourite().ifPresent(food -> likes.add(new GiftPreferenceRow.Chip(
                food, Component.translatable("dropzone.screen.info.favourite_food", food.getDescription()))));
        for (Item food : foodTastes.liked()) {
            likes.add(new GiftPreferenceRow.Chip(food, food.getDescription()));
        }
        foodTastes.disliked().ifPresent(food -> dislikes.add(new GiftPreferenceRow.Chip(food, food.getDescription())));
        for (GiftCategory category : GiftCategory.values()) {
            if (category == GiftCategory.FOOD) {
                continue;
            }
            GiftAffinity affinity = affinities.get(category);
            GiftPreferenceRow.Chip chip = new GiftPreferenceRow.Chip(giftCategoryIcon(category), Component.translatable(category.labelKey()));
            if (affinity == GiftAffinity.LOVED || affinity == GiftAffinity.LIKED) {
                likes.add(chip);
            } else if (affinity == GiftAffinity.DISLIKED || affinity == GiftAffinity.HATED) {
                dislikes.add(chip);
            }
        }

        this.addCardWidget(new TintedSectionHeader(x, y, w, Component.translatable("dropzone.screen.info.likes"), LIKES_HEADER_COLOR));
        y += TITLE_ROW_HEIGHT;
        y = this.addGiftPreferenceRow(x, y, w, likes, true);

        this.addCardWidget(new TintedSectionHeader(x, y, w, Component.translatable("dropzone.screen.info.dislikes"), DISLIKES_HEADER_COLOR));
        y += TITLE_ROW_HEIGHT;
        y = this.addGiftPreferenceRow(x, y, w, dislikes, false);

        y = this.addSectionLabel(x, y, w, "dropzone.screen.info.bio");
        if (this.bioEditing) {
            this.bioEditBox = new MultiLineEditBox(
                    this.font, x, y, w, BIO_DISPLAY_HEIGHT,
                    Component.translatable("dropzone.screen.info.bio_hint"), Component.translatable("dropzone.screen.info.bio")
            );
            this.bioEditBox.setCharacterLimit(CompanionEntity.MAX_BIO_LENGTH);
            this.bioEditBox.setValue(this.companion.getBio());
            this.addCardWidget(this.bioEditBox);
            y += BIO_DISPLAY_HEIGHT + VANILLA_EDIT_BOX_COUNTER_OFFSET + this.font.lineHeight + ROW_GAP;

            Button saveBioButton = Button.builder(Component.translatable("dropzone.screen.info.save_bio"), b -> this.saveBio())
                    .bounds(x, y, w, ROW_HEIGHT)
                    .build();
            this.addCardWidget(saveBioButton);
            y += ROW_HEIGHT + ROW_GAP;
        } else {
            String bio = this.companion.getBio();
            Component bioText = bio.isEmpty() ? Component.translatable("dropzone.screen.info.bio_hint") : Component.literal(bio);
            this.bioDisplay = new ScrollableTextBox(x, y, w, BIO_DISPLAY_HEIGHT, bioText);
            this.addCardWidget(this.bioDisplay);
            y += BIO_DISPLAY_HEIGHT + ROW_GAP;

            Button editBioButton = Button.builder(Component.translatable("dropzone.screen.info.edit_bio"), b -> this.startEditingBio())
                    .bounds(x, y, w, ROW_HEIGHT)
                    .build();
            this.addCardWidget(editBioButton);
            y += ROW_HEIGHT + ROW_GAP;
        }

        CompanionInfoPanelEvent event = new CompanionInfoPanelEvent(this.companion);
        NeoForge.EVENT_BUS.post(event);
        for (CompanionInfoPanelEvent.Entry entry : event.getEntries()) {
            y = this.addInfoRow(x, y, w, entry.label(), entry.value(), 0xFFFFFFFF);
        }

        return y;
    }

    private int buildControlsGuideCard(int x, int y, int w) {
        this.addCardWidget(Button.builder(Component.translatable("gui.back"), b -> this.closeControlsGuide())
                .bounds(x, y, w, ROW_HEIGHT)
                .build());
        y += ROW_HEIGHT + ROW_GAP;

        y = this.addSectionLabel(x, y, w, ControlsGuide.TITLE_KEY);
        y = this.addWrappedTextRow(x, y, w, Component.translatable(ControlsGuide.INTRO_KEY));
        for (ControlsGuide.Section section : ControlsGuide.sections()) {
            y = this.addSectionLabel(x, y + ROW_GAP, w, section.titleKey());
            for (ControlsGuideText.Line line : ControlsGuideText.lines(section)) {
                y = this.addGuideRow(x, y, w, line.icon(), line.text());
            }
        }
        return y;
    }

    private int buildSparringGuideCard(int x, int y, int w) {
        this.addCardWidget(Button.builder(Component.translatable("gui.back"), b -> this.showSparringGuide(false))
                .bounds(x, y, w, ROW_HEIGHT)
                .build());
        y += ROW_HEIGHT + ROW_GAP;

        y = this.addSectionLabel(x, y, w, SparringGuide.TITLE_KEY);
        y = this.addWrappedTextRow(x, y, w, Component.translatable(SparringGuide.INTRO_KEY));
        for (SparringGuide.Section section : SparringGuide.sections()) {
            y = this.addSectionLabel(x, y + ROW_GAP, w, section.titleKey());
            for (SparringGuide.Step step : section.steps()) {
                y = this.addGuideRow(x, y, w, guideIcon(step.iconItemId()), Component.translatable(step.textKey()));
            }
        }
        return y;
    }

    private static Item guideIcon(String itemId) {
        return BuiltInRegistries.ITEM.get(ResourceLocation.parse(itemId));
    }

    private void showSparringGuide(boolean shown) {
        this.showingSparringGuide = shown;
        this.cardScrollOffset = 0;
        this.rebuild();
    }

    private void openControlsGuide() {
        this.showingControlsGuide = true;
        this.cardScrollOffset = 0;
        this.rebuild();
    }

    private void closeControlsGuide() {
        this.showingControlsGuide = false;
        this.cardScrollOffset = 0;
        this.rebuild();
    }

    private void startEditingBio() {
        this.bioEditing = true;
        this.rebuild();
    }

    private void saveBio() {
        String bio = this.bioEditBox.getValue().trim();
        this.companion.setCustomBio(bio);
        PacketDistributor.sendToServer(new SetCompanionBioPayload(this.companion.getId(), bio));
        this.bioEditing = false;
        this.rebuild();
    }

    private static boolean viewerIsCreative() {
        Player viewer = Minecraft.getInstance().player;
        return viewer != null && viewer.isCreative();
    }

    private int buildPersonalityRow(int x, int y, int w) {
        Component displayName = this.personalityDisplayName(this.companion.getPersonalityId());
        if (viewerIsCreative() && !PersonalityRosterSink.get().isEmpty()) {
            this.addCardWidget(new FieldRow(x, y, w, ROW_HEIGHT, Component.translatable("dropzone.screen.info.personality"), displayName, this::openPersonalityPicker));
            return y + ROW_HEIGHT + ROW_GAP;
        }
        return this.addInfoRow(x, y, w, "dropzone.screen.info.personality", displayName);
    }

    private static Component relationshipTierDisplayName(RelationshipTier tier) {
        return switch (tier) {
            case STRANGER -> Component.translatable("dropzone.relationship_tier.stranger");
            case ACQUAINTANCE -> Component.translatable("dropzone.relationship_tier.acquaintance");
            case FRIEND -> Component.translatable("dropzone.relationship_tier.friend");
            case CLOSE -> Component.translatable("dropzone.relationship_tier.close");
            case BONDED -> Component.translatable("dropzone.relationship_tier.bonded");
        };
    }

    private Component personalityDisplayName(String personalityId) {
        if (personalityId.isEmpty()) {
            return Component.translatable("dropzone.screen.info.personality_undecided");
        }
        for (PersonalityRosterPayload.Entry entry : PersonalityRosterSink.get()) {
            if (entry.id().equals(personalityId)) {
                return Component.literal(entry.displayName());
            }
        }
        return Component.literal(personalityId);
    }

    private void openPersonalityPicker() {
        List<PersonalityRosterPayload.Entry> roster = PersonalityRosterSink.get();
        if (roster.isEmpty()) {
            return;
        }
        List<Component> optionLabels = roster.stream().<Component>map(entry -> Component.literal(entry.displayName())).toList();
        String currentId = this.companion.getPersonalityId();
        int currentIndex = 0;
        for (int i = 0; i < roster.size(); i++) {
            if (roster.get(i).id().equals(currentId)) {
                currentIndex = i;
                break;
            }
        }
        this.openFieldPicker("dropzone.screen.info.personality", optionLabels, currentIndex, picked -> this.setPersonality(roster.get(picked).id()));
    }

    private void setPersonality(String personalityId) {
        this.companion.setPersonalityIdForDisplay(personalityId);
        PacketDistributor.sendToServer(new SetCompanionPersonalityPayload(this.companion.getId(), personalityId));
        this.rebuild();
    }

    private int addGiftPreferenceRow(int x, int y, int w, List<GiftPreferenceRow.Chip> chips, boolean positive) {
        if (chips.isEmpty()) {
            return this.addWrappedTextRow(x, y, w, Component.translatable("dropzone.screen.info.none"));
        }
        this.addCardWidget(new GiftPreferenceRow(x, y, w, GIFT_ROW_HEIGHT, chips, positive));
        return y + GIFT_ROW_HEIGHT + ROW_GAP;
    }

    private static Item giftCategoryIcon(GiftCategory category) {
        return switch (category) {
            case FOOD -> Items.BREAD;
            case ROTTEN_FOOD -> Items.ROTTEN_FLESH;
            case CURRENCY -> Items.EMERALD;
        };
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

    private void applySkinUrl() {
        String url = this.skinUrlBox.getValue().trim();
        this.companion.setSkinUrl(url);
        PacketDistributor.sendToServer(new SetCompanionSkinUrlPayload(this.companion.getId(), url));
    }

    private void setSkinUrlSlim(boolean slim) {
        this.companion.setSkinUrlSlim(slim);
        PacketDistributor.sendToServer(new SetSkinUrlSlimPayload(this.companion.getId(), slim));
    }

    private void refreshSkins() {
        SkinLibrary.scan();
    }

    private static Component positionStatus(Component label, Optional<BlockPos> pos) {
        if (pos.isEmpty()) {
            return Component.translatable("dropzone.status.position_unset", label);
        }
        BlockPos p = pos.get();
        return Component.translatable("dropzone.status.position_set", label, p.getX(), p.getY(), p.getZ());
    }

    private int customizePreviewSize() {
        int top = this.cardTop() + CARD_PADDING;
        int available = this.cardBottom() - top - ROW_GAP - CUSTOMIZE_NAME_SECTION_HEIGHT - CUSTOMIZE_SKIN_URL_SECTION_HEIGHT;
        int minimumSize = this.layout.tight() ? CUSTOMIZE_TIGHT_PREVIEW_MIN_SIZE : CUSTOMIZE_PREVIEW_MIN_SIZE;
        return Mth.clamp(available, minimumSize, Math.min(CUSTOMIZE_PREVIEW_MAX_SIZE, this.customizeRightWidth()));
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

    private void selectLowHealthResponse(LowHealthResponse response) {
        this.companion.setLowHealthResponse(response);
        PacketDistributor.sendToServer(new SetLowHealthResponsePayload(this.companion.getId(), response));
        this.rebuild();
    }

    private ChoiceSection dodgeSection() {
        DodgeStyle chosen = this.companion.getDodgeStyle();
        Component group = Component.translatable("dropzone.screen.behavior.dodge_label");
        List<ChoiceEntry> entries = new ArrayList<>();
        for (DodgeOption option : DODGE_OPTIONS) {
            entries.add(new ChoiceEntry(
                    option.label(), option.style() == chosen, true, () -> this.selectDodgeStyle(option.style()),
                    this.optionHint(BehaviorHints.DODGE, option.style(), option.label(), group)
            ));
        }
        return new ChoiceSection(Component.translatable("dropzone.screen.behavior.section.dodge"),
                Component.translatable("dropzone.screen.behavior.section.dodge.subtitle"), entries, 0, null);
    }

    private ChoiceSection guardSection() {
        GuardStyle chosen = this.companion.getGuardStyle();
        Component group = Component.translatable("dropzone.screen.behavior.guard_label");
        List<ChoiceEntry> entries = new ArrayList<>();
        for (GuardOption option : GUARD_OPTIONS) {
            entries.add(new ChoiceEntry(
                    option.label(), option.style() == chosen, true, () -> this.selectGuardStyle(option.style()),
                    this.optionHint(BehaviorHints.GUARD, option.style(), option.label(), group)
            ));
        }
        return new ChoiceSection(Component.translatable("dropzone.screen.behavior.section.guard"),
                Component.translatable("dropzone.screen.behavior.section.guard.subtitle"), entries, 0, null);
    }

    private ChoiceSection passiveSection() {
        CompanionPassive chosen = this.companion.getPassive();
        Component group = Component.translatable("dropzone.screen.behavior.passive_label");
        List<ChoiceEntry> entries = new ArrayList<>();
        int chosenIndex = 0;
        for (CompanionPassive passive : CompanionPassive.values()) {
            Component label = Component.translatable(BehaviorHints.nameKey(BehaviorHints.PASSIVE, passive));
            if (passive == chosen) {
                chosenIndex = entries.size();
            }
            entries.add(new ChoiceEntry(
                    label, passive == chosen, true, () -> this.selectPassive(passive),
                    this.optionHint(BehaviorHints.PASSIVE, passive, label, group)
            ));
        }
        this.passiveFirstVisible = this.passiveFirstVisible < 0
                ? CanvasLayout.firstVisibleChoiceShowing(chosenIndex, entries.size())
                : CanvasLayout.clampFirstVisibleChoice(this.passiveFirstVisible, entries.size());
        return new ChoiceSection(Component.translatable("dropzone.screen.behavior.section.passive"),
                Component.translatable("dropzone.screen.behavior.section.passive.subtitle"),
                entries, this.passiveFirstVisible, ScrollingChoices.PASSIVES);
    }

    private void selectDodgeStyle(DodgeStyle style) {
        this.companion.setDodgeStyle(style);
        PacketDistributor.sendToServer(new SetDodgeStylePayload(this.companion.getId(), style));
        this.rebuild();
    }

    private void selectGuardStyle(GuardStyle style) {
        this.companion.setGuardStyle(style);
        PacketDistributor.sendToServer(new SetGuardStylePayload(this.companion.getId(), style));
        this.rebuild();
    }

    private void selectPassive(CompanionPassive passive) {
        this.companion.setPassive(passive);
        PacketDistributor.sendToServer(new SetPassivePayload(this.companion.getId(), passive));
        this.rebuild();
    }

    private void selectProfile(CombatProfile profile) {
        this.companion.setProfile(profile);
        PacketDistributor.sendToServer(new SetCombatProfilePayload(this.companion.getId(), profile));
        this.rebuild();
    }

    private void selectFoodAtHand(FoodAtHand foodAtHand) {
        this.companion.setFoodAtHand(foodAtHand);
        PacketDistributor.sendToServer(new SetFoodAtHandPayload(this.companion.getId(), foodAtHand));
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
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (this.isOverPinnedCardArea(mouseX, mouseY)) {
            return true;
        }
        ChoiceScrollRegion grabbed = button == 0 ? this.choiceScrollAt(mouseX, mouseY, true) : null;
        if (grabbed != null) {
            this.choicesBeingDragged = grabbed.choices();
            this.dragChoicesTo(mouseY);
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (this.choicesBeingDragged != null) {
            this.dragChoicesTo(mouseY);
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button == 0 && this.choicesBeingDragged != null) {
            this.choicesBeingDragged = null;
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    private boolean isOverPinnedCardArea(double mouseX, double mouseY) {
        return mouseX >= this.cardX() && mouseX < this.cardX() + this.cardWidth()
                && mouseY >= this.cardTop() && mouseY < this.cardViewportTop;
    }

    private void updateBehaviorHint(int mouseX, int mouseY) {
        if (this.behaviorHintPanel == null) {
            return;
        }
        BehaviorHintPanel.Content shown = this.behaviorOverview;
        boolean asHint = false;
        boolean overScrollingArea = mouseX >= this.cardX() && mouseX < this.cardX() + this.cardWidth()
                && mouseY >= this.cardViewportTop && mouseY < this.cardBottom();
        if (overScrollingArea) {
            for (HintTarget target : this.behaviorHintTargets) {
                if (target.widget().isMouseOver(mouseX, mouseY)) {
                    shown = target.content();
                    asHint = true;
                    break;
                }
            }
        }
        this.behaviorHintPanel.show(shown, asHint);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (this.bioEditBox != null && this.bioEditBox.isMouseOver(mouseX, mouseY) && this.bioEditBox.mouseScrolled(mouseX, mouseY, scrollX, scrollY)) {
            return true;
        }
        if (this.bioDisplay != null && this.bioDisplay.takesTheWheelAt(mouseX, mouseY)
                && this.bioDisplay.mouseScrolled(mouseX, mouseY, scrollX, scrollY)) {
            return true;
        }
        ChoiceScrollRegion scrolled = scrollY == 0.0D ? null : this.choiceScrollAt(mouseX, mouseY, false);
        if (scrolled != null) {
            this.showChoicesFrom(scrolled, this.firstVisibleOf(scrolled.choices()) - (int) Math.signum(scrollY));
            return true;
        }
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
        this.updateBehaviorHint(mouseX, mouseY);
        this.renderCardWidgets(guiGraphics, mouseX, mouseY, partialTick);
        guiGraphics.drawCenteredString(this.font, this.companion.getDisplayName(), this.width / 2, this.layout.titleY(), 0xFFFFFF);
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
        if (!this.isOverWorkListColumn(mouseX, mouseY)) {
            return;
        }
        for (AbstractWidget widget : this.workListWidgets) {
            if (widget instanceof WorkJobRow row && row.isLabelClipped() && row.isMouseOver(mouseX, mouseY)) {
                guiGraphics.renderTooltip(this.font, row.getMessage(), mouseX, mouseY);
                return;
            }
            if (widget instanceof WorkSiteGuideListRow row && row.isLabelClipped() && row.isMouseOver(mouseX, mouseY)) {
                guiGraphics.renderTooltip(this.font, row.getMessage(), mouseX, mouseY);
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
            if (widget.getBottom() > y1 && widget.getY() < y2) {
                widget.render(guiGraphics, mouseX, mouseY, partialTick);
            }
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
        int viewportTop = this.cardViewportTop;
        guiGraphics.enableScissor(x1, viewportTop, x2, y2);
        for (AbstractWidget widget : this.cardWidgets) {
            if (widget.getBottom() > viewportTop && widget.getY() < y2) {
                widget.render(guiGraphics, mouseX, mouseY, partialTick);
            }
        }
        guiGraphics.disableScissor();

        if (!this.pinnedCardWidgets.isEmpty()) {
            guiGraphics.enableScissor(x1, y1, x2, y2);
            for (AbstractWidget widget : this.pinnedCardWidgets) {
                widget.render(guiGraphics, mouseX, mouseY, partialTick);
            }
            guiGraphics.disableScissor();
        }

        if (this.cardMaxScroll > 0) {
            int trackX = x2 - SCROLLBAR_WIDTH - 2;
            int trackY1 = viewportTop + 2;
            int trackY2 = y2 - 2;
            guiGraphics.fill(trackX, trackY1, trackX + SCROLLBAR_WIDTH, trackY2, 0x33FFFFFF);
            int trackHeight = trackY2 - trackY1;
            int visibleHeight = y2 - CARD_PADDING - this.cardContentTop;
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
            drawPanel(guiGraphics, leftX - 4, top - 4, leftX + this.customizeLeftWidth() + 4, this.cardBottom() + 4);
            int rightX = this.customizeRightX();
            int previewSize = this.customizePreviewSize();
            drawPanel(
                    guiGraphics, rightX - 4, top - 4, rightX + this.customizeRightWidth() + 4,
                    top + previewSize + ROW_GAP + CUSTOMIZE_NAME_SECTION_HEIGHT + CUSTOMIZE_SKIN_URL_SECTION_HEIGHT + 4
            );
            return;
        }
        drawPanel(guiGraphics, this.cardX(), this.cardTop(), this.cardX() + this.cardWidth(), this.cardBottom());
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void removed() {
        sendPresence(this.companion, false);
        super.removed();
    }

    public static void open(CompanionEntity companion) {
        open(companion, Tab.BEHAVIOR);
    }

    static void open(CompanionEntity companion, Tab startingTab) {
        Minecraft.getInstance().setScreen(new CompanionScreen(companion, startingTab));
        sendPresence(companion, true);
        requestGrowthState(companion);
    }

    private static void requestGrowthState(CompanionEntity companion) {
        if (GrowthClientView.tabAvailable() && Minecraft.getInstance().getConnection() != null) {
            PacketDistributor.sendToServer(new RequestGrowthStatePayload(companion.getId()));
        }
    }

    private static void sendPresence(CompanionEntity companion, boolean open) {
        if (Minecraft.getInstance().getConnection() != null) {
            PacketDistributor.sendToServer(new CompanionScreenPresencePayload(companion.getId(), open));
        }
    }

    private static void drawTrack(GuiGraphics g, int x, int y, int w, double fraction) {
        g.fill(x, y, x + w, y + 2, 0x33FFFFFF);
        int fillEndX = x + (int) Math.round(w * fraction);
        g.fill(x, y, fillEndX, y + 2, ACCENT_COLOR());
    }

    private static final class NavRailButton extends AbstractWidget {
        private static final int ICON_INSET = 6;
        private static final int ICON_TEXT_GAP = 8;
        private static final int BADGE_PADDING = 3;
        private static final int BADGE_MAX = 99;
        private static final int BADGE_COLOR = 0xFFF2C94C;

        private final Item icon;
        private final boolean active;
        private final boolean showsLabel;
        private final FormattedCharSequence label;
        private final int badge;
        private final Runnable onClick;

        NavRailButton(int x, int y, int width, int height, Component label, Item icon, boolean active, boolean showsLabel, int badge, Runnable onClick) {
            super(x, y, width, height, label);
            this.icon = icon;
            this.badge = badge;
            this.active = active;
            this.showsLabel = showsLabel;
            this.onClick = onClick;
            Font font = Minecraft.getInstance().font;
            int labelSpace = width - ICON_INSET - NAV_ICON_SIZE - ICON_TEXT_GAP - ICON_INSET;
            this.label = GuiText.fit(font, label, labelSpace);
            if (!showsLabel || !GuiText.fits(font, label, labelSpace)) {
                this.setTooltip(Tooltip.create(label));
            }
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            if (this.active) {
                g.fill(this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height, 0x334FD1A5);
                g.fill(this.getX(), this.getY(), this.getX() + 2, this.getY() + this.height, ACCENT_COLOR());
            } else if (this.isHovered) {
                g.fill(this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height, 0x1AFFFFFF);
            }

            int iconX = this.showsLabel ? this.getX() + ICON_INSET : this.getX() + (this.width - NAV_ICON_SIZE) / 2;
            int iconY = this.getY() + (this.height - NAV_ICON_SIZE) / 2;
            g.renderItem(new ItemStack(this.icon), iconX, iconY);
            this.renderBadge(g, iconX);

            if (!this.showsLabel) {
                return;
            }
            Font font = Minecraft.getInstance().font;
            int textX = iconX + NAV_ICON_SIZE + ICON_TEXT_GAP;
            int textY = centeredTextY(this.getY(), this.height, font.lineHeight);
            g.drawString(font, this.label, textX, textY, this.active ? 0xFFFFFFFF : 0xFFCCCCCC, false);
        }

        private void renderBadge(GuiGraphics g, int iconX) {
            if (this.badge <= 0) {
                return;
            }
            Font font = Minecraft.getInstance().font;
            String text = this.badge > BADGE_MAX ? BADGE_MAX + "+" : Integer.toString(this.badge);
            int boxWidth = font.width(text) + 2 * BADGE_PADDING;
            int boxHeight = font.lineHeight + 2;
            int boxX = this.showsLabel ? this.getX() + this.width - boxWidth - BADGE_PADDING : iconX + NAV_ICON_SIZE - boxWidth + BADGE_PADDING;
            int boxY = this.showsLabel ? GuiTheme.centeredTextY(this.getY(), this.height, boxHeight) : this.getY();
            g.fill(boxX, boxY, boxX + boxWidth, boxY + boxHeight, BADGE_COLOR);
            g.drawString(font, text, boxX + BADGE_PADDING, boxY + 1, 0xFF000000, false);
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

    private static final class WorkJobRow extends AbstractWidget {
        private static final int ICON_INSET = 4;
        private static final int TIER_BADGE_WIDTH = 14;
        private static final int TIER_BADGE_HEIGHT = 12;
        private static final int TIER_BADGE_GAP_TO_DOT = 6;

        private static final int LABEL_OFFSET = ICON_INSET + 18;
        private static final int LABEL_GAP_TO_BADGE = 4;

        private final Item icon;
        private final boolean enabled;
        private final boolean active;
        private final int tier;
        private final Consumer<Boolean> onToggleEnabled;
        private final IntConsumer onSetTier;
        private final Runnable onSelect;
        private final FormattedCharSequence label;
        private final boolean labelClipped;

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
            Font font = Minecraft.getInstance().font;
            int labelSpace = tierBadgeX(x, w) - LABEL_GAP_TO_BADGE - (x + LABEL_OFFSET);
            this.label = GuiText.fit(font, label, labelSpace);
            this.labelClipped = !GuiText.fits(font, label, labelSpace);
        }

        boolean isLabelClipped() {
            return this.labelClipped;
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
                    Component.translatable("dropzone.tooltip.tier_value", this.tier),
                    Component.translatable("dropzone.tooltip.tier_click_hint"),
                    Component.translatable("dropzone.tooltip.tier_order_hint")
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
            g.drawString(font, this.label, textX, textY, this.enabled ? 0xFFFFFFFF : 0xFFAAAAAA, false);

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

    private abstract static class PortraitPanel extends AbstractWidget {
        PortraitPanel(int x, int y, int size) {
            super(x, y, size, size, Component.translatable("dropzone.widget.preview"));
        }

        protected abstract void renderPortrait(GuiGraphics g, int right, int bottom);

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            int right = this.getX() + this.width;
            int bottom = this.getY() + this.height;
            g.fill(this.getX() - 1, this.getY() - 1, right + 1, bottom + 1, 0xFF555555);
            g.fill(this.getX(), this.getY(), right, bottom, 0xFF1E1E1E);
            this.renderPortrait(g, right, bottom);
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

    private static final class SpinningPortraitPanel extends PortraitPanel {
        private final CompanionEntity companion;
        private float rotation;

        SpinningPortraitPanel(int x, int y, int size, CompanionEntity companion) {
            super(x, y, size);
            this.companion = companion;
        }

        @Override
        protected void renderPortrait(GuiGraphics g, int right, int bottom) {
            this.rotation = (this.rotation + 0.5F) % 360.0F;
            EntityPreviewRenderer.renderRotating(g, this.getX(), this.getY(), right, bottom, 0.0F, this.rotation, this.companion);
        }
    }

    private static final class StillPortraitPanel extends PortraitPanel {
        private final CompanionEntity companion;
        private final CompanionPreviewFigure figure;

        StillPortraitPanel(int x, int y, int size, CompanionEntity companion, CompanionPreviewFigure figure) {
            super(x, y, size);
            this.companion = companion;
            this.figure = figure;
        }

        @Override
        protected void renderPortrait(GuiGraphics g, int right, int bottom) {
            this.figure.dressAs(this.companion);
            this.figure.render(g, this.getX(), this.getY(), right, bottom);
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
            this.setMessage(Component.translatable(
                    "dropzone.slider.value", Component.translatable(this.title), Component.translatable("dropzone.unit.blocks", this.currentRadius())
            ));
        }

        @Override
        protected void applyValue() {
            this.onChange.accept(this.currentRadius());
        }

        @Override
        public void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            GuiText.drawCentered(g, Minecraft.getInstance().font, this.getMessage(), this.getX() + this.width / 2, this.getY(), this.width, 0xFFFFFF);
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
            this.setMessage(Component.translatable("dropzone.slider.value", Component.translatable(this.title), this.stepLabels.get(this.currentIndex())));
        }

        @Override
        protected void applyValue() {
            this.onChange.accept(this.steps.get(this.currentIndex()));
        }

        @Override
        public void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            GuiText.drawCentered(g, Minecraft.getInstance().font, this.getMessage(), this.getX() + this.width / 2, this.getY(), this.width, 0xFFFFFF);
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
