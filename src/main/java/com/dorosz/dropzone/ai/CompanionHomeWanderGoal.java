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

    /**
     * This goal outranks {@code CompanionJobGoal} in priority (9 vs. 10), and both only ever run in
     * Home mode, so without this check a companion mid-dig on a claimed Tunnel would get yanked away
     * to wander at random the moment this goal's own inherited cooldown fired - confirmed by real
     * play as the cause of a companion visibly walking off mid-tunnel with no warning or break
     * involved (breaks were off). A claimed site is the one piece of job state genuinely costly to
     * interrupt repeatedly: each interruption clears the in-flight target and restarts its approach
     * timer from zero, and enough of them in a row against an already-awkward approach can burn
     * through all three attempts {@code FailedTargetTracker} allows before marking a position
     * permanently failed - so idle wandering needs to stay off entirely while a claim is held, not
     * just avoid canceling it once started.
     */
    private boolean hasActiveWorkSiteClaim() {
        return this.companion.getMiningState().activeSitePos() != null;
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
