package com.dorosz.dropzone.ai.courier;

import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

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
    @Nullable
    private UUID haulWorker;
    private final Set<Item> haulItems = new HashSet<>();
    private final Set<ResourceLocation> protectedItems = new LinkedHashSet<>();
    private int tripTicks;
    private final ChestVisit chestVisit = new ChestVisit();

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
    }

    public void beginHaul(UUID worker, Set<ResourceLocation> protectedItems) {
        this.taskKind = TaskKind.HAUL;
        this.haulWorker = worker;
        this.haulItems.clear();
        this.protectedItems.clear();
        this.protectedItems.addAll(protectedItems);
    }

    public void beginSiteHaul(BlockPos sitePos, Set<ResourceLocation> protectedItems) {
        this.taskKind = TaskKind.HAUL;
        this.sitePos = sitePos.immutable();
        this.haulWorker = null;
        this.haulItems.clear();
        this.protectedItems.clear();
        this.protectedItems.addAll(protectedItems);
    }

    public void clearTask() {
        this.chestVisit.endRoute();
        this.taskKind = TaskKind.NONE;
        this.sitePos = null;
        this.item = null;
        this.amount = 0;
        this.haulWorker = null;
        this.haulItems.clear();
        this.protectedItems.clear();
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

    @Nullable
    public UUID haulWorker() {
        return this.haulWorker;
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
