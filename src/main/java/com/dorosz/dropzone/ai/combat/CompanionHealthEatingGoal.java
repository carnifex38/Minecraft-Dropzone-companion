package com.dorosz.dropzone.ai.combat;

import java.util.EnumSet;

import com.dorosz.dropzone.DebugSettings;
import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.world.entity.ai.goal.Goal;

/**
 * Health Threshold Eating - Peter's own ask, sub-milestone 1/5 of the larger multi-mob combat
 * AI overhaul: if the companion's health drops below 50% of max, eat/drink the best healing
 * item in its hotbar (see CompanionHealingConsumption) once it's judged safe enough to do so.
 * Once that first bite has started a healing bout, it keeps topping off (eating again each time
 * a well-fed window expires, if still hurt) all the way up to genuinely full health, not just
 * back over the 50% starting line - see healingBoutActive's own doc comment for why that
 * distinction matters.
 *
 * Claims MOVE and LOOK - a correction from this goal's own original flagless design, made after
 * Peter reported the original instant-consume version skipped the real held-item process
 * entirely. The original flagless choice was correct FOR an instant, zero-tick action (mirrored
 * CompanionEquipmentUpgradeGoal's own shape, which is genuinely instant); a real multi-tick
 * channel needs to hold still the same way CompanionRangedAttackGoal's real bow-draw does, since
 * CompanionHealingConsumption now drives several real ticks of startUsingItem()/equip-and-throw
 * state that shouldn't be interrupted or fought over by Follow/Wander wanting to also move.
 *
 * "Safe enough" used to also require zero Monster-class entities within a 10-block radius, on
 * top of having no combat target - removed after a real report from Peter: a single hostile
 * merely standing nearby (not even aware of the companion) blocked eating for a full 35 real
 * seconds in one test, while health sat below 50% the whole time - "this makes it very risky for
 * the companion to die to random danger. The companion should eat the food." Reusing "has a
 * target" as the actual danger signal (rather than raw proximity) is exactly the same correction
 * already made to CompanionEmergencyRetreatGoal - getTarget() != null is the real, already-
 * battle-tested indicator that something is actually fighting the companion; a monster standing
 * nearby with no target set is, by that same logic, not actually a threat yet. The bounded risk
 * this accepts (a hostile aggroing mid-bite) is small - the bite itself is short, and once a real
 * threat does show up, the target-selector goals set a target immediately, EmergencyRetreat can
 * still preempt this goal (priority 2 vs this goal's 3), and this goal's own isInterruptable()
 * only refuses interruption while actively mid-consumption, not before it starts.
 */
public class CompanionHealthEatingGoal extends Goal {
    private static final float HEALTH_THRESHOLD_FRACTION = 0.5F;
    /** Re-checking every tick would be wasteful once below the threshold with no safe moment
     *  yet - matches CompanionEquipmentUpgradeGoal's own cooldown pattern. */
    private static final long COOLDOWN_TICKS = 20L;

    private final CompanionEntity companion;
    private final CompanionHealingConsumption consumption;
    private long lastCheck;
    /** True from the moment health first drops below HEALTH_THRESHOLD_FRACTION until it's back
     *  to genuinely full - lets the goal keep topping off past the 50% mark once it's already
     *  committed to healing, rather than the threshold silently acting as a ceiling too. Real bug
     *  Peter reported via screenshot: health sitting at 17.4/20 (87%, comfortably above 50%) with
     *  no further eating happening even though it wasn't at max - the 50% check was only ever
     *  meant to answer "is this worth bothering with at all" (skip eating over a minor scratch),
     *  not "stop as soon as it's no longer critical". Without this flag, the moment a well-fed
     *  window's regen pushed health back over 50%, the very next canUse() check would see
     *  "healthy enough" and refuse to continue - even mid-bout, one HP short of the threshold. */
    private boolean healingBoutActive;

