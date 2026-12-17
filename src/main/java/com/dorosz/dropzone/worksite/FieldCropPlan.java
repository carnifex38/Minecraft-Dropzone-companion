package com.dorosz.dropzone.worksite;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

import javax.annotation.Nullable;

import io.netty.handler.codec.DecoderException;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

public final class FieldCropPlan {
    public static final int SPAN = 16;
    public static final int ORIGIN = SPAN / 2;
    public static final int MAX_PALETTE = 100;

    private static final byte UNASSIGNED = 0;
    private static final byte LEFT_EMPTY = -1;
    private static final String PALETTE_KEY = "Palette";
    private static final String CELLS_KEY = "Cells";

    private final List<ResourceLocation> palette = new ArrayList<>();
    private final byte[] cells = new byte[SPAN * SPAN];

    public static FieldCropPlan unassigned() {
        return new FieldCropPlan();
    }

    public static boolean contains(int side, int forward) {
        return side >= -ORIGIN && side < SPAN - ORIGIN && forward >= -ORIGIN && forward < SPAN - ORIGIN;
    }

    private static int index(int side, int forward) {
        return (forward + ORIGIN) * SPAN + side + ORIGIN;
    }

    public FieldCropPlan copy() {
        FieldCropPlan copy = new FieldCropPlan();
        copy.palette.addAll(this.palette);
        System.arraycopy(this.cells, 0, copy.cells, 0, this.cells.length);
        return copy;
    }

    public boolean hasOverrides() {
        for (byte cell : this.cells) {
            if (cell != UNASSIGNED) {
                return true;
            }
        }
        return false;
    }

    public boolean isLeftEmpty(int side, int forward) {
        return contains(side, forward) && this.cells[index(side, forward)] == LEFT_EMPTY;
    }

    @Nullable
    public ResourceLocation assignedCrop(int side, int forward) {
        if (!contains(side, forward)) {
            return null;
        }
        byte cell = this.cells[index(side, forward)];
        return cell > UNASSIGNED ? this.palette.get(cell - 1) : null;
    }

    @Nullable
    public ResourceLocation cropAt(int side, int forward, ResourceLocation unassignedFallback) {
        if (!contains(side, forward)) {
            return null;
        }
        byte cell = this.cells[index(side, forward)];
        if (cell == LEFT_EMPTY) {
            return null;
        }
        return cell == UNASSIGNED ? unassignedFallback : this.palette.get(cell - 1);
    }

    public boolean assign(int side, int forward, ResourceLocation crop) {
        if (!contains(side, forward)) {
            return false;
        }
        int paletteIndex = this.palette.indexOf(crop);
        if (paletteIndex < 0) {
            if (this.palette.size() >= MAX_PALETTE) {
                return false;
            }
            this.palette.add(crop);
            paletteIndex = this.palette.size() - 1;
        }
        this.cells[index(side, forward)] = (byte) (paletteIndex + 1);
        return true;
    }

    public void leaveEmpty(int side, int forward) {
        if (contains(side, forward)) {
            this.cells[index(side, forward)] = LEFT_EMPTY;
        }
    }

    public List<ResourceLocation> usedCrops(int width, int length, ResourceLocation unassignedFallback) {
        Set<ResourceLocation> used = new LinkedHashSet<>();
        for (int forward = FieldGeometry.forwardMin(length); forward <= FieldGeometry.forwardMax(length); forward++) {
            for (int side = FieldGeometry.sideMin(width); side <= FieldGeometry.sideMax(width); side++) {
                ResourceLocation crop = this.cropAt(side, forward, unassignedFallback);
                if (crop != null) {
                    used.add(crop);
                }
            }
        }
        return List.copyOf(used);
    }

    public List<ResourceLocation> paletteCrops() {
        return List.copyOf(this.palette);
    }

    public FieldCropPlan retaining(Predicate<ResourceLocation> accepts) {
        FieldCropPlan kept = new FieldCropPlan();
        int[] newIndexByOld = new int[this.palette.size() + 1];
        for (int old = 0; old < this.palette.size(); old++) {
            ResourceLocation crop = this.palette.get(old);
            if (!accepts.test(crop)) {
                continue;
            }
            int existing = kept.palette.indexOf(crop);
            if (existing < 0) {
                kept.palette.add(crop);
                existing = kept.palette.size() - 1;
            }
            newIndexByOld[old + 1] = existing + 1;
        }
        for (int i = 0; i < this.cells.length; i++) {
            byte cell = this.cells[i];
            if (cell == LEFT_EMPTY) {
                kept.cells[i] = LEFT_EMPTY;
            } else if (cell > UNASSIGNED && cell <= this.palette.size()) {
                kept.cells[i] = (byte) newIndexByOld[cell];
            }
        }
        return kept;
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        ListTag paletteTag = new ListTag();
        for (ResourceLocation crop : this.palette) {
            paletteTag.add(StringTag.valueOf(crop.toString()));
        }
        tag.put(PALETTE_KEY, paletteTag);
        tag.putByteArray(CELLS_KEY, this.cells.clone());
        return tag;
    }

    public static FieldCropPlan load(CompoundTag tag, Predicate<ResourceLocation> accepts) {
        FieldCropPlan raw = new FieldCropPlan();
        ListTag paletteTag = tag.getList(PALETTE_KEY, Tag.TAG_STRING);
        for (int i = 0; i < paletteTag.size() && raw.palette.size() < MAX_PALETTE; i++) {
            ResourceLocation crop = ResourceLocation.tryParse(paletteTag.getString(i));
            raw.palette.add(crop == null ? ResourceLocation.withDefaultNamespace("air") : crop);
        }
        byte[] stored = tag.getByteArray(CELLS_KEY);
        if (stored.length == raw.cells.length) {
            System.arraycopy(stored, 0, raw.cells, 0, stored.length);
        }
        return raw.retaining(accepts);
    }

    public void write(FriendlyByteBuf buffer) {
        buffer.writeVarInt(this.palette.size());
        for (ResourceLocation crop : this.palette) {
            buffer.writeResourceLocation(crop);
        }
        buffer.writeByteArray(this.cells);
    }

    public static FieldCropPlan read(FriendlyByteBuf buffer) {
        int paletteSize = buffer.readVarInt();
        if (paletteSize < 0 || paletteSize > MAX_PALETTE) {
            throw new DecoderException("Crop plan palette of " + paletteSize + " entries is out of range");
        }
        FieldCropPlan plan = new FieldCropPlan();
        for (int i = 0; i < paletteSize; i++) {
            plan.palette.add(buffer.readResourceLocation());
        }
        byte[] received = buffer.readByteArray(plan.cells.length);
        if (received.length != plan.cells.length) {
            throw new DecoderException("Crop plan of " + received.length + " squares is not " + plan.cells.length);
        }
        System.arraycopy(received, 0, plan.cells, 0, received.length);
        return plan.retaining(crop -> true);
    }
}
