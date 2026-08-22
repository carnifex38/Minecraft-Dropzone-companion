package com.dorosz.dropzone.ai.combat;

import com.dorosz.dropzone.entity.CombatProfile;
import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.pathfinder.Path;

/**
 * Decides which weapon CATEGORY (melee vs. ranged) should be in MAINHAND right now, based on
 * the companion's CombatProfile, and swaps it via CompanionEntity.trySwapToWeaponOfCategory()
 * when it differs from what's currently equipped - see that method for the mechanics. This goal
 * only ever forces a CATEGORY change; picking the single best item WITHIN whichever category is
 * already equipped stays CompanionEquipmentUpgradeGoal's job (unaffected by this class - kept as
 * a clean separation rather than duplicating that comparison here).
 *
 * No MOVE/LOOK flags (mirrors CompanionEquipmentUpgradeGoal exactly) - a category swap is
 * instantaneous, not an ongoing behavior. Cooldown-throttled canUse() (same ~20-tick pattern),
 * which performs the actual swap as a side effect and returns whether one happened - relies on
 * the same GoalSelector per-tick sequential-evaluation guarantee CompanionEquipmentUpgradeGoal
 * already depends on, and is registered at a LOWER priority number than the attack goals
 * specifically so this runs first each tick and the right category is already equipped by the
 * time CompanionMeleeAttackGoal/CompanionRangedAttackGoal ask their own canUse().
 */
public class CompanionWeaponSelectionGoal extends Goal {
    private static final long COOLDOWN_TICKS = 20L;

    /** ADAPTIVE: far + visible -> ranged. Matches CompanionRangedAttackGoal's own
     *  ATTACK_RADIUS, so "far enough to prefer ranged" agrees with "far enough that the ranged
     *  goal will actually stop and shoot" instead of fighting each other - see that constant's
     *  own doc comment for why it's 50 (a real charged player shot's range) rather than
     *  vanilla's own 15-block skeleton tuning. There's no equivalent "close" distance constant -
     *  see desiresRangedAdaptive()'s own doc comment for why raw closeness alone was dropped as
     *  a melee shortcut. */
    private static final double RANGED_PREFERRED_DISTANCE = CompanionRangedAttackGoal.ATTACK_RADIUS;
    private static final double RANGED_PREFERRED_DISTANCE_SQR = RANGED_PREFERRED_DISTANCE * RANGED_PREFERRED_DISTANCE;

    private final CompanionEntity companion;
    private long lastCheck;

    public CompanionWeaponSelectionGoal(CompanionEntity companion) {
        this.companion = companion;
    }

    @Override
    public boolean canUse() {
        long time = this.companion.level().getGameTime();
        if (time - this.lastCheck < COOLDOWN_TICKS) {
            return false;
        }
        this.lastCheck = time;

        LivingEntity target = this.companion.getTarget();
        if (target == null) {
            return false;
        }

        boolean wantsRanged = this.desiresRanged(target);
        ItemStack mainhand = this.companion.getItemBySlot(EquipmentSlot.MAINHAND);
        boolean alreadyRanged = CompanionEntity.isRangedWeapon(mainhand);
        boolean alreadyMelee = CompanionEntity.isMeleeWeapon(mainhand);

        if (wantsRanged && !alreadyRanged) {
            return this.companion.trySwapToWeaponOfCategory(CompanionEntity::isRangedWeapon);
        }
        if (!wantsRanged && !alreadyMelee) {
            return this.companion.trySwapToWeaponOfCategory(CompanionEntity::isMeleeWeapon);
        }
        return false;
    }

    @Override
    public boolean canContinueToUse() {
        // The swap already happened (in canUse()) by the time this could ever be asked - there
        // is nothing left to keep running. Same reasoning as CompanionEquipmentUpgradeGoal.
        return false;
    }

    /** @return true if the profile currently wants a ranged weapon equipped, false for melee. */
    private boolean desiresRanged(LivingEntity target) {
        return switch (this.companion.getProfile()) {
            case MELEE -> false;
            case RANGED -> true;
            case ADAPTIVE -> this.desiresRangedAdaptive(target);
            case MELEE_FIRST -> !this.canReachTarget(target);
        };
    }

    /**
     * Peter's three ADAPTIVE rules: far + LOS -> ranged; close -> melee; melee but unreachable
     * -> ranged. Originally implemented "close -> melee" as an unconditional early return before
     * ever checking reachability - wrong, per Peter's own test: rule 3 ("Active Weapon is Melee
     * AND Path Reachability is False") has no distance qualifier in his spec, and the real test
     * case (a target standing right next to the companion but separated by a genuine gap/
     * overhang - close in raw distance, but not actually walkable) is exactly the scenario rule
     * 3 exists to catch. So "close" alone is never enough to commit to melee on its own anymore
     * - reachability is checked once rule 1 hasn't already decided things, and gates BOTH rule 2
     * and rule 3 the same way (they resolve to the same check: stay/switch to melee only if
     * actually reachable, otherwise ranged). Costs one more pathfind call in the common close-
     * and-reachable case than the original shortcut did, but that's the real price of rule 3
     * meaning what Peter asked for it to mean - and it's still only paid once per this goal's
     * own ~20-tick throttle, not every tick.
     */
    private boolean desiresRangedAdaptive(LivingEntity target) {
        double distanceSqr = this.companion.distanceToSqr(target);
        boolean hasLineOfSight = this.companion.getSensing().hasLineOfSight(target);
        if (distanceSqr >= RANGED_PREFERRED_DISTANCE_SQR && hasLineOfSight) {
            return true;
        }
        return !this.canReachTarget(target);
    }

    /** The real vanilla reachability idiom (verified during planning): a synchronous path
     *  computation, not free - safe here specifically because canUse() already throttles this
     *  whole goal to once per COOLDOWN_TICKS. Goes through the companion's own navigation, which
     *  already installs the parkour-aware CompanionNodeEvaluator - "unreachable" here genuinely
     *  means "even with jump-shortcuts, no route exists," not a false negative from a dumber
     *  generic evaluator. */
    private boolean canReachTarget(LivingEntity target) {
        Path path = this.companion.getNavigation().createPath(target, 0);
        return path != null && path.canReach();
    }
}
