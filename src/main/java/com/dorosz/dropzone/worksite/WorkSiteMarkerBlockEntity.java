package com.dorosz.dropzone.worksite;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import javax.annotation.Nullable;

import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.WorkSiteJobType;
import com.dorosz.dropzone.entity.WorkJob;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class WorkSiteMarkerBlockEntity extends BlockEntity {
    public static final int CLAIM_TIMEOUT_TICKS = 6000;
    public static final WorkJob[] SITE_CATEGORIES = {
            WorkJob.MINING, WorkJob.WOOD_CUTTING, WorkJob.FARMING, WorkJob.HUSBANDRY, WorkJob.FISHING, WorkJob.CRAFTING, WorkJob.COOKING, WorkJob.SMELTING
    };

    public static final int MIN_WIDTH = 1;
    public static final int MAX_WIDTH = 3;
    public static final int MIN_HEIGHT = 2;
    public static final int MAX_HEIGHT = 5;
    public static final int MIN_LENGTH = 4;
    public static final int MAX_LENGTH = 64;
    public static final int MAX_ROOM_WIDTH = 32;
    public static final int MAX_ROOM_HEIGHT = 16;
    public static final int MAX_ROOM_LENGTH = 64;
    public static final int MIN_OFFSET_FORWARD = 1;
    public static final int MAX_OFFSET_FORWARD = 32;
    public static final int MIN_OFFSET_SIDE = -16;
    public static final int MAX_OFFSET_SIDE = 16;
    public static final int MIN_OFFSET_VERTICAL = -16;
    public static final int MAX_OFFSET_VERTICAL = 16;
    public static final int MIN_FLOOR_COUNT = 1;
    public static final int MAX_FLOOR_COUNT = 8;
    public static final int MIN_BRANCHES_PER_FLOOR = 1;
    public static final int MAX_BRANCHES_PER_FLOOR = 4;
    public static final int MIN_QUARRY_WIDTH = 3;
    public static final int MAX_QUARRY_WIDTH = 16;
    public static final int MIN_QUARRY_LENGTH = 3;
    public static final int MAX_QUARRY_LENGTH = 16;
    public static final int MIN_QUARRY_DEPTH = 3;
    public static final int MAX_QUARRY_DEPTH = 64;
    public static final int MIN_GROVE_WIDTH = 3;
    public static final int MAX_GROVE_WIDTH = 16;
    public static final int MIN_GROVE_LENGTH = 3;
    public static final int MAX_GROVE_LENGTH = 16;
    public static final int MIN_FIELD_WIDTH = 3;
    public static final int MAX_FIELD_WIDTH = 16;
    public static final int MIN_FIELD_LENGTH = 3;
    public static final int MAX_FIELD_LENGTH = 16;
    public static final int MIN_HUSBANDRY_WIDTH = 3;
    public static final int MAX_HUSBANDRY_WIDTH = 32;
    public static final int MIN_HUSBANDRY_LENGTH = 3;
    public static final int MAX_HUSBANDRY_LENGTH = 32;
    public static final int MIN_STOREHOUSE_WIDTH = 3;
    public static final int MAX_STOREHOUSE_WIDTH = 16;
    public static final int MIN_STOREHOUSE_LENGTH = 3;
    public static final int MAX_STOREHOUSE_LENGTH = 16;
    public static final int MIN_STOREHOUSE_HEIGHT = 1;
    public static final int MAX_STOREHOUSE_HEIGHT = 8;
    public static final int STOREHOUSE_RESCAN_TICKS = 100;
    public static final int DELIVERY_CLAIM_TICKS = 1200;
    public static final String DEFAULT_NEVER_COLLECT = "minecraft:wheat_seeds,minecraft:beetroot_seeds,minecraft:melon_seeds,minecraft:pumpkin_seeds,"
            + "minecraft:torchflower_seeds,minecraft:pitcher_pod,minecraft:oak_sapling,minecraft:spruce_sapling,minecraft:birch_sapling,"
            + "minecraft:jungle_sapling,minecraft:acacia_sapling,minecraft:dark_oak_sapling,minecraft:cherry_sapling,minecraft:mangrove_propagule,"
            + "minecraft:bone_meal";
    public static final String DEFAULT_STATION_FUEL = "minecraft:coal,minecraft:charcoal,minecraft:coal_block,minecraft:dried_kelp_block,minecraft:blaze_rod";
    public static final ResourceLocation DEFAULT_CROP = BuiltInRegistries.BLOCK.getKey(Blocks.WHEAT);

    private WorkJob category = WorkJob.MINING;
    private WorkSiteJobType miningTask = WorkSiteJobType.TUNNEL;
    private boolean started = true;

    private int width = MIN_WIDTH;
    private int height = MIN_HEIGHT;
    private int length = 16;
    private int offsetForward = MIN_OFFSET_FORWARD;
    private int offsetSide;
    private int offsetVertical;
    private int floorCount = MIN_FLOOR_COUNT;
    private int branchesPerFloor = MIN_BRANCHES_PER_FLOOR;
    private int quarryWidth = MIN_QUARRY_WIDTH;
    private int quarryLength = MIN_QUARRY_LENGTH;
    private int quarryDepth = 8;
    private int groveWidth = 5;
    private int groveLength = 5;
    private int fieldWidth = 5;
    private int fieldLength = 5;
    private int husbandryWidth = 8;
    private int husbandryLength = 8;
    private int storehouseWidth = 5;
    private int storehouseLength = 5;
    private int storehouseHeight = 3;
    private boolean receivesDeposits = true;
    private WorkSiteKind kind = WorkSiteKind.WORK;
    private final List<BlockPos> storehouseContainers = new ArrayList<>();
    private final List<BlockPos> storehouseContainersView = Collections.unmodifiableList(this.storehouseContainers);
    private long storehouseScanTick = Long.MIN_VALUE;
    private final List<BlockPos> siteContainers = new ArrayList<>();
    private final List<BlockPos> siteContainersView = Collections.unmodifiableList(this.siteContainers);
    private long siteScanTick = Long.MIN_VALUE;
    private List<CraftingBill> stockRules = List.of();
    private Set<ResourceLocation> neverCollect = Collections.unmodifiableSet(ItemIdSets.decode(DEFAULT_NEVER_COLLECT));
    private Set<ResourceLocation> stationFuel = Collections.unmodifiableSet(ItemIdSets.decode(DEFAULT_STATION_FUEL));
    private Set<FoodListEntry> keptFood = Collections.unmodifiableSet(FoodListEntry.defaults());
    private final Map<ResourceLocation, DeliveryClaim> deliveryClaims = new HashMap<>();

    private record DeliveryClaim(UUID courier, long expiresAtTick) {}
    @Nullable
    private UUID haulClaimedBy;
    private long haulClaimExpiresAtTick = Long.MIN_VALUE;
    private ResourceLocation cropBlockId = DEFAULT_CROP;
    private FieldCropPlan cropPlan = FieldCropPlan.unassigned();
    @Nullable
    private Set<Item> plannedSeedItemsCache;
    private List<CraftingBill> craftingBills = List.of();

    @Nullable
    private UUID placedBy;

    @Nullable
    private UUID claimedBy;
    @Nullable
    private String claimedByName;
    private long claimedAtTick;

    private long husbandryReadySinceTick = -1L;

    private boolean complete;
    private int settingsVersion;

    public WorkSiteMarkerBlockEntity(BlockPos pos, BlockState state) {
        super(ModWorkSiteBlockEntities.WORK_SITE_MARKER.get(), pos, state);
    }

    public WorkJob category() {
        return this.category;
    }

    public void cycleCategory() {
        if (this.kind == WorkSiteKind.STOREHOUSE) {
            this.kind = WorkSiteKind.WORK;
            this.category = SITE_CATEGORIES[0];
        } else {
            int index = indexOfCategory(this.category);
            if (index + 1 < SITE_CATEGORIES.length) {
                this.category = SITE_CATEGORIES[index + 1];
            } else {
                this.becomeStorehouse();
            }
        }
        this.placeFieldWaterIfFarming();
        this.clearCompletion();
        this.syncToClients();
    }

    public void setCategory(WorkJob category) {
        if (isValidCategory(category)) {
            this.category = category;
            this.kind = WorkSiteKind.WORK;
            this.placeFieldWaterIfFarming();
            this.clearCompletion();
            this.syncToClients();
        }
    }

    private void placeFieldWaterIfFarming() {
        if (this.category == WorkJob.FARMING && this.kind == WorkSiteKind.WORK && this.level instanceof ServerLevel serverLevel) {
            FieldWater.ensureBeneathMarker(serverLevel, this.worldPosition);
        }
    }

    public boolean isStorehouse() {
        return this.kind == WorkSiteKind.STOREHOUSE;
    }

    public void setKind(WorkSiteKind kind) {
        if (kind == WorkSiteKind.STOREHOUSE) {
            this.becomeStorehouse();
        } else {
            this.kind = WorkSiteKind.WORK;
        }
        this.clearCompletion();
        this.syncToClients();
    }

    private void becomeStorehouse() {
        this.kind = WorkSiteKind.STOREHOUSE;
        this.claimedBy = null;
        this.claimedByName = null;
        this.storehouseScanTick = Long.MIN_VALUE;
    }

    public int storehouseWidth() {
        return this.storehouseWidth;
    }

    public void setStorehouseWidth(int width) {
        this.storehouseWidth = Mth.clamp(width, MIN_STOREHOUSE_WIDTH, MAX_STOREHOUSE_WIDTH);
        this.storehouseScanTick = Long.MIN_VALUE;
        this.syncToClients();
    }

    public int storehouseLength() {
        return this.storehouseLength;
    }

    public void setStorehouseLength(int length) {
        this.storehouseLength = Mth.clamp(length, MIN_STOREHOUSE_LENGTH, MAX_STOREHOUSE_LENGTH);
        this.storehouseScanTick = Long.MIN_VALUE;
        this.syncToClients();
    }

    public int storehouseHeight() {
        return this.storehouseHeight;
    }

    public void setStorehouseHeight(int height) {
        this.storehouseHeight = Mth.clamp(height, MIN_STOREHOUSE_HEIGHT, MAX_STOREHOUSE_HEIGHT);
        this.storehouseScanTick = Long.MIN_VALUE;
        this.syncToClients();
    }

    public boolean receivesDeposits() {
        return this.receivesDeposits;
    }

    public void setReceivesDeposits(boolean receivesDeposits) {
        this.receivesDeposits = receivesDeposits;
        this.syncToClients();
    }

    public List<BlockPos> storehouseContainerPositions(ServerLevel level, long now) {
        if (this.storehouseScanTick == Long.MIN_VALUE || now - this.storehouseScanTick >= STOREHOUSE_RESCAN_TICKS) {
            this.storehouseContainers.clear();
            this.storehouseContainers.addAll(StorehouseGeometry.containerPositions(level, this));
            this.storehouseScanTick = now;
        }
        return this.storehouseContainersView;
    }

    public List<BlockPos> siteContainerPositions(ServerLevel level, long now) {
        if (this.siteScanTick == Long.MIN_VALUE || now - this.siteScanTick >= STOREHOUSE_RESCAN_TICKS) {
            this.siteContainers.clear();
            this.siteContainers.addAll(SiteStorageGeometry.containerPositions(level, this));
            this.siteScanTick = now;
        }
        return this.siteContainersView;
    }

    private static int indexOfCategory(WorkJob category) {
        for (int i = 0; i < SITE_CATEGORIES.length; i++) {
            if (SITE_CATEGORIES[i] == category) {
                return i;
            }
        }
        return 0;
    }

    private static boolean isValidCategory(WorkJob category) {
        for (WorkJob candidate : SITE_CATEGORIES) {
            if (candidate == category) {
                return true;
            }
        }
        return false;
    }

    public WorkSiteJobType miningTask() {
        return this.miningTask;
    }

    public static int maxWidthFor(WorkSiteJobType task) {
        return task == WorkSiteJobType.TUNNEL ? MAX_ROOM_WIDTH : MAX_WIDTH;
    }

    public static int maxHeightFor(WorkSiteJobType task) {
        return task == WorkSiteJobType.TUNNEL ? MAX_ROOM_HEIGHT : MAX_HEIGHT;
    }

    public static int maxLengthFor(WorkSiteJobType task) {
        return task == WorkSiteJobType.TUNNEL ? MAX_ROOM_LENGTH : MAX_LENGTH;
    }

    private void clampSharedGeometryToTask() {
        this.width = Mth.clamp(this.width, MIN_WIDTH, maxWidthFor(this.miningTask));
        this.height = Mth.clamp(this.height, MIN_HEIGHT, maxHeightFor(this.miningTask));
        this.length = Mth.clamp(this.length, MIN_LENGTH, maxLengthFor(this.miningTask));
    }

    public boolean isStarted() {
        return this.started;
    }

    public boolean isOpenForWork() {
        return this.category != WorkJob.MINING || this.started;
    }

    public void setStarted(boolean started) {
        if (this.started == started) {
            return;
        }
        this.started = started;
        if (!started) {
            this.clearClaim();
        }
        this.siteScanTick = Long.MIN_VALUE;
        this.syncToClients();
    }

    public void pauseForPlayerEdit() {
        if (this.category == WorkJob.MINING && this.kind == WorkSiteKind.WORK) {
            this.setStarted(false);
        }
    }

    public void applyPlayerIntField(WorkSiteIntField field, int value) {
        this.setIntField(field, value);
        if (field != WorkSiteIntField.MINING_STARTED) {
            this.pauseForPlayerEdit();
        }
    }

    public void applyPlayerMiningTask(WorkSiteJobType task) {
        this.setMiningTask(task);
        this.pauseForPlayerEdit();
    }

    public void applyPlayerCategory(WorkJob category) {
        this.setCategory(category);
        this.pauseForPlayerEdit();
    }

    public void cycleMiningTask() {
        WorkSiteJobType[] values = WorkSiteJobType.values();
        this.miningTask = values[(this.miningTask.ordinal() + 1) % values.length];
        this.clampSharedGeometryToTask();
        this.clearCompletion();
        this.syncToClients();
    }

    public void setMiningTask(WorkSiteJobType miningTask) {
        this.miningTask = miningTask;
        this.clampSharedGeometryToTask();
        this.clearCompletion();
        this.syncToClients();
    }

    public int width() {
        return this.width;
    }

    public void setWidth(int width) {
        this.width = Mth.clamp(width, MIN_WIDTH, maxWidthFor(this.miningTask));
        this.clearCompletion();
        this.syncToClients();
    }

    public int height() {
        return this.height;
    }

    public void setHeight(int height) {
        this.height = Mth.clamp(height, MIN_HEIGHT, maxHeightFor(this.miningTask));
        this.clearCompletion();
        this.syncToClients();
    }

    public int length() {
        return this.length;
    }

    public void setLength(int length) {
        this.length = Mth.clamp(length, MIN_LENGTH, maxLengthFor(this.miningTask));
        this.clearCompletion();
        this.syncToClients();
    }

    public int offsetForward() {
        return this.offsetForward;
    }

    public void setOffsetForward(int offsetForward) {
        this.offsetForward = Mth.clamp(offsetForward, MIN_OFFSET_FORWARD, MAX_OFFSET_FORWARD);
        this.clearCompletion();
        this.syncToClients();
    }

    public int offsetSide() {
        return this.offsetSide;
    }

    public void setOffsetSide(int offsetSide) {
        this.offsetSide = Mth.clamp(offsetSide, MIN_OFFSET_SIDE, MAX_OFFSET_SIDE);
        this.clearCompletion();
        this.syncToClients();
    }

    public int offsetVertical() {
        return this.offsetVertical;
    }

    public void setOffsetVertical(int offsetVertical) {
        this.offsetVertical = Mth.clamp(offsetVertical, MIN_OFFSET_VERTICAL, MAX_OFFSET_VERTICAL);
        this.clearCompletion();
        this.syncToClients();
    }

    public int floorCount() {
        return this.floorCount;
    }

    public void setFloorCount(int floorCount) {
        this.floorCount = Mth.clamp(floorCount, MIN_FLOOR_COUNT, MAX_FLOOR_COUNT);
        this.clearCompletion();
        this.syncToClients();
    }

    public int branchesPerFloor() {
        return this.branchesPerFloor;
    }

    public void setBranchesPerFloor(int branchesPerFloor) {
        this.branchesPerFloor = Mth.clamp(branchesPerFloor, MIN_BRANCHES_PER_FLOOR, MAX_BRANCHES_PER_FLOOR);
        this.clearCompletion();
        this.syncToClients();
    }

    public int quarryWidth() {
        return this.quarryWidth;
    }

    public void setQuarryWidth(int quarryWidth) {
        this.quarryWidth = Mth.clamp(quarryWidth, MIN_QUARRY_WIDTH, MAX_QUARRY_WIDTH);
        this.clearCompletion();
        this.syncToClients();
    }

    public int quarryLength() {
        return this.quarryLength;
    }

    public void setQuarryLength(int quarryLength) {
        this.quarryLength = Mth.clamp(quarryLength, MIN_QUARRY_LENGTH, MAX_QUARRY_LENGTH);
        this.clearCompletion();
        this.syncToClients();
    }

    public int quarryDepth() {
        return this.quarryDepth;
    }

    public void setQuarryDepth(int quarryDepth) {
        this.quarryDepth = Mth.clamp(quarryDepth, MIN_QUARRY_DEPTH, MAX_QUARRY_DEPTH);
        this.clearCompletion();
        this.syncToClients();
    }

    public int groveWidth() {
        return this.groveWidth;
    }

    public void setGroveWidth(int groveWidth) {
        this.groveWidth = Mth.clamp(groveWidth, MIN_GROVE_WIDTH, MAX_GROVE_WIDTH);
        this.clearCompletion();
        this.syncToClients();
    }

    public int groveLength() {
        return this.groveLength;
    }

    public void setGroveLength(int groveLength) {
        this.groveLength = Mth.clamp(groveLength, MIN_GROVE_LENGTH, MAX_GROVE_LENGTH);
        this.clearCompletion();
        this.syncToClients();
    }

    public int fieldWidth() {
        return this.fieldWidth;
    }

    public void setFieldWidth(int fieldWidth) {
        this.fieldWidth = Mth.clamp(fieldWidth, MIN_FIELD_WIDTH, MAX_FIELD_WIDTH);
        this.clearCompletion();
        this.syncToClients();
    }

    public int fieldLength() {
        return this.fieldLength;
    }

    public void setFieldLength(int fieldLength) {
        this.fieldLength = Mth.clamp(fieldLength, MIN_FIELD_LENGTH, MAX_FIELD_LENGTH);
        this.clearCompletion();
        this.syncToClients();
    }

    public int husbandryWidth() {
        return this.husbandryWidth;
    }

    public void setHusbandryWidth(int husbandryWidth) {
        this.husbandryWidth = Mth.clamp(husbandryWidth, MIN_HUSBANDRY_WIDTH, MAX_HUSBANDRY_WIDTH);
        this.clearCompletion();
        this.syncToClients();
    }

    public int husbandryLength() {
        return this.husbandryLength;
    }

    public void setHusbandryLength(int husbandryLength) {
        this.husbandryLength = Mth.clamp(husbandryLength, MIN_HUSBANDRY_LENGTH, MAX_HUSBANDRY_LENGTH);
        this.clearCompletion();
        this.syncToClients();
    }

    public ResourceLocation cropBlockId() {
        return this.cropBlockId;
    }

    public FieldCropPlan cropPlanCopy() {
        return this.cropPlan.copy();
    }

    @Nullable
    public Block cropBlockAt(int side, int forward) {
        ResourceLocation crop = this.cropPlan.cropAt(side, forward, this.cropBlockId);
        if (crop == null) {
            return null;
        }
        Block block = BuiltInRegistries.BLOCK.get(crop);
        return FieldCropKind.isSupported(block) ? block : null;
    }

    @Nullable
    public Block cropBlockAboveGround(BlockPos ground) {
        FieldGeometry.FieldCell cell = FieldGeometry.cellAt(this, ground);
        return cell == null ? null : this.cropBlockAt(cell.side(), cell.forward());
    }

    public List<ResourceLocation> plannedCropIds() {
        return this.cropPlan.usedCrops(this.fieldWidth, this.fieldLength, this.cropBlockId);
    }

    public Set<Item> plannedSeedItems(Level level) {
        Set<Item> cached = this.plannedSeedItemsCache;
        if (cached == null) {
            Set<Item> seeds = new LinkedHashSet<>();
            addSeedItem(seeds, level, this.cropBlockId);
            for (ResourceLocation crop : this.cropPlan.paletteCrops()) {
                addSeedItem(seeds, level, crop);
            }
            cached = Collections.unmodifiableSet(seeds);
            this.plannedSeedItemsCache = cached;
        }
        return cached;
    }

    private static void addSeedItem(Set<Item> seeds, Level level, ResourceLocation cropId) {
        Block block = BuiltInRegistries.BLOCK.get(cropId);
        if (FieldCropKind.isSupported(block)) {
            seeds.add(FieldCropKind.seedItem(block, level));
        }
    }

    public static boolean isSupportedCrop(ResourceLocation cropId) {
        return FieldCropKind.isSupported(BuiltInRegistries.BLOCK.get(cropId));
    }

    public void setCrop(ResourceLocation cropBlockId) {
        if (isSupportedCrop(cropBlockId)) {
            this.cropBlockId = cropBlockId;
            this.cropPlan = FieldCropPlan.unassigned();
            this.cropPlanChanged();
        }
    }

    public void setCropPlan(FieldCropPlan plan) {
        this.cropPlan = plan.retaining(WorkSiteMarkerBlockEntity::isSupportedCrop);
        this.cropPlanChanged();
    }

    private void cropPlanChanged() {
        this.plannedSeedItemsCache = null;
        this.clearCompletion();
        this.syncToClients();
    }

    public List<CraftingBill> craftingBills() {
        return this.craftingBills;
    }

    public void setCraftingBills(List<CraftingBill> bills) {
        List<CraftingBill> capped = bills.size() > CraftingBill.MAX_BILLS ? bills.subList(0, CraftingBill.MAX_BILLS) : bills;
        this.craftingBills = List.copyOf(capped);
        this.syncToClients();
    }

    public List<CraftingBill> stockRules() {
        return this.stockRules;
    }

    public void setStockRules(List<CraftingBill> rules) {
        List<CraftingBill> capped = rules.size() > CraftingBill.MAX_BILLS ? rules.subList(0, CraftingBill.MAX_BILLS) : rules;
        this.stockRules = List.copyOf(capped);
        this.deliveryClaims.keySet().removeIf(item -> this.stockRules.stream().noneMatch(rule -> rule.item().equals(item)));
        this.syncToClients();
    }

    public Set<ResourceLocation> neverCollect() {
        return this.neverCollect;
    }

    public void setNeverCollect(Set<ResourceLocation> items) {
        this.neverCollect = Collections.unmodifiableSet(new LinkedHashSet<>(items));
        this.syncToClients();
    }

    public Set<ResourceLocation> stationFuel() {
        return this.stationFuel;
    }

    public void setStationFuel(Set<ResourceLocation> items) {
        this.stationFuel = Collections.unmodifiableSet(new LinkedHashSet<>(items));
        this.syncToClients();
    }

    public Set<FoodListEntry> keptFood() {
        return this.keptFood;
    }

    public void setKeptFood(Set<FoodListEntry> entries) {
        this.keptFood = Collections.unmodifiableSet(new LinkedHashSet<>(entries));
        this.syncToClients();
    }

    public boolean tryClaimDelivery(ResourceLocation item, UUID courier, long now) {
        if (this.isDeliveryClaimedByAnother(item, courier, now)) {
            return false;
        }
        this.deliveryClaims.put(item, new DeliveryClaim(courier, now + DELIVERY_CLAIM_TICKS));
        return true;
    }

    public void releaseDelivery(ResourceLocation item, UUID courier) {
        DeliveryClaim claim = this.deliveryClaims.get(item);
        if (claim != null && claim.courier().equals(courier)) {
            this.deliveryClaims.remove(item);
        }
    }

    public boolean isDeliveryClaimedByAnother(ResourceLocation item, UUID courier, long now) {
        DeliveryClaim claim = this.deliveryClaims.get(item);
        if (claim == null) {
            return false;
        }
        if (claim.expiresAtTick() <= now) {
            this.deliveryClaims.remove(item);
            return false;
        }
        return !claim.courier().equals(courier);
    }

    public boolean tryClaimHaul(UUID courier, long now) {
        if (this.isHaulClaimedByAnother(courier, now)) {
            return false;
        }
        this.haulClaimedBy = courier;
        this.haulClaimExpiresAtTick = now + DELIVERY_CLAIM_TICKS;
        return true;
    }

    public void releaseHaul(UUID courier) {
        if (courier.equals(this.haulClaimedBy)) {
            this.haulClaimedBy = null;
            this.haulClaimExpiresAtTick = Long.MIN_VALUE;
        }
    }

    public boolean isHaulClaimedByAnother(UUID courier, long now) {
        if (this.haulClaimedBy == null || this.haulClaimExpiresAtTick <= now) {
            return false;
        }
        return !this.haulClaimedBy.equals(courier);
    }

    public Set<ResourceLocation> stockRuleItems() {
        Set<ResourceLocation> items = new LinkedHashSet<>();
        for (CraftingBill rule : this.stockRules) {
            items.add(rule.item());
        }
        return items;
    }

    public int getIntField(WorkSiteIntField field) {
        return switch (field) {
            case WIDTH -> this.width;
            case HEIGHT -> this.height;
            case LENGTH -> this.length;
            case OFFSET_FORWARD -> this.offsetForward;
            case OFFSET_SIDE -> this.offsetSide;
            case OFFSET_VERTICAL -> this.offsetVertical;
            case FLOOR_COUNT -> this.floorCount;
            case BRANCHES_PER_FLOOR -> this.branchesPerFloor;
            case QUARRY_WIDTH -> this.quarryWidth;
            case QUARRY_LENGTH -> this.quarryLength;
            case QUARRY_DEPTH -> this.quarryDepth;
            case GROVE_WIDTH -> this.groveWidth;
            case GROVE_LENGTH -> this.groveLength;
            case FIELD_WIDTH -> this.fieldWidth;
            case FIELD_LENGTH -> this.fieldLength;
            case HUSBANDRY_WIDTH -> this.husbandryWidth;
            case HUSBANDRY_LENGTH -> this.husbandryLength;
            case STOREHOUSE_WIDTH -> this.storehouseWidth;
            case STOREHOUSE_LENGTH -> this.storehouseLength;
            case STOREHOUSE_HEIGHT -> this.storehouseHeight;
            case STOREHOUSE_RECEIVES_DEPOSITS -> this.receivesDeposits ? 1 : 0;
            case MINING_STARTED -> this.started ? 1 : 0;
        };
    }

    public void setIntField(WorkSiteIntField field, int value) {
        switch (field) {
            case WIDTH -> this.setWidth(value);
            case HEIGHT -> this.setHeight(value);
            case LENGTH -> this.setLength(value);
            case OFFSET_FORWARD -> this.setOffsetForward(value);
            case OFFSET_SIDE -> this.setOffsetSide(value);
            case OFFSET_VERTICAL -> this.setOffsetVertical(value);
            case FLOOR_COUNT -> this.setFloorCount(value);
            case BRANCHES_PER_FLOOR -> this.setBranchesPerFloor(value);
            case QUARRY_WIDTH -> this.setQuarryWidth(value);
            case QUARRY_LENGTH -> this.setQuarryLength(value);
            case QUARRY_DEPTH -> this.setQuarryDepth(value);
            case GROVE_WIDTH -> this.setGroveWidth(value);
            case GROVE_LENGTH -> this.setGroveLength(value);
            case FIELD_WIDTH -> this.setFieldWidth(value);
            case FIELD_LENGTH -> this.setFieldLength(value);
            case HUSBANDRY_WIDTH -> this.setHusbandryWidth(value);
            case HUSBANDRY_LENGTH -> this.setHusbandryLength(value);
            case STOREHOUSE_WIDTH -> this.setStorehouseWidth(value);
            case STOREHOUSE_LENGTH -> this.setStorehouseLength(value);
            case STOREHOUSE_HEIGHT -> this.setStorehouseHeight(value);
            case STOREHOUSE_RECEIVES_DEPOSITS -> this.setReceivesDeposits(value != 0);
            case MINING_STARTED -> this.setStarted(value != 0);
        }
    }

    @Nullable
    public UUID placedBy() {
        return this.placedBy;
    }

    public void setPlacedBy(@Nullable UUID placedBy) {
        this.placedBy = placedBy;
        this.setChanged();
    }

    public boolean isPlacedBy(Player player) {
        return this.placedBy == null || this.placedBy.equals(player.getUUID());
    }

    @Nullable
    public UUID claimedBy() {
        return this.claimedBy;
    }

    @Nullable
    public String claimedByName() {
        return this.claimedByName;
    }

    public boolean isClaimed() {
        return this.claimedBy != null && !this.isClaimStale(this.currentGameTime());
    }

    public boolean isComplete() {
        return this.complete;
    }

    public void markComplete() {
        this.complete = true;
        this.syncToClients();
    }

    public int settingsVersion() {
        return this.settingsVersion;
    }

    private void clearCompletion() {
        this.complete = false;
        this.settingsVersion++;
        this.siteScanTick = Long.MIN_VALUE;
    }

    public boolean isClaimedBy(CompanionEntity companion) {
        return this.claimedBy != null && this.claimedBy.equals(companion.getUUID());
    }

    public long husbandryReadySinceTick() {
        return this.husbandryReadySinceTick;
    }

    public void markHusbandryReady(long tick) {
        if (this.husbandryReadySinceTick < 0) {
            this.husbandryReadySinceTick = tick;
        }
    }

    public void clearHusbandryReady() {
        this.husbandryReadySinceTick = -1L;
    }

    public boolean tryClaim(CompanionEntity companion) {
        return this.tryClaim(companion, this.currentGameTime());
    }

    public boolean tryClaim(CompanionEntity companion, long currentTick) {
        if (this.claimedBy != null && !this.claimedBy.equals(companion.getUUID()) && !this.isClaimStale(currentTick)) {
            return false;
        }
        this.claimedBy = companion.getUUID();
        this.claimedByName = companion.getName().getString();
        this.claimedAtTick = currentTick;
        this.syncToClients();
        return true;
    }

    public void forceClaim(CompanionEntity companion) {
        this.claimedBy = companion.getUUID();
        this.claimedByName = companion.getName().getString();
        this.claimedAtTick = this.currentGameTime();
        this.syncToClients();
    }

    public void renewClaim(CompanionEntity companion) {
        this.renewClaim(companion, this.currentGameTime());
    }

    public void renewClaim(CompanionEntity companion, long currentTick) {
        if (companion.getUUID().equals(this.claimedBy)) {
            this.claimedAtTick = currentTick;
            this.setChanged();
        }
    }

    public void release(CompanionEntity companion) {
        if (companion.getUUID().equals(this.claimedBy)) {
            this.clearClaim();
        }
    }

    public void forceReleaseClaim() {
        this.clearClaim();
    }

    private void clearClaim() {
        this.claimedBy = null;
        this.claimedByName = null;
        this.syncToClients();
    }

    boolean isClaimStale(long currentTick) {
        return this.claimedBy != null && currentTick - this.claimedAtTick > CLAIM_TIMEOUT_TICKS;
    }

    private long currentGameTime() {
        return this.level != null ? this.level.getGameTime() : 0L;
    }

    private void syncToClients() {
        this.setChanged();
        if (this.level != null && !this.level.isClientSide) {
            BlockState state = this.getBlockState();
            this.level.sendBlockUpdated(this.worldPosition, state, state, Block.UPDATE_CLIENTS);
            this.showLookOfCurrentJob();
        }
    }

    private boolean showsAnotherLookThanItsJob() {
        BlockState placed = this.getBlockState();
        return placed.hasProperty(WorkSiteMarkerBlock.LOOK) && placed.getValue(WorkSiteMarkerBlock.LOOK) != WorkSiteLook.of(this.kind, this.category);
    }

    public void showLookOfCurrentJob() {
        if (this.level == null || this.level.isClientSide || this.isRemoved()) {
            return;
        }
        BlockState placed = this.level.getBlockState(this.worldPosition);
        if (!placed.hasProperty(WorkSiteMarkerBlock.LOOK)) {
            return;
        }
        WorkSiteLook look = WorkSiteLook.of(this.kind, this.category);
        if (placed.getValue(WorkSiteMarkerBlock.LOOK) != look) {
            this.level.setBlock(this.worldPosition, placed.setValue(WorkSiteMarkerBlock.LOOK, look), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (this.level instanceof ServerLevel serverLevel) {
            WorkSiteRegistry.register(serverLevel.dimension(), this.worldPosition);
            if (this.showsAnotherLookThanItsJob()) {
                OutdatedMarkerLooks.correctAfterLoading(serverLevel, this.worldPosition);
            }
        }
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        if (this.level instanceof ServerLevel serverLevel) {
            WorkSiteRegistry.unregister(serverLevel.dimension(), this.worldPosition);
        }
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (this.level instanceof ServerLevel serverLevel) {
            WorkSiteRegistry.unregister(serverLevel.dimension(), this.worldPosition);
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return this.saveWithoutMetadata(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putString("Category", this.category.name());
        tag.putString("MiningTask", this.miningTask.name());
        tag.putInt("Width", this.width);
        tag.putInt("Height", this.height);
        tag.putInt("Length", this.length);
        tag.putInt("OffsetForward", this.offsetForward);
        tag.putInt("OffsetSide", this.offsetSide);
        tag.putInt("OffsetVertical", this.offsetVertical);
        tag.putInt("FloorCount", this.floorCount);
        tag.putInt("BranchesPerFloor", this.branchesPerFloor);
        tag.putInt("QuarryWidth", this.quarryWidth);
        tag.putInt("QuarryLength", this.quarryLength);
        tag.putInt("QuarryDepth", this.quarryDepth);
        tag.putInt("GroveWidth", this.groveWidth);
        tag.putInt("GroveLength", this.groveLength);
        tag.putInt("FieldWidth", this.fieldWidth);
        tag.putInt("FieldLength", this.fieldLength);
        tag.putInt("HusbandryWidth", this.husbandryWidth);
        tag.putInt("HusbandryLength", this.husbandryLength);
        tag.putInt("StorehouseWidth", this.storehouseWidth);
        tag.putInt("StorehouseLength", this.storehouseLength);
        tag.putInt("StorehouseHeight", this.storehouseHeight);
        tag.putBoolean("ReceivesDeposits", this.receivesDeposits);
        tag.putBoolean("Started", this.started);
        tag.putString("Kind", this.kind.name());
        tag.putString("CropBlockId", this.cropBlockId.toString());
        tag.put("CropPlan", this.cropPlan.save());
        tag.putString("CraftingBills", CraftingBill.encodeList(this.craftingBills));
        tag.putString("StockRules", CraftingBill.encodeList(this.stockRules));
        tag.putString("NeverCollect", ItemIdSets.encode(this.neverCollect));
        tag.putString("StationFuel", ItemIdSets.encode(this.stationFuel));
        tag.putString("KeptFood", FoodListEntry.encode(this.keptFood));
        tag.putBoolean("Complete", this.complete);
        if (this.placedBy != null) {
            tag.putUUID("PlacedBy", this.placedBy);
        }
        if (this.claimedBy != null) {
            tag.putUUID("ClaimedBy", this.claimedBy);
            tag.putLong("ClaimedAtTick", this.claimedAtTick);
            if (this.claimedByName != null) {
                tag.putString("ClaimedByName", this.claimedByName);
            }
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        try {
            WorkJob loaded = WorkJob.valueOf(tag.getString("Category"));
            this.category = isValidCategory(loaded) ? loaded : WorkJob.MINING;
        } catch (IllegalArgumentException ignored) {
            this.category = WorkJob.MINING;
        }
        try {
            this.miningTask = WorkSiteJobType.valueOf(tag.getString("MiningTask"));
        } catch (IllegalArgumentException ignored) {
            this.miningTask = WorkSiteJobType.TUNNEL;
        }
        this.width = Mth.clamp(tag.contains("Width") ? tag.getInt("Width") : MIN_WIDTH, MIN_WIDTH, maxWidthFor(this.miningTask));
        this.height = Mth.clamp(tag.contains("Height") ? tag.getInt("Height") : MIN_HEIGHT, MIN_HEIGHT, maxHeightFor(this.miningTask));
        this.length = Mth.clamp(tag.contains("Length") ? tag.getInt("Length") : 16, MIN_LENGTH, maxLengthFor(this.miningTask));
        this.offsetForward = Mth.clamp(tag.getInt("OffsetForward"), MIN_OFFSET_FORWARD, MAX_OFFSET_FORWARD);
        this.offsetSide = Mth.clamp(tag.getInt("OffsetSide"), MIN_OFFSET_SIDE, MAX_OFFSET_SIDE);
        this.offsetVertical = Mth.clamp(tag.getInt("OffsetVertical"), MIN_OFFSET_VERTICAL, MAX_OFFSET_VERTICAL);
        this.floorCount = Mth.clamp(tag.contains("FloorCount") ? tag.getInt("FloorCount") : MIN_FLOOR_COUNT, MIN_FLOOR_COUNT, MAX_FLOOR_COUNT);
        this.branchesPerFloor = Mth.clamp(tag.contains("BranchesPerFloor") ? tag.getInt("BranchesPerFloor") : MIN_BRANCHES_PER_FLOOR, MIN_BRANCHES_PER_FLOOR, MAX_BRANCHES_PER_FLOOR);
        this.quarryWidth = Mth.clamp(tag.contains("QuarryWidth") ? tag.getInt("QuarryWidth") : MIN_QUARRY_WIDTH, MIN_QUARRY_WIDTH, MAX_QUARRY_WIDTH);
        this.quarryLength = Mth.clamp(tag.contains("QuarryLength") ? tag.getInt("QuarryLength") : MIN_QUARRY_LENGTH, MIN_QUARRY_LENGTH, MAX_QUARRY_LENGTH);
        this.quarryDepth = Mth.clamp(tag.contains("QuarryDepth") ? tag.getInt("QuarryDepth") : 8, MIN_QUARRY_DEPTH, MAX_QUARRY_DEPTH);
        this.groveWidth = Mth.clamp(tag.contains("GroveWidth") ? tag.getInt("GroveWidth") : 5, MIN_GROVE_WIDTH, MAX_GROVE_WIDTH);
        this.groveLength = Mth.clamp(tag.contains("GroveLength") ? tag.getInt("GroveLength") : 5, MIN_GROVE_LENGTH, MAX_GROVE_LENGTH);
        this.fieldWidth = Mth.clamp(tag.contains("FieldWidth") ? tag.getInt("FieldWidth") : 5, MIN_FIELD_WIDTH, MAX_FIELD_WIDTH);
        this.fieldLength = Mth.clamp(tag.contains("FieldLength") ? tag.getInt("FieldLength") : 5, MIN_FIELD_LENGTH, MAX_FIELD_LENGTH);
        this.husbandryWidth = Mth.clamp(tag.contains("HusbandryWidth") ? tag.getInt("HusbandryWidth") : 8, MIN_HUSBANDRY_WIDTH, MAX_HUSBANDRY_WIDTH);
        this.husbandryLength = Mth.clamp(tag.contains("HusbandryLength") ? tag.getInt("HusbandryLength") : 8, MIN_HUSBANDRY_LENGTH, MAX_HUSBANDRY_LENGTH);
        this.storehouseWidth = Mth.clamp(tag.contains("StorehouseWidth") ? tag.getInt("StorehouseWidth") : 5, MIN_STOREHOUSE_WIDTH, MAX_STOREHOUSE_WIDTH);
        this.storehouseLength = Mth.clamp(tag.contains("StorehouseLength") ? tag.getInt("StorehouseLength") : 5, MIN_STOREHOUSE_LENGTH, MAX_STOREHOUSE_LENGTH);
        this.storehouseHeight = Mth.clamp(tag.contains("StorehouseHeight") ? tag.getInt("StorehouseHeight") : 3, MIN_STOREHOUSE_HEIGHT, MAX_STOREHOUSE_HEIGHT);
        this.receivesDeposits = !tag.contains("ReceivesDeposits") || tag.getBoolean("ReceivesDeposits");
        this.started = !tag.contains("Started") || tag.getBoolean("Started");
        try {
            this.kind = tag.contains("Kind") ? WorkSiteKind.valueOf(tag.getString("Kind")) : WorkSiteKind.WORK;
        } catch (IllegalArgumentException ignored) {
            this.kind = WorkSiteKind.WORK;
        }
        this.storehouseScanTick = Long.MIN_VALUE;
        this.siteScanTick = Long.MIN_VALUE;
        ResourceLocation loadedCrop = tag.contains("CropBlockId") ? ResourceLocation.tryParse(tag.getString("CropBlockId")) : null;
        this.cropBlockId = loadedCrop != null && isSupportedCrop(loadedCrop) ? loadedCrop : DEFAULT_CROP;
        this.cropPlan = tag.contains("CropPlan", Tag.TAG_COMPOUND)
                ? FieldCropPlan.load(tag.getCompound("CropPlan"), WorkSiteMarkerBlockEntity::isSupportedCrop)
                : FieldCropPlan.unassigned();
        this.plannedSeedItemsCache = null;
        this.craftingBills = List.copyOf(CraftingBill.decodeList(tag.getString("CraftingBills")));
        this.stockRules = List.copyOf(CraftingBill.decodeList(tag.getString("StockRules")));
        if (tag.contains("StationFuel")) {
            this.stationFuel = Collections.unmodifiableSet(ItemIdSets.decode(tag.getString("StationFuel")));
        } else if (tag.contains("KitchenFuel")) {
            this.stationFuel = Collections.unmodifiableSet(ItemIdSets.decode(tag.getString("KitchenFuel")));
        }
        if (tag.contains("NeverCollect")) {
            this.neverCollect = Collections.unmodifiableSet(ItemIdSets.decode(tag.getString("NeverCollect")));
        }
        this.keptFood = Collections.unmodifiableSet(tag.contains("KeptFood") ? FoodListEntry.decode(tag.getString("KeptFood")) : FoodListEntry.defaults());
        this.complete = tag.getBoolean("Complete");
        this.placedBy = tag.hasUUID("PlacedBy") ? tag.getUUID("PlacedBy") : null;
        this.claimedBy = tag.hasUUID("ClaimedBy") ? tag.getUUID("ClaimedBy") : null;
        this.claimedAtTick = tag.getLong("ClaimedAtTick");
        this.claimedByName = tag.contains("ClaimedByName") ? tag.getString("ClaimedByName") : null;
    }
}
