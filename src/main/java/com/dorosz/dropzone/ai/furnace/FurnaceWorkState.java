package com.dorosz.dropzone.ai.furnace;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

import javax.annotation.Nullable;

import com.dorosz.dropzone.ai.crafting.CraftPlanner;
import com.dorosz.dropzone.homebase.ChestVisit;
import com.dorosz.dropzone.worksite.StationKind;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;

public final class FurnaceWorkState {
    public enum Phase {
        IDLE,
        SUPPLY,
        APPROACH,
        TEND,
        CRAFT,
        DELIVER
    }

    @Nullable
    private BlockPos activeSitePos;
    @Nullable
    private BlockPos stationPos;
    @Nullable
    private StationKind stationKind;
    private Phase phase = Phase.IDLE;
    private boolean collectOnly;

    @Nullable
    private ResourceLocation billItem;
    @Nullable
    private Item ingredient;
    @Nullable
    private Item result;
    private int cookTime;
    private int itemsPlanned;
    private int loaded;
    @Nullable
    private Item fuelItem;
    private int fuelBurnTicks;
    private int fuelUnits;
    private int fuelInserted;

    @Nullable
    private ResourceLocation recipeId;
    private final Map<Item, Integer> perCraft = new LinkedHashMap<>();
    private int resultCount;
    private int craftsRemaining;
    private int craftTimer;

    private int tendTicks;
    private int lastInputCount = -1;
    private int lastProgressTendTick;
    private int approachTicks;
    private int tripTicks;
    private final ChestVisit chestVisit = new ChestVisit();

    private final Map<ResourceLocation, Long> blockedBillsUntil = new HashMap<>();
    private final Set<ResourceLocation> billsWaitingForMaterials = new HashSet<>();
    private final Map<BlockPos, Long> stationsFailedUntil = new HashMap<>();

    @Nullable
    public BlockPos activeSitePos() {
        return this.activeSitePos;
    }

    public void setActiveSite(BlockPos pos) {
        this.activeSitePos = pos.immutable();
    }

    public void clearActiveSite() {
        this.activeSitePos = null;
    }

    @Nullable
    public BlockPos stationPos() {
        return this.stationPos;
    }

    @Nullable
    public StationKind stationKind() {
        return this.stationKind;
    }

    public Phase phase() {
        return this.phase;
    }

    public void setPhase(Phase phase) {
        this.phase = phase;
        this.approachTicks = 0;
        this.tripTicks = 0;
        this.tendTicks = 0;
        this.craftTimer = 0;
        this.lastInputCount = -1;
        this.lastProgressTendTick = 0;
        this.chestVisit.clear();
    }

    public boolean isCollectOnly() {
        return this.collectOnly;
    }

    public void beginCollect(BlockPos stationPos, StationKind stationKind) {
        this.clearBatchFields();
        this.collectOnly = true;
        this.stationPos = stationPos.immutable();
        this.stationKind = stationKind;
    }

    public void beginBatch(ResourceLocation billItem, FurnacePlanner.Plan plan, int items, BlockPos stationPos, FurnacePlanner.Fuel fuel) {
        this.clearBatchFields();
        this.billItem = billItem;
        this.stationKind = plan.stationKind();
        this.ingredient = plan.ingredient();
        this.result = plan.result();
        this.cookTime = plan.cookTime();
        this.itemsPlanned = items;
        this.fuelItem = fuel.item();
        this.fuelBurnTicks = fuel.burnTicksPerUnit();
        this.fuelUnits = fuel.units();
        this.stationPos = stationPos.immutable();
    }

    public void beginTableBatch(ResourceLocation billItem, CraftPlanner.Plan plan, BlockPos tablePos) {
        this.clearBatchFields();
        this.billItem = billItem;
        this.recipeId = plan.recipe().id();
        this.perCraft.putAll(plan.perCraft());
        this.resultCount = plan.resultCount();
        this.craftsRemaining = plan.crafts();
        this.stationPos = tablePos.immutable();
    }

    private void clearBatchFields() {
        this.collectOnly = false;
        this.billItem = null;
        this.stationKind = null;
        this.ingredient = null;
        this.result = null;
        this.cookTime = 0;
        this.itemsPlanned = 0;
        this.loaded = 0;
        this.fuelItem = null;
        this.fuelBurnTicks = 0;
        this.fuelUnits = 0;
        this.fuelInserted = 0;
        this.recipeId = null;
        this.perCraft.clear();
        this.resultCount = 0;
        this.craftsRemaining = 0;
        this.stationPos = null;
    }

