package com.dorosz.dropzone.gametest;

import com.dorosz.dropzone.entity.CompanionEntity;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

final class CompanionHitRecord {
    private final Map<Entity, List<Float>> amounts = new HashMap<>();
    private final Map<Entity, List<Long>> gameTimes = new HashMap<>();
    private final Consumer<LivingIncomingDamageEvent> listener;

    CompanionHitRecord(CompanionEntity attacker) {
        this.listener = event -> {
            if (event.getSource().getEntity() == attacker) {
                this.amounts.computeIfAbsent(event.getEntity(), entity -> new ArrayList<>()).add(event.getAmount());
                this.gameTimes.computeIfAbsent(event.getEntity(), entity -> new ArrayList<>()).add(attacker.level().getGameTime());
            }
        };
        NeoForge.EVENT_BUS.addListener(LivingIncomingDamageEvent.class, this.listener);
    }

    List<Float> on(Entity victim) {
        return this.amounts.getOrDefault(victim, List.of());
    }

    List<Long> timesOn(Entity victim) {
        return this.gameTimes.getOrDefault(victim, List.of());
    }

    void stop() {
        NeoForge.EVENT_BUS.unregister(this.listener);
    }
}
