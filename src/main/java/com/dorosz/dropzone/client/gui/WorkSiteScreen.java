package com.dorosz.dropzone.client.gui;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

import javax.annotation.Nullable;

import com.dorosz.dropzone.ai.furnace.FurnaceWorkProfile;
import com.dorosz.dropzone.ai.crafting.CraftingRecipes;
import com.dorosz.dropzone.client.debug.WorkSitePreviewState;
import com.dorosz.dropzone.entity.WorkJob;
import com.dorosz.dropzone.entity.WorkSiteJobType;
import com.dorosz.dropzone.network.ForceAssignCompanionPayload;
import com.dorosz.dropzone.network.ReleaseWorkSiteClaimPayload;
import com.dorosz.dropzone.network.RequestWorkSiteCompanionCandidatesPayload;
import com.dorosz.dropzone.network.SetWorkSiteCategoryPayload;
import com.dorosz.dropzone.network.SetWorkSiteCraftingBillsPayload;
import com.dorosz.dropzone.network.SetWorkSiteCropPayload;
import com.dorosz.dropzone.network.SetWorkSiteStationFuelPayload;
import com.dorosz.dropzone.network.SetWorkSiteKeptFoodPayload;
import com.dorosz.dropzone.network.SetWorkSiteNeverCollectPayload;
import com.dorosz.dropzone.network.SetWorkSiteStockRulesPayload;
import com.dorosz.dropzone.network.SetWorkSiteIntFieldPayload;
import com.dorosz.dropzone.network.SetWorkSiteMiningTaskPayload;
import com.dorosz.dropzone.network.WorkSiteCompanionCandidatesPayload;
import com.dorosz.dropzone.network.WorkSiteCompanionCandidatesSink;
import com.dorosz.dropzone.worksite.CraftingBill;
import com.dorosz.dropzone.worksite.FoodListEntry;
import com.dorosz.dropzone.worksite.ItemIdSets;
import com.dorosz.dropzone.worksite.FurnaceSiteGeometry;
import com.dorosz.dropzone.worksite.StationKind;
import com.dorosz.dropzone.worksite.SiteStorageGeometry;
import com.dorosz.dropzone.worksite.StorehouseGeometry;
import com.dorosz.dropzone.worksite.WorkSiteIntField;
import com.dorosz.dropzone.worksite.WorkSiteKind;
import com.dorosz.dropzone.worksite.WorkSiteMarkerBlockEntity;
import com.dorosz.dropzone.worksite.WorkshopGeometry;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.neoforged.neoforge.network.PacketDistributor;

public class WorkSiteScreen extends Screen {
    private record CategoryOption(WorkJob category, WorkSiteKind kind, Component label) {}

    private record MiningTaskOption(WorkSiteJobType task, Component label) {}

    private record CropOption(ResourceLocation blockId, Item seedItem) {}

    private record FieldPickerContext(String title, List<Component> optionLabels, int currentIndex, IntConsumer onPick) {}

    private static final List<CategoryOption> CATEGORY_OPTIONS = List.of(
            new CategoryOption(WorkJob.MINING, WorkSiteKind.WORK, Component.translatable("dropzone.job.mining")),
            new CategoryOption(WorkJob.WOOD_CUTTING, WorkSiteKind.WORK, Component.translatable("dropzone.job.wood_cutting")),
            new CategoryOption(WorkJob.FARMING, WorkSiteKind.WORK, Component.translatable("dropzone.job.farming")),
            new CategoryOption(WorkJob.HUSBANDRY, WorkSiteKind.WORK, Component.translatable("dropzone.job.husbandry")),
            new CategoryOption(WorkJob.FISHING, WorkSiteKind.WORK, Component.translatable("dropzone.job.fishing")),
            new CategoryOption(WorkJob.CRAFTING, WorkSiteKind.WORK, Component.translatable("dropzone.job.crafting")),
            new CategoryOption(WorkJob.COOKING, WorkSiteKind.WORK, Component.translatable("dropzone.job.cooking")),
            new CategoryOption(WorkJob.SMELTING, WorkSiteKind.WORK, Component.translatable("dropzone.job.smelting")),
            new CategoryOption(WorkJob.MINING, WorkSiteKind.STOREHOUSE, Component.translatable("dropzone.job.storehouse"))
    );

    private static final List<MiningTaskOption> MINING_TASK_OPTIONS = List.of(
            new MiningTaskOption(WorkSiteJobType.TUNNEL, Component.translatable("dropzone.mining_task.tunnel")),
            new MiningTaskOption(WorkSiteJobType.BRANCH, Component.translatable("dropzone.mining_task.branch")),
            new MiningTaskOption(WorkSiteJobType.QUARRY, Component.translatable("dropzone.mining_task.quarry"))
    );

    private static int ACCENT_COLOR() {
        return 0xFF4FD1A5;
    }

    private static int DANGER_COLOR() {
        return 0xFFE2574C;
    }

    private static final int CARD_WIDTH = 260;
    private static final int CARD_PADDING = 14;
    private static final int CARD_BG = 0xCC141414;
    private static final int CARD_BORDER = 0xFF3A3A3A;
    private static final int ROW_HEIGHT = 20;
    private static final int ROW_GAP = 6;
    private static final int TITLE_ROW_HEIGHT = 16;
    private static final int SEARCH_HEIGHT = 18;
    private static final int PICKER_GRID_HEIGHT = 140;
    private static final int BILL_ROW_HEIGHT = 22;
    private static final int MAX_VISIBLE_BILL_ROWS = 5;
    private static final int CRAFTING_CARD_WIDTH = 320;
    private static final int DEFAULT_STOCK_RULE_COUNT = 16;
    private static final int CHIP_SIZE = 40;
    private static final int CHIP_GAP = 4;
    private static final int STATION_ICON_SIZE = 32;
    private static final int STATION_ICON_GAP = 6;
    private static final int CARD_MARGIN = 20;
    private static final int TIGHT_CARD_MARGIN = 8;
    private static final int SCROLLBAR_WIDTH = 3;
    private static final double SCROLL_STEP = 16.0;

    private static final String COMPANION_PICKER_TITLE = "dropzone.field.assign_companion";

    private final WorkSiteMarkerBlockEntity site;

    private FieldPickerContext fieldPicker;
    private boolean cropPickerOpen;
    private String cropPickerFilter = "";
    private CropCandidateGrid cropCandidateGrid;
    private boolean billPickerOpen;
    private boolean stockPickerOpen;
    private boolean neverCollectPickerOpen;
    private boolean fuelPickerOpen;
    private boolean keptFoodItemPickerOpen;
    private boolean keptFoodTagPickerOpen;
    private TagCandidateList tagPickerGrid;
    private double cardScrollOffset;
    private double mainScrollOffset;
    private int cardMaxScroll;
    private int cardContentHeight;
    private String pickerFilter = "";
    private ItemCandidateGrid pickerGrid;
    private CraftingBillList billList;
    private double billListScroll;
    private CraftingBillList stockList;
    private double stockListScroll;
    private List<WorkSiteCompanionCandidatesPayload.Option> companionOptions = List.of();
    private long lastSeenCompanionRevision = -1L;

    private int cardTop;
    private int cardHeight;

    public WorkSiteScreen(WorkSiteMarkerBlockEntity site) {
        super(Component.translatable("dropzone.screen.work_site.title"));
        this.site = site;
    }

    @Override
    protected void init() {
        this.rebuild();
    }

    @Override
    public void tick() {
        super.tick();
        if (this.fieldPicker != null && COMPANION_PICKER_TITLE.equals(this.fieldPicker.title())
                && WorkSiteCompanionCandidatesSink.revision() != this.lastSeenCompanionRevision) {
            this.refreshCompanionPicker();
        }
    }

    private void rebuild() {
        if (this.billList != null) {
            this.billListScroll = this.billList.scrollOffset();
            this.billList = null;
        }
        if (this.stockList != null) {
            this.stockListScroll = this.stockList.scrollOffset();
            this.stockList = null;
        }
        this.clearWidgets();
        int contentHeight;
        if (this.cropPickerOpen) {
            contentHeight = this.computeCropPickerHeight();
        } else if (this.billPickerOpen || this.stockPickerOpen || this.neverCollectPickerOpen || this.fuelPickerOpen || this.keptFoodItemPickerOpen || this.keptFoodTagPickerOpen) {
            contentHeight = this.computeItemPickerHeight();
        } else if (this.fieldPicker != null) {
            contentHeight = this.computePickerHeight(this.fieldPicker);
        } else {
            contentHeight = this.computeMainHeight();
        }
        this.cardContentHeight = contentHeight + CARD_PADDING * 2;
        int margin = this.cardMargin();
        this.cardHeight = Math.min(this.cardContentHeight, Math.max(ROW_HEIGHT * 4, this.height - margin * 2));
        this.cardMaxScroll = Math.max(0, this.cardContentHeight - this.cardHeight);
        this.cardScrollOffset = Mth.clamp(this.cardScrollOffset, 0, this.cardMaxScroll);
        this.cardTop = Math.max(margin, (this.height - this.cardHeight) / 2);

        int x = this.cardX() + CARD_PADDING;
        int w = this.cardWidth() - CARD_PADDING * 2;
        int y = this.cardTop + CARD_PADDING - (int) Math.round(this.cardScrollOffset);

        if (this.cropPickerOpen) {
            this.buildCropPickerWidgets(x, y, w);
        } else if (this.billPickerOpen) {
            this.buildBillPickerWidgets(x, y, w);
        } else if (this.stockPickerOpen) {
            this.buildStockPickerWidgets(x, y, w);
        } else if (this.neverCollectPickerOpen) {
            this.buildNeverCollectPickerWidgets(x, y, w);
        } else if (this.fuelPickerOpen) {
            this.buildFuelPickerWidgets(x, y, w);
        } else if (this.keptFoodItemPickerOpen) {
            this.buildKeptFoodItemPickerWidgets(x, y, w);
        } else if (this.keptFoodTagPickerOpen) {
            this.buildKeptFoodTagPickerWidgets(x, y, w);
        } else if (this.fieldPicker != null) {
            this.buildFieldPickerWidgets(x, y, w, this.fieldPicker);
        } else {
            this.buildMainWidgets(x, y, w);
        }
    }

    private boolean isMainPage() {
        return !this.cropPickerOpen && !this.billPickerOpen && !this.stockPickerOpen && !this.neverCollectPickerOpen && !this.fuelPickerOpen
                && !this.keptFoodItemPickerOpen && !this.keptFoodTagPickerOpen
                && this.fieldPicker == null;
    }

    private void leaveMainPage() {
        if (this.isMainPage()) {
            this.mainScrollOffset = this.cardScrollOffset;
        }
        this.cardScrollOffset = 0;
    }

    private void returnToMainPage() {
        this.cardScrollOffset = this.mainScrollOffset;
    }

