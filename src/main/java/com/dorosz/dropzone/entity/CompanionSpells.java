package com.dorosz.dropzone.entity;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.compat.SpellcastingIntegration;

import net.minecraft.world.entity.LivingEntity;

public final class CompanionSpells {

    private static volatile SpellcastingIntegration integration = SpellcastingIntegration.NONE;

    private CompanionSpells() {}

    public static SpellcastingIntegration integration() {
        return integration;
    }

    public static void install(SpellcastingIntegration spellcastingIntegration) {
        integration = spellcastingIntegration;
    }

    public static void uninstall(SpellcastingIntegration spellcastingIntegration) {
        if (integration == spellcastingIntegration) {
            integration = SpellcastingIntegration.NONE;
        }
    }

    public static boolean isPresent() {
        return integration != SpellcastingIntegration.NONE;
    }

    public static void tick(LivingEntity caster) {
        SpellcastingIntegration current = integration;
        if (current == SpellcastingIntegration.NONE) {
            return;
        }
        try {
            current.tick(caster);
        } catch (RuntimeException | LinkageError failure) {
            fail(current, failure);
        }
    }

    public static boolean canCast(LivingEntity caster, SpellcastingIntegration.Role role, LivingEntity target) {
        SpellcastingIntegration current = integration;
        if (current == SpellcastingIntegration.NONE) {
            return false;
        }
        try {
            return current.canCast(caster, role, target);
        } catch (RuntimeException | LinkageError failure) {
            fail(current, failure);
            return false;
        }
    }

    public static boolean begin(LivingEntity caster, SpellcastingIntegration.Role role, LivingEntity target) {
        SpellcastingIntegration current = integration;
        if (current == SpellcastingIntegration.NONE) {
            return false;
        }
        try {
            return current.begin(caster, role, target);
        } catch (RuntimeException | LinkageError failure) {
            fail(current, failure);
            return false;
        }
    }

    public static SpellcastingIntegration.Readiness readiness(LivingEntity caster, SpellcastingIntegration.Role role) {
        SpellcastingIntegration current = integration;
        if (current == SpellcastingIntegration.NONE) {
            return SpellcastingIntegration.Readiness.NO_SPELLS;
        }
        try {
            return current.readiness(caster, role);
        } catch (RuntimeException | LinkageError failure) {
            fail(current, failure);
            return SpellcastingIntegration.Readiness.NO_SPELLS;
        }
    }

    public static int ticksUntilReady(LivingEntity caster, SpellcastingIntegration.Role role) {
        SpellcastingIntegration current = integration;
        if (current == SpellcastingIntegration.NONE) {
            return Integer.MAX_VALUE;
        }
        try {
            return current.ticksUntilReady(caster, role);
        } catch (RuntimeException | LinkageError failure) {
            fail(current, failure);
            return Integer.MAX_VALUE;
        }
    }

    public static boolean isCasting(LivingEntity caster) {
        SpellcastingIntegration current = integration;
        if (current == SpellcastingIntegration.NONE) {
            return false;
        }
        try {
            return current.isCasting(caster);
        } catch (RuntimeException | LinkageError failure) {
            fail(current, failure);
            return false;
        }
    }

    public static boolean holdsStill(LivingEntity caster) {
        SpellcastingIntegration current = integration;
        if (current == SpellcastingIntegration.NONE) {
            return false;
        }
        try {
            return current.holdsStill(caster);
        } catch (RuntimeException | LinkageError failure) {
            fail(current, failure);
            return false;
        }
    }

    public static void cancel(LivingEntity caster) {
        SpellcastingIntegration current = integration;
        if (current == SpellcastingIntegration.NONE) {
            return;
        }
        try {
            current.cancel(caster);
        } catch (RuntimeException | LinkageError failure) {
            fail(current, failure);
        }
    }

    public static float manaFraction(LivingEntity caster) {
        SpellcastingIntegration current = integration;
        if (current == SpellcastingIntegration.NONE) {
            return 0.0F;
        }
        try {
            return current.manaFraction(caster);
        } catch (RuntimeException | LinkageError failure) {
            fail(current, failure);
            return 0.0F;
        }
    }

    public static void fail(Throwable failure) {
        fail(integration, failure);
    }

    private static void fail(SpellcastingIntegration failed, Throwable failure) {
        if (failed == SpellcastingIntegration.NONE || integration != failed) {
            return;
        }
        integration = SpellcastingIntegration.NONE;
        Dropzone.LOGGER.warn("[dropzone] the spellcasting integration failed and is disabled; companions fall back to weapons only", failure);
    }
}
