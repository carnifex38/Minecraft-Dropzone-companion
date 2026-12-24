package com.dorosz.dropzone.sparring;

import javax.annotation.Nullable;

import com.dorosz.dropzone.ai.combat.NeutralMobRules;
import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.world.entity.Entity;

public final class SparringEngagement {
    private SparringEngagement() {}

    @Nullable
    public static SparringRole roleOf(@Nullable Entity entity) {
        return entity instanceof CompanionEntity companion ? companion.sparring().role() : null;
    }

    public static boolean isFighting(@Nullable Entity entity) {
        return SparringRole.isFighting(roleOf(entity));
    }

    public static boolean areOpponents(@Nullable Entity first, @Nullable Entity second) {
        return SparringRole.areOpponents(roleOf(first), roleOf(second));
    }

    public static boolean mayShelter(@Nullable Entity helper, @Nullable Entity sheltered) {
        return SparringRole.mayShelter(roleOf(helper), roleOf(sheltered));
    }

    public static boolean mayTarget(CompanionEntity attacker, @Nullable Entity target) {
        return SparringRole.mayTarget(attacker.sparring().role(), roleOf(target));
    }

    public static boolean mayStrike(CompanionEntity attacker, @Nullable Entity victim) {
        return SparringRole.judge(attacker.sparring().role(), roleOf(victim), SparringRole.AttackerKind.ANYONE_ELSE) != SparringRole.Blow.REFUSED;
    }

    public static SparringRole.Blow judge(@Nullable Entity attacker, Entity victim) {
        return SparringRole.judge(roleOf(attacker), roleOf(victim), kindOf(attacker));
    }

    private static SparringRole.AttackerKind kindOf(@Nullable Entity attacker) {
        if (attacker == null) {
            return SparringRole.AttackerKind.NOTHING_ALIVE;
        }
        return NeutralMobRules.isHostileKind(attacker) ? SparringRole.AttackerKind.HOSTILE_CREATURE : SparringRole.AttackerKind.ANYONE_ELSE;
    }
}
