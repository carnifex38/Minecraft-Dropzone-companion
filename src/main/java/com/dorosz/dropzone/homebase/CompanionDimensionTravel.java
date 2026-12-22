package com.dorosz.dropzone.homebase;

import java.util.Optional;

import javax.annotation.Nullable;

import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionSleep;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.Vec3;

public final class CompanionDimensionTravel {
    private CompanionDimensionTravel() {}

    @Nullable
    public static CompanionEntity travelTo(CompanionEntity companion, ServerLevel destinationLevel, BlockPos nearPos) {
        Optional<HomePositioning.StandingSpot> standingSpot = HomePositioning.resolveSafeStandingSpot(destinationLevel, companion, nearPos);
        if (standingSpot.isEmpty()) {
            return null;
        }
        Vec3 position = standingSpot.get().position();

        companion.wakeUp(CompanionSleep.WakeCause.TRAVEL);

        if (companion.level().dimension().equals(destinationLevel.dimension())) {
            Vec3 from = companion.position();
            companion.teleportTo(position.x, position.y, position.z);
            companion.reintroduceToClientsAfterMovingFrom(from);
            return companion;
        }

        DimensionTransition transition = new DimensionTransition(
                destinationLevel,
                position,
                Vec3.ZERO,
                companion.getYRot(),
                companion.getXRot(),
                DimensionTransition.DO_NOTHING
        );
        Entity arrived = companion.changeDimension(transition);
        return arrived instanceof CompanionEntity companionArrived ? companionArrived : null;
    }

    public static void playTeleportEffects(ServerLevel level, Vec3 pos) {
        level.sendParticles(ParticleTypes.POOF, pos.x, pos.y + 0.5D, pos.z, 12, 0.3, 0.3, 0.3, 0.02);
        level.playSound(null, BlockPos.containing(pos), SoundEvents.ENDERMAN_TELEPORT, SoundSource.NEUTRAL, 1.0F, 1.0F);
    }
}
