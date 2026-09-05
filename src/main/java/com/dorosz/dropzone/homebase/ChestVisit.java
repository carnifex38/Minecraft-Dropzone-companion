package com.dorosz.dropzone.homebase;

import java.util.ArrayList;
import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;

public final class ChestVisit {
    private final List<BlockPos> route = new ArrayList<>();
    private int routeIndex;
    private int stopStartedTick;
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

    public void beginRoute(List<BlockPos> stops) {
        this.route.clear();
        for (BlockPos stop : stops) {
            this.route.add(stop.immutable());
        }
        this.routeIndex = 0;
        this.stopStartedTick = 0;
    }

    public boolean hasRoute() {
        return this.routeIndex < this.route.size();
    }

    @Nullable
    public BlockPos currentTarget() {
        return this.hasRoute() ? this.route.get(this.routeIndex) : null;
    }

    public boolean advanceRoute(int tick) {
        if (this.routeIndex < this.route.size()) {
            this.routeIndex++;
        }
        this.stopStartedTick = tick;
        return this.hasRoute();
    }

    public int stopStartedTick() {
        return this.stopStartedTick;
    }

    public void endRoute() {
        this.route.clear();
        this.routeIndex = 0;
        this.stopStartedTick = 0;
    }
}
