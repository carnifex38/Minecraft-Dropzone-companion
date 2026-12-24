package com.dorosz.dropzone.ai.combat;

import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.sparring.SparringEngagement;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;

public final class WideSwingTargets {
    private WideSwingTargets() {}

    public static boolean mayCatch(CompanionEntity companion, LivingEntity bystander) {
        if (bystander == companion || !bystander.isAlive() || !bystander.isAttackable() || bystander.isSpectator()) {
            return false;
        }
        if (companion.sparring().isFighting()) {
            return SparringEngagement.areOpponents(companion, bystander);
        }
        if (bystander instanceof Player || bystander instanceof ArmorStand) {
            return false;
        }
        if (bystander instanceof TamableAnimal tamed && tamed.isTame()) {
            return false;
        }
        if (!(bystander instanceof Mob mob) || companion.isAlliedTo(mob) || !companion.canAttack(mob)) {
            return false;
        }
        if (NeutralMobRules.isTargetingUs(mob, companion)) {
            return true;
        }
        return NeutralMobRules.isHostileKind(mob) && NeutralMobRules.mayHunt(mob, companion);
    }
}