    public CompanionHealthEatingGoal(CompanionEntity companion) {
        this.companion = companion;
        this.consumption = new CompanionHealingConsumption(companion);
        this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        long time = this.companion.level().getGameTime();
        if (time - this.lastCheck < COOLDOWN_TICKS) {
            return false;
        }
        this.lastCheck = time;

        if (this.companion.getHealth() >= this.companion.getMaxHealth()) {
            // Genuinely full - any healing bout that was in progress is now complete.
            this.healingBoutActive = false;
            return false;
        }
        if (!this.healingBoutActive
                && this.companion.getHealth() >= this.companion.getMaxHealth() * HEALTH_THRESHOLD_FRACTION) {
            // Not hurt enough to bother starting a fresh healing bout over.
            return false;
        }
        // Peter's own ask: a companion still below the eating threshold but already benefiting
        // from a still-counting-down well-fed window (see CompanionEntity.isWellFed()) shouldn't
        // reach for MORE food every time the cooldown allows it - the regen from the last bite is
        // deliberately slow (vanilla's own real rate, 1 HP/4s), so "still under 50%" can stay true
        // for a while after eating even though it's actively healing the whole time. Waiting for
        // the window to actually expire (or health to cross the threshold, whichever first) before
        // eating again avoids burning through the whole food supply one piece per cooldown tick.
        if (this.companion.isWellFed()) {
            if (DebugSettings.isCombatDebugEnabled()) {
                Dropzone.LOGGER.info("[dropzone] healthEating blocked: still well-fed, already regenerating");
            }
            return false;
        }
        if (this.companion.getTarget() != null) {
            if (DebugSettings.isCombatDebugEnabled()) {
                Dropzone.LOGGER.info("[dropzone] healthEating blocked: has target {}", this.companion.getTarget());
            }
            return false;
        }
        // Avoids briefly claiming MOVE/LOOK (interrupting Follow/Wander) only to immediately
        // stop again when the hotbar has nothing usable - cheap to check here since
        // findBestHealingItemSlot() is a plain query, no side effects.
        int slot = this.companion.findBestHealingItemSlot();
        if (slot < 0) {
            if (DebugSettings.isCombatDebugEnabled()) {
                Dropzone.LOGGER.info("[dropzone] healthEating blocked: no usable food/potion found in hotbar (health={}/{})",
                        this.companion.getHealth(), this.companion.getMaxHealth());
            }
            return false;
        }
        this.healingBoutActive = true;
        return true;
    }

    @Override
    public void start() {
        this.consumption.tryStart();
    }

    @Override
    public void tick() {
        this.consumption.tick();
    }

    @Override
    public boolean canContinueToUse() {
        return this.consumption.isActive();
    }

    /**
     * Root cause of a real reported bug: with the default (true) isInterruptable(), this goal's
     * shared MOVE/LOOK flags were fair game for ANY lower-priority-number goal the instant its
     * own canUse() went true - chiefly CompanionFollowGoal (priority 4, one slot above this
     * goal's 5), which re-evaluates every tick and flips true the moment the owner wanders more
     * than a few blocks away. That force-stopped this goal mid-bite via GoalSelector's own
     * flag-preemption rule, which calls stop() -&gt; consumption.cancel() - unequipping the food
     * and putting it back in the hotbar BEFORE the real eat duration ever finished naturally, so
     * addWellFed() (only called on natural completion, see CompanionHealingConsumption's
     * USING_FOOD case) was never reached. Symptom matched exactly: the companion kept
     * re-starting a bite (next COOLDOWN_TICKS check, health still low) only to get bumped off
     * again next time the owner moved - "continuously eating" with health never actually rising,
     * since the regen perk that only kicks in via addWellFed() was never once triggered.
     * Once a real consumption is underway, commit to finishing it - the same "commits to
     * completing" precedent CompanionEmergencyRetreatGoal's own class doc already establishes,
     * just applied here via isInterruptable() instead of a low priority number (Follow sits
     * between this goal and the threat-response goals, so raising priority isn't an option
     * without also changing how eating relates to following in general).
     */
    @Override
    public boolean isInterruptable() {
        return !this.consumption.isActive();
    }

    @Override
    public void stop() {
        // Cleans up if this goal gets preempted mid-consumption (e.g. by
        // CompanionEmergencyRetreatGoal, if health crashes further while already eating - both
        // share Flag.MOVE, and its lower priority number lets it force-stop this one) - see
        // CompanionHealingConsumption.cancel()'s own doc comment for why this matters. A no-op
        // on a normal completion, since the consumption is already IDLE by then.
        this.consumption.cancel();
    }
}
