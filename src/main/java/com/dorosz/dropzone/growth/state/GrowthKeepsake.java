package com.dorosz.dropzone.growth.state;

import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;

public final class GrowthKeepsake {
    private static final String DROP_MARKER = "dropzone_growth_keepsake";

    private ItemStack stack = ItemStack.EMPTY;
    private String trackId = "";
    private int tierIndex;

    public boolean isEmpty() {
        return this.stack.isEmpty();
    }

    public ItemStack stack() {
        return this.stack;
    }

    public String trackId() {
        return this.trackId;
    }

    public int tierIndex() {
        return this.tierIndex;
    }

    public void keep(ItemStack offered, String pickTrackId, int pickTierIndex) {
        this.stack = offered.copy();
        this.trackId = pickTrackId;
        this.tierIndex = pickTierIndex;
    }

    public ItemStack take() {
        ItemStack taken = this.stack;
        this.stack = ItemStack.EMPTY;
        this.trackId = "";
        this.tierIndex = 0;
        return taken;
    }

    public static void markDropped(ItemEntity entity) {
        entity.getPersistentData().putBoolean(DROP_MARKER, true);
    }

    public static boolean isDropped(ItemEntity entity) {
        return entity.getPersistentData().getBoolean(DROP_MARKER);
    }
}
