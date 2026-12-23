package com.dorosz.dropzone.entity;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

import com.dorosz.dropzone.network.CompanionWeaponSwingPayload;

import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.network.PacketDistributor;

public final class CompanionWeaponSwings {
    private static final List<Consumer<CompanionWeaponSwingPayload>> listeners = new CopyOnWriteArrayList<>();

    private CompanionWeaponSwings() {}

    public static Runnable listen(Consumer<CompanionWeaponSwingPayload> listener) {
        listeners.add(listener);
        return () -> listeners.remove(listener);
    }

    public static void announce(LivingEntity attacker, String animationId, int windUpTicks, float swingTicks, float windUpShare) {
        if (attacker.level().isClientSide()) {
            return;
        }
        CompanionWeaponSwingPayload payload = new CompanionWeaponSwingPayload(attacker.getId(), animationId, windUpTicks, swingTicks, windUpShare);
        listeners.forEach(listener -> listener.accept(payload));
        PacketDistributor.sendToPlayersTrackingEntity(attacker, payload);
    }
}
