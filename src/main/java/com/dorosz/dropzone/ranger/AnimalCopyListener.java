package com.dorosz.dropzone.ranger;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingExperienceDropEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

@EventBusSubscriber(modid = Dropzone.MODID)
public final class AnimalCopyListener {
    private AnimalCopyListener() {}

    @SubscribeEvent
    static void onJoin(EntityJoinLevelEvent event) {
        if (event.loadedFromDisk() && !event.getLevel().isClientSide() && AnimalCopyKeeper.isCopy(event.getEntity())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof Mob mob && AnimalCopyKeeper.isCopy(mob)) {
            AnimalCopyKeeper.onCopyFell(mob);
        }
    }

    @SubscribeEvent
    static void onDrops(LivingDropsEvent event) {
        if (AnimalCopyKeeper.isCopy(event.getEntity())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void onExperience(LivingExperienceDropEvent event) {
        if (AnimalCopyKeeper.isCopy(event.getEntity())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (AnimalCopyKeeper.isCopy(event.getEntity()) && isFromItsOwnSide(event.getEntity(), event.getSource())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void onInteract(PlayerInteractEvent.EntityInteract event) {
        if (AnimalCopyKeeper.isCopy(event.getTarget())) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.FAIL);
        }
    }

    private static boolean isFromItsOwnSide(Entity copy, DamageSource source) {
        Entity attacker = source.getEntity();
        if (attacker == null || !(copy.level() instanceof ServerLevel level)) {
            return false;
        }
        return AnimalCopyKeeper.companionIdOf(copy).map(companionId -> {
            if (attacker.getUUID().equals(companionId)) {
                return true;
            }
            return attacker instanceof Player player
                    && level.getEntity(companionId) instanceof CompanionEntity companion
                    && player.getUUID().equals(companion.getOwnerUUID());
        }).orElse(false);
    }
}
