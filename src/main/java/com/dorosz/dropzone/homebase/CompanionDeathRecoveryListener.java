package com.dorosz.dropzone.homebase;

import java.util.List;
import java.util.Optional;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.chat.DialogueCategory;
import com.dorosz.dropzone.entity.CompanionConversation;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionMode;
import com.dorosz.dropzone.social.DefeatMilestone;
import com.dorosz.dropzone.social.conversation.AdventureEvent;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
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

        BlockPos originalPos = companion.blockPosition();
        String defeatedName = companion.getName().getString();
        Player witnessOwner = companion.getOwner() instanceof Player player ? player : null;

        event.setCanceled(true);
        if (witnessOwner != null) {
            CompanionConversation.recordAdventure(
                    serverLevel, witnessOwner.getUUID(), AdventureEvent.Kind.FALL, CompanionConversation.PRIORITY_FALL,
                    defeatedName, Optional.of(companion.getUUID()), originalPos);
        }
        companion.setHealth(companion.getMaxHealth());
        companion.deathTime = 0;
        companion.hurtTime = 0;
        companion.hurtDuration = 0;
        companion.setDeltaMovement(Vec3.ZERO);
        companion.resetFallDistance();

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
                    CompanionDimensionTravel.playTeleportEffects(arrivedLevel, recovered.position());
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
                recovered.speakLine(ownerPlayer, DialogueCategory.EVENT_BARK, milestone.get().triggerKey());
            }
        }
        recovered.tryBark("event.respawn");

        if (witnessOwner != null) {
            String triggerKey = arrivedHome ? "event.ally_recovered_home" : "event.ally_recovered_field";
            for (CompanionEntity witness : findNearbyWitnesses(serverLevel, originalPos, companion, witnessOwner)) {
                witness.tryBark(triggerKey, defeatedName);
            }
        }
    }

    private static final double WITNESS_RANGE = 16.0;

    public static List<CompanionEntity> findNearbyWitnesses(ServerLevel level, BlockPos pos, CompanionEntity defeated, Player owner) {
        AABB area = new AABB(pos).inflate(WITNESS_RANGE);
        return level.getEntitiesOfClass(CompanionEntity.class, area).stream()
                .filter(other -> other != defeated)
                .filter(other -> other.isOwnedBy(owner))
                .toList();
    }

    private static void playRevivalEffects(ServerLevel serverLevel, Vec3 pos) {
        serverLevel.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, pos.x, pos.y + 0.5D, pos.z, 20, 0.4, 0.4, 0.4, 0.05);
        serverLevel.playSound(null, BlockPos.containing(pos), SoundEvents.TOTEM_USE, SoundSource.NEUTRAL, 1.0F, 1.0F);
    }
}
