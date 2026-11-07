package com.dorosz.dropzone.entity;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

import com.dorosz.dropzone.network.CompanionSpellAnimationPayload;

import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.network.PacketDistributor;

public final class CompanionSpellAnimations {
    private static final List<Consumer<CompanionSpellAnimationPayload>> listeners = new CopyOnWriteArrayList<>();

    private CompanionSpellAnimations() {}

    public static Runnable listen(Consumer<CompanionSpellAnimationPayload> listener) {
        listeners.add(listener);
        return () -> listeners.remove(listener);
    }

    public static void announce(LivingEntity caster, String spellId, CompanionSpellAnimationPayload.Phase phase) {
        if (caster.level().isClientSide()) {
            return;
        }
        CompanionSpellAnimationPayload payload = new CompanionSpellAnimationPayload(caster.getId(), spellId, phase);
        listeners.forEach(listener -> listener.accept(payload));
        PacketDistributor.sendToPlayersTrackingEntity(caster, payload);
    }
}
