package com.dorosz.dropzone.ai.combat;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

@EventBusSubscriber(modid = Dropzone.MODID)
public final class OwnerStrikeListener {
    public static final double HEARD_WITHIN_BLOCKS = 48.0D;

    private OwnerStrikeListener() {}

    @SubscribeEvent
    static void onLivingDamagePost(LivingDamageEvent.Post event) {
        LivingEntity struck = event.getEntity();
        if (!BodyParts.isMadeOfParts(struck)
                || !(struck.level() instanceof ServerLevel level)
                || !(event.getSource().getEntity() instanceof ServerPlayer owner)
                || OwnerCredit.wasStruckByACompanion(event.getSource().getDirectEntity())) {
            return;
        }
        tellCompanionsOf(owner, level, struck);
    }

    public static void tellCompanionsOf(ServerPlayer owner, ServerLevel level, LivingEntity struck) {
        for (CompanionEntity companion : level.getEntitiesOfClass(
                CompanionEntity.class, owner.getBoundingBox().inflate(HEARD_WITHIN_BLOCKS), candidate -> candidate.isOwnedBy(owner))) {
            companion.ownerStrikes().remember(struck, level.getGameTime());
        }
    }
}
