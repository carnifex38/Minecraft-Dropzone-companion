package com.dorosz.dropzone.growth.listener;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.growth.CombatXpSharing;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerXpEvent;

@EventBusSubscriber(modid = Dropzone.MODID)
public final class GrowthXpListener {
    private GrowthXpListener() {}

    @SubscribeEvent
    static void onOrbPickup(PlayerXpEvent.PickupXp event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            CombatXpSharing.shareOrb(player, event.getOrb().getValue());
        }
    }
}
