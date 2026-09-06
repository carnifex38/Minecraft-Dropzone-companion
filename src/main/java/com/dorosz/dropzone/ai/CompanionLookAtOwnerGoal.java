package com.dorosz.dropzone.ai;

import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.inventory.CompanionMenu;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.player.Player;

public class CompanionLookAtOwnerGoal extends LookAtPlayerGoal {
    private final CompanionEntity companion;

    public CompanionLookAtOwnerGoal(CompanionEntity companion) {
        super(companion, Player.class, 8.0F);
        this.companion = companion;
    }

    @Override
    public boolean canUse() {
        if (this.companion.getOwner() instanceof ServerPlayer owner
                && owner.containerMenu instanceof CompanionMenu menu
                && menu.getCompanion() == this.companion) {
            this.lookAt = owner;
            return true;
        }
        return false;
    }
}
