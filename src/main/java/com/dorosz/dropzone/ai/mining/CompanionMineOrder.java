package com.dorosz.dropzone.ai.mining;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.function.Predicate;

import net.minecraft.core.BlockPos;

public final class CompanionMineOrder {
    public static final long DURATION_TICKS = 20L * 180L;

    private final Set<BlockPos> remaining = new LinkedHashSet<>();
    private long expiresAtTick;

    public void issue(Collection<BlockPos> vein, long expiresAtTick) {
        this.remaining.clear();
        this.remaining.addAll(vein);
        this.expiresAtTick = expiresAtTick;
    }

    public boolean isActive(long now) {
        return !this.remaining.isEmpty() && now < this.expiresAtTick;
    }

    public Set<BlockPos> remaining() {
        return Collections.unmodifiableSet(this.remaining);
    }

    public void forgetWhere(Predicate<BlockPos> shouldForget) {
        this.remaining.removeIf(shouldForget);
    }

    public void finish(BlockPos pos) {
        this.remaining.remove(pos);
    }

    public void clear() {
        this.remaining.clear();
        this.expiresAtTick = 0L;
    }
}
