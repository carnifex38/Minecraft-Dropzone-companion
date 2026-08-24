package com.dorosz.dropzone.ai;

import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.world.entity.ai.goal.Goal;

/**
 * Lantern Behavior - Peter's own ask: a player-facing toggle that lets the companion equip a
 * real lantern in OFFHAND to illuminate the area (displacing a shield if one's equipped -
 * accepted explicitly, see CompanionEntity.setLanternWanted()'s own doc comment), automatically
 * while awake in the dark, put away again the moment it goes to sleep. Explicitly out of scope:
 * any actual light emission - Peter's own words, "we can have a resource pack and mod handle the
 * rest for us." This goal only ever decides WHEN a lantern should be out; the real equipment
 * swap itself lives entirely in CompanionEntity.setLanternWanted().
 *
 * Same flagless "side-effecting reflex" shape as CompanionWeaponSelectionGoal/
 * CompanionActiveDefenseGoal/CompanionTargetReachabilityGoal (verified against real decompiled
 * GoalSelector.tick() during planning: a flagless goal with canContinueToUse() always false gets
 * canUse() re-invoked fresh every single game tick - stop() fires every cleanup phase for a
 * non-continuing goal, freeing it to be tried again in that same tick's update phase) - never
 * competes with combat/follow/wander for MOVE/LOOK.
 *
 * Light level, not day/night clock - a real, deliberate difference from CompanionBedSleepGoal's
 * own isNight() helper. Peter's own "dark and bright places really quick" framing is explicitly
 * about walking in and out of physically dark spots (a cave at high noon, a lit interior at
 * midnight), which a pure clock check can't distinguish. Level.getMaxLocalRawBrightness(pos)
 * (real, verified vanilla API - combines sky+block light, already adjusted for time of day) is
 * the one number that already accounts for both. DARK_THRESHOLD (7) is the real, commonly-known
 * vanilla "not safe from hostile spawns without a light source" level - legible to Peter himself
 * as a player, not an arbitrary pick.
 */
public class CompanionLanternGoal extends Goal {
    private static final long CHECK_INTERVAL_TICKS = 20L; // once a second - plenty for a decision
                                                            // debounced to 30-60s anyway
    private static final int DARK_THRESHOLD = 7;
    /** Peter's own explicit ask: "maybe a 30 second to 1 minute delay before putting it away" -
     *  45 seconds, the middle of that range. */
    private static final long UNEQUIP_DELAY_TICKS = 900L;

    private final CompanionEntity companion;
    private long lastCheckTick;
    /** Game time this spot first read as bright enough - Long.MIN_VALUE while still dark, or
     *  right after being reset. Reset back to the sentinel the instant a check finds it dark
     *  again - this alone is the whole debounce: the lantern only actually comes off once this
     *  has held continuously for UNEQUIP_DELAY_TICKS, so a brief walk through a lit doorway or a
     *  quick trip outside doesn't pull it in and out. */
    private long brightSinceTick = Long.MIN_VALUE;

    public CompanionLanternGoal(CompanionEntity companion) {
        this.companion = companion;
    }

    @Override
    public boolean canUse() {
        long time = this.companion.level().getGameTime();
        if (time - this.lastCheckTick < CHECK_INTERVAL_TICKS) {
            return false;
        }
        this.lastCheckTick = time;

        if (!this.companion.isLanternEnabled() || this.companion.isSleeping()) {
            // Toggle off, or asleep - "put it away when it goes to sleep" is immediate, not
            // subject to the bright-debounce below (a deliberate state change, not a quick pass
            // through a lit area).
            this.brightSinceTick = Long.MIN_VALUE;
            this.companion.setLanternWanted(false);
            return false;
        }

        boolean dark = this.companion.level().getMaxLocalRawBrightness(this.companion.blockPosition()) <= DARK_THRESHOLD;
        if (dark) {
            this.brightSinceTick = Long.MIN_VALUE;
            this.companion.setLanternWanted(true);
        } else {
            if (this.brightSinceTick == Long.MIN_VALUE) {
                this.brightSinceTick = time;
            }
            if (time - this.brightSinceTick >= UNEQUIP_DELAY_TICKS) {
                this.companion.setLanternWanted(false);
            }
            // else: still within the debounce window - leave whatever's currently equipped alone.
        }
        return false;
    }

    @Override
    public boolean canContinueToUse() {
        // Everything already happened as a side effect inside canUse() - same reasoning as
        // CompanionWeaponSelectionGoal/CompanionActiveDefenseGoal/CompanionTargetReachabilityGoal.
        return false;
    }
}
