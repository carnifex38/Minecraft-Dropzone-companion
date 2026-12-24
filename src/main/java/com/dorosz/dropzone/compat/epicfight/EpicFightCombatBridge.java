package com.dorosz.dropzone.compat.epicfight;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.compat.CombatIntegration;
import com.dorosz.dropzone.entity.CompanionCombat;
import com.dorosz.dropzone.entity.CompanionEntity;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Supplier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;

public final class EpicFightCombatBridge implements CombatIntegration {
    private static final class Swings {
        int count;
        String lastMove = "";
    }

    private static final double FURTHEST_AN_ATTACK_MOVE_STARTS_FROM = 5.0D;

    private static int hitsBeingDelivered;

    private final Map<Mob, Swings> swings = new WeakHashMap<>();
    private volatile boolean disabled;

    static <T> T whileDeliveringAHit(Supplier<T> delivery) {
        hitsBeingDelivered++;
        try {
            return delivery.get();
        } finally {
            hitsBeingDelivered--;
        }
    }

    public boolean isDisabled() {
        return this.disabled;
    }

    @Override
    public boolean isPresent() {
        return !this.disabled;
    }

    @Override
    public boolean animatedAttacksAvailable() {
        return !this.disabled;
    }

    @Override
    public boolean raisesTheShieldItself() {
        return !this.disabled;
    }

    @Override
    public boolean offersDodgeAndGuardStyles() {
        return !this.disabled;
    }

    @Override
    public boolean restartsAttackPaceOnDeliveredHits() {
        return false;
    }

    @Override
    public boolean hitsEveryTargetOfItsSwings() {
        return true;
    }

    @Override
    public AttackStart beginAnimatedAttack(Mob attacker, Entity target) {
        if (this.disabled || hitsBeingDelivered > 0 || !(attacker instanceof CompanionEntity companion)) {
            return AttackStart.NOT_HANDLED;
        }
        try {
            EpicFightCompanionPatch body = bodyOf(companion);
            if (body == null || mustKeepMoving(companion)) {
                return AttackStart.NOT_HANDLED;
            }
            switch (body.beginTheNextAttackMoveAt(target)) {
                case STARTED:
                    Swings record = this.swings.computeIfAbsent(attacker, mob -> new Swings());
                    record.count++;
                    record.lastMove = body.nameOfTheMoveUnderWay();
                    return AttackStart.SCHEDULED;
                case MID_MOVE:
                    return AttackStart.BUSY;
                default:
                    return AttackStart.NOT_HANDLED;
            }
        } catch (RuntimeException | LinkageError failure) {
            this.disable(failure);
            return AttackStart.NOT_HANDLED;
        }
    }

    @Override
    public double distanceAnimatedAttacksMayStartFrom(Mob attacker) {
        if (this.disabled || !(attacker instanceof CompanionEntity companion)) {
            return 0.0D;
        }
        try {
            EpicFightCompanionPatch body = bodyOf(companion);
            return body == null || mustKeepMoving(companion) ? 0.0D : body.furthestItsNextMoveMayBeginFrom(FURTHEST_AN_ATTACK_MOVE_STARTS_FROM);
        } catch (RuntimeException | LinkageError failure) {
            this.disable(failure);
            return 0.0D;
        }
    }

    @Override
    public boolean isDeliveringAnimatedHit() {
        return hitsBeingDelivered > 0;
    }

    @Override
    public boolean isHeldByItsAnimatedAttack(Mob attacker) {
        if (this.disabled || !(attacker instanceof CompanionEntity companion)) {
            return false;
        }
        try {
            EpicFightCompanionPatch body = bodyOf(companion);
            return body != null && body.isHeldByItsAttackMove();
        } catch (RuntimeException | LinkageError failure) {
            this.disable(failure);
            return false;
        }
    }

    @Override
    public boolean isWindingUp(Mob attacker) {
        if (this.disabled || !(attacker instanceof CompanionEntity companion)) {
            return false;
        }
        try {
            EpicFightCompanionPatch body = bodyOf(companion);
            return body != null && body.isSwingingTowardsContact();
        } catch (RuntimeException | LinkageError failure) {
            this.disable(failure);
            return false;
        }
    }

    @Override
    public int animatedSwingCount(Mob attacker) {
        Swings record = this.swings.get(attacker);
        return record == null ? 0 : record.count;
    }

    @Override
    public String describeLastAnimatedAttack(Mob attacker) {
        Swings record = this.swings.get(attacker);
        return record == null ? "" : record.lastMove;
    }

    static boolean mustKeepMoving(CompanionEntity companion) {
        return companion.isPassenger() || companion.isEmergencyRetreating() || companion.isBelowRetreatHealth();
    }

    private static EpicFightCompanionPatch bodyOf(CompanionEntity companion) {
        return EpicFightCapabilities.getEntityPatch(companion, EpicFightCompanionPatch.class);
    }

    private void disable(Throwable failure) {
        if (this.disabled) {
            return;
        }
        this.disabled = true;
        CompanionCombat.uninstall(this);
        Dropzone.LOGGER.warn("[dropzone] Epic Fight combat bridge failed and is disabled; companions fall back to plain attacks", failure);
    }
}
