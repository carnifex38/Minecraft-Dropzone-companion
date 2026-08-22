package com.dorosz.dropzone.ai.combat;

import com.dorosz.dropzone.entity.CombatStance;
import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.world.entity.ai.goal.Goal;

/**
 * Periodically checks whether the companion is holding something better in its hotbar than
 * what's currently equipped in MAINHAND, and swaps to it if so - see
 * CompanionEntity.trySwapToBetterMainhand() for the actual comparison/swap logic (vanilla's own
 * real Mob.canReplaceCurrentItem(), the same mechanism zombies/skeletons use for loot-pickup
 * upgrades - this class only decides WHEN to trigger it).
 *
 * Unlike the other goals in this package, this one doesn't wrap a vanilla goal + add a stance
 * gate - there's no vanilla analog for "AI decides to switch its own weapon mid-fight," so this
 * is bespoke. No MOVE/LOOK/etc. flags (Goal's own default is an empty flag set, confirmed by
 * reading Goal.java directly) - a swap is a single instantaneous action, not an ongoing
 * behavior that should compete with the combat/follow/wander goals for priority.
 *
 * Only re-evaluates while the companion actually has a combat target and isn't PASSIVE -
 * matches "decides to swap weapons" as something triggered by actually being in or about to be
 * in a fight, not constant idle inventory-shuffling while just wandering peacefully.
 */
public class CompanionEquipmentUpgradeGoal extends Goal {
    // Mirrors MeleeAttackGoal's own lastCanUseCheck/COOLDOWN_BETWEEN_CAN_USE_CHECKS pattern -
    // re-checking every tick would be wasteful (a hotbar scan + comparison isn't free, and
    // there's no reason to re-evaluate faster than roughly once a second).
    private static final long COOLDOWN_TICKS = 20L;

    private final CompanionEntity companion;
    private long lastCheck;

    public CompanionEquipmentUpgradeGoal(CompanionEntity companion) {
        this.companion = companion;
    }

    @Override
    public boolean canUse() {
        long time = this.companion.level().getGameTime();
        if (time - this.lastCheck < COOLDOWN_TICKS) {
            return false;
        }
        this.lastCheck = time;
        if (this.companion.getStance() == CombatStance.PASSIVE || this.companion.getTarget() == null) {
            return false;
        }
        // The swap happens here, as a side effect of canUse(), rather than being deferred to
        // start() - a query-only variant would just duplicate this exact hotbar scan a second
        // time for no benefit. Safe here specifically because GoalSelector always immediately
        // follows a true canUse() with start() in the same tick - it never speculatively calls
        // canUse() and discards the result without committing to the goal.
        return this.companion.trySwapToBetterMainhand();
    }

    @Override
    public boolean canContinueToUse() {
        // The swap already happened (in canUse()) by the time this could ever be asked - there
        // is nothing left to keep running.
        return false;
    }
}