    private boolean isInsideCard(double mouseX, double mouseY) {
        return mouseX >= this.cardX() && mouseX < this.cardX() + this.cardWidth() && mouseY >= this.cardTop && mouseY < this.cardTop + this.cardHeight;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        boolean insideCard = this.isInsideCard(mouseX, mouseY);
        if (insideCard && super.mouseScrolled(mouseX, mouseY, scrollX, scrollY)) {
            return true;
        }
        if (insideCard && this.cardMaxScroll > 0) {
            this.cardScrollOffset = Mth.clamp(this.cardScrollOffset - scrollY * SCROLL_STEP, 0, this.cardMaxScroll);
            this.rebuild();
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        boolean withinCardColumns = mouseX >= this.cardX() && mouseX < this.cardX() + this.cardWidth();
        if (withinCardColumns && !this.isInsideCard(mouseX, mouseY)) {
            return false;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }


    private int cardMargin() {
        return CanvasLayout.isTight(this.height) ? TIGHT_CARD_MARGIN : CARD_MARGIN;
    }

    private int cardWidth() {
        int desired = this.site.category() == WorkJob.CRAFTING || FurnaceWorkProfile.isFurnaceJob(this.site.category()) ? CRAFTING_CARD_WIDTH : CARD_WIDTH;
        return CanvasLayout.dialogWidth(this.width, desired);
    }

    private int cardX() {
        return (this.width - this.cardWidth()) / 2;
    }

    private int computeMainHeight() {
        int h = TITLE_ROW_HEIGHT;
        h += ROW_HEIGHT + ROW_GAP;
        if (this.site.isStorehouse()) {
            h += (ROW_HEIGHT + ROW_GAP) * 6;
            h += TITLE_ROW_HEIGHT;
            h += this.chipGridHeight(this.cardWidth() - CARD_PADDING * 2, this.site.neverCollect().size()) + ROW_GAP;
            h += ROW_HEIGHT;
            return h;
        }
        if (this.site.category() == WorkJob.MINING) {
            h += ROW_HEIGHT + ROW_GAP;
            if (this.site.miningTask() == WorkSiteJobType.TUNNEL) {
                h += (ROW_HEIGHT + ROW_GAP) * 6;
                h += ROW_HEIGHT + ROW_GAP;
            } else if (this.site.miningTask() == WorkSiteJobType.BRANCH) {
                h += (ROW_HEIGHT + ROW_GAP) * 8;
                h += ROW_HEIGHT + ROW_GAP;
            } else if (this.site.miningTask() == WorkSiteJobType.QUARRY) {
                h += (ROW_HEIGHT + ROW_GAP) * 6;
                h += ROW_HEIGHT + ROW_GAP;
            }
        } else if (this.site.category() == WorkJob.WOOD_CUTTING) {
            h += (ROW_HEIGHT + ROW_GAP) * 5;
            h += ROW_HEIGHT + ROW_GAP;
        } else if (this.site.category() == WorkJob.FARMING) {
            h += (ROW_HEIGHT + ROW_GAP) * 3;
            h += ROW_HEIGHT + ROW_GAP;
        } else if (this.site.category() == WorkJob.HUSBANDRY) {
            h += (ROW_HEIGHT + ROW_GAP) * 5;
            h += ROW_HEIGHT + ROW_GAP;
        } else if (this.site.category() == WorkJob.FISHING) {
            h += ROW_HEIGHT + ROW_GAP;
        } else if (this.site.category() == WorkJob.CRAFTING) {
            h += (ROW_HEIGHT + ROW_GAP) * 2;
            h += TITLE_ROW_HEIGHT;
            h += this.itemListHeight(this.site.craftingBills()) + ROW_GAP;
            if (this.site.craftingBills().size() < CraftingBill.MAX_BILLS) {
                h += ROW_HEIGHT + ROW_GAP;
            }
        } else if (FurnaceWorkProfile.isFurnaceJob(this.site.category())) {
            h += STATION_ICON_SIZE + ROW_GAP;
            h += ROW_HEIGHT + ROW_GAP;
            h += TITLE_ROW_HEIGHT;
            h += this.itemListHeight(this.site.craftingBills()) + ROW_GAP;
            if (this.site.craftingBills().size() < CraftingBill.MAX_BILLS) {
                h += ROW_HEIGHT + ROW_GAP;
            }
            h += TITLE_ROW_HEIGHT;
            h += this.chipGridHeight(this.cardWidth() - CARD_PADDING * 2, this.site.stationFuel().size()) + ROW_GAP;
            if (this.site.category() == WorkJob.COOKING) {
                h += TITLE_ROW_HEIGHT;
                h += this.chipGridHeight(this.cardWidth() - CARD_PADDING * 2, this.site.keptFood().size() + 1) + ROW_GAP;
            }
        }
        h += ROW_HEIGHT + ROW_GAP;
        h += TITLE_ROW_HEIGHT;
        h += this.itemListHeight(this.site.stockRules()) + ROW_GAP;
        if (this.site.stockRules().size() < CraftingBill.MAX_BILLS) {
            h += ROW_HEIGHT + ROW_GAP;
        }
        h += TITLE_ROW_HEIGHT;
        h += ROW_HEIGHT + ROW_GAP;
        h += ROW_HEIGHT + ROW_GAP;
        if (this.site.isClaimed()) {
            h += ROW_HEIGHT + ROW_GAP;
        }
        h += ROW_HEIGHT;
        return h;
    }

    private int computePickerHeight(FieldPickerContext ctx) {
        int h = TITLE_ROW_HEIGHT;
        h += ctx.optionLabels().size() * (ROW_HEIGHT + ROW_GAP);
        h += ROW_HEIGHT;
        return h;
    }

    private int computeCropPickerHeight() {
        int h = TITLE_ROW_HEIGHT;
        h += SEARCH_HEIGHT + ROW_GAP;
        h += PICKER_GRID_HEIGHT + ROW_GAP;
        h += ROW_HEIGHT;
        return h;
    }

    private void buildMainWidgets(int x, int y, int w) {
        y = this.addSectionLabel(x, y, w, "dropzone.screen.work_site.title");

        WorkJob category = this.site.category();
        int optionIndex = indexOfOption(this.site);
        y = this.addFieldRow(x, y, w, "dropzone.field.job", CATEGORY_OPTIONS.get(optionIndex).label(), () -> this.openFieldPicker(
                "dropzone.field.job", CATEGORY_OPTIONS.stream().map(CategoryOption::label).toList(), optionIndex,
                picked -> this.applyCategoryOption(CATEGORY_OPTIONS.get(picked))
        ));

        if (this.site.isStorehouse()) {
            y = this.buildStorehouseRows(x, y, w);
            this.addRenderableWidget(Button.builder(Component.translatable("dropzone.screen.close"), b -> this.onClose())
                    .bounds(x, y, w, ROW_HEIGHT)
                    .build());
            return;
        }

        if (category == WorkJob.MINING) {
            WorkSiteJobType task = this.site.miningTask();
            y = this.addFieldRow(x, y, w, "dropzone.field.mining_task", labelForTask(task), () -> this.openFieldPicker(
                    "dropzone.field.mining_task", MINING_TASK_OPTIONS.stream().map(MiningTaskOption::label).toList(), task.ordinal(),
                    picked -> this.setMiningTask(MINING_TASK_OPTIONS.get(picked).task())
            ));

            if (task == WorkSiteJobType.TUNNEL) {
                y = this.addGeometryFields(x, y, w, false);
                y = this.addPreviewToggle(x, y, w);
            } else if (task == WorkSiteJobType.BRANCH) {
                y = this.addIntStepper(x, y, w, "dropzone.field.floor_count", WorkSiteMarkerBlockEntity.MIN_FLOOR_COUNT, WorkSiteMarkerBlockEntity.MAX_FLOOR_COUNT,
                        this.site.floorCount(), WorkSiteIntField.FLOOR_COUNT);
                y = this.addIntStepper(x, y, w, "dropzone.field.branches_per_floor", WorkSiteMarkerBlockEntity.MIN_BRANCHES_PER_FLOOR, WorkSiteMarkerBlockEntity.MAX_BRANCHES_PER_FLOOR,
                        this.site.branchesPerFloor(), WorkSiteIntField.BRANCHES_PER_FLOOR);
                y = this.addGeometryFields(x, y, w, true);
                y = this.addPreviewToggle(x, y, w);
            } else if (task == WorkSiteJobType.QUARRY) {
                y = this.addIntStepper(x, y, w, "dropzone.field.quarry_width", WorkSiteMarkerBlockEntity.MIN_QUARRY_WIDTH, WorkSiteMarkerBlockEntity.MAX_QUARRY_WIDTH,
                        this.site.quarryWidth(), WorkSiteIntField.QUARRY_WIDTH);
                y = this.addIntStepper(x, y, w, "dropzone.field.quarry_length", WorkSiteMarkerBlockEntity.MIN_QUARRY_LENGTH, WorkSiteMarkerBlockEntity.MAX_QUARRY_LENGTH,
                        this.site.quarryLength(), WorkSiteIntField.QUARRY_LENGTH);
                y = this.addIntStepper(x, y, w, "dropzone.field.quarry_depth", WorkSiteMarkerBlockEntity.MIN_QUARRY_DEPTH, WorkSiteMarkerBlockEntity.MAX_QUARRY_DEPTH,
                        this.site.quarryDepth(), WorkSiteIntField.QUARRY_DEPTH);
                y = this.addIntStepper(x, y, w, "dropzone.field.forward_offset", WorkSiteMarkerBlockEntity.MIN_OFFSET_FORWARD, WorkSiteMarkerBlockEntity.MAX_OFFSET_FORWARD,
                        this.site.offsetForward(), WorkSiteIntField.OFFSET_FORWARD);
                y = this.addIntStepper(x, y, w, "dropzone.field.side_offset", WorkSiteMarkerBlockEntity.MIN_OFFSET_SIDE, WorkSiteMarkerBlockEntity.MAX_OFFSET_SIDE,
                        this.site.offsetSide(), WorkSiteIntField.OFFSET_SIDE);
                y = this.addIntStepper(x, y, w, "dropzone.field.vertical_offset", WorkSiteMarkerBlockEntity.MIN_OFFSET_VERTICAL, WorkSiteMarkerBlockEntity.MAX_OFFSET_VERTICAL,
                        this.site.offsetVertical(), WorkSiteIntField.OFFSET_VERTICAL);
                y = this.addPreviewToggle(x, y, w);
            }
        } else if (category == WorkJob.WOOD_CUTTING) {
            y = this.addIntStepper(x, y, w, "dropzone.field.grove_width", WorkSiteMarkerBlockEntity.MIN_GROVE_WIDTH, WorkSiteMarkerBlockEntity.MAX_GROVE_WIDTH,
                    this.site.groveWidth(), WorkSiteIntField.GROVE_WIDTH);
            y = this.addIntStepper(x, y, w, "dropzone.field.grove_length", WorkSiteMarkerBlockEntity.MIN_GROVE_LENGTH, WorkSiteMarkerBlockEntity.MAX_GROVE_LENGTH,
                    this.site.groveLength(), WorkSiteIntField.GROVE_LENGTH);
            y = this.addIntStepper(x, y, w, "dropzone.field.forward_offset", WorkSiteMarkerBlockEntity.MIN_OFFSET_FORWARD, WorkSiteMarkerBlockEntity.MAX_OFFSET_FORWARD,
                    this.site.offsetForward(), WorkSiteIntField.OFFSET_FORWARD);
            y = this.addIntStepper(x, y, w, "dropzone.field.side_offset", WorkSiteMarkerBlockEntity.MIN_OFFSET_SIDE, WorkSiteMarkerBlockEntity.MAX_OFFSET_SIDE,
                    this.site.offsetSide(), WorkSiteIntField.OFFSET_SIDE);
            y = this.addIntStepper(x, y, w, "dropzone.field.vertical_offset", WorkSiteMarkerBlockEntity.MIN_OFFSET_VERTICAL, WorkSiteMarkerBlockEntity.MAX_OFFSET_VERTICAL,
                    this.site.offsetVertical(), WorkSiteIntField.OFFSET_VERTICAL);
            y = this.addPreviewToggle(x, y, w);
        } else if (category == WorkJob.FARMING) {
            List<CropOption> crops = cropOptions();
            int cropIndex = indexOfCrop(crops, this.site.cropBlockId());
            Item cropItem = cropIndex >= 0 ? crops.get(cropIndex).seedItem() : Items.WHEAT_SEEDS;
            this.addRenderableWidget(new CropRow(x, y, w, ROW_HEIGHT, cropItem, this::openCropPicker));
            y += ROW_HEIGHT + ROW_GAP;
            y = this.addIntStepper(x, y, w, "dropzone.field.field_width", WorkSiteMarkerBlockEntity.MIN_FIELD_WIDTH, WorkSiteMarkerBlockEntity.MAX_FIELD_WIDTH,
                    this.site.fieldWidth(), WorkSiteIntField.FIELD_WIDTH);
            y = this.addIntStepper(x, y, w, "dropzone.field.field_length", WorkSiteMarkerBlockEntity.MIN_FIELD_LENGTH, WorkSiteMarkerBlockEntity.MAX_FIELD_LENGTH,
                    this.site.fieldLength(), WorkSiteIntField.FIELD_LENGTH);
            y = this.addPreviewToggle(x, y, w);
        } else if (category == WorkJob.HUSBANDRY) {
            y = this.addIntStepper(x, y, w, "dropzone.field.pen_width", WorkSiteMarkerBlockEntity.MIN_HUSBANDRY_WIDTH, WorkSiteMarkerBlockEntity.MAX_HUSBANDRY_WIDTH,
                    this.site.husbandryWidth(), WorkSiteIntField.HUSBANDRY_WIDTH);
            y = this.addIntStepper(x, y, w, "dropzone.field.pen_length", WorkSiteMarkerBlockEntity.MIN_HUSBANDRY_LENGTH, WorkSiteMarkerBlockEntity.MAX_HUSBANDRY_LENGTH,
                    this.site.husbandryLength(), WorkSiteIntField.HUSBANDRY_LENGTH);
            y = this.addIntStepper(x, y, w, "dropzone.field.forward_offset", WorkSiteMarkerBlockEntity.MIN_OFFSET_FORWARD, WorkSiteMarkerBlockEntity.MAX_OFFSET_FORWARD,
                    this.site.offsetForward(), WorkSiteIntField.OFFSET_FORWARD);
            y = this.addIntStepper(x, y, w, "dropzone.field.side_offset", WorkSiteMarkerBlockEntity.MIN_OFFSET_SIDE, WorkSiteMarkerBlockEntity.MAX_OFFSET_SIDE,
                    this.site.offsetSide(), WorkSiteIntField.OFFSET_SIDE);
            y = this.addIntStepper(x, y, w, "dropzone.field.vertical_offset", WorkSiteMarkerBlockEntity.MIN_OFFSET_VERTICAL, WorkSiteMarkerBlockEntity.MAX_OFFSET_VERTICAL,
                    this.site.offsetVertical(), WorkSiteIntField.OFFSET_VERTICAL);
            y = this.addPreviewToggle(x, y, w);
        } else if (category == WorkJob.FISHING) {
            this.addRenderableWidget(new StatusRow(
                    x, y, w, ROW_HEIGHT, Component.translatable("dropzone.field.water_needed"),
                    Component.translatable("dropzone.worksite.water_needed_value"), 0x80FFFFFF
            ));
            y += ROW_HEIGHT + ROW_GAP;
        } else if (category == WorkJob.CRAFTING) {
            this.addRenderableWidget(new StatusRow(
                    x, y, w, ROW_HEIGHT, Component.translatable("dropzone.field.workbench"),
                    Component.translatable("dropzone.worksite.workbench_value", WorkshopGeometry.RADIUS), 0x80FFFFFF
            ));
            y += ROW_HEIGHT + ROW_GAP;
            y = this.addPreviewToggle(x, y, w);
            y = this.addSectionLabel(x, y, w, "dropzone.worksite.bills_title");
            List<CraftingBill> bills = this.site.craftingBills();
            int listHeight = this.itemListHeight(bills);
            this.billList = new CraftingBillList(x, y, w, listHeight, bills, this.billListScroll, true, this::updateBill, this::removeBill);
            this.addRenderableWidget(this.billList);
            y += listHeight + ROW_GAP;
            if (bills.size() < CraftingBill.MAX_BILLS) {
                this.addRenderableWidget(Button.builder(Component.translatable("dropzone.worksite.add_bill"), b -> this.openBillPicker())
                        .bounds(x, y, w, ROW_HEIGHT)
                        .build());
                y += ROW_HEIGHT + ROW_GAP;
            }
        } else if (FurnaceWorkProfile.forJob(category) instanceof FurnaceWorkProfile profile) {
            var level = Minecraft.getInstance().level;
            FurnaceSiteGeometry.Stations stations = level == null
                    ? FurnaceSiteGeometry.Stations.none(profile.stations())
                    : FurnaceSiteGeometry.findStations(level, this.site, profile.stations(), profile.usesCraftingTable());
            y = this.addStationIcons(x, y, profile, stations);
            y = this.addPreviewToggle(x, y, w);
            y = this.addSectionLabel(x, y, w, "dropzone.worksite.bills_title");
            List<CraftingBill> bills = this.site.craftingBills();
            int listHeight = this.itemListHeight(bills);
            this.billList = new CraftingBillList(x, y, w, listHeight, bills, this.billListScroll, true, this::updateBill, this::removeBill);
            this.addRenderableWidget(this.billList);
            y += listHeight + ROW_GAP;
            if (bills.size() < CraftingBill.MAX_BILLS) {
                this.addRenderableWidget(Button.builder(Component.translatable("dropzone.worksite.add_bill"), b -> this.openBillPicker())
                        .bounds(x, y, w, ROW_HEIGHT)
                        .build());
                y += ROW_HEIGHT + ROW_GAP;
            }
            y = this.addSectionLabel(x, y, w, "dropzone.worksite.fuel_title");
            y = this.addFuelGrid(x, y, w);
            if (category == WorkJob.COOKING) {
                SectionLabel keptFoodLabel = new SectionLabel(x, y, w, Component.translatable("dropzone.worksite.kept_food_title"));
                keptFoodLabel.setTooltip(Tooltip.create(Component.translatable("dropzone.worksite.kept_food_tooltip")));
                this.addRenderableWidget(keptFoodLabel);
                y += TITLE_ROW_HEIGHT;
                y = this.addKeptFoodGrid(x, y, w);
            }
        }

        int siteChests =Minecraft.getInstance().level == null ? 0 : SiteStorageGeometry.containerPositions(Minecraft.getInstance().level, this.site).size();
        Component siteChestCount = siteChests > 0 ? Component.literal(String.valueOf(siteChests)) : Component.translatable("dropzone.worksite.site_chests_none");
        StatusRow siteChestRow = new StatusRow(
                x, y, w, ROW_HEIGHT, Component.translatable("dropzone.worksite.site_chests_label"),
                Component.translatable("dropzone.worksite.site_chests_count", siteChestCount, SiteStorageGeometry.RADIUS),
                siteChests > 0 ? ACCENT_COLOR() : 0x80FFFFFF
        );
        siteChestRow.setTooltip(Tooltip.create(Component.translatable("dropzone.worksite.site_chests_tooltip", SiteStorageGeometry.RADIUS)));
        this.addRenderableWidget(siteChestRow);
        y += ROW_HEIGHT + ROW_GAP;

        y = this.addSectionLabel(x, y, w, "dropzone.worksite.stock_title");
        List<CraftingBill> stockRules = this.site.stockRules();
        int stockHeight = this.itemListHeight(stockRules);
        this.stockList = new CraftingBillList(x, y, w, stockHeight, stockRules, this.stockListScroll, false, this::updateStockRule, this::removeStockRule);
        this.addRenderableWidget(this.stockList);
        y += stockHeight + ROW_GAP;
        if (stockRules.size() < CraftingBill.MAX_BILLS) {
            this.addRenderableWidget(Button.builder(Component.translatable("dropzone.worksite.add_stock_rule"), b -> this.openStockPicker())
                    .bounds(x, y, w, ROW_HEIGHT)
                    .build());
            y += ROW_HEIGHT + ROW_GAP;
        }

        y = this.addSectionLabel(x, y, w, "dropzone.worksite.status_title");
        boolean claimed = this.site.isClaimed();
        String claimedName = this.site.claimedByName();
        Component statusValue = claimed
                ? (claimedName != null ? Component.literal(claimedName) : Component.translatable("dropzone.worksite.a_companion"))
                : Component.translatable("dropzone.worksite.unclaimed");
        int statusColor = claimed ? ACCENT_COLOR() : 0x80FFFFFF;
        this.addRenderableWidget(new StatusRow(x, y, w, ROW_HEIGHT, Component.translatable("dropzone.worksite.claimed_by_label"), statusValue, statusColor));
        y += ROW_HEIGHT + ROW_GAP;

        y = this.addFieldRow(x, y, w, "dropzone.field.assign_companion", Component.empty(), this::openCompanionPicker);

        if (claimed) {
            this.addRenderableWidget(new ConfirmButton(x, y, w, ROW_HEIGHT, Component.translatable("dropzone.worksite.release_claim"), this::releaseClaim));
            y += ROW_HEIGHT + ROW_GAP;
        }

        this.addRenderableWidget(Button.builder(Component.translatable("dropzone.screen.close"), b -> this.onClose())
                .bounds(x, y, w, ROW_HEIGHT)
                .build());
    }

    private void buildFieldPickerWidgets(int x, int y, int w, FieldPickerContext ctx) {
        y = this.addSectionLabel(x, y, w, Component.translatable("dropzone.screen.field_picker.select_title", Component.translatable(ctx.title())));

        for (int i = 0; i < ctx.optionLabels().size(); i++) {
            boolean current = i == ctx.currentIndex();
            int picked = i;
            this.addRenderableWidget(new DropdownOptionRow(x, y, w, ROW_HEIGHT, ctx.optionLabels().get(i), current, () -> {
                ctx.onPick().accept(picked);
                this.closeFieldPicker();
            }));
            y += ROW_HEIGHT + ROW_GAP;
        }

        this.addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), b -> this.closeFieldPicker())
                .bounds(x, y, w, ROW_HEIGHT)
                .build());
    }

    private int addGeometryFields(int x, int y, int w, boolean isBranch) {
        y = this.addIntStepper(x, y, w, isBranch ? "dropzone.field.branch_width" : "dropzone.field.width", WorkSiteMarkerBlockEntity.MIN_WIDTH, WorkSiteMarkerBlockEntity.MAX_WIDTH,
                this.site.width(), WorkSiteIntField.WIDTH);
        y = this.addIntStepper(x, y, w, isBranch ? "dropzone.field.branch_height" : "dropzone.field.height", WorkSiteMarkerBlockEntity.MIN_HEIGHT, WorkSiteMarkerBlockEntity.MAX_HEIGHT,
                this.site.height(), WorkSiteIntField.HEIGHT);
        y = this.addIntStepper(x, y, w, isBranch ? "dropzone.field.branch_length" : "dropzone.field.length", WorkSiteMarkerBlockEntity.MIN_LENGTH, WorkSiteMarkerBlockEntity.MAX_LENGTH,
                this.site.length(), WorkSiteIntField.LENGTH);
        y = this.addIntStepper(x, y, w, isBranch ? "dropzone.field.tunnel_forward_offset" : "dropzone.field.forward_offset", WorkSiteMarkerBlockEntity.MIN_OFFSET_FORWARD, WorkSiteMarkerBlockEntity.MAX_OFFSET_FORWARD,
                this.site.offsetForward(), WorkSiteIntField.OFFSET_FORWARD);
        y = this.addIntStepper(x, y, w, isBranch ? "dropzone.field.tunnel_side_offset" : "dropzone.field.side_offset", WorkSiteMarkerBlockEntity.MIN_OFFSET_SIDE, WorkSiteMarkerBlockEntity.MAX_OFFSET_SIDE,
                this.site.offsetSide(), WorkSiteIntField.OFFSET_SIDE);
        y = this.addIntStepper(x, y, w, isBranch ? "dropzone.field.tunnel_vertical_offset" : "dropzone.field.vertical_offset", WorkSiteMarkerBlockEntity.MIN_OFFSET_VERTICAL, WorkSiteMarkerBlockEntity.MAX_OFFSET_VERTICAL,
                this.site.offsetVertical(), WorkSiteIntField.OFFSET_VERTICAL);
        return y;
    }

    private int addPreviewToggle(int x, int y, int w) {
        boolean previewVisible = WorkSitePreviewState.isVisible(this.site.getBlockPos());
        this.addRenderableWidget(new ToggleRow(x, y, w, ROW_HEIGHT, Component.translatable("dropzone.field.show_preview"), previewVisible, ignored -> {
            WorkSitePreviewState.toggle(this.site.getBlockPos());
            this.rebuild();
        }));
        return y + ROW_HEIGHT + ROW_GAP;
    }

    private int addFieldRow(int x, int y, int w, String labelKey, Component value, Runnable onClick) {
        return this.addFieldRow(x, y, w, Component.translatable(labelKey), value, onClick);
    }

    private int addFieldRow(int x, int y, int w, Component label, Component value, Runnable onClick) {
        this.addRenderableWidget(new FieldRow(x, y, w, ROW_HEIGHT, label, value, onClick));
        return y + ROW_HEIGHT + ROW_GAP;
    }

    private int addSectionLabel(int x, int y, int w, String textKey) {
        return this.addSectionLabel(x, y, w, Component.translatable(textKey));
    }

    private int addSectionLabel(int x, int y, int w, Component text) {
        this.addRenderableWidget(new SectionLabel(x, y, w, text));
        return y + TITLE_ROW_HEIGHT;
    }

    private int addIntStepper(int x, int y, int w, String labelKey, int min, int max, int value, WorkSiteIntField field) {
        Component label = Component.translatable(labelKey);
        IntStepperRow stepper = new IntStepperRow(x, y, w, ROW_HEIGHT, label, min, max, value, newValue -> {
            this.setIntField(field, newValue);
            this.rebuild();
        });
        this.addRenderableWidget(stepper);

        boolean allowNegative = min < 0;
        EditBox box = new EditBox(this.font, IntStepperRow.valueBoxX(x, w), y, IntStepperRow.VALUE_BOX_WIDTH, ROW_HEIGHT, label);
        box.setMaxLength(4);
        box.setValue(Integer.toString(value));
        box.setFilter(text -> text.isEmpty() || text.equals("-")
                || text.matches(allowNegative ? "-?[0-9]{1,4}" : "[0-9]{1,4}"));
        box.setResponder(text -> {
            try {
                int parsed = Mth.clamp(Integer.parseInt(text), min, max);
                stepper.setCurrentValue(parsed);
                this.setIntField(field, parsed);
            } catch (NumberFormatException ignored) {
            }
        });
        this.addRenderableWidget(box);

        return y + ROW_HEIGHT + ROW_GAP;
    }

    private void setIntField(WorkSiteIntField field, int value) {
        this.site.setIntField(field, value);
        PacketDistributor.sendToServer(new SetWorkSiteIntFieldPayload(this.site.getBlockPos(), field, value));
    }

    private void openFieldPicker(String title, List<Component> optionLabels, int currentIndex, IntConsumer onPick) {
        this.leaveMainPage();
        this.fieldPicker = new FieldPickerContext(title, optionLabels, currentIndex, onPick);
        this.rebuild();
    }

    private void closeFieldPicker() {
        this.fieldPicker = null;
        this.returnToMainPage();
        this.rebuild();
    }

    private void applyCategoryOption(CategoryOption option) {
        if (option.kind() == WorkSiteKind.STOREHOUSE) {
            this.site.setKind(WorkSiteKind.STOREHOUSE);
        } else {
            this.site.setCategory(option.category());
        }
        PacketDistributor.sendToServer(new SetWorkSiteCategoryPayload(this.site.getBlockPos(), option.category(), option.kind()));
        this.rebuild();
    }

    private int buildStorehouseRows(int x, int y, int w) {
        y = this.addIntStepper(x, y, w, "dropzone.field.storehouse_width", WorkSiteMarkerBlockEntity.MIN_STOREHOUSE_WIDTH, WorkSiteMarkerBlockEntity.MAX_STOREHOUSE_WIDTH,
                this.site.storehouseWidth(), WorkSiteIntField.STOREHOUSE_WIDTH);
        y = this.addIntStepper(x, y, w, "dropzone.field.storehouse_length", WorkSiteMarkerBlockEntity.MIN_STOREHOUSE_LENGTH, WorkSiteMarkerBlockEntity.MAX_STOREHOUSE_LENGTH,
                this.site.storehouseLength(), WorkSiteIntField.STOREHOUSE_LENGTH);
        y = this.addIntStepper(x, y, w, "dropzone.field.storehouse_height", WorkSiteMarkerBlockEntity.MIN_STOREHOUSE_HEIGHT, WorkSiteMarkerBlockEntity.MAX_STOREHOUSE_HEIGHT,
                this.site.storehouseHeight(), WorkSiteIntField.STOREHOUSE_HEIGHT);
        this.addRenderableWidget(new ToggleRow(x, y, w, ROW_HEIGHT, Component.translatable("dropzone.field.receive_deposits"), this.site.receivesDeposits(), on -> {
            this.setIntField(WorkSiteIntField.STOREHOUSE_RECEIVES_DEPOSITS, on ? 1 : 0);
            this.rebuild();
        }));
        y += ROW_HEIGHT + ROW_GAP;
        y = this.addPreviewToggle(x, y, w);
        int containers = Minecraft.getInstance().level == null ? 0 : StorehouseGeometry.containerPositions(Minecraft.getInstance().level, this.site).size();
        this.addRenderableWidget(new StatusRow(
                x, y, w, ROW_HEIGHT, Component.translatable("dropzone.worksite.containers_label"),
                Component.translatable("dropzone.worksite.containers_value", containers), containers > 0 ? ACCENT_COLOR() : 0x80FFFFFF
        ));
        y += ROW_HEIGHT + ROW_GAP;
        y = this.addSectionLabel(x, y, w, "dropzone.worksite.never_collect_section");
        return this.addNeverCollectGrid(x, y, w);
    }

    private int chipColumns(int w) {
        return Math.max(1, (w + CHIP_GAP) / (CHIP_SIZE + CHIP_GAP));
    }

    private int chipGridHeight(int w, int chips) {
        int rows = (chips + 1 + this.chipColumns(w) - 1) / this.chipColumns(w);
        return rows * (CHIP_SIZE + CHIP_GAP) - CHIP_GAP;
    }

    private int addNeverCollectGrid(int x, int y, int w) {
        int cols = this.chipColumns(w);
        int rowX = x;
        int rowY = y;
        int col = 0;
        for (ResourceLocation id : this.site.neverCollect()) {
            Item item = BuiltInRegistries.ITEM.get(id);
            if (item == Items.AIR) {
                continue;
            }
            this.addRenderableWidget(new ItemSlotCell(rowX, rowY, CHIP_SIZE, item, () -> this.removeNeverCollect(id)));
            col++;
            rowX += CHIP_SIZE + CHIP_GAP;
            if (col >= cols) {
                col = 0;
                rowX = x;
                rowY += CHIP_SIZE + CHIP_GAP;
            }
        }
        this.addRenderableWidget(new ItemSlotCell(rowX, rowY, CHIP_SIZE, null, this::openNeverCollectPicker));
        return rowY + CHIP_SIZE + ROW_GAP;
    }

    private void openNeverCollectPicker() {
        this.leaveMainPage();
        this.neverCollectPickerOpen = true;
        this.pickerFilter = "";
        this.rebuild();
    }

    private void closeNeverCollectPicker() {
        this.neverCollectPickerOpen = false;
        this.returnToMainPage();
        this.rebuild();
    }

    private void buildNeverCollectPickerWidgets(int x, int y, int w) {
        List<Item> candidates = new ArrayList<>();
        for (Item item : allItemCandidates()) {
            if (!this.site.neverCollect().contains(BuiltInRegistries.ITEM.getKey(item))) {
                candidates.add(item);
            }
        }
        this.buildItemPickerWidgets(x, y, w, "dropzone.worksite.never_collect_picker", "dropzone.worksite.search_all_items", candidates, this::addNeverCollect, this::closeNeverCollectPicker);
    }

    private void addNeverCollect(Item item) {
        Set<ResourceLocation> items = new LinkedHashSet<>(this.site.neverCollect());
        items.add(BuiltInRegistries.ITEM.getKey(item));
        this.sendNeverCollect(items);
        this.closeNeverCollectPicker();
    }

    private void removeNeverCollect(ResourceLocation id) {
        Set<ResourceLocation> items = new LinkedHashSet<>(this.site.neverCollect());
        items.remove(id);
        this.sendNeverCollect(items);
        this.rebuild();
    }

    private void sendNeverCollect(Set<ResourceLocation> items) {
        this.site.setNeverCollect(items);
        PacketDistributor.sendToServer(new SetWorkSiteNeverCollectPayload(this.site.getBlockPos(), ItemIdSets.encode(items)));
    }

    private void setMiningTask(WorkSiteJobType task) {
        this.site.setMiningTask(task);
        PacketDistributor.sendToServer(new SetWorkSiteMiningTaskPayload(this.site.getBlockPos(), task));
        this.rebuild();
    }

    private void setCrop(ResourceLocation cropId) {
        this.site.setCrop(cropId);
        PacketDistributor.sendToServer(new SetWorkSiteCropPayload(this.site.getBlockPos(), cropId));
    }

    private void openCropPicker() {
        this.leaveMainPage();
        this.cropPickerOpen = true;
        this.cropPickerFilter = "";
        this.rebuild();
    }

    private void closeCropPicker() {
        this.cropPickerOpen = false;
        this.returnToMainPage();
        this.rebuild();
    }

    private void pickCrop(CropOption option) {
        this.setCrop(option.blockId());
        this.closeCropPicker();
    }

    private int itemListHeight(List<CraftingBill> rows) {
        return rows.isEmpty() ? ROW_HEIGHT : Math.min(rows.size(), MAX_VISIBLE_BILL_ROWS) * BILL_ROW_HEIGHT;
    }

    private int computeItemPickerHeight() {
        int h = TITLE_ROW_HEIGHT;
        h += SEARCH_HEIGHT + ROW_GAP;
        h += PICKER_GRID_HEIGHT + ROW_GAP;
        h += ROW_HEIGHT;
        return h;
    }

    private void openBillPicker() {
        this.leaveMainPage();
        this.billPickerOpen = true;
        this.pickerFilter = "";
        this.rebuild();
    }

    private void closeBillPicker() {
        this.billPickerOpen = false;
        this.returnToMainPage();
        this.rebuild();
    }

    private void openStockPicker() {
        this.leaveMainPage();
        this.stockPickerOpen = true;
        this.pickerFilter = "";
        this.rebuild();
    }

    private void closeStockPicker() {
        this.stockPickerOpen = false;
        this.returnToMainPage();
        this.rebuild();
    }

    private void buildBillPickerWidgets(int x, int y, int w) {
        FurnaceWorkProfile profile = FurnaceWorkProfile.forJob(this.site.category());
        String hintKey = profile == null ? "dropzone.worksite.search_craftable" : profile.job() == WorkJob.COOKING ? "dropzone.worksite.search_cookable" : "dropzone.worksite.search_smeltable";
        List<Item> candidates = profile == null ? craftableCandidates() : producibleCandidates(profile);
        this.buildItemPickerWidgets(x, y, w, "dropzone.worksite.add_bill", hintKey, withoutListed(candidates, this.site.craftingBills()), this::addBill, this::closeBillPicker);
    }

    private int addStationIcons(int x, int y, FurnaceWorkProfile profile, FurnaceSiteGeometry.Stations stations) {
        int iconX = x;
        for (StationKind kind : profile.stations()) {
            iconX = this.addStationIcon(iconX, y, kind.icon(), stations.has(kind), stationDetailKey(profile, kind));
        }
        if (profile.usesCraftingTable()) {
            this.addStationIcon(
                    iconX, y, Items.CRAFTING_TABLE, stations.craftingTable() != null,
                    "dropzone.worksite.station.crafting_table"
            );
        }
        return y + STATION_ICON_SIZE + ROW_GAP;
    }

    private static String stationDetailKey(FurnaceWorkProfile profile, StationKind kind) {
        if (profile.job() == WorkJob.COOKING) {
            return switch (kind) {
                case SMOKER -> "dropzone.worksite.station.cooking.smoker";
                case FURNACE -> "dropzone.worksite.station.cooking.furnace";
                case BLAST_FURNACE -> "dropzone.worksite.station.cooking.blast_furnace";
            };
        }
        return switch (kind) {
            case BLAST_FURNACE -> "dropzone.worksite.station.smelting.blast_furnace";
            case FURNACE -> "dropzone.worksite.station.smelting.furnace";
            case SMOKER -> "dropzone.worksite.station.smelting.smoker";
        };
    }

    private int addStationIcon(int x, int y, Item item, boolean found, String detailKey) {
        StationIndicatorCell cell = new StationIndicatorCell(x, y, STATION_ICON_SIZE, item, found);
        Component foundStatus = Component.translatable(found ? "dropzone.worksite.station_found" : "dropzone.worksite.station_not_found");
        cell.setTooltip(Tooltip.create(Component.translatable(
                "dropzone.worksite.station_tooltip", Component.translatable(detailKey), FurnaceSiteGeometry.RADIUS, foundStatus
        )));
        this.addRenderableWidget(cell);
        return x + STATION_ICON_SIZE + STATION_ICON_GAP;
    }

    private int addFuelGrid(int x, int y, int w) {
        int cols = this.chipColumns(w);
        int rowX = x;
        int rowY = y;
        int col = 0;
        for (ResourceLocation id : this.site.stationFuel()) {
            Item item = BuiltInRegistries.ITEM.get(id);
            if (item == Items.AIR) {
                continue;
            }
            this.addRenderableWidget(new ItemSlotCell(rowX, rowY, CHIP_SIZE, item, () -> this.removeFuel(id)));
            col++;
            rowX += CHIP_SIZE + CHIP_GAP;
            if (col >= cols) {
                col = 0;
                rowX = x;
                rowY += CHIP_SIZE + CHIP_GAP;
            }
        }
        this.addRenderableWidget(new ItemSlotCell(rowX, rowY, CHIP_SIZE, null, this::openFuelPicker));
        return rowY + CHIP_SIZE + ROW_GAP;
    }

    private void openFuelPicker() {
        this.leaveMainPage();
        this.fuelPickerOpen = true;
        this.pickerFilter = "";
        this.rebuild();
    }

    private void closeFuelPicker() {
        this.fuelPickerOpen = false;
        this.returnToMainPage();
        this.rebuild();
    }

    private void buildFuelPickerWidgets(int x, int y, int w) {
        List<Item> candidates = new ArrayList<>();
        for (Item item : allItemCandidates()) {
            if (!this.site.stationFuel().contains(BuiltInRegistries.ITEM.getKey(item)) && new ItemStack(item).getBurnTime(null) > 0) {
                candidates.add(item);
            }
        }
        this.buildItemPickerWidgets(x, y, w, "dropzone.worksite.fuel_title", "dropzone.worksite.search_fuels", candidates, this::addFuel, this::closeFuelPicker);
    }

    private void addFuel(Item item) {
        Set<ResourceLocation> items = new LinkedHashSet<>(this.site.stationFuel());
        items.add(BuiltInRegistries.ITEM.getKey(item));
        this.sendFuel(items);
        this.closeFuelPicker();
    }

    private void removeFuel(ResourceLocation id) {
        Set<ResourceLocation> items = new LinkedHashSet<>(this.site.stationFuel());
        items.remove(id);
        this.sendFuel(items);
        this.rebuild();
    }

    private void sendFuel(Set<ResourceLocation> items) {
        this.site.setStationFuel(items);
        PacketDistributor.sendToServer(new SetWorkSiteStationFuelPayload(this.site.getBlockPos(), ItemIdSets.encode(items)));
    }

    private int addKeptFoodGrid(int x, int y, int w) {
        int cols = this.chipColumns(w);
        int rowX = x;
        int rowY = y;
        int col = 0;
        for (FoodListEntry entry : this.site.keptFood()) {
            ItemSlotCell chip;
            if (entry.tag()) {
                chip = ItemSlotCell.tagChip(rowX, rowY, CHIP_SIZE, tagIcon(entry.id()), Component.translatable("dropzone.worksite.kept_food_tag_chip", "#" + entry.id()),
                        () -> this.removeKeptFood(entry));
            } else {
                Item item = BuiltInRegistries.ITEM.get(entry.id());
                if (item == Items.AIR) {
                    continue;
                }
                chip = new ItemSlotCell(rowX, rowY, CHIP_SIZE, item, () -> this.removeKeptFood(entry));
            }
            this.addRenderableWidget(chip);
            col++;
            rowX += CHIP_SIZE + CHIP_GAP;
            if (col >= cols) {
                col = 0;
                rowX = x;
                rowY += CHIP_SIZE + CHIP_GAP;
            }
        }
        this.addRenderableWidget(new ItemSlotCell(rowX, rowY, CHIP_SIZE, null, this::openKeptFoodItemPicker));
        col++;
        rowX += CHIP_SIZE + CHIP_GAP;
        if (col >= cols) {
            rowX = x;
            rowY += CHIP_SIZE + CHIP_GAP;
        }
        this.addRenderableWidget(ItemSlotCell.addTagChip(rowX, rowY, CHIP_SIZE, this::openKeptFoodTagPicker));
        return rowY + CHIP_SIZE + ROW_GAP;
    }

    private static Item tagIcon(ResourceLocation tagId) {
        for (Item item : foodItemsInTag(tagId)) {
            return item;
        }
        return Items.NAME_TAG;
    }

    private static List<Item> foodItemsInTag(ResourceLocation tagId) {
        List<Item> foods = new ArrayList<>();
        BuiltInRegistries.ITEM.getTag(TagKey.create(Registries.ITEM, tagId)).ifPresent(named -> {
            for (Holder<Item> holder : named) {
                if (holder.value().components().has(DataComponents.FOOD)) {
                    foods.add(holder.value());
                }
            }
        });
        return foods;
    }

    private void openKeptFoodItemPicker() {
        this.leaveMainPage();
        this.keptFoodItemPickerOpen = true;
        this.pickerFilter = "";
        this.rebuild();
    }

    private void closeKeptFoodItemPicker() {
        this.keptFoodItemPickerOpen = false;
        this.returnToMainPage();
        this.rebuild();
    }

    private void buildKeptFoodItemPickerWidgets(int x, int y, int w) {
        List<Item> candidates = new ArrayList<>();
        for (Item item : allItemCandidates()) {
            if (item.components().has(DataComponents.FOOD) && !this.site.keptFood().contains(FoodListEntry.ofItem(item))) {
                candidates.add(item);
            }
        }
        this.buildItemPickerWidgets(x, y, w, "dropzone.worksite.kept_food_item_picker", "dropzone.worksite.search_foods", candidates, this::addKeptFoodItem, this::closeKeptFoodItemPicker);
    }

    private void addKeptFoodItem(Item item) {
        this.addKeptFood(FoodListEntry.ofItem(item));
        this.closeKeptFoodItemPicker();
    }

    private void openKeptFoodTagPicker() {
        this.leaveMainPage();
        this.keptFoodTagPickerOpen = true;
        this.pickerFilter = "";
        this.rebuild();
    }

    private void closeKeptFoodTagPicker() {
        this.keptFoodTagPickerOpen = false;
        this.returnToMainPage();
        this.rebuild();
    }

    private void buildKeptFoodTagPickerWidgets(int x, int y, int w) {
        y = this.addSectionLabel(x, y, w, "dropzone.worksite.kept_food_tag_picker");

        EditBox search = new EditBox(this.font, x, y, w, SEARCH_HEIGHT, Component.translatable("dropzone.screen.item_picker.search"));
        search.setMaxLength(64);
        search.setHint(Component.translatable("dropzone.worksite.search_food_tags"));
        search.setValue(this.pickerFilter);
        search.setResponder(query -> {
            this.pickerFilter = query;
            if (this.tagPickerGrid != null) {
                this.tagPickerGrid.setFilter(query);
            }
        });
        this.addRenderableWidget(search);
        y += SEARCH_HEIGHT + ROW_GAP;

        List<TagCandidateList.Candidate> candidates = new ArrayList<>();
        BuiltInRegistries.ITEM.getTags().forEach(entry -> {
            ResourceLocation id = entry.getFirst().location();
            if (this.site.keptFood().contains(FoodListEntry.ofTag(id))) {
                return;
            }
            List<Item> foods = foodItemsInTag(id);
            if (!foods.isEmpty()) {
                candidates.add(new TagCandidateList.Candidate(id, new ItemStack(foods.get(0))));
            }
        });
        candidates.sort((a, b) -> a.id().toString().compareTo(b.id().toString()));

        this.tagPickerGrid = new TagCandidateList(x, y, w, PICKER_GRID_HEIGHT, candidates, this::addKeptFoodTag);
        this.tagPickerGrid.setFilter(this.pickerFilter);
        this.addRenderableWidget(this.tagPickerGrid);
        y += PICKER_GRID_HEIGHT + ROW_GAP;

        this.addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), b -> this.closeKeptFoodTagPicker())
                .bounds(x, y, w, ROW_HEIGHT)
                .build());
    }

    private void addKeptFoodTag(ResourceLocation tagId) {
        this.addKeptFood(FoodListEntry.ofTag(tagId));
        this.closeKeptFoodTagPicker();
    }

    private void addKeptFood(FoodListEntry entry) {
        Set<FoodListEntry> entries = new LinkedHashSet<>(this.site.keptFood());
        if (entries.size() < FoodListEntry.MAX_ENTRIES) {
            entries.add(entry);
        }
        this.sendKeptFood(entries);
    }

    private void removeKeptFood(FoodListEntry entry) {
        Set<FoodListEntry> entries = new LinkedHashSet<>(this.site.keptFood());
        entries.remove(entry);
        this.sendKeptFood(entries);
        this.rebuild();
    }

    private void sendKeptFood(Set<FoodListEntry> entries) {
        this.site.setKeptFood(entries);
        PacketDistributor.sendToServer(new SetWorkSiteKeptFoodPayload(this.site.getBlockPos(), FoodListEntry.encode(entries)));
    }

    private static List<Item> producibleCandidates(FurnaceWorkProfile profile) {
        var level = Minecraft.getInstance().level;
        return level == null ? List.of() : sortedByName(profile.producibleItems(level));
    }

    private void buildStockPickerWidgets(int x, int y, int w) {
        this.buildItemPickerWidgets(x, y, w, "dropzone.worksite.add_stock_rule", "dropzone.worksite.search_items", withoutListed(allItemCandidates(), this.site.stockRules()),
                this::addStockRule, this::closeStockPicker);
    }

    private void buildItemPickerWidgets(int x, int y, int w, String titleKey, String hintKey, List<Item> candidates, Consumer<Item> onPick, Runnable onCancel) {
        y = this.addSectionLabel(x, y, w, titleKey);

        EditBox search = new EditBox(this.font, x, y, w, SEARCH_HEIGHT, Component.translatable("dropzone.screen.item_picker.search"));
        search.setMaxLength(64);
        search.setHint(Component.translatable(hintKey));
        search.setValue(this.pickerFilter);
        search.setResponder(query -> {
            this.pickerFilter = query;
            if (this.pickerGrid != null) {
                this.pickerGrid.setFilter(query);
            }
        });
        this.addRenderableWidget(search);
        y += SEARCH_HEIGHT + ROW_GAP;

        this.pickerGrid = new ItemCandidateGrid(x, y, w, PICKER_GRID_HEIGHT, candidates, onPick);
        this.pickerGrid.setFilter(this.pickerFilter);
        this.addRenderableWidget(this.pickerGrid);
        y += PICKER_GRID_HEIGHT + ROW_GAP;

        this.addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), b -> onCancel.run())
                .bounds(x, y, w, ROW_HEIGHT)
                .build());
    }

    private static List<Item> withoutListed(List<Item> candidates, List<CraftingBill> listed) {
        Set<ResourceLocation> taken = new LinkedHashSet<>();
        for (CraftingBill row : listed) {
            taken.add(row.item());
        }
        List<Item> available = new ArrayList<>();
        for (Item item : candidates) {
            if (!taken.contains(BuiltInRegistries.ITEM.getKey(item))) {
                available.add(item);
            }
        }
        return available;
    }

    private static List<Item> craftableCandidates() {
        var level = Minecraft.getInstance().level;
        return level == null ? List.of() : sortedByName(CraftingRecipes.of(level).craftableItems());
    }

    private static List<Item> allItemCandidates() {
        return sortedByName(BuiltInRegistries.ITEM);
    }

    private static List<Item> sortedByName(Iterable<Item> items) {
        record Named(Item item, String name) {}
        List<Named> named = new ArrayList<>();
        for (Item item : items) {
            if (item != Items.AIR) {
                named.add(new Named(item, item.getDefaultInstance().getHoverName().getString()));
            }
        }
        named.sort(Comparator.comparing(Named::name));
        List<Item> result = new ArrayList<>(named.size());
        for (Named entry : named) {
            result.add(entry.item());
        }
        return result;
    }

    private void addStockRule(Item item) {
        List<CraftingBill> rules = new ArrayList<>(this.site.stockRules());
        if (rules.size() < CraftingBill.MAX_BILLS) {
            rules.add(new CraftingBill(BuiltInRegistries.ITEM.getKey(item), CraftingBill.Mode.UNTIL_HAVE, DEFAULT_STOCK_RULE_COUNT));
            this.sendStockRules(rules);
        }
        this.closeStockPicker();
    }

    private void updateStockRule(int index, CraftingBill updated) {
        List<CraftingBill> rules = new ArrayList<>(this.site.stockRules());
        if (index < 0 || index >= rules.size()) {
            return;
        }
        rules.set(index, updated.withMode(CraftingBill.Mode.UNTIL_HAVE));
        this.sendStockRules(rules);
        this.rebuild();
    }

    private void removeStockRule(int index) {
        List<CraftingBill> rules = new ArrayList<>(this.site.stockRules());
        if (index < 0 || index >= rules.size()) {
            return;
        }
        rules.remove(index);
        this.sendStockRules(rules);
        this.rebuild();
    }

    private void sendStockRules(List<CraftingBill> rules) {
        this.site.setStockRules(rules);
        PacketDistributor.sendToServer(new SetWorkSiteStockRulesPayload(this.site.getBlockPos(), CraftingBill.encodeList(rules)));
    }

    private void addBill(Item item) {
        List<CraftingBill> bills = new ArrayList<>(this.site.craftingBills());
        if (bills.size() < CraftingBill.MAX_BILLS) {
            bills.add(new CraftingBill(BuiltInRegistries.ITEM.getKey(item), CraftingBill.Mode.TIMES, 1));
            this.sendBills(bills);
        }
        this.closeBillPicker();
    }

    private void updateBill(int index, CraftingBill updated) {
        List<CraftingBill> bills = new ArrayList<>(this.site.craftingBills());
        if (index < 0 || index >= bills.size()) {
            return;
        }
        bills.set(index, updated);
        this.sendBills(bills);
        this.rebuild();
    }

    private void removeBill(int index) {
        List<CraftingBill> bills = new ArrayList<>(this.site.craftingBills());
        if (index < 0 || index >= bills.size()) {
            return;
        }
        bills.remove(index);
        this.sendBills(bills);
        this.rebuild();
    }

    private void sendBills(List<CraftingBill> bills) {
        this.site.setCraftingBills(bills);
        PacketDistributor.sendToServer(new SetWorkSiteCraftingBillsPayload(this.site.getBlockPos(), CraftingBill.encodeList(bills)));
    }

    private void buildCropPickerWidgets(int x, int y, int w) {
        y = this.addSectionLabel(x, y, w, "dropzone.worksite.select_crop");

        EditBox search = new EditBox(this.font, x, y, w, SEARCH_HEIGHT, Component.translatable("dropzone.screen.item_picker.search"));
        search.setMaxLength(64);
        search.setHint(Component.translatable("dropzone.worksite.search_crops"));
        search.setValue(this.cropPickerFilter);
        search.setResponder(query -> {
            this.cropPickerFilter = query;
            if (this.cropCandidateGrid != null) {
                this.cropCandidateGrid.setFilter(query);
            }
        });
        this.addRenderableWidget(search);
        y += SEARCH_HEIGHT + ROW_GAP;

        this.cropCandidateGrid = new CropCandidateGrid(x, y, w, PICKER_GRID_HEIGHT, cropOptions(), this::pickCrop);
        this.cropCandidateGrid.setFilter(this.cropPickerFilter);
        this.addRenderableWidget(this.cropCandidateGrid);
        y += PICKER_GRID_HEIGHT + ROW_GAP;

        this.addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), b -> this.closeCropPicker())
                .bounds(x, y, w, ROW_HEIGHT)
                .build());
    }

    @Nullable
    private static List<CropOption> cropOptionsCache;

    private static List<CropOption> cropOptions() {
        if (cropOptionsCache != null) {
            return cropOptionsCache;
        }
        List<CropOption> options = new ArrayList<>();
        for (Block block : BuiltInRegistries.BLOCK) {
            if (!(block instanceof CropBlock crop)) {
                continue;
            }
            ResourceLocation id = BuiltInRegistries.BLOCK.getKey(block);
            ItemStack seed = crop.getCloneItemStack(Minecraft.getInstance().level, BlockPos.ZERO, block.defaultBlockState());
            options.add(new CropOption(id, seed.getItem()));
        }
        options.sort(Comparator.comparing(option -> option.seedItem().getDefaultInstance().getHoverName().getString()));
        cropOptionsCache = List.copyOf(options);
        return cropOptionsCache;
    }

    private static int indexOfCrop(List<CropOption> options, ResourceLocation id) {
        for (int i = 0; i < options.size(); i++) {
            if (options.get(i).blockId().equals(id)) {
                return i;
            }
        }
        return -1;
    }

    private void openCompanionPicker() {
        PacketDistributor.sendToServer(new RequestWorkSiteCompanionCandidatesPayload(this.site.getBlockPos()));
        this.refreshCompanionPicker();
    }

    private void refreshCompanionPicker() {
        this.lastSeenCompanionRevision = WorkSiteCompanionCandidatesSink.revision();
        List<WorkSiteCompanionCandidatesPayload.Option> options = WorkSiteCompanionCandidatesSink.get(this.site.getBlockPos());
        this.companionOptions = options != null ? options : List.of();
        List<Component> labels = this.companionOptions.isEmpty()
                ? List.of(Component.translatable("dropzone.worksite.no_companions_in_range"))
                : this.companionOptions.stream().<Component>map(option -> Component.literal(option.name())).toList();
        this.openFieldPicker(COMPANION_PICKER_TITLE, labels, -1, this::assignCompanion);
    }

    private void assignCompanion(int picked) {
        if (picked < 0 || picked >= this.companionOptions.size()) {
            return;
        }
        PacketDistributor.sendToServer(new ForceAssignCompanionPayload(this.companionOptions.get(picked).companionId(), this.site.getBlockPos()));
    }

    private void releaseClaim() {
        this.site.forceReleaseClaim();
        PacketDistributor.sendToServer(new ReleaseWorkSiteClaimPayload(this.site.getBlockPos()));
        this.rebuild();
    }

    private static int indexOfOption(WorkSiteMarkerBlockEntity site) {
        for (int i = 0; i < CATEGORY_OPTIONS.size(); i++) {
            CategoryOption option = CATEGORY_OPTIONS.get(i);
            boolean matches = site.isStorehouse()
                    ? option.kind() == WorkSiteKind.STOREHOUSE
                    : option.kind() == WorkSiteKind.WORK && option.category() == site.category();
            if (matches) {
                return i;
            }
        }
        return 0;
    }

    private static Component labelForTask(WorkSiteJobType task) {
        return MINING_TASK_OPTIONS.get(task.ordinal()).label();
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(guiGraphics, mouseX, mouseY, partialTick);
        int x1 = this.cardX();
        int y1 = this.cardTop;
        int x2 = x1 + this.cardWidth();
        int y2 = y1 + this.cardHeight;
        guiGraphics.fill(x1, y1, x2, y2, CARD_BG);
        guiGraphics.fill(x1, y1, x2, y1 + 1, CARD_BORDER);
        guiGraphics.fill(x1, y2 - 1, x2, y2, CARD_BORDER);
        guiGraphics.fill(x1, y1, x1 + 1, y2, CARD_BORDER);
        guiGraphics.fill(x2 - 1, y1, x2, y2, CARD_BORDER);
        guiGraphics.enableScissor(x1, y1, x2, y2);
        for (Renderable renderable : this.renderables) {
            renderable.render(guiGraphics, mouseX, mouseY, partialTick);
        }
        guiGraphics.disableScissor();
        if (this.cardMaxScroll > 0) {
            int trackX = x2 - SCROLLBAR_WIDTH - 2;
            int trackY1 = y1 + 2;
            int trackY2 = y2 - 2;
            guiGraphics.fill(trackX, trackY1, trackX + SCROLLBAR_WIDTH, trackY2, 0x33FFFFFF);
            int trackHeight = trackY2 - trackY1;
            int handleHeight = Math.max(12, (int) ((double) this.cardHeight / this.cardContentHeight * trackHeight));
            int handleY = trackY1 + (int) ((trackHeight - handleHeight) * (this.cardScrollOffset / this.cardMaxScroll));
            guiGraphics.fill(trackX, handleY, trackX + SCROLLBAR_WIDTH, handleY + handleHeight, ACCENT_COLOR());
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void onClose() {
        WorkSiteCompanionCandidatesSink.remove(this.site.getBlockPos());
        super.onClose();
    }

    public static void open(WorkSiteMarkerBlockEntity site) {
        Minecraft.getInstance().setScreen(new WorkSiteScreen(site));
    }

    private static int centeredTextY(int boxY, int boxHeight, int textHeight) {
        return boxY + Math.round((boxHeight - textHeight) / 2.0F);
    }

    private static final class IntStepperRow extends AbstractWidget {
        private static final int VALUE_BOX_WIDTH = 40;
        private static final int BUTTON_WIDTH = 20;
        private static final int GAP = 4;

        private final int min;
        private final int max;
        private int value;
        private final IntConsumer onChange;

        IntStepperRow(int x, int y, int w, int h, Component label, int min, int max, int value, IntConsumer onChange) {
            super(x, y, w, h, label);
            this.min = min;
            this.max = max;
            this.value = value;
            this.onChange = onChange;
        }

        void setCurrentValue(int value) {
            this.value = value;
        }

        static int valueBoxX(int rowX, int rowWidth) {
            return rowX + rowWidth - BUTTON_WIDTH - GAP - VALUE_BOX_WIDTH;
        }

        private int buttonX() {
            return valueBoxX(this.getX(), this.width) + VALUE_BOX_WIDTH + GAP;
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            Font font = Minecraft.getInstance().font;
            int textY = centeredTextY(this.getY(), this.height, font.lineHeight);
            g.drawString(font, this.getMessage(), this.getX(), textY, 0xB3FFFFFF, false);

            int btnX = this.buttonX();
            int halfHeight = this.height / 2;
            int centerX = btnX + BUTTON_WIDTH / 2;
            boolean overUp = this.isHovered && mouseX >= btnX && mouseX < btnX + BUTTON_WIDTH && mouseY < this.getY() + halfHeight;
            boolean overDown = this.isHovered && mouseX >= btnX && mouseX < btnX + BUTTON_WIDTH && mouseY >= this.getY() + halfHeight;
            g.fill(btnX, this.getY(), btnX + BUTTON_WIDTH, this.getY() + halfHeight - 1, overUp ? 0x33FFFFFF : 0x1AFFFFFF);
            g.fill(btnX, this.getY() + halfHeight + 1, btnX + BUTTON_WIDTH, this.getY() + this.height, overDown ? 0x33FFFFFF : 0x1AFFFFFF);
            drawTriangleUp(g, centerX, this.getY() + (halfHeight - 4) / 2, 0xFFFFFFFF);
            drawTriangleDown(g, centerX, this.getY() + halfHeight + (halfHeight - 4) / 2, 0xFFFFFFFF);
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            if (button != 0 || !this.isMouseOver(mouseX, mouseY)) {
                return false;
            }
            int btnX = this.buttonX();
            if (mouseX < btnX || mouseX >= btnX + BUTTON_WIDTH) {
                return false;
            }
            if (mouseY < this.getY() + this.height / 2) {
                this.onChange.accept(Math.min(this.max, this.value + 1));
            } else {
                this.onChange.accept(Math.max(this.min, this.value - 1));
            }
            return true;
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput narrationElementOutput) {
            narrationElementOutput.add(NarratedElementType.TITLE, this.getMessage());
        }
    }

    private static void drawTriangleUp(GuiGraphics g, int centerX, int topY, int color) {
        g.fill(centerX, topY, centerX + 1, topY + 1, color);
        g.fill(centerX - 1, topY + 1, centerX + 2, topY + 2, color);
        g.fill(centerX - 2, topY + 2, centerX + 3, topY + 3, color);
        g.fill(centerX - 3, topY + 3, centerX + 4, topY + 4, color);
    }

    private static void drawTriangleDown(GuiGraphics g, int centerX, int topY, int color) {
        g.fill(centerX - 3, topY, centerX + 4, topY + 1, color);
        g.fill(centerX - 2, topY + 1, centerX + 3, topY + 2, color);
        g.fill(centerX - 1, topY + 2, centerX + 2, topY + 3, color);
        g.fill(centerX, topY + 3, centerX + 1, topY + 4, color);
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

    private static final class StatusRow extends AbstractWidget {
        private final Component value;
        private final int valueColor;

        StatusRow(int x, int y, int w, int h, Component label, Component value, int valueColor) {
            super(x, y, w, h, label);
            this.value = value;
            this.valueColor = valueColor;
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            g.fill(this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height, 0x14FFFFFF);
            Font font = Minecraft.getInstance().font;
            int textY = centeredTextY(this.getY(), this.height, font.lineHeight);
            g.drawString(font, this.getMessage(), this.getX() + 6, textY, 0xB3FFFFFF, false);
            int valueWidth = font.width(this.value);
            g.drawString(font, this.value, this.getX() + this.width - 6 - valueWidth, textY, this.valueColor, false);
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

    private static final class StationIndicatorCell extends AbstractWidget {
        private final ItemStack icon;
        private final boolean found;

        StationIndicatorCell(int x, int y, int size, Item item, boolean found) {
            super(x, y, size, size, item.getDefaultInstance().getHoverName());
            this.icon = new ItemStack(item);
            this.found = found;
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            int boxSize = this.width;
            int border = this.found ? ACCENT_COLOR() : DANGER_COLOR();
            int tint = (border & 0x00FFFFFF) | 0x33000000;
            g.fill(this.getX(), this.getY(), this.getX() + boxSize, this.getY() + boxSize, border);
            g.fill(this.getX() + 1, this.getY() + 1, this.getX() + boxSize - 1, this.getY() + boxSize - 1, 0xFF1E1E1E);
            g.fill(this.getX() + 1, this.getY() + 1, this.getX() + boxSize - 1, this.getY() + boxSize - 1, tint);
            int iconX = this.getX() + (boxSize - 16) / 2;
            int iconY = this.getY() + (boxSize - 16) / 2;
            g.renderItem(this.icon, iconX, iconY);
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

    private static final class ConfirmButton extends AbstractWidget {
        private final Runnable onClick;

        ConfirmButton(int x, int y, int w, int h, Component label, Runnable onClick) {
            super(x, y, w, h, label);
            this.onClick = onClick;
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            int bg = this.isHovered ? 0xFFEB6656 : 0xFFCC4A3F;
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

    private static final class CropRow extends AbstractWidget {
        private final Item item;
        private final Runnable onClick;

        CropRow(int x, int y, int w, int h, Item item, Runnable onClick) {
            super(x, y, w, h, Component.translatable("dropzone.field.crop"));
            this.item = item;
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

            int iconY = this.getY() + (this.height - 16) / 2;
            int iconX = arrowX - 6 - 16;
            g.renderItem(new ItemStack(this.item), iconX, iconY);

            String name = this.item.getDefaultInstance().getHoverName().getString();
            int nameRight = iconX - 4;
            int nameMaxWidth = Math.max(0, nameRight - (this.getX() + 60));
            String label = font.width(name) <= nameMaxWidth
                    ? name
                    : font.plainSubstrByWidth(name, Math.max(0, nameMaxWidth - font.width("..."))) + "...";
            g.drawString(font, Component.literal(label), nameRight - font.width(label), textY, 0xFFFFFFFF, false);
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
            narrationElementOutput.add(
                    NarratedElementType.TITLE, Component.translatable("dropzone.worksite.crop_narration", this.item.getDefaultInstance().getHoverName())
            );
        }
    }

    private static final class CraftingBillList extends AbstractWidget {
        private static final int ICON_INSET = 3;
        private static final int GAP = 4;
        private static final int REMOVE_WIDTH = 16;
        private static final int STEP_WIDTH = 14;
        private static final int COUNT_WIDTH = 28;
        private static final int MODE_WIDTH = 66;
        private static final int CONTROL_HEIGHT = 14;
        private static final int SHIFT_STEP = 10;
        private static final int SCROLLBAR_WIDTH = 2;
        private static final Component MINUS_LABEL = Component.literal("-");
        private static final Component PLUS_LABEL = Component.literal("+");
        private static final Component REMOVE_LABEL = Component.literal("x");

        interface BillEditor {
            void edit(int index, CraftingBill updated);
        }

        private record RowView(ItemStack icon, String name) {}

        private final List<CraftingBill> bills;
        private final List<RowView> rows;
        private final boolean showMode;
        private final BillEditor onEdit;
        private final IntConsumer onRemove;
        private double scrollOffset;

        CraftingBillList(
                int x, int y, int w, int h, List<CraftingBill> bills, double scrollOffset, boolean showMode, BillEditor onEdit, IntConsumer onRemove
        ) {
            super(x, y, w, h, Component.translatable(showMode ? "dropzone.worksite.bills_title" : "dropzone.worksite.stock_rules_widget"));
            this.bills = bills;
            this.rows = new ArrayList<>(bills.size());
            for (CraftingBill bill : bills) {
                ItemStack icon = new ItemStack(BuiltInRegistries.ITEM.get(bill.item()));
                this.rows.add(new RowView(icon, icon.getHoverName().getString()));
            }
            this.showMode = showMode;
            this.scrollOffset = scrollOffset;
            this.onEdit = onEdit;
            this.onRemove = onRemove;
            this.setTooltip(Tooltip.create(Component.translatable(
                    showMode ? "dropzone.worksite.bill_tooltip" : "dropzone.worksite.stock_tooltip", SHIFT_STEP
            )));
        }

        double scrollOffset() {
            return this.scrollOffset;
        }

        private int maxScroll() {
            return Math.max(0, this.bills.size() * BILL_ROW_HEIGHT - this.height);
        }

        private int rowsWidth() {
            return this.width - (this.maxScroll() > 0 ? SCROLLBAR_WIDTH + GAP : 0);
        }

        private int rowY(int index) {
            return this.getY() + index * BILL_ROW_HEIGHT - (int) this.scrollOffset;
        }

        private int rowAt(double mouseY) {
            if (mouseY < this.getY() || mouseY >= this.getY() + this.height) {
                return -1;
            }
            int index = (int) ((mouseY - this.getY() + this.scrollOffset) / BILL_ROW_HEIGHT);
            return index >= 0 && index < this.bills.size() ? index : -1;
        }

        private int removeX() {
            return this.getX() + this.rowsWidth() - REMOVE_WIDTH;
        }

        private int plusX() {
            return this.removeX() - GAP - STEP_WIDTH;
        }

        private int countX() {
            return this.plusX() - GAP - COUNT_WIDTH;
        }

        private int minusX() {
            return this.countX() - GAP - STEP_WIDTH;
        }

        private int modeX() {
            return this.showMode ? this.minusX() - GAP - MODE_WIDTH : this.minusX();
        }

        private static int controlY(int rowY) {
            return rowY + (BILL_ROW_HEIGHT - CONTROL_HEIGHT) / 2;
        }

        private static boolean inControl(double mouseX, double mouseY, int rowY, int controlX, int controlWidth) {
            int controlY = controlY(rowY);
            return mouseX >= controlX && mouseX < controlX + controlWidth && mouseY >= controlY && mouseY < controlY + CONTROL_HEIGHT;
        }

        private static void drawControl(GuiGraphics g, int rowY, int controlX, int controlWidth, int fill, Component label, boolean hovered) {
            int controlY = controlY(rowY);
            int border = hovered ? 0xCCFFFFFF : 0x33FFFFFF;
            g.fill(controlX, controlY, controlX + controlWidth, controlY + CONTROL_HEIGHT, fill);
            g.fill(controlX, controlY, controlX + controlWidth, controlY + 1, border);
            g.fill(controlX, controlY + CONTROL_HEIGHT - 1, controlX + controlWidth, controlY + CONTROL_HEIGHT, border);
            g.fill(controlX, controlY, controlX + 1, controlY + CONTROL_HEIGHT, border);
            g.fill(controlX + controlWidth - 1, controlY, controlX + controlWidth, controlY + CONTROL_HEIGHT, border);
            Font font = Minecraft.getInstance().font;
            int textX = controlX + (controlWidth - font.width(label)) / 2;
            g.drawString(font, label, textX, centeredTextY(controlY, CONTROL_HEIGHT, font.lineHeight), 0xFFFFFFFF, false);
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            Font font = Minecraft.getInstance().font;
            g.fill(this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height, 0x14FFFFFF);
            if (this.bills.isEmpty()) {
                g.drawCenteredString(
                        font, Component.translatable(this.showMode ? "dropzone.worksite.no_bills_yet" : "dropzone.worksite.no_stock_rules_yet"), this.getX() + this.width / 2,
                        centeredTextY(this.getY(), this.height, font.lineHeight), 0x80FFFFFF
                );
                return;
            }
            this.scrollOffset = Mth.clamp(this.scrollOffset, 0, this.maxScroll());
            int hoveredRow = this.isHovered ? this.rowAt(mouseY) : -1;
            int rowsWidth = this.rowsWidth();

            g.enableScissor(this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height);
            for (int index = 0; index < this.bills.size(); index++) {
                int rowY = this.rowY(index);
                if (rowY + BILL_ROW_HEIGHT < this.getY() || rowY > this.getY() + this.height) {
                    continue;
                }
                CraftingBill bill = this.bills.get(index);
                boolean rowHovered = index == hoveredRow;
                if (rowHovered) {
                    g.fill(this.getX(), rowY, this.getX() + rowsWidth, rowY + BILL_ROW_HEIGHT, 0x1FFFFFFF);
                }
                g.fill(this.getX(), rowY + BILL_ROW_HEIGHT - 1, this.getX() + rowsWidth, rowY + BILL_ROW_HEIGHT, 0x33FFFFFF);

                RowView row = this.rows.get(index);
                int iconX = this.getX() + ICON_INSET;
                g.renderItem(row.icon(), iconX, rowY + (BILL_ROW_HEIGHT - 16) / 2);
                int textX = iconX + 18;
                int textY = centeredTextY(rowY, BILL_ROW_HEIGHT, font.lineHeight);
                String name = font.plainSubstrByWidth(row.name(), Math.max(0, this.modeX() - GAP - textX));
                g.drawString(font, name, textX, textY, 0xFFFFFFFF, false);

                if (this.showMode) {
                    boolean untilHave = bill.mode() == CraftingBill.Mode.UNTIL_HAVE;
                    int accent = ACCENT_COLOR() & 0x00FFFFFF;
                    drawControl(
                            g, rowY, this.modeX(), MODE_WIDTH, untilHave ? accent | 0x80000000 : 0x33FFFFFF,
                            Component.translatable(untilHave ? "dropzone.worksite.until_have" : "dropzone.worksite.do_times"),
                            rowHovered && inControl(mouseX, mouseY, rowY, this.modeX(), MODE_WIDTH)
                    );
                }
                drawControl(g, rowY, this.minusX(), STEP_WIDTH, 0x33FFFFFF, MINUS_LABEL, rowHovered && inControl(mouseX, mouseY, rowY, this.minusX(), STEP_WIDTH));
                String count = Integer.toString(bill.count());
                g.drawString(font, count, this.countX() + (COUNT_WIDTH - font.width(count)) / 2, textY, 0xFFFFFFFF, false);
                drawControl(g, rowY, this.plusX(), STEP_WIDTH, 0x33FFFFFF, PLUS_LABEL, rowHovered && inControl(mouseX, mouseY, rowY, this.plusX(), STEP_WIDTH));
                int danger = DANGER_COLOR() & 0x00FFFFFF;
                drawControl(g, rowY, this.removeX(), REMOVE_WIDTH, danger | 0x80000000, REMOVE_LABEL, rowHovered && inControl(mouseX, mouseY, rowY, this.removeX(), REMOVE_WIDTH));
            }
            g.disableScissor();

            int maxScroll = this.maxScroll();
            if (maxScroll > 0) {
                int trackX = this.getX() + this.width - SCROLLBAR_WIDTH;
                g.fill(trackX, this.getY(), trackX + SCROLLBAR_WIDTH, this.getY() + this.height, 0x33FFFFFF);
                int thumbHeight = Math.max(8, this.height * this.height / (this.bills.size() * BILL_ROW_HEIGHT));
                int thumbY = this.getY() + (int) ((this.height - thumbHeight) * (this.scrollOffset / maxScroll));
                g.fill(trackX, thumbY, trackX + SCROLLBAR_WIDTH, thumbY + thumbHeight, 0xB3FFFFFF);
            }
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            if (button != 0 || !this.isMouseOver(mouseX, mouseY)) {
                return false;
            }
            int index = this.rowAt(mouseY);
            if (index < 0) {
                return true;
            }
            CraftingBill bill = this.bills.get(index);
            int rowY = this.rowY(index);
            int step = hasShiftDown() ? SHIFT_STEP : 1;
            if (this.showMode && inControl(mouseX, mouseY, rowY, this.modeX(), MODE_WIDTH)) {
                this.onEdit.edit(index, bill.withMode(bill.mode() == CraftingBill.Mode.TIMES ? CraftingBill.Mode.UNTIL_HAVE : CraftingBill.Mode.TIMES));
            } else if (inControl(mouseX, mouseY, rowY, this.minusX(), STEP_WIDTH)) {
                this.onEdit.edit(index, bill.withCount(bill.count() - step));
            } else if (inControl(mouseX, mouseY, rowY, this.plusX(), STEP_WIDTH)) {
                this.onEdit.edit(index, bill.withCount(bill.count() + step));
            } else if (inControl(mouseX, mouseY, rowY, this.removeX(), REMOVE_WIDTH)) {
                this.onRemove.accept(index);
            }
            return true;
        }

        @Override
        public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
            if (!this.isMouseOver(mouseX, mouseY)) {
                return false;
            }
            this.scrollOffset = Mth.clamp(this.scrollOffset - scrollY * BILL_ROW_HEIGHT, 0, this.maxScroll());
            return true;
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput narrationElementOutput) {
            narrationElementOutput.add(NarratedElementType.TITLE, this.getMessage());
        }
    }

    private static final class CropCandidateGrid extends AbstractWidget {
        private static final int CELL_WIDTH = 64;
        private static final int CELL_HEIGHT = 34;

        private final List<CropOption> allCrops;
        private final Consumer<CropOption> onPick;
        private List<CropOption> visible;
        private String filter = "";
        private String lastFilterApplied;
        private double scrollOffset;

        CropCandidateGrid(int x, int y, int w, int h, List<CropOption> crops, Consumer<CropOption> onPick) {
            super(x, y, w, h, Component.translatable("dropzone.worksite.crops_widget"));
            this.allCrops = crops;
            this.visible = crops;
            this.onPick = onPick;
        }

        void setFilter(String filter) {
            this.filter = filter == null ? "" : filter.toLowerCase(Locale.ROOT);
        }

        private int columns() {
            return Math.max(1, this.width / CELL_WIDTH);
        }

        private List<CropOption> filtered() {
            if (this.filter.isEmpty()) {
                return this.allCrops;
            }
            List<CropOption> result = new ArrayList<>();
            for (CropOption option : this.allCrops) {
                if (option.seedItem().getDefaultInstance().getHoverName().getString().toLowerCase(Locale.ROOT).contains(this.filter)) {
                    result.add(option);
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
                g.drawWordWrap(font, Component.translatable("dropzone.screen.picker.no_matches"), this.getX() + 4, this.getY() + 4, this.width - 8, 0xAAAAAA);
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
                CropOption option = this.visible.get(i);
                boolean hovered = mouseX >= cellX && mouseX < cellX + CELL_WIDTH && mouseY >= cellY && mouseY < cellY + CELL_HEIGHT;
                if (hovered) {
                    g.fill(cellX, cellY, cellX + CELL_WIDTH, cellY + CELL_HEIGHT, 0x33FFFFFF);
                }
                g.renderItem(new ItemStack(option.seedItem()), cellX + 4, cellY + 4);
                String name = option.seedItem().getDefaultInstance().getHoverName().getString();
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
            narrationElementOutput.add(NarratedElementType.TITLE, Component.translatable("dropzone.worksite.crop_picker_narration"));
        }
    }
}
