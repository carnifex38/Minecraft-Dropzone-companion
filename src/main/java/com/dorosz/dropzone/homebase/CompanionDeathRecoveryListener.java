package com.dorosz.dropzone.homebase;

import java.util.Optional;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionMode;
import com.dorosz.dropzone.social.DefeatMilestone;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

@EventBusSubscriber(modid = Dropzone.MODID)
public final class CompanionDeathRecoveryListener {
    private CompanionDeathRecoveryListener() {}

    @SubscribeEvent
    static void onLivingDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof CompanionEntity companion)) {
            return;
        }
        if (!companion.isTame()) {

            return;
        }
        if (!(companion.level() instanceof ServerLevel serverLevel)) {

            return;
        }
        if (event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            PendingAssignmentLifecycle.cancelForCompanion(
                    serverLevel.getServer(),
                    companion.getUUID(),
                    Component.translatable("dropzone.message.assignment_canceled", Component.translatable("dropzone.reason.companion_died"))
            );
            return;
        }

        event.setCanceled(true);
        companion.setHealth(companion.getMaxHealth());

        companion.setTarget(null);
        companion.setLastHurtByMob(null);

        playRevivalEffects(serverLevel, companion.position());

        Optional<BlockPos> homePos = companion.getHomePos();
        ResourceKey<Level> homeDimension = companion.getHomeDimension();
        ServerLevel homeLevel = homeDimension != null ? serverLevel.getServer().getLevel(homeDimension) : null;

        CompanionEntity recovered = companion;
        boolean arrivedHome = false;
        if (homePos.isPresent() && homeLevel != null) {
            CompanionEntity arrived = CompanionDimensionTravel.travelTo(companion, homeLevel, homePos.get());
            if (arrived != null) {
                recovered = arrived;
                arrivedHome = true;
                if (recovered.level() instanceof ServerLevel arrivedLevel) {
                    playArrivalEffects(arrivedLevel, recovered.position());
                }
                recovered.setMode(CompanionMode.HOME);
            }
        }

        Optional<DefeatMilestone> milestone = recovered.incrementDefeatCount();

        if (recovered.getOwner() instanceof ServerPlayer ownerPlayer) {
            ownerPlayer.displayClientMessage(Component.translatable(arrivedHome
                    ? "dropzone.message.recovered_home"
                    : "dropzone.message.recovered_field"), false);
            if (milestone.isPresent()) {
                recovered.speakLine(ownerPlayer, milestone.get().triggerKey());
            }
        }
        recovered.tryBark("event.respawn");
    }

    private static void playRevivalEffects(ServerLevel serverLevel, Vec3 pos) {
        serverLevel.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, pos.x, pos.y + 0.5D, pos.z, 20, 0.4, 0.4, 0.4, 0.05);
        serverLevel.playSound(null, BlockPos.containing(pos), SoundEvents.TOTEM_USE, SoundSource.NEUTRAL, 1.0F, 1.0F);
    }

    private static void playArrivalEffects(ServerLevel serverLevel, Vec3 pos) {
        serverLevel.sendParticles(ParticleTypes.POOF, pos.x, pos.y + 0.5D, pos.z, 12, 0.3, 0.3, 0.3, 0.02);
        serverLevel.playSound(null, BlockPos.containing(pos), SoundEvents.ENDERMAN_TELEPORT, SoundSource.NEUTRAL, 1.0F, 1.0F);
    }
}
