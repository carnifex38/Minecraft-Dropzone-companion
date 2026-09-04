package com.dorosz.dropzone.client.gui;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

import javax.annotation.Nullable;

import com.dorosz.dropzone.client.debug.WorkSitePreviewState;
import com.dorosz.dropzone.entity.WorkJob;
import com.dorosz.dropzone.entity.WorkSiteJobType;
import com.dorosz.dropzone.network.ForceAssignCompanionPayload;
import com.dorosz.dropzone.network.ReleaseWorkSiteClaimPayload;
import com.dorosz.dropzone.network.RequestWorkSiteCompanionCandidatesPayload;
import com.dorosz.dropzone.network.SetWorkSiteCategoryPayload;
import com.dorosz.dropzone.network.SetWorkSiteCropPayload;
import com.dorosz.dropzone.network.SetWorkSiteIntFieldPayload;
import com.dorosz.dropzone.network.SetWorkSiteMiningTaskPayload;
import com.dorosz.dropzone.network.WorkSiteCompanionCandidatesPayload;
import com.dorosz.dropzone.network.WorkSiteCompanionCandidatesSink;
import com.dorosz.dropzone.worksite.WorkSiteIntField;
import com.dorosz.dropzone.worksite.WorkSiteMarkerBlockEntity;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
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
    private record CategoryOption(WorkJob category, Component label) {}

    private record MiningTaskOption(WorkSiteJobType task, Component label) {}

    private record CropOption(ResourceLocation blockId, Item seedItem) {}

    private record FieldPickerContext(String title, List<Component> optionLabels, int currentIndex, IntConsumer onPick) {}

    private static final List<CategoryOption> CATEGORY_OPTIONS = List.of(
            new CategoryOption(WorkJob.MINING, Component.literal("Mining")),
            new CategoryOption(WorkJob.WOOD_CUTTING, Component.literal("Wood Cutting")),
            new CategoryOption(WorkJob.FARMING, Component.literal("Farming")),
            new CategoryOption(WorkJob.HUSBANDRY, Component.literal("Husbandry")),
            new CategoryOption(WorkJob.FISHING, Component.literal("Fishing"))
    );

    private static final List<MiningTaskOption> MINING_TASK_OPTIONS = List.of(
            new MiningTaskOption(WorkSiteJobType.TUNNEL, Component.literal("Tunnel")),
            new MiningTaskOption(WorkSiteJobType.BRANCH, Component.literal("Branch")),
            new MiningTaskOption(WorkSiteJobType.QUARRY, Component.literal("Quarry"))
    );

    private static int ACCENT_COLOR() {
        return 0xFF4FD1A5;
    }

    private static final int CARD_WIDTH = 260;
    private static final int CARD_PADDING = 14;
    private static final int CARD_BG = 0xCC141414;
    private static final int CARD_BORDER = 0xFF3A3A3A;
    private static final int ROW_HEIGHT = 20;
    private static final int ROW_GAP = 6;
    private static final int TITLE_ROW_HEIGHT = 16;
    private static final int SEARCH_HEIGHT = 18;
    private static final int CROP_GRID_HEIGHT = 140;

    private static final String COMPANION_PICKER_TITLE = "Assign Companion";

    private final WorkSiteMarkerBlockEntity site;

    private FieldPickerContext fieldPicker;
    private boolean cropPickerOpen;
    private String cropPickerFilter = "";
    private CropCandidateGrid cropCandidateGrid;
    private List<WorkSiteCompanionCandidatesPayload.Option> companionOptions = List.of();
    private long lastSeenCompanionRevision = -1L;

    private int cardTop;
    private int cardHeight;

    public WorkSiteScreen(WorkSiteMarkerBlockEntity site) {
        super(Component.literal("Work Site"));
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
        this.clearWidgets();
        int contentHeight;
        if (this.cropPickerOpen) {
            contentHeight = this.computeCropPickerHeight();
        } else if (this.fieldPicker != null) {
            contentHeight = this.computePickerHeight(this.fieldPicker);
        } else {
            contentHeight = this.computeMainHeight();
        }
        this.cardHeight = contentHeight + CARD_PADDING * 2;
        this.cardTop = Math.max(20, (this.height - this.cardHeight) / 2);

        int x = this.cardX() + CARD_PADDING;
        int w = CARD_WIDTH - CARD_PADDING * 2;
        int y = this.cardTop + CARD_PADDING;

        if (this.cropPickerOpen) {
            this.buildCropPickerWidgets(x, y, w);
        } else if (this.fieldPicker != null) {
            this.buildFieldPickerWidgets(x, y, w, this.fieldPicker);
        } else {
            this.buildMainWidgets(x, y, w);
        }
    }

    private int cardX() {
        return (this.width - CARD_WIDTH) / 2;
    }

    private int computeMainHeight() {
        int h = TITLE_ROW_HEIGHT;
        h += ROW_HEIGHT + ROW_GAP;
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
        h += CROP_GRID_HEIGHT + ROW_GAP;
        h += ROW_HEIGHT;
        return h;
    }

    private void buildMainWidgets(int x, int y, int w) {
        y = this.addSectionLabel(x, y, w, "Work Site");

        WorkJob category = this.site.category();
        int categoryIndex = indexOfCategory(category);
        y = this.addFieldRow(x, y, w, "Job", labelForCategory(category), () -> this.openFieldPicker(
                "Job", CATEGORY_OPTIONS.stream().map(CategoryOption::label).toList(), categoryIndex,
                picked -> this.setCategory(CATEGORY_OPTIONS.get(picked).category())
        ));

        if (category == WorkJob.MINING) {
            WorkSiteJobType task = this.site.miningTask();
            y = this.addFieldRow(x, y, w, "Mining Task", labelForTask(task), () -> this.openFieldPicker(
                    "Mining Task", MINING_TASK_OPTIONS.stream().map(MiningTaskOption::label).toList(), task.ordinal(),
                    picked -> this.setMiningTask(MINING_TASK_OPTIONS.get(picked).task())
            ));

            if (task == WorkSiteJobType.TUNNEL) {
                y = this.addGeometryFields(x, y, w, false);
                y = this.addPreviewToggle(x, y, w);
            } else if (task == WorkSiteJobType.BRANCH) {
                y = this.addIntStepper(x, y, w, "Floor Count", WorkSiteMarkerBlockEntity.MIN_FLOOR_COUNT, WorkSiteMarkerBlockEntity.MAX_FLOOR_COUNT,
                        this.site.floorCount(), WorkSiteIntField.FLOOR_COUNT);
                y = this.addIntStepper(x, y, w, "Branches Per Floor", WorkSiteMarkerBlockEntity.MIN_BRANCHES_PER_FLOOR, WorkSiteMarkerBlockEntity.MAX_BRANCHES_PER_FLOOR,
                        this.site.branchesPerFloor(), WorkSiteIntField.BRANCHES_PER_FLOOR);
                y = this.addGeometryFields(x, y, w, true);
                y = this.addPreviewToggle(x, y, w);
            } else if (task == WorkSiteJobType.QUARRY) {
                y = this.addIntStepper(x, y, w, "Quarry Width", WorkSiteMarkerBlockEntity.MIN_QUARRY_WIDTH, WorkSiteMarkerBlockEntity.MAX_QUARRY_WIDTH,
                        this.site.quarryWidth(), WorkSiteIntField.QUARRY_WIDTH);
                y = this.addIntStepper(x, y, w, "Quarry Length", WorkSiteMarkerBlockEntity.MIN_QUARRY_LENGTH, WorkSiteMarkerBlockEntity.MAX_QUARRY_LENGTH,
                        this.site.quarryLength(), WorkSiteIntField.QUARRY_LENGTH);
                y = this.addIntStepper(x, y, w, "Quarry Depth", WorkSiteMarkerBlockEntity.MIN_QUARRY_DEPTH, WorkSiteMarkerBlockEntity.MAX_QUARRY_DEPTH,
                        this.site.quarryDepth(), WorkSiteIntField.QUARRY_DEPTH);
                y = this.addIntStepper(x, y, w, "Forward Offset", WorkSiteMarkerBlockEntity.MIN_OFFSET_FORWARD, WorkSiteMarkerBlockEntity.MAX_OFFSET_FORWARD,
                        this.site.offsetForward(), WorkSiteIntField.OFFSET_FORWARD);
                y = this.addIntStepper(x, y, w, "Side Offset", WorkSiteMarkerBlockEntity.MIN_OFFSET_SIDE, WorkSiteMarkerBlockEntity.MAX_OFFSET_SIDE,
                        this.site.offsetSide(), WorkSiteIntField.OFFSET_SIDE);
                y = this.addIntStepper(x, y, w, "Vertical Offset", WorkSiteMarkerBlockEntity.MIN_OFFSET_VERTICAL, WorkSiteMarkerBlockEntity.MAX_OFFSET_VERTICAL,
                        this.site.offsetVertical(), WorkSiteIntField.OFFSET_VERTICAL);
                y = this.addPreviewToggle(x, y, w);
            }
        } else if (category == WorkJob.WOOD_CUTTING) {
            y = this.addIntStepper(x, y, w, "Grove Width", WorkSiteMarkerBlockEntity.MIN_GROVE_WIDTH, WorkSiteMarkerBlockEntity.MAX_GROVE_WIDTH,
                    this.site.groveWidth(), WorkSiteIntField.GROVE_WIDTH);
            y = this.addIntStepper(x, y, w, "Grove Length", WorkSiteMarkerBlockEntity.MIN_GROVE_LENGTH, WorkSiteMarkerBlockEntity.MAX_GROVE_LENGTH,
                    this.site.groveLength(), WorkSiteIntField.GROVE_LENGTH);
            y = this.addIntStepper(x, y, w, "Forward Offset", WorkSiteMarkerBlockEntity.MIN_OFFSET_FORWARD, WorkSiteMarkerBlockEntity.MAX_OFFSET_FORWARD,
                    this.site.offsetForward(), WorkSiteIntField.OFFSET_FORWARD);
            y = this.addIntStepper(x, y, w, "Side Offset", WorkSiteMarkerBlockEntity.MIN_OFFSET_SIDE, WorkSiteMarkerBlockEntity.MAX_OFFSET_SIDE,
                    this.site.offsetSide(), WorkSiteIntField.OFFSET_SIDE);
            y = this.addIntStepper(x, y, w, "Vertical Offset", WorkSiteMarkerBlockEntity.MIN_OFFSET_VERTICAL, WorkSiteMarkerBlockEntity.MAX_OFFSET_VERTICAL,
                    this.site.offsetVertical(), WorkSiteIntField.OFFSET_VERTICAL);
            y = this.addPreviewToggle(x, y, w);
        } else if (category == WorkJob.FARMING) {
            List<CropOption> crops = cropOptions();
            int cropIndex = indexOfCrop(crops, this.site.cropBlockId());
            Item cropItem = cropIndex >= 0 ? crops.get(cropIndex).seedItem() : Items.WHEAT_SEEDS;
            this.addRenderableWidget(new CropRow(x, y, w, ROW_HEIGHT, cropItem, this::openCropPicker));
            y += ROW_HEIGHT + ROW_GAP;
            y = this.addIntStepper(x, y, w, "Field Width", WorkSiteMarkerBlockEntity.MIN_FIELD_WIDTH, WorkSiteMarkerBlockEntity.MAX_FIELD_WIDTH,
                    this.site.fieldWidth(), WorkSiteIntField.FIELD_WIDTH);
            y = this.addIntStepper(x, y, w, "Field Length", WorkSiteMarkerBlockEntity.MIN_FIELD_LENGTH, WorkSiteMarkerBlockEntity.MAX_FIELD_LENGTH,
                    this.site.fieldLength(), WorkSiteIntField.FIELD_LENGTH);
            y = this.addPreviewToggle(x, y, w);
        } else if (category == WorkJob.HUSBANDRY) {
            y = this.addIntStepper(x, y, w, "Pen Width", WorkSiteMarkerBlockEntity.MIN_HUSBANDRY_WIDTH, WorkSiteMarkerBlockEntity.MAX_HUSBANDRY_WIDTH,
                    this.site.husbandryWidth(), WorkSiteIntField.HUSBANDRY_WIDTH);
            y = this.addIntStepper(x, y, w, "Pen Length", WorkSiteMarkerBlockEntity.MIN_HUSBANDRY_LENGTH, WorkSiteMarkerBlockEntity.MAX_HUSBANDRY_LENGTH,
                    this.site.husbandryLength(), WorkSiteIntField.HUSBANDRY_LENGTH);
            y = this.addIntStepper(x, y, w, "Forward Offset", WorkSiteMarkerBlockEntity.MIN_OFFSET_FORWARD, WorkSiteMarkerBlockEntity.MAX_OFFSET_FORWARD,
                    this.site.offsetForward(), WorkSiteIntField.OFFSET_FORWARD);
            y = this.addIntStepper(x, y, w, "Side Offset", WorkSiteMarkerBlockEntity.MIN_OFFSET_SIDE, WorkSiteMarkerBlockEntity.MAX_OFFSET_SIDE,
                    this.site.offsetSide(), WorkSiteIntField.OFFSET_SIDE);
            y = this.addIntStepper(x, y, w, "Vertical Offset", WorkSiteMarkerBlockEntity.MIN_OFFSET_VERTICAL, WorkSiteMarkerBlockEntity.MAX_OFFSET_VERTICAL,
                    this.site.offsetVertical(), WorkSiteIntField.OFFSET_VERTICAL);
            y = this.addPreviewToggle(x, y, w);
        } else if (category == WorkJob.FISHING) {
            this.addRenderableWidget(new StatusRow(
                    x, y, w, ROW_HEIGHT, Component.literal("Water Needed"), Component.literal("3x3 open water, minimum"), 0x80FFFFFF
            ));
            y += ROW_HEIGHT + ROW_GAP;
        }

        y = this.addSectionLabel(x, y, w, "Status");
        boolean claimed = this.site.isClaimed();
        String claimedName = this.site.claimedByName();
        Component statusValue = claimed
                ? Component.literal(claimedName != null ? claimedName : "A companion")
                : Component.literal("Unclaimed");
        int statusColor = claimed ? ACCENT_COLOR() : 0x80FFFFFF;
        this.addRenderableWidget(new StatusRow(x, y, w, ROW_HEIGHT, Component.literal("Claimed By"), statusValue, statusColor));
        y += ROW_HEIGHT + ROW_GAP;

        y = this.addFieldRow(x, y, w, "Assign Companion", Component.empty(), this::openCompanionPicker);

        if (claimed) {
            this.addRenderableWidget(new ConfirmButton(x, y, w, ROW_HEIGHT, Component.literal("Release Claim"), this::releaseClaim));
            y += ROW_HEIGHT + ROW_GAP;
        }

        this.addRenderableWidget(Button.builder(Component.literal("Close"), b -> this.onClose())
                .bounds(x, y, w, ROW_HEIGHT)
                .build());
    }

    private void buildFieldPickerWidgets(int x, int y, int w, FieldPickerContext ctx) {
        y = this.addSectionLabel(x, y, w, "Select " + ctx.title());

        for (int i = 0; i < ctx.optionLabels().size(); i++) {
            boolean current = i == ctx.currentIndex();
            int picked = i;
            this.addRenderableWidget(new DropdownOptionRow(x, y, w, ROW_HEIGHT, ctx.optionLabels().get(i), current, () -> {
                ctx.onPick().accept(picked);
                this.closeFieldPicker();
            }));
            y += ROW_HEIGHT + ROW_GAP;
        }

        this.addRenderableWidget(Button.builder(Component.literal("Cancel"), b -> this.closeFieldPicker())
                .bounds(x, y, w, ROW_HEIGHT)
                .build());
    }

    private int addGeometryFields(int x, int y, int w, boolean isBranch) {
        y = this.addIntStepper(x, y, w, isBranch ? "Branch Width" : "Width", WorkSiteMarkerBlockEntity.MIN_WIDTH, WorkSiteMarkerBlockEntity.MAX_WIDTH,
                this.site.width(), WorkSiteIntField.WIDTH);
        y = this.addIntStepper(x, y, w, isBranch ? "Branch Height" : "Height", WorkSiteMarkerBlockEntity.MIN_HEIGHT, WorkSiteMarkerBlockEntity.MAX_HEIGHT,
                this.site.height(), WorkSiteIntField.HEIGHT);
        y = this.addIntStepper(x, y, w, isBranch ? "Branch Length" : "Length", WorkSiteMarkerBlockEntity.MIN_LENGTH, WorkSiteMarkerBlockEntity.MAX_LENGTH,
                this.site.length(), WorkSiteIntField.LENGTH);
        y = this.addIntStepper(x, y, w, isBranch ? "Tunnel Forward Offset" : "Forward Offset", WorkSiteMarkerBlockEntity.MIN_OFFSET_FORWARD, WorkSiteMarkerBlockEntity.MAX_OFFSET_FORWARD,
                this.site.offsetForward(), WorkSiteIntField.OFFSET_FORWARD);
        y = this.addIntStepper(x, y, w, isBranch ? "Tunnel Side Offset" : "Side Offset", WorkSiteMarkerBlockEntity.MIN_OFFSET_SIDE, WorkSiteMarkerBlockEntity.MAX_OFFSET_SIDE,
                this.site.offsetSide(), WorkSiteIntField.OFFSET_SIDE);
        y = this.addIntStepper(x, y, w, isBranch ? "Tunnel Vertical Offset" : "Vertical Offset", WorkSiteMarkerBlockEntity.MIN_OFFSET_VERTICAL, WorkSiteMarkerBlockEntity.MAX_OFFSET_VERTICAL,
                this.site.offsetVertical(), WorkSiteIntField.OFFSET_VERTICAL);
        return y;
    }

    private int addPreviewToggle(int x, int y, int w) {
        boolean previewVisible = WorkSitePreviewState.isVisible(this.site.getBlockPos());
        this.addRenderableWidget(new ToggleRow(x, y, w, ROW_HEIGHT, Component.literal("Show Preview"), previewVisible, ignored -> {
            WorkSitePreviewState.toggle(this.site.getBlockPos());
            this.rebuild();
        }));
        return y + ROW_HEIGHT + ROW_GAP;
    }

    private int addFieldRow(int x, int y, int w, String label, Component value, Runnable onClick) {
        this.addRenderableWidget(new FieldRow(x, y, w, ROW_HEIGHT, Component.literal(label), value, onClick));
        return y + ROW_HEIGHT + ROW_GAP;
    }

    private int addSectionLabel(int x, int y, int w, String text) {
        this.addRenderableWidget(new SectionLabel(x, y, w, Component.literal(text)));
        return y + TITLE_ROW_HEIGHT;
    }

    private int addIntStepper(int x, int y, int w, String label, int min, int max, int value, WorkSiteIntField field) {
        IntStepperRow stepper = new IntStepperRow(x, y, w, ROW_HEIGHT, Component.literal(label), min, max, value, newValue -> {
            this.setIntField(field, newValue);
            this.rebuild();
        });
        this.addRenderableWidget(stepper);

        boolean allowNegative = min < 0;
        EditBox box = new EditBox(this.font, IntStepperRow.valueBoxX(x, w), y, IntStepperRow.VALUE_BOX_WIDTH, ROW_HEIGHT, Component.literal(label));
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
        this.fieldPicker = new FieldPickerContext(title, optionLabels, currentIndex, onPick);
        this.rebuild();
    }

    private void closeFieldPicker() {
        this.fieldPicker = null;
        this.rebuild();
    }

    private void setCategory(WorkJob category) {
        this.site.setCategory(category);
        PacketDistributor.sendToServer(new SetWorkSiteCategoryPayload(this.site.getBlockPos(), category));
        this.rebuild();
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
        this.cropPickerOpen = true;
        this.cropPickerFilter = "";
        this.rebuild();
    }

    private void closeCropPicker() {
        this.cropPickerOpen = false;
        this.rebuild();
    }

    private void pickCrop(CropOption option) {
        this.setCrop(option.blockId());
        this.closeCropPicker();
    }

    private void buildCropPickerWidgets(int x, int y, int w) {
        y = this.addSectionLabel(x, y, w, "Select Crop");

        EditBox search = new EditBox(this.font, x, y, w, SEARCH_HEIGHT, Component.literal("Search"));
        search.setMaxLength(64);
        search.setHint(Component.literal("Search crops..."));
        search.setValue(this.cropPickerFilter);
        search.setResponder(query -> {
            this.cropPickerFilter = query;
            if (this.cropCandidateGrid != null) {
                this.cropCandidateGrid.setFilter(query);
            }
        });
        this.addRenderableWidget(search);
        y += SEARCH_HEIGHT + ROW_GAP;

        this.cropCandidateGrid = new CropCandidateGrid(x, y, w, CROP_GRID_HEIGHT, cropOptions(), this::pickCrop);
        this.cropCandidateGrid.setFilter(this.cropPickerFilter);
        this.addRenderableWidget(this.cropCandidateGrid);
        y += CROP_GRID_HEIGHT + ROW_GAP;

        this.addRenderableWidget(Button.builder(Component.literal("Cancel"), b -> this.closeCropPicker())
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
                ? List.of(Component.literal("No companions in range"))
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

    private static int indexOfCategory(WorkJob category) {
        for (int i = 0; i < CATEGORY_OPTIONS.size(); i++) {
            if (CATEGORY_OPTIONS.get(i).category() == category) {
                return i;
            }
        }
        return 0;
    }

    private static Component labelForCategory(WorkJob category) {
        return CATEGORY_OPTIONS.get(indexOfCategory(category)).label();
    }

    private static Component labelForTask(WorkSiteJobType task) {
        return MINING_TASK_OPTIONS.get(task.ordinal()).label();
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        int x1 = this.cardX();
        int y1 = this.cardTop;
        int x2 = x1 + CARD_WIDTH;
        int y2 = y1 + this.cardHeight;
        guiGraphics.fill(x1, y1, x2, y2, CARD_BG);
        guiGraphics.fill(x1, y1, x2, y1 + 1, CARD_BORDER);
        guiGraphics.fill(x1, y2 - 1, x2, y2, CARD_BORDER);
        guiGraphics.fill(x1, y1, x1 + 1, y2, CARD_BORDER);
        guiGraphics.fill(x2 - 1, y1, x2, y2, CARD_BORDER);
        super.render(guiGraphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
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
            super(x, y, w, h, Component.literal("Crop"));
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
                    NarratedElementType.TITLE, Component.literal("Crop: " + this.item.getDefaultInstance().getHoverName().getString())
            );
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
            super(x, y, w, h, Component.literal("Crops"));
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
            narrationElementOutput.add(NarratedElementType.TITLE, Component.literal("Crop picker"));
        }
    }
}
