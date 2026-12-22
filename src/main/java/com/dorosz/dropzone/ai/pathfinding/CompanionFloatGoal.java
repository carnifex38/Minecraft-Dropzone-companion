package com.dorosz.dropzone.ai.pathfinding;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.FloatGoal;

public class CompanionFloatGoal extends FloatGoal {
    private final Mob mob;

    public CompanionFloatGoal(Mob mob) {
        super(mob);
        this.mob = mob;
    }

    @Override
    public boolean canUse() {
        if (this.mob.getNavigation() instanceof CompanionPathNavigation navigation && navigation.isDivingAlongItsPath()) {
            return false;
        }
        return super.canUse();
    }
}
