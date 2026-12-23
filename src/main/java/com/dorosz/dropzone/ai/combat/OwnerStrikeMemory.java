package com.dorosz.dropzone.ai.combat;

import java.util.Optional;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;

public final class OwnerStrikeMemory {
    public static final long REMEMBERED_FOR_TICKS = 100L;
    private static final int NOBODY = -1;

    private int struckEntityId = NOBODY;
    private long struckAtTick;

    public void remember(LivingEntity struck, long now) {
        this.struckEntityId = struck.getId();
        this.struckAtTick = now;
    }

    public Optional<LivingEntity> recent(Level level) {
        if (this.struckEntityId == NOBODY) {
            return Optional.empty();
        }
        if (level.getGameTime() - this.struckAtTick > REMEMBERED_FOR_TICKS
                || !(level.getEntity(this.struckEntityId) instanceof LivingEntity struck)
                || !struck.isAlive()) {
            this.forget();
            return Optional.empty();
        }
        return Optional.of(struck);
    }

    public void forget() {
        this.struckEntityId = NOBODY;
        this.struckAtTick = 0L;
    }
}
