package com.dorosz.dropzone.homebase;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;

public final class ChestVisit {
    @Nullable
    private BlockPos pos;
    private int openedAtTick = -1;

    public boolean isOpen() {
        return this.pos != null;
    }

    @Nullable
    public BlockPos pos() {
        return this.pos;
    }

    public int openedAtTick() {
        return this.openedAtTick;
    }

    public void open(BlockPos pos, int tick) {
        this.pos = pos.immutable();
        this.openedAtTick = tick;
    }

    public void clear() {
        this.pos = null;
        this.openedAtTick = -1;
    }
}
