package com.dorosz.dropzone.ai.crafting;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

import javax.annotation.Nullable;

import com.dorosz.dropzone.homebase.ChestVisit;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;

public final class CompanionCraftingState {
    public enum Phase {
        IDLE,
        SUPPLY,
        APPROACH,
        CRAFT,
        DELIVER
    }

    @Nullable
    private BlockPos activeSitePos;
    @Nullable
    private BlockPos tablePos;
    private Phase phase = Phase.IDLE;

    @Nullable
    private ResourceLocation billItem;
    @Nullable
    private ResourceLocation recipeId;
    private final Map<Item, Integer> perCraft = new LinkedHashMap<>();
    private int resultCount;
    private int craftsRemaining;
    private int craftTimer;
    private int approachTicks;

    private int tripTicks;
    private final ChestVisit chestVisit = new ChestVisit();

    private final Map<ResourceLocation, Long> blockedBillsUntil = new HashMap<>();
    private final Set<ResourceLocation> billsWaitingForMaterials = new HashSet<>();
    private long tableFailedUntilTick = Long.MIN_VALUE;

    @Nullable
    public BlockPos activeSitePos() {
        return this.activeSitePos;
    }

    public void setActiveSite(BlockPos pos) {
        this.activeSitePos = pos;
    }

    public void clearActiveSite() {
        this.activeSitePos = null;
    }

    @Nullable
    public BlockPos tablePos() {
        return this.tablePos;
    }

    public Phase phase() {
        return this.phase;
    }

    public void setPhase(Phase phase) {
        this.phase = phase;
        this.craftTimer = 0;
        this.approachTicks = 0;
        this.tripTicks = 0;
        this.chestVisit.clear();
    }

    public void beginBatch(ResourceLocation billItem, CraftPlanner.Plan plan, BlockPos tablePos) {
        this.billItem = billItem;
        this.recipeId = plan.recipe().id();
        this.perCraft.clear();
        this.perCraft.putAll(plan.perCraft());
        this.resultCount = plan.resultCount();
        this.craftsRemaining = plan.crafts();
        this.tablePos = tablePos.immutable();
    }

    public void clearBatch() {
        this.chestVisit.endRoute();
        this.billItem = null;
        this.recipeId = null;
        this.perCraft.clear();
        this.resultCount = 0;
        this.craftsRemaining = 0;
        this.tablePos = null;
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

    public long tableFailedUntilTick() {
        return this.tableFailedUntilTick;
    }

    public void markTableFailed(long untilTick) {
        this.tableFailedUntilTick = untilTick;
    }

    public void reset() {
        this.clearBatch();
        this.clearActiveSite();
        this.blockedBillsUntil.clear();
        this.billsWaitingForMaterials.clear();
        this.tableFailedUntilTick = Long.MIN_VALUE;
    }
}
