package com.dorosz.dropzone.ai;

import java.util.EnumSet;
import java.util.Optional;

import com.dorosz.dropzone.DebugSettings;
import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionMode;
import com.dorosz.dropzone.homebase.HomePositioning;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public class CompanionDismissalGoal extends Goal {

    private static final int WALK_AWAY_SEARCH_RADIUS = 20;
    private static final int WALK_AWAY_SEARCH_VERTICAL = 8;

    private static final int MAX_DESTINATION_ATTEMPTS = 5;

    private static final int MAX_WALK_START_ATTEMPTS = 20;
    private static final double WALK_SPEED_MODIFIER = 1.0D;

    private static final double VANISH_DISTANCE = 24.0D;
    private static final double VANISH_DISTANCE_SQR = VANISH_DISTANCE * VANISH_DISTANCE;

    private final CompanionEntity companion;

    private boolean walkMoveSucceeded;
    private boolean walkAbandoned;
    private int walkAttemptTicks;
    private boolean dismissalComplete;

    public CompanionDismissalGoal(CompanionEntity companion) {
        this.companion = companion;
        this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        return this.companion.isDismissalRequested()
                && this.companion.getHomePos().isPresent()
                && this.companion.getOwner() != null;
    }

    @Override
    public boolean canContinueToUse() {
        return !this.dismissalComplete;
    }

    @Override
    public void start() {
        this.companion.consumeDismissalRequest();
        this.walkMoveSucceeded = false;
        this.walkAbandoned = false;
        this.walkAttemptTicks = 0;
        this.dismissalComplete = false;
        this.attemptWalkAway();
    }

    private void attemptWalkAway() {
        LivingEntity owner = this.companion.getOwner();
        if (owner == null) {
            this.walkAbandoned = true;
            this.vanishAndTeleport();
            return;
        }

        Vec3 destination = null;
        for (int attempt = 0; attempt < MAX_DESTINATION_ATTEMPTS && destination == null; attempt++) {
            destination = DefaultRandomPos.getPosAway(this.companion, WALK_AWAY_SEARCH_RADIUS, WALK_AWAY_SEARCH_VERTICAL, owner.position());
        }
        if (destination == null) {

            this.walkAbandoned = true;
            if (DebugSettings.isCombatDebugEnabled()) {
                Dropzone.LOGGER.info("[dropzone] dismissal attemptWalkAway: no valid destination found - Instant Recall");
            }
            this.vanishAndTeleport();
            return;
        }

        boolean moveStarted = this.companion.getNavigation().moveTo(destination.x, destination.y, destination.z, WALK_SPEED_MODIFIER);
        if (moveStarted) {
            this.walkMoveSucceeded = true;
        } else {
            this.walkAttemptTicks++;
            if (this.walkAttemptTicks >= MAX_WALK_START_ATTEMPTS) {
                this.walkAbandoned = true;
                if (DebugSettings.isCombatDebugEnabled()) {
                    Dropzone.LOGGER.info("[dropzone] dismissal attemptWalkAway: walk never started after {} attempts - Instant Recall", MAX_WALK_START_ATTEMPTS);
                }
                this.vanishAndTeleport();
            }
        }
    }

    @Override
    public void tick() {
        if (this.dismissalComplete) {
            return;
        }
        if (!this.walkMoveSucceeded) {
            if (!this.walkAbandoned) {
                this.attemptWalkAway();
            }
            return;
        }

        LivingEntity owner = this.companion.getOwner();
        if (owner == null) {
            this.vanishAndTeleport();
            return;
        }

        boolean losBroken = !this.companion.getSensing().hasLineOfSight(owner);
        boolean farEnough = this.companion.distanceToSqr(owner) >= VANISH_DISTANCE_SQR;
        if (losBroken || farEnough) {
            this.vanishAndTeleport();
            return;
        }

        if (this.companion.getNavigation().isDone()) {

            this.walkMoveSucceeded = false;
            this.attemptWalkAway();
        }
    }

    @Override
    public void stop() {
        this.companion.getNavigation().stop();
    }

    private void vanishAndTeleport() {
        Optional<BlockPos> homePos = this.companion.getHomePos();
        ResourceKey<Level> homeDimension = this.companion.getHomeDimension();
        if (homePos.isPresent() && homeDimension != null && homeDimension.equals(this.companion.level().dimension())) {
            Optional<BlockPos> safeHome = HomePositioning.resolveSafeStandingPos(this.companion.level(), this.companion, homePos.get());
            if (safeHome.isPresent()) {
                this.playVanishEffects(this.companion.position());
                BlockPos pos = safeHome.get();
                this.companion.teleportTo(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D);
                this.playVanishEffects(this.companion.position());
                this.companion.setMode(CompanionMode.HOME);
            } else if (this.companion.getOwner() instanceof ServerPlayer owner) {
                owner.displayClientMessage(Component.literal("Home is blocked. Clear a safe standing space and try again."), false);
            }
        } else if (DebugSettings.isCombatDebugEnabled()) {
            Dropzone.LOGGER.info(
                    "[dropzone] dismissal vanishAndTeleport: skipping teleport - HomePos dimension={} does not match current dimension={} (cross-dimension homes not yet supported)",
                    homeDimension, this.companion.level().dimension()
            );
        }

        this.dismissalComplete = true;
        this.companion.getNavigation().stop();
    }

    private void playVanishEffects(Vec3 pos) {
        if (this.companion.level() instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(ParticleTypes.POOF, pos.x, pos.y + 0.5D, pos.z, 12, 0.3, 0.3, 0.3, 0.02);
        }
        this.companion.level().playSound(null, BlockPos.containing(pos), SoundEvents.ENDERMAN_TELEPORT, SoundSource.NEUTRAL, 1.0F, 1.0F);
    }
}
