package com.dorosz.dropzone.compat;

import java.util.List;

import javax.annotation.Nullable;

import com.dorosz.dropzone.entity.CombatProfile;

import net.minecraft.world.entity.LivingEntity;

public interface SpellcastingIntegration {

    enum Role {
        ATTACK,
        HEAL,
        BUFF
    }

    enum Readiness {
        NO_SPELLS,
        WAITING,
        READY
    }

    record SpellEntry(String spellId, Role role, int level) {}

    record SpellListing(List<SpellEntry> usable, List<String> ignored) {
        public static final SpellListing EMPTY = new SpellListing(List.of(), List.of());
    }

    int NO_MANA_PERCENT = -1;

    SpellcastingIntegration NONE = new SpellcastingIntegration() {};

    default void tick(LivingEntity caster) {}

    default int manaPercent(LivingEntity caster) {
        return NO_MANA_PERCENT;
    }

    default boolean canCast(LivingEntity caster, Role role, @Nullable LivingEntity enemy, List<LivingEntity> allies) {
        return false;
    }

    default boolean begin(LivingEntity caster, Role role, @Nullable LivingEntity enemy, List<LivingEntity> allies) {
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

    default boolean isInTimedCast(LivingEntity caster) {
        return false;
    }

    default void cancel(LivingEntity caster) {}

    default void forget(LivingEntity caster) {}

    default List<SpellEntry> classSpells(CombatProfile profile) {
        return List.of();
    }

    default SpellListing listing(LivingEntity caster, CombatProfile profile) {
        return SpellListing.EMPTY;
    }
}
