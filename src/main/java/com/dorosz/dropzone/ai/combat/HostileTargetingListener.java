package com.dorosz.dropzone.ai.combat;

import com.dorosz.dropzone.Dropzone;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.monster.Enemy;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

@EventBusSubscriber(modid = Dropzone.MODID)
public final class HostileTargetingListener {
    private static final int TARGET_PRIORITY = 50;

    private HostileTargetingListener() {}

    @SubscribeEvent
    static void onEntityJoinLevel(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide()) {
            return;
        }
        if (!(event.getEntity() instanceof Mob mob) || !(mob instanceof Enemy) || mob instanceof NeutralMob) {
            return;
        }
        boolean alreadyTargetsCompanions = mob.targetSelector.getAvailableGoals().stream()
                .anyMatch(goal -> goal.getGoal() instanceof TargetCompanionGoal);
        if (!alreadyTargetsCompanions) {
            mob.targetSelector.addGoal(TARGET_PRIORITY, new TargetCompanionGoal(mob));
        }
    }
}
