package com.dorosz.dropzone.ai.courier;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

import javax.annotation.Nullable;

import com.dorosz.dropzone.homebase.ChestVisit;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;

public final class CompanionCourierState {
    public enum Phase {
        IDLE,
        PICKUP,
        DELIVER
    }

    public enum TaskKind {
        NONE,
        DELIVERY,
        HAUL
    }

    private Phase phase = Phase.IDLE;
    private TaskKind taskKind = TaskKind.NONE;
    @Nullable
    private BlockPos sitePos;
    @Nullable
    private Item item;
    private int amount;
    private int loaded;
    private final Set<Item> haulItems = new HashSet<>();
    private final Set<ResourceLocation> protectedItems = new LinkedHashSet<>();
    private final Set<Item> seedsKeptAtTheChest = new HashSet<>();
    private int tripTicks;
    private final ChestVisit chestVisit = new ChestVisit();
    @Nullable
    private BlockPos pickupChest;
    private boolean pickupChestOpened;
    private final Map<BlockPos, Long> chestsNotReachedUntil = new HashMap<>();

    public void beginPickupAt(BlockPos chest) {
        this.pickupChest = chest.immutable();
        this.pickupChestOpened = false;
    }

    public void pickupChestOpened() {
        this.pickupChestOpened = true;
    }

    public void rememberIfThePickupChestWasNeverReached(long untilTick) {
        if (this.pickupChest != null && !this.pickupChestOpened) {
            this.chestsNotReachedUntil.put(this.pickupChest, untilTick);
        }
    }

    public Set<BlockPos> chestsNotReached(long now) {
        this.chestsNotReachedUntil.values().removeIf(until -> until <= now);
        return this.chestsNotReachedUntil.keySet();
    }

    public void forgetChestsNotReached() {
        this.chestsNotReachedUntil.clear();
    }

    public Phase phase() {
        return this.phase;
    }

    public void setPhase(Phase phase) {
        this.phase = phase;
        this.tripTicks = 0;
        this.chestVisit.clear();
    }

    public TaskKind taskKind() {
        return this.taskKind;
    }

    public void beginDelivery(BlockPos sitePos, Item item, int amount) {
        this.taskKind = TaskKind.DELIVERY;
        this.sitePos = sitePos.immutable();
        this.item = item;
        this.amount = amount;
        this.loaded = 0;
    }

    public void beginHaul(BlockPos sitePos, Set<ResourceLocation> protectedItems, Set<Item> seedsKeptAtTheChest) {
        this.taskKind = TaskKind.HAUL;
        this.sitePos = sitePos.immutable();
        this.haulItems.clear();
        this.protectedItems.clear();
        this.protectedItems.addAll(protectedItems);
        this.seedsKeptAtTheChest.clear();
        this.seedsKeptAtTheChest.addAll(seedsKeptAtTheChest);
    }

    public Set<Item> seedsKeptAtTheChest() {
        return this.seedsKeptAtTheChest;
    }

    public void clearTask() {
        this.chestVisit.endRoute();
        this.taskKind = TaskKind.NONE;
        this.sitePos = null;
        this.item = null;
        this.amount = 0;
        this.loaded = 0;
        this.haulItems.clear();
        this.protectedItems.clear();
        this.seedsKeptAtTheChest.clear();
        this.pickupChest = null;
        this.pickupChestOpened = false;
        this.setPhase(Phase.IDLE);
    }

    @Nullable
    public BlockPos sitePos() {
        return this.sitePos;
    }

    @Nullable
    public Item item() {
        return this.item;
    }

    public int amount() {
        return this.amount;
    }

    public void setAmount(int amount) {
        this.amount = amount;
    }

    public int loaded() {
        return this.loaded;
    }

    public void addLoaded(int count) {
        this.loaded += count;
    }

    public void removeLoaded(int count) {
        this.loaded = Math.max(0, this.loaded - count);
    }

    public Set<Item> haulItems() {
        return this.haulItems;
    }

    public Set<ResourceLocation> protectedItems() {
        return this.protectedItems;
    }

    public int incrementTripTicks() {
        return ++this.tripTicks;
    }

    public ChestVisit chestVisit() {
        return this.chestVisit;
    }
}
