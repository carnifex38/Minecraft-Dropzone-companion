package com.dorosz.dropzone.compat.bettercombat;

import com.dorosz.dropzone.entity.CompanionEntity;

import net.bettercombat.logic.TargetHelper;
import net.minecraft.world.entity.Entity;

public final class BetterCombatCompanionRelations {
    public static final String MATCHER_NAME = "dropzone_companions";

    private static final TargetHelper.TeamRelation HIT_ONLY_WHEN_AIMED_AT = new TargetHelper.TeamRelation(true, true);

    private static volatile boolean registered;

    private BetterCombatCompanionRelations() {}

    public static void register() {
        if (registered) {
            return;
        }
        TargetHelper.registerTeamMatcher(MATCHER_NAME, BetterCombatCompanionRelations::relationBetween);
        registered = true;
    }

    public static boolean isRegistered() {
        return registered;
    }

    public static TargetHelper.TeamRelation relationBetween(Entity attacker, Entity target) {
        return target instanceof CompanionEntity ? HIT_ONLY_WHEN_AIMED_AT : null;
    }
}
