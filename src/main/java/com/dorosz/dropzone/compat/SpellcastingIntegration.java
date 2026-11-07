package com.dorosz.dropzone.compat;

import net.minecraft.world.entity.LivingEntity;

public interface SpellcastingIntegration {

    enum Role {
        ATTACK,
        HEAL
    }

    enum Readiness {
        NO_SPELLS,
        WAITING,
        READY
    }

    SpellcastingIntegration NONE = new SpellcastingIntegration() {};

    default void tick(LivingEntity caster) {}

    default boolean canCast(LivingEntity caster, Role role, LivingEntity target) {
        return false;
    }

    default boolean begin(LivingEntity caster, Role role, LivingEntity target) {
        return false;
    }

    default Readiness readiness(LivingEntity caster, Role role) {
        return Readiness.NO_SPELLS;
    }

    default int ticksUntilReady(LivingEntity caster, Role role) {
        return Integer.MAX_VALUE;
    }

    default boolean isCasting(LivingEntity caster) {
        return false;
    }

    default boolean holdsStill(LivingEntity caster) {
        return false;
    }

    default void cancel(LivingEntity caster) {}

    default float manaFraction(LivingEntity caster) {
        return 0.0F;
    }
}
