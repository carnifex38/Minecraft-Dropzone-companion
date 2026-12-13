package com.dorosz.dropzone.ranger;

import com.dorosz.dropzone.entity.CombatStance;
import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.player.Player;

final class AnimalCopyRules {
    static final double HUNT_RANGE = 16.0D;

    private AnimalCopyRules() {}

    static boolean mayFight(CompanionEntity companion) {
        return companion.getStance() != CombatStance.PASSIVE;
    }

    static boolean mayHunt(CompanionEntity companion) {
        return companion.getStance() == CombatStance.AGGRESSIVE;
    }

    static boolean withinLeash(Mob copy, CompanionEntity companion) {
        return copy.distanceToSqr(companion) <= AnimalCopyFollowGoal.TELEPORT_DISTANCE * AnimalCopyFollowGoal.TELEPORT_DISTANCE;
    }

    static boolean mayAttack(Mob copy, CompanionEntity companion, LivingEntity target) {
        return target != null
                && target.isAlive()
                && target != copy
                && target != companion
                && !AnimalCopyKeeper.isCopy(target)
                && !(target instanceof Player player && player.getUUID().equals(companion.getOwnerUUID()))
                && copy.canAttack(target);
    }

    static boolean mayChooseItself(Mob copy, CompanionEntity companion, LivingEntity target) {
        return mayAttack(copy, companion, target)
                && companion.wantsToAttack(target, companion)
                && !(target instanceof NeutralMob neutral && !neutral.isAngry());
    }
}
