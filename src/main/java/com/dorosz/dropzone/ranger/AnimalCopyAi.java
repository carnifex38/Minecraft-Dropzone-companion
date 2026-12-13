package com.dorosz.dropzone.ranger;

import java.util.UUID;

import com.dorosz.dropzone.ai.pathfinding.CompanionFenceGateGoal;
import com.dorosz.dropzone.ai.pathfinding.CompanionMoveControl;
import com.dorosz.dropzone.ai.pathfinding.CompanionPathNavigation;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.OcelotAttackGoal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.SitWhenOrderedToGoal;

final class AnimalCopyAi {
    private static final int TETHER_PRIORITY = 0;
    private static final int PASSAGE_PRIORITY = 2;
    private static final int RETALIATE_PRIORITY = 1;
    private static final int ASSIST_PRIORITY = 2;
    private static final int HUNT_PRIORITY = 3;
    private static final int MELEE_PRIORITY = 5;
    private static final int FOLLOW_PRIORITY = 6;
    private static final double MELEE_SPEED = 1.0D;

    private AnimalCopyAi() {}

    static boolean install(Mob copy, UUID companionId) {
        if (!AnimalTagRegistration.walksOnTheGround(copy)) {
            return false;
        }
        copy.navigation = new CompanionPathNavigation(copy, copy.level());
        copy.moveControl = new CompanionMoveControl(copy);
        copy.goalSelector.removeAllGoals(AnimalCopyAi::keepsACopyFromStandingItsGround);
        copy.targetSelector.removeAllGoals(goal -> true);
        copy.goalSelector.addGoal(TETHER_PRIORITY, new AnimalCopyTetherGoal(copy, companionId));
        copy.goalSelector.addGoal(PASSAGE_PRIORITY, new OpenDoorGoal(copy, true));
        copy.goalSelector.addGoal(PASSAGE_PRIORITY, new CompanionFenceGateGoal(copy));
        copy.goalSelector.addGoal(FOLLOW_PRIORITY, new AnimalCopyFollowGoal(copy, companionId));
        if (canFight(copy)) {
            if (copy instanceof PathfinderMob pathfinder && !hasMeleeGoal(copy)) {
                copy.goalSelector.addGoal(MELEE_PRIORITY, new MeleeAttackGoal(pathfinder, MELEE_SPEED, true));
            }
            copy.targetSelector.addGoal(RETALIATE_PRIORITY, new AnimalCopyRetaliateGoal(copy, companionId));
            copy.targetSelector.addGoal(ASSIST_PRIORITY, new AnimalCopyAssistGoal(copy, companionId));
            copy.targetSelector.addGoal(HUNT_PRIORITY, new AnimalCopyHuntGoal(copy, companionId));
        }
        return true;
    }

    static boolean canFight(Mob copy) {
        return copy.getAttributes().hasAttribute(Attributes.ATTACK_DAMAGE);
    }

    private static boolean keepsACopyFromStandingItsGround(Goal goal) {
        return goal instanceof SitWhenOrderedToGoal
                || goal instanceof AvoidEntityGoal
                || goal instanceof PanicGoal && !(goal instanceof TamableAnimal.TamableAnimalPanicGoal);
    }

    private static boolean hasMeleeGoal(Mob copy) {
        return copy.goalSelector.getAvailableGoals().stream()
                .anyMatch(wrapped -> wrapped.getGoal() instanceof MeleeAttackGoal || wrapped.getGoal() instanceof OcelotAttackGoal);
    }
}
