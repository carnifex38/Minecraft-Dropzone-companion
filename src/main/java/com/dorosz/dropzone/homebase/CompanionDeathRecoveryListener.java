package com.dorosz.dropzone.homebase;

import com.dorosz.dropzone.interaction.InteractionStyles;
import com.dorosz.dropzone.config.DropzoneServerConfig;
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
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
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
        if (diesForGood(event.getSource()) || DropzoneServerConfig.defeatIsPermanent()) {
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
        companion.sparring().forfeit();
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

        CompanionEntity arrivedAtHome = homePos.isPresent() && homeLevel != null
                ? CompanionDimensionTravel.travelTo(companion, homeLevel, homePos.get())
                : null;
        boolean arrivedHome = arrivedAtHome != null;
        CompanionEntity recovered = arrivedHome ? arrivedAtHome : companion;
        Optional<DefeatMilestone> milestone = recovered.incrementDefeatCount();
        ServerPlayer ownerPlayer = recovered.getOwner() instanceof ServerPlayer player ? player : null;

        if (arrivedHome) {
            if (recovered.level() instanceof ServerLevel arrivedLevel) {
                CompanionDimensionTravel.playTeleportEffects(arrivedLevel, recovered.position());
            }
            recovered.setMode(CompanionMode.HOME);
            recovered.recoverAtHomeAfterDefeat();
            if (ownerPlayer != null) {
                ownerPlayer.displayClientMessage(DefeatMessages.defeatedAtHome(recovered.getName()), false);
                milestone.ifPresent(reached -> recovered.speakLine(ownerPlayer, DialogueCategory.EVENT_BARK, reached.triggerKey()));
            }
            recovered.tryBark("event.respawn");
        } else {
            if (ownerPlayer != null) {
                ownerPlayer.displayClientMessage(DefeatMessages.defeatedWithoutHome(recovered.getName()), false);
                ownerPlayer.displayClientMessage(DefeatMessages.homeTip(InteractionStyles.of(ownerPlayer.getUUID())), false);
                milestone.ifPresent(reached -> recovered.speakLine(ownerPlayer, DialogueCategory.EVENT_BARK, reached.triggerKey()));
            }
            CompanionDimensionTravel.playTeleportEffects(serverLevel, recovered.position());
            recovered.goAwayToRecover();
            CompanionRegistry.oweReadyNotice(serverLevel.getServer(), recovered.getUUID());
        }

        if (witnessOwner != null && arrivedHome) {
            for (CompanionEntity witness : findNearbyWitnesses(serverLevel, originalPos, companion, witnessOwner)) {
                witness.tryBark("event.ally_recovered_home", defeatedName);
            }
        }
    }

    public static boolean diesForGood(DamageSource source) {
        return source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && !source.is(DamageTypes.FELL_OUT_OF_WORLD);
    }

    private static final double WITNESS_RANGE = 16.0;

    public static List<CompanionEntity> findNearbyWitnesses(ServerLevel level, BlockPos pos, CompanionEntity defeated, Player owner) {
        AABB area = new AABB(pos).inflate(WITNESS_RANGE);
        return level.getEntitiesOfClass(CompanionEntity.class, area).stream()
                .filter(other -> other != defeated && !other.isAwayRecovering())
                .filter(other -> other.isOwnedBy(owner))
                .toList();
    }

    private static void playRevivalEffects(ServerLevel serverLevel, Vec3 pos) {
        serverLevel.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, pos.x, pos.y + 0.5D, pos.z, 20, 0.4, 0.4, 0.4, 0.05);
        serverLevel.playSound(null, BlockPos.containing(pos), SoundEvents.TOTEM_USE, SoundSource.NEUTRAL, 1.0F, 1.0F);
    }
}
