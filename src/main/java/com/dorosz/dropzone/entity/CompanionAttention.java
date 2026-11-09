package com.dorosz.dropzone.entity;

import javax.annotation.Nullable;

import com.dorosz.dropzone.inventory.CompanionMenu;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;

public final class CompanionAttention {
    public static final double OPTIONS_SCREEN_RANGE = 8.0D;

    private static final double OPEN_REQUEST_REACH_MARGIN = 4.0D;

    private final CompanionEntity companion;
    private boolean optionsScreenOpen;
    private long glanceUntilTick = -1L;
    @Nullable
    private AbstractContainerMenu backpackMenu;

    public CompanionAttention(CompanionEntity companion) {
        this.companion = companion;
    }

    public static void onOptionsScreenPresence(ServerPlayer sender, int entityId, boolean open) {
        if (sender.level().getEntity(entityId) instanceof CompanionEntity companion && companion.isOwnedBy(sender)) {
            companion.attention().setOptionsScreenOpen(open && sender.canInteractWithEntity(companion, OPEN_REQUEST_REACH_MARGIN));
        }
    }

    public void setOptionsScreenOpen(boolean open) {
        this.optionsScreenOpen = open;
    }

    public void watchBackpackMenu(AbstractContainerMenu menu) {
        this.backpackMenu = menu;
    }

    public void glanceAtOwner(long untilTick) {
        this.glanceUntilTick = untilTick;
    }

    @Nullable
    public ServerPlayer lookTarget() {
        ServerPlayer viewer = this.viewer();
        return viewer != null ? viewer : this.glanceTarget();
    }

    @Nullable
    private ServerPlayer glanceTarget() {
        if (this.companion.level().getGameTime() >= this.glanceUntilTick) {
            return null;
        }
        if (!(this.companion.getOwner() instanceof ServerPlayer owner) || !owner.isAlive() || owner.level() != this.companion.level()) {
            return null;
        }
        return owner;
    }

    @Nullable
    public ServerPlayer viewer() {
        if (!(this.companion.getOwner() instanceof ServerPlayer owner) || !owner.isAlive() || owner.level() != this.companion.level()) {
            this.optionsScreenOpen = false;
            this.backpackMenu = null;
            return null;
        }
        if (owner.containerMenu instanceof CompanionMenu menu && menu.getCompanion() == this.companion) {
            return owner;
        }
        if (this.backpackMenu != null) {
            if (owner.containerMenu == this.backpackMenu) {
                return owner;
            }
            this.backpackMenu = null;
        }
        if (this.optionsScreenOpen) {
            if (owner.distanceToSqr(this.companion) <= OPTIONS_SCREEN_RANGE * OPTIONS_SCREEN_RANGE) {
                return owner;
            }
            this.optionsScreenOpen = false;
        }
        return null;
    }
}
