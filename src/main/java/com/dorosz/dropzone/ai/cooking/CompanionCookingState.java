package com.dorosz.dropzone.ai.cooking;

import java.util.HashMap;
import java.util.Map;

import javax.annotation.Nullable;

import com.dorosz.dropzone.homebase.ChestVisit;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.RecipeType;

public final class CompanionCookingState {
    public enum Phase {
        IDLE,
        SUPPLY,
        APPROACH,
        TEND,
        DELIVER
    }

    @Nullable
    private BlockPos activeSitePos;
    @Nullable
    private BlockPos stationPos;
    private Phase phase = Phase.IDLE;
    private boolean collectOnly;

    @Nullable
    private ResourceLocation billItem;
    @Nullable
    private ResourceLocation recipeId;
    @Nullable
    private RecipeType<?> stationType;
    private boolean smoker;
    @Nullable
    private Item ingredient;
    @Nullable
    private Item result;
    private int cookTime;
    private int itemsToCook;
    private int loaded;
    private int cooked;
    @Nullable
    private Item fuelItem;
    private int fuelBurnTicks;
    private int fuelUnits;
    private int fuelInserted;

    private int tendTicks;
    private int lastInputCount = -1;
    private int lastProgressTendTick;
    private int approachTicks;
    private int tripTicks;
    private final ChestVisit chestVisit = new ChestVisit();

    private final Map<ResourceLocation, Long> blockedBillsUntil = new HashMap<>();
    private long stationFailedUntilTick = Long.MIN_VALUE;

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

    public Phase phase() {
        return this.phase;
    }

    public void setPhase(Phase phase) {
        this.phase = phase;
        this.approachTicks = 0;
        this.tripTicks = 0;
        this.tendTicks = 0;
        this.lastInputCount = -1;
        this.lastProgressTendTick = 0;
        this.chestVisit.clear();
    }

    public boolean isCollectOnly() {
        return this.collectOnly;
    }

    public void beginCollect(BlockPos stationPos) {
        this.clearBatchFields();
        this.collectOnly = true;
        this.stationPos = stationPos.immutable();
    }

    public void beginBatch(ResourceLocation billItem, CookPlanner.Plan plan, int items, BlockPos stationPos, boolean smoker, CookPlanner.Fuel fuel) {
        this.clearBatchFields();
        this.billItem = billItem;
        this.recipeId = plan.recipe().id();
        this.stationType = plan.stationType();
        this.smoker = smoker;
        this.ingredient = plan.ingredient();
        this.result = plan.result();
        this.cookTime = plan.cookTime();
        this.itemsToCook = items;
        this.fuelItem = fuel.item();
        this.fuelBurnTicks = fuel.burnTicksPerUnit();
        this.fuelUnits = fuel.units();
        this.stationPos = stationPos.immutable();
    }

    private void clearBatchFields() {
        this.collectOnly = false;
        this.billItem = null;
        this.recipeId = null;
        this.stationType = null;
        this.smoker = false;
        this.ingredient = null;
        this.result = null;
        this.cookTime = 0;
        this.itemsToCook = 0;
        this.loaded = 0;
        this.cooked = 0;
        this.fuelItem = null;
        this.fuelBurnTicks = 0;
        this.fuelUnits = 0;
        this.fuelInserted = 0;
        this.stationPos = null;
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
    public ResourceLocation recipeId() {
        return this.recipeId;
    }

    @Nullable
    public RecipeType<?> stationType() {
        return this.stationType;
    }

    public boolean isSmoker() {
        return this.smoker;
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

    public int itemsToCook() {
        return this.itemsToCook;
    }

    public void setItemsToCook(int items) {
        this.itemsToCook = items;
    }

    public int loaded() {
        return this.loaded;
    }

    public void addLoaded(int items) {
        this.loaded += items;
    }

    public int cooked() {
        return this.cooked;
    }

    public void addCooked(int items) {
        this.cooked += items;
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

    public long stationFailedUntilTick() {
        return this.stationFailedUntilTick;
    }

    public void markStationFailed(long untilTick) {
        this.stationFailedUntilTick = untilTick;
    }

    public void reset() {
        this.clearBatch();
        this.clearActiveSite();
        this.blockedBillsUntil.clear();
        this.stationFailedUntilTick = Long.MIN_VALUE;
    }
}
