package com.dorosz.dropzone.gametest;

import java.util.UUID;

import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionMode;
import com.dorosz.dropzone.entity.ModEntityTypes;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.ai.goal.FloatGoal;

final class PathfindingTestCompanions {
    private PathfindingTestCompanions() {}

    static CompanionEntity withNoGoalsButFloating(GameTestHelper helper, BlockPos spot) {
        CompanionEntity companion = ModEntityTypes.COMPANION.get().create(helper.getLevel());
        companion.setUUID(UUID.randomUUID());
        companion.setTame(true, false);
        companion.setOwnerUUID(UUID.randomUUID());
        BlockPos start = helper.absolutePos(spot);
        companion.setHomePos(start, helper.getLevel().dimension());
        companion.setHomeRadius(64);
        companion.setMode(CompanionMode.HOME);
        companion.setPos(start.getX() + 0.5D, start.getY(), start.getZ() + 0.5D);
        helper.getLevel().addFreshEntity(companion);
        companion.setOnGround(true);
        companion.goalSelector.removeAllGoals(goal -> !(goal instanceof FloatGoal));
        companion.targetSelector.removeAllGoals(goal -> true);
        return companion;
    }
}
