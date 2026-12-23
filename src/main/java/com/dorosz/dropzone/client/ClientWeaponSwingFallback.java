package com.dorosz.dropzone.client;

import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.network.CompanionWeaponSwingPayload;

import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;

public final class ClientWeaponSwingFallback {
    private ClientWeaponSwingFallback() {}

    public static void handle(CompanionWeaponSwingPayload payload) {
        if (Minecraft.getInstance().level == null) {
            return;
        }
        if (Minecraft.getInstance().level.getEntity(payload.entityId()) instanceof CompanionEntity companion) {
            swingTheVanillaWay(companion);
        }
    }

    public static void swingTheVanillaWay(CompanionEntity companion) {
        companion.swing(InteractionHand.MAIN_HAND);
    }
}
