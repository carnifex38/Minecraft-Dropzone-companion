package com.dorosz.dropzone.compat;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

public interface CombatIntegration {

    enum AttackStart {
        NOT_HANDLED,
        SCHEDULED,
        BUSY
    }

    CombatIntegration NONE = new CombatIntegration() {};

    default boolean isPresent() {
        return false;
    }

    default boolean guardsWithShield() {
        return false;
    }

    default boolean raisesTheShieldItself() {
        return false;
    }

    default boolean offersDodgeAndGuardStyles() {
        return false;
    }

    default boolean writesHitDamageIntoBaseAttackDamage() {
        return false;
    }

    default boolean restartsAttackPaceOnDeliveredHits() {
        return true;
    }

    default boolean hitsEveryTargetOfItsSwings() {
        return false;
    }

    default boolean animatedAttacksAvailable() {
        return false;
    }

    default AttackStart beginAnimatedAttack(Mob attacker, Entity target) {
        return AttackStart.NOT_HANDLED;
    }

    default String describeLastAnimatedAttack(Mob attacker) {
        return "";
    }

    default int animatedSwingCount(Mob attacker) {
        return 0;
    }

    default boolean isDeliveringAnimatedHit() {
        return false;
    }

    default boolean isWindingUp(Mob attacker) {
        return false;
    }

    default boolean suspendsAiForSwing(Mob attacker) {
        return false;
    }

    default float damageMultiplierAgainst(LivingEntity target) {
        return 1.0F;
    }

    default double meleeReach(Mob attacker) {
        return 0.0D;
    }

    default double distanceAnimatedAttacksMayStartFrom(Mob attacker) {
        return 0.0D;
    }

    default boolean isHeldByItsAnimatedAttack(Mob attacker) {
        return false;
    }

    default void onParry(Mob defender, LivingEntity attacker) {
    }
}