    public boolean isTableBatch() {
        return this.recipeId != null;
    }

    @Nullable
    public ResourceLocation recipeId() {
        return this.recipeId;
    }

    public Map<Item, Integer> perCraft() {
        return this.perCraft;
    }

    public int resultCount() {
        return this.resultCount;
    }

    public int craftsRemaining() {
        return this.craftsRemaining;
    }

    public void setCraftsRemaining(int crafts) {
        this.craftsRemaining = crafts;
    }

    public void completeCraft() {
        this.craftsRemaining = Math.max(0, this.craftsRemaining - 1);
        this.craftTimer = 0;
    }

    public int incrementCraftTimer() {
        return ++this.craftTimer;
    }

    public void clearBatch() {
        this.chestVisit.endRoute();
        this.clearBatchFields();
        this.setPhase(Phase.IDLE);
    }

    @Nullable
    public ResourceLocation billItem() {
        return this.billItem;
    }

    @Nullable
    public Item ingredient() {
        return this.ingredient;
    }

    @Nullable
    public Item result() {
        return this.result;
    }

    public int cookTime() {
        return this.cookTime;
    }

    public int itemsPlanned() {
        return this.itemsPlanned;
    }

    public void setItemsPlanned(int items) {
        this.itemsPlanned = items;
    }

    public int loaded() {
        return this.loaded;
    }

    public void addLoaded(int items) {
        this.loaded += items;
    }

    @Nullable
    public Item fuelItem() {
        return this.fuelItem;
    }

    public int fuelBurnTicks() {
        return this.fuelBurnTicks;
    }

    public int fuelUnits() {
        return this.fuelUnits;
    }

    public void setFuelUnits(int units) {
        this.fuelUnits = units;
    }

    public int fuelInserted() {
        return this.fuelInserted;
    }

    public void addFuelInserted(int units) {
        this.fuelInserted += units;
    }

    public int incrementTendTicks() {
        return ++this.tendTicks;
    }

    public int lastInputCount() {
        return this.lastInputCount;
    }

    public int lastProgressTendTick() {
        return this.lastProgressTendTick;
    }

    public void markInputProgress(int inputCount, int tendTick) {
        this.lastInputCount = inputCount;
        this.lastProgressTendTick = tendTick;
    }

    public int incrementApproachTicks() {
        return ++this.approachTicks;
    }

    public int incrementTripTicks() {
        return ++this.tripTicks;
    }

    public ChestVisit chestVisit() {
        return this.chestVisit;
    }

    public boolean startWaitingForMaterials(ResourceLocation item, long untilTick) {
        this.blockedBillsUntil.put(item, untilTick);
        return this.billsWaitingForMaterials.add(item);
    }

    public void stopWaitingForMaterials(ResourceLocation item) {
        this.billsWaitingForMaterials.remove(item);
    }

    public void blockBill(ResourceLocation item, long untilTick) {
        this.blockedBillsUntil.put(item, untilTick);
    }

    public boolean isBillBlocked(ResourceLocation item, long now) {
        Long until = this.blockedBillsUntil.get(item);
        if (until == null) {
            return false;
        }
        if (until <= now) {
            this.blockedBillsUntil.remove(item);
            return false;
        }
        return true;
    }

    public void pruneExpiredBlockedBills(long now) {
        this.blockedBillsUntil.values().removeIf(until -> until <= now);
    }

    public boolean isStationFailed(BlockPos station, long now) {
        Long until = this.stationsFailedUntil.get(station);
        if (until == null) {
            return false;
        }
        if (until <= now) {
            this.stationsFailedUntil.remove(station);
            return false;
        }
        return true;
    }

    public void markStationFailed(BlockPos station, long untilTick) {
        this.stationsFailedUntil.put(station.immutable(), untilTick);
    }

    public void reset() {
        this.clearBatch();
        this.clearActiveSite();
        this.blockedBillsUntil.clear();
        this.billsWaitingForMaterials.clear();
        this.stationsFailedUntil.clear();
    }
}
