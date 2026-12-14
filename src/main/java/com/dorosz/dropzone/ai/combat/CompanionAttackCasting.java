package com.dorosz.dropzone.ai.combat;

import javax.annotation.Nullable;

import com.dorosz.dropzone.compat.SpellcastingIntegration.Readiness;
import com.dorosz.dropzone.compat.SpellcastingIntegration.Role;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionSpells;

import net.minecraft.world.entity.LivingEntity;

final class CompanionAttackCasting {

    private static final int DECISION_INTERVAL_TICKS = 5;
    private static final int MIN_CAST_INTERVAL_TICKS = 20;
    private static final int MAX_CAST_INTERVAL_TICKS = 35;
    private static final int SHORT_WAIT_TICKS = 30;
    private static final int MIN_MELEE_TICKS = 40;
    private static final int MAX_MELEE_TICKS = 200;

    private final CompanionEntity companion;
    private long nextDecisionTick;
    private long nextCastTick;

    CompanionAttackCasting(CompanionEntity companion) {
        this.companion = companion;
    }

    void decideNextTickToo() {
        this.nextDecisionTick = 0L;
    }

    boolean decideWhenDue(@Nullable LivingEntity enemy, boolean sees, long now) {
        if (now < this.nextDecisionTick) {
            return false;
        }
        this.nextDecisionTick = now + DECISION_INTERVAL_TICKS;
        return this.decide(enemy, sees, now);
    }

    private boolean decide(@Nullable LivingEntity enemy, boolean sees, long now) {
        if (CompanionSpells.readiness(this.companion, Role.ATTACK) != Readiness.READY) {
            int wait = CompanionSpells.ticksUntilReady(this.companion, Role.ATTACK);
            if (wait > SHORT_WAIT_TICKS) {
                this.companion.fallBackToMeleeUntil(now + Math.max(MIN_MELEE_TICKS, Math.min(wait, MAX_MELEE_TICKS)));
                return true;
            }
            return false;
        }
        if (!sees || now < this.nextCastTick || !CompanionSpells.canCast(this.companion, Role.ATTACK, enemy)) {
            return false;
        }
        boolean began = CompanionSpells.begin(this.companion, Role.ATTACK, enemy);
        int interval = began
                ? MIN_CAST_INTERVAL_TICKS + this.companion.getRandom().nextInt(MAX_CAST_INTERVAL_TICKS - MIN_CAST_INTERVAL_TICKS + 1)
                : DECISION_INTERVAL_TICKS * 2;
        this.nextCastTick = now + interval;
        return began;
    }
}
