package com.dorosz.dropzone.sparring;

import java.util.Optional;
import java.util.UUID;

import javax.annotation.Nullable;

import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.Event;

public class SparringYieldEvent extends Event {
    public enum Cause {
        KNOCKED_DOWN,
        LEFT_THE_MATCH
    }

    private final ServerLevel level;
    private final BlockPos bell;
    private final UUID fighterId;
    private final UUID ownerId;
    private final int side;
    private final Cause cause;
    private final int matchTicks;
    @Nullable
    private final CompanionEntity fighter;
    @Nullable
    private final LivingEntity broughtDownBy;

    public SparringYieldEvent(
            ServerLevel level,
            BlockPos bell,
            UUID fighterId,
            UUID ownerId,
            int side,
            Cause cause,
            int matchTicks,
            @Nullable CompanionEntity fighter,
            @Nullable LivingEntity broughtDownBy) {
        this.level = level;
        this.bell = bell;
        this.fighterId = fighterId;
        this.ownerId = ownerId;
        this.side = side;
        this.cause = cause;
        this.matchTicks = matchTicks;
        this.fighter = fighter;
        this.broughtDownBy = broughtDownBy;
    }

    public ServerLevel level() {
        return this.level;
    }

    public BlockPos bell() {
        return this.bell;
    }

    public UUID fighterId() {
        return this.fighterId;
    }

    public UUID ownerId() {
        return this.ownerId;
    }

    public int side() {
        return this.side;
    }

    public Cause cause() {
        return this.cause;
    }

    public int matchTicks() {
        return this.matchTicks;
    }

    public Optional<CompanionEntity> fighter() {
        return Optional.ofNullable(this.fighter);
    }

    public Optional<LivingEntity> broughtDownBy() {
        return Optional.ofNullable(this.broughtDownBy);
    }
}
