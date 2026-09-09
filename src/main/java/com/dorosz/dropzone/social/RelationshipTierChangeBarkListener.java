package com.dorosz.dropzone.social;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.chat.DialogueCategory;
import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

@EventBusSubscriber(modid = Dropzone.MODID)
public final class RelationshipTierChangeBarkListener {
    private RelationshipTierChangeBarkListener() {}

    @SubscribeEvent
    static void onRelationshipTierChange(RelationshipTierChangeEvent event) {
        CompanionEntity companion = event.companion();
        if (!(companion.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        ServerPlayer player = serverLevel.getServer().getPlayerList().getPlayer(event.playerId());
        if (player == null) {
            return;
        }
        companion.speakLine(player, DialogueCategory.EVENT_BARK, triggerKeyFor(event.oldTier(), event.newTier()));
    }

    public static String triggerKeyFor(RelationshipTier oldTier, RelationshipTier newTier) {
        return newTier.ordinal() > oldTier.ordinal() ? "event.relationship_tier_up" : "event.relationship_tier_down";
    }
}
