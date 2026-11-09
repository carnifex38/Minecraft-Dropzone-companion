package com.dorosz.dropzone.ai;

import com.dorosz.dropzone.entity.CompanionEntity;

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
        ServerPlayer viewer = this.companion.attention().lookTarget();
        if (viewer == null) {
            return false;
        }
        this.lookAt = viewer;
        return true;
    }
}
