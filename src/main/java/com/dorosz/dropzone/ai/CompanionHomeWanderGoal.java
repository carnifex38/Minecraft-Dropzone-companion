package com.dorosz.dropzone.ai;

import java.util.Optional;

import javax.annotation.Nullable;

import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionMode;

import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.entity.ai.util.RandomPos;
import net.minecraft.world.phys.Vec3;

public class CompanionHomeWanderGoal extends WaterAvoidingRandomStrollGoal {
    private final CompanionEntity companion;

    public CompanionHomeWanderGoal(CompanionEntity companion, double speedModifier) {
        super(companion, speedModifier);
        this.companion = companion;
    }

    @Override
    public boolean canUse() {
        return this.companion.getMode() == CompanionMode.HOME && !hasActiveWorkSiteClaim() && super.canUse();
    }

    @Override
    public boolean canContinueToUse() {
        return this.companion.getMode() == CompanionMode.HOME && !hasActiveWorkSiteClaim() && super.canContinueToUse();
    }

    private boolean hasActiveWorkSiteClaim() {
        return this.companion.getMiningState().activeSitePos() != null
                || this.companion.getWoodCuttingState().activeSitePos() != null
                || this.companion.getFarmingState().activeSitePos() != null;
    }

    @Nullable
    @Override
    protected Vec3 getPosition() {
        Optional<BlockPos> homePos = this.companion.getHomePos();
        if (homePos.isEmpty() || this.companion.getHomeDimension() == null
                || !this.companion.level().dimension().equals(this.companion.getHomeDimension())) {
            return super.getPosition();
        }
        BlockPos home = homePos.get();
        int radius = this.companion.getHomeRadius();
        RandomSource random = this.companion.getRandom();
        return RandomPos.generateRandomPos(this.companion, () -> {
            double angle = random.nextDouble() * Math.PI * 2.0D;
            double distance = Math.sqrt(random.nextDouble()) * radius;
            int dx = (int) Math.round(Math.cos(angle) * distance);
            int dz = (int) Math.round(Math.sin(angle) * distance);
            return LandRandomPos.movePosUpOutOfSolid(this.companion, home.offset(dx, 0, dz));
        });
    }
}
