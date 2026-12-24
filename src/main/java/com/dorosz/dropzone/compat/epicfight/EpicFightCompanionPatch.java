package com.dorosz.dropzone.compat.epicfight;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.ai.combat.WideSwingTargets;
import com.dorosz.dropzone.ai.pathfinding.ClearGround;
import com.dorosz.dropzone.ai.pathfinding.StraightLane;
import com.dorosz.dropzone.entity.CompanionEntity;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.entity.PartEntity;
import yesman.epicfight.api.animation.AnimationManager;
import yesman.epicfight.api.animation.AnimationPlayer;
import yesman.epicfight.api.animation.Animator;
import yesman.epicfight.api.animation.LivingMotion;
import yesman.epicfight.api.animation.LivingMotions;
import yesman.epicfight.api.animation.types.AttackAnimation;
import yesman.epicfight.api.animation.types.DynamicAnimation;
import yesman.epicfight.api.animation.types.EntityState;
import yesman.epicfight.api.animation.types.StaticAnimation;
import yesman.epicfight.api.asset.AssetAccessor;
import yesman.epicfight.api.client.animation.Layer;
import yesman.epicfight.api.utils.AttackResult;
import yesman.epicfight.api.utils.math.MathUtils;
import yesman.epicfight.api.utils.math.OpenMatrix4f;
import yesman.epicfight.gameasset.Animations;
import yesman.epicfight.registry.entries.EpicFightSynchedAnimationVariableKeys;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.Factions;
import yesman.epicfight.world.capabilities.entitypatch.HumanoidMobPatch;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;
import yesman.epicfight.world.damagesource.EpicFightDamageSource;
import yesman.epicfight.world.entity.ai.goal.CombatBehaviors;

public final class EpicFightCompanionPatch extends HumanoidMobPatch<CompanionEntity> {
    public enum AttackTurn {
        STARTED,
        MID_MOVE,
        NO_MOVE_FITS
    }

    private static volatile Predicate<CompanionEntity> drawnTheUsualWay = companion -> false;
    private static volatile Predicate<CompanionEntity> markedAsATarget = companion -> true;
    private static volatile boolean strikesAtTargetsTheWeaponSwungOver = true;
    private static volatile boolean usesSpecialMoves = true;
    private static final ResourceLocation CHARGE_SLOW_DOWN = ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "epic_fight_charge");
    private static final long LONG_BEFORE_ANY_FIGHT = Long.MIN_VALUE / 4;

    private boolean tracksItsSteps;
    private double lastX;
    private double lastY;
    private double lastZ;
    private final CompanionStride stride = new CompanionStride();
    private double blocksFallenThisTick;
    private boolean running;
    private CombatBehaviors<HumanoidMobPatch<?>> attackMoves;
    private Item mainHandTheMovesSuit;
    private Item offHandTheMovesSuit;
    private int attackPhaseLastTick;
    private LivingEntity creatureTheMoveIsAimedAt;
    private boolean knowsTheSpecialMoveOfTheHeldWeapon;
    private EpicFightSpecialMoves.SpecialMove specialMoveOfTheHeldWeapon;
    private int hitsLandedSinceTheLastSpecialMove;
    private long gameTimeOfTheLastSpecialMove = LONG_BEFORE_ANY_FIGHT;
    private EpicFightSpecialMoves.SpecialMove specialMoveUnderWay;
    private AnimationManager.AnimationAccessor<? extends AttackAnimation> strikeOfTheSpecialMoveUnderWay;
    private boolean owesTheSecondStrike;
    private int specialMovesStruck;
    private EpicFightSpecialMoves.SpecialMove moveBeingCharged;
    private int ticksCharged;
    private int ticksTheChargeMustLast;
    private long gameTimeOfTheLastInterruptedCharge = LONG_BEFORE_ANY_FIGHT;
    private int quickChargesBegun;
    private float healthAtTheLastChargeTick;
    private ClearGround groundADashCrosses;
    private int specialMovesBegun;
    private float chargeTheSpecialMoveOfTheHeldWeaponNeeds;
    private final EpicFightCompanionDefence defence;
    private final EpicFightCompanionPassives passives;

    public EpicFightCompanionPatch(CompanionEntity companion) {
        super(companion, Factions.NEUTRAL);
        this.defence = new EpicFightCompanionDefence(this);
        this.passives = new EpicFightCompanionPassives(this);
    }

    public static void drawTheUsualWayWhen(Predicate<CompanionEntity> rule) {
        drawnTheUsualWay = rule;
    }

    public static void markAsATargetWhen(Predicate<CompanionEntity> rule) {
        markedAsATarget = rule;
    }

    @Override
    protected void initAI() {
    }

    @Override
    protected void selectGoalToRemove(Set<Goal> toRemove) {
    }

    @Override
    public void setAIAsInfantry(boolean holdingRangedWeapon) {
    }

    @Override
    public void setAIAsMounted(Entity ridingEntity) {
    }

    @Override
    protected void setWeaponMotions() {
        super.setWeaponMotions();
        this.weaponLivingMotions.clear();
    }

    @Override
    protected void initAnimator(Animator animator) {
        super.initAnimator(animator);
        animator.addLivingAnimation(LivingMotions.IDLE, Animations.BIPED_IDLE);
        animator.addLivingAnimation(LivingMotions.WALK, Animations.BIPED_WALK);
        animator.addLivingAnimation(LivingMotions.RUN, Animations.BIPED_RUN);
        animator.addLivingAnimation(LivingMotions.FALL, Animations.BIPED_FALL);
        animator.addLivingAnimation(LivingMotions.FLOAT, Animations.BIPED_FLOAT);
        animator.addLivingAnimation(LivingMotions.CLIMB, Animations.BIPED_CLIMBING);
        animator.addLivingAnimation(LivingMotions.MOUNT, Animations.BIPED_MOUNT);
        animator.addLivingAnimation(LivingMotions.SIT, Animations.BIPED_SIT);
        animator.addLivingAnimation(LivingMotions.SLEEP, Animations.BIPED_SLEEPING);
        animator.addLivingAnimation(LivingMotions.DEATH, Animations.BIPED_DEATH);
        animator.addLivingAnimation(LivingMotions.DIGGING, Animations.BIPED_DIG);
        animator.addLivingAnimation(LivingMotions.AIM, Animations.BIPED_BOW_AIM);
        animator.addLivingAnimation(LivingMotions.SHOT, Animations.BIPED_BOW_SHOT);
        animator.addLivingAnimation(LivingMotions.BLOCK_SHIELD, Animations.BIPED_BLOCK);
        animator.addLivingAnimation(LivingMotions.DRINK, Animations.BIPED_DRINK);
        animator.addLivingAnimation(LivingMotions.EAT, Animations.BIPED_EAT);
    }

    @Override
    public void preTick() {
        this.measureTheLastStep();
        super.preTick();
        if (this.isLogicalClient()) {
            return;
        }
        if (this.attackMoves != null) {
            this.attackMoves.tick();
        }
        int attackPhase = this.getEntityState().getLevel();
        boolean contactJustEnded = AttackMovePhases.contactJustEnded(this.attackPhaseLastTick, attackPhase);
        this.attackPhaseLastTick = attackPhase;
        if (contactJustEnded && strikesAtTargetsTheWeaponSwungOver) {
            try {
                this.strikeTheAimedTargetTheWeaponSwungOver();
            } catch (RuntimeException | LinkageError failure) {
                strikesAtTargetsTheWeaponSwungOver = false;
                Dropzone.LOGGER.warn("[dropzone] Epic Fight attack moves now hit only what the weapon passes through", failure);
            }
        }
        this.passives.tick();
        this.followTheSpecialMove();
        this.defence.tick();
        if (this.creatureTheMoveIsAimedAt != null && this.moveBeingCharged == null && !this.isPlayingAnAttackMove()) {
            this.creatureTheMoveIsAimedAt = null;
        }
    }

    private void followTheSpecialMove() {
        if (this.moveBeingCharged != null) {
            try {
                this.continueTheCharge();
            } catch (RuntimeException | LinkageError failure) {
                this.moveBeingCharged = null;
                giveUpSpecialMoves(failure);
            }
        }
        if (this.specialMoveUnderWay != null
                && this.moveBeingCharged == null
                && !this.isPlayingTheSpecialMoveUnderWay()
                && !this.followsItWithItsSecondStrike()) {
            this.specialMoveUnderWay = null;
        }
        this.keepTheChargeSlowDownInStep();
    }

    private boolean isPlayingTheSpecialMoveUnderWay() {
        AssetAccessor<? extends StaticAnimation> playing = this.getServerAnimator().animationPlayer.getRealAnimation();
        return (this.strikeOfTheSpecialMoveUnderWay != null && this.strikeOfTheSpecialMoveUnderWay.get() == playing.get())
                || this.specialMoveUnderWay.isItsSecondStrike(playing);
    }

    private boolean followsItWithItsSecondStrike() {
        if (!this.owesTheSecondStrike) {
            return false;
        }
        this.owesTheSecondStrike = false;
        try {
            EpicFightSpecialMoves.SpecialMove move = this.specialMoveUnderWay;
            this.updateEntityState();
            List<LivingEntity> struck = this.getCurrentlyActuallyHitEntities();
            boolean landedOnACreatureStillAlive = !struck.isEmpty() && struck.get(0).isAlive();
            boolean freeToStrike = usesSpecialMoves
                    && !this.getEntityState().inaction()
                    && !EpicFightCombatBridge.mustKeepMoving(this.original)
                    && this.specialMoveOfTheHeldWeapon() == move;
            if (!SpecialMoveRules.followsWithItsSecondStrike(landedOnACreatureStillAlive, freeToStrike)) {
                return false;
            }
            this.playAnimationSynchronized(move.secondStrike(), 0.0F);
            this.updateEntityState();
            return true;
        } catch (RuntimeException | LinkageError failure) {
            giveUpSpecialMoves(failure);
            return false;
        }
    }

    private static void giveUpSpecialMoves(Throwable failure) {
        if (!usesSpecialMoves) {
            return;
        }
        usesSpecialMoves = false;
        Dropzone.LOGGER.warn("[dropzone] Epic Fight special moves failed and are off; companions keep their ordinary attack moves", failure);
    }

    private boolean beginASpecialMoveAt(LivingEntity enemy) {
        if (!usesSpecialMoves) {
            return false;
        }
        try {
            EpicFightSpecialMoves.SpecialMove move = this.specialMoveThatIsEarned();
            if (move == null) {
                return false;
            }
            SpecialMoveRules.Situation situation = this.situationFacing(enemy, move.reach());
            boolean charged = move.timing() == SpecialMoveRules.Timing.CHARGED;
            boolean quickly = false;
            if (!SpecialMoveRules.mayBegin(move.timing(), move.reach(), situation)) {
                if (!charged) {
                    return false;
                }
                double reachOfAQuickCharge = SpecialMoveRules.reachAQuickChargeBeginsWithin(move.reach());
                if (!SpecialMoveRules.mayBeginAQuickCharge(reachOfAQuickCharge, this.situationFacing(enemy, reachOfAQuickCharge))) {
                    return false;
                }
                quickly = true;
            }
            int mostItIsCharged = quickly ? SpecialMoveRules.TICKS_A_QUICK_CHARGE_IS_HELD : SpecialMoveRules.FULL_CHARGE_TICKS;
            if (this.wouldDashOverUnsafeGround(move, mostItIsCharged, enemy, this.original.distanceTo(enemy))) {
                return false;
            }
            if (!this.hasLandedTheHitsASpecialMoveNeeds()) {
                this.passives.buyASpecialMove(this.chargeTheSpecialMoveOfTheHeldWeaponNeeds);
            }
            this.specialMovesBegun++;
            if (quickly) {
                this.quickChargesBegun++;
                this.beginCharging(move, SpecialMoveRules.TICKS_A_QUICK_CHARGE_IS_HELD);
            } else if (charged) {
                this.beginCharging(move, SpecialMoveRules.SHORTEST_CHARGE_TICKS);
            } else {
                this.strikeWith(move, 0);
            }
            return true;
        } catch (RuntimeException | LinkageError failure) {
            giveUpSpecialMoves(failure);
            return false;
        }
    }

    private EpicFightSpecialMoves.SpecialMove specialMoveThatIsEarned() {
        long now = this.original.level().getGameTime();
        if (!SpecialMoveRules.mayTryAgainAfterAnInterruptedCharge(now - this.gameTimeOfTheLastInterruptedCharge)
                || !SpecialMoveRules.isEarned(SpecialMoveRules.LANDED_HITS_THAT_EARN_A_SPECIAL_MOVE, now - this.gameTimeOfTheLastSpecialMove)) {
            return null;
        }
        EpicFightSpecialMoves.SpecialMove move = this.specialMoveOfTheHeldWeapon();
        if (move == null || this.hasLandedTheHitsASpecialMoveNeeds()) {
            return move;
        }
        return this.passives.mayBuyASpecialMove(this.chargeTheSpecialMoveOfTheHeldWeaponNeeds) ? move : null;
    }

    boolean hasLandedTheHitsASpecialMoveNeeds() {
        return this.hitsLandedSinceTheLastSpecialMove >= SpecialMoveRules.LANDED_HITS_THAT_EARN_A_SPECIAL_MOVE;
    }

    boolean isASpecialMoveUnderWay() {
        return this.specialMoveUnderWay != null;
    }

    private EpicFightSpecialMoves.SpecialMove specialMoveOfTheHeldWeapon() {
        this.movesForTheHeldWeapon();
        if (!this.knowsTheSpecialMoveOfTheHeldWeapon) {
            EpicFightSpecialMoves.HeldMove held = EpicFightSpecialMoves.ofTheWeaponHeldBy(this);
            this.specialMoveOfTheHeldWeapon = held == null ? null : held.move();
            this.chargeTheSpecialMoveOfTheHeldWeaponNeeds = held == null ? 0.0F : held.chargeItNeeds();
            this.knowsTheSpecialMoveOfTheHeldWeapon = true;
        }
        return this.specialMoveOfTheHeldWeapon;
    }

    private SpecialMoveRules.Situation situationFacing(LivingEntity enemy, double reach) {
        return new SpecialMoveRules.Situation(
                this.original.distanceTo(enemy),
                this.blocksClosedEachTickBy(enemy),
                isReeling(enemy),
                this.enemiesInsideASweepTowards(enemy, reach),
                this.enemiesAMoveMayCatchWithin(reach).size());
    }

    private int enemiesInsideASweepTowards(LivingEntity enemy, double reach) {
        int inside = 0;
        for (LivingEntity caught : this.enemiesAMoveMayCatchWithin(reach)) {
            if (caught == enemy || SpecialMoveRules.isInsideASweepTowards(
                    enemy.getX() - this.original.getX(),
                    enemy.getZ() - this.original.getZ(),
                    caught.getX() - this.original.getX(),
                    caught.getZ() - this.original.getZ())) {
                inside++;
            }
        }
        return inside;
    }

    private double blocksClosedEachTickBy(LivingEntity enemy) {
        double towardsX = this.original.getX() - enemy.getX();
        double towardsZ = this.original.getZ() - enemy.getZ();
        double gap = Math.sqrt(towardsX * towardsX + towardsZ * towardsZ);
        if (gap < 1.0E-4D) {
            return 0.0D;
        }
        return ((enemy.getX() - enemy.xo) * towardsX + (enemy.getZ() - enemy.zo) * towardsZ) / gap;
    }

    private static boolean isReeling(LivingEntity enemy) {
        LivingEntityPatch<?> body = EpicFightCapabilities.getEntityPatch(enemy, LivingEntityPatch.class);
        if (body == null) {
            return enemy.hurtTime > 0;
        }
        EntityState state = body.getEntityState();
        return !state.knockDown() && (enemy.hurtTime > 0 || state.hurt());
    }

    private List<LivingEntity> enemiesAMoveMayCatchWithin(double blocks) {
        return this.original.level().getEntitiesOfClass(
                LivingEntity.class,
                this.original.getBoundingBox().inflate(blocks),
                creature -> creature != this.original
                        && creature.isAlive()
                        && this.original.distanceTo(creature) <= blocks
                        && (creature == this.creatureTheMoveIsAimedAt || WideSwingTargets.mayCatch(this.original, creature)));
    }

    private void beginCharging(EpicFightSpecialMoves.SpecialMove move, int ticksItMustLast) {
        this.moveBeingCharged = move;
        this.specialMoveUnderWay = move;
        this.strikeOfTheSpecialMoveUnderWay = move.strike();
        this.owesTheSecondStrike = false;
        this.ticksCharged = 0;
        this.ticksTheChargeMustLast = ticksItMustLast;
        this.healthAtTheLastChargeTick = this.original.getHealth();
        AssetAccessor<? extends StaticAnimation> playing = this.getServerAnimator().animationPlayer.getRealAnimation();
        if (playing.get().isMainFrameAnimation()) {
            this.stopPlaying(playing);
        }
        this.playAnimationSynchronized(move.charging(), 0.0F);
    }

    private void continueTheCharge() {
        EpicFightSpecialMoves.SpecialMove move = this.moveBeingCharged;
        this.ticksCharged++;
        boolean bodyStillCharging = this.getServerAnimator().isPlaying(move.charging())
                && !EpicFightCombatBridge.mustKeepMoving(this.original)
                && this.specialMoveOfTheHeldWeapon() == move;
        LivingEntity nearest = null;
        double nearestEnemy = Double.MAX_VALUE;
        for (LivingEntity enemy : this.enemiesAMoveMayCatchWithin(SpecialMoveRules.BLOCKS_BEYOND_WHICH_A_CHARGE_HAS_NO_ENEMY)) {
            double blocks = this.original.distanceTo(enemy);
            if (blocks < nearestEnemy) {
                nearestEnemy = blocks;
                nearest = enemy;
            }
        }
        boolean hitSinceTheLastTick = this.original.getHealth() < this.healthAtTheLastChargeTick;
        this.healthAtTheLastChargeTick = this.original.getHealth();
        int powerItsDashMayUse = SpecialMoveRules.powerThatKeepsADashWithin(
                SpecialMoveRules.FULL_CHARGE_TICKS, move::blocksItsStrikeTravelsAt, nearestEnemy + SpecialMoveRules.BLOCKS_A_DASH_MAY_PASS_THE_ENEMY_BY);
        SpecialMoveRules.ChargeStep step = SpecialMoveRules.nextChargeStep(
                this.ticksCharged,
                SpecialMoveRules.ticksAChargeIsWorthHolding(this.ticksTheChargeMustLast, powerItsDashMayUse),
                bodyStillCharging,
                hitSinceTheLastTick,
                nearestEnemy,
                SpecialMoveRules.reachOfAChargedStrike(
                        move.reach(), move.blocksItsStrikeTravelsAt(SpecialMoveRules.powerOf(this.ticksCharged))));
        if (step == SpecialMoveRules.ChargeStep.RELEASE) {
            int power = SpecialMoveRules.powerThatKeepsADashWithin(
                    this.ticksCharged, move::blocksItsStrikeTravelsAt, nearestEnemy + SpecialMoveRules.BLOCKS_A_DASH_MAY_PASS_THE_ENEMY_BY);
            if (this.wouldDashOverUnsafeGround(move, power, nearest, move.blocksItsStrikeTravelsAt(power))) {
                this.giveTheChargeUp();
                return;
            }
            this.moveBeingCharged = null;
            this.creatureTheMoveIsAimedAt = nearest;
            this.strikeWith(move, power);
        } else if (step == SpecialMoveRules.ChargeStep.INTERRUPTED) {
            this.gameTimeOfTheLastInterruptedCharge = this.original.level().getGameTime();
            this.endTheChargeUnused();
        } else if (step == SpecialMoveRules.ChargeStep.GIVEN_UP) {
            this.giveTheChargeUp();
        }
    }

    private boolean wouldDashOverUnsafeGround(EpicFightSpecialMoves.SpecialMove move, int power, LivingEntity towards, double blocks) {
        if (move.blocksItsStrikeTravelsAt(power) < SpecialMoveRules.SHORTEST_DASH_THAT_NEEDS_SAFE_GROUND) {
            return false;
        }
        double runX = towards.getX() - this.original.getX();
        double runZ = towards.getZ() - this.original.getZ();
        double length = Math.sqrt(runX * runX + runZ * runZ);
        if (length < 1.0E-4D) {
            return false;
        }
        if (this.groundADashCrosses == null) {
            this.groundADashCrosses = new ClearGround(this.original);
        }
        ClearGround ground = this.groundADashCrosses;
        int feetY = this.original.getBlockY();
        ground.startLooking(this.original.level().getGameTime());
        try {
            return !StraightLane.everyColumnPasses(
                    this.original.getX(),
                    this.original.getZ(),
                    this.original.getX() + runX / length * blocks,
                    this.original.getZ() + runZ / length * blocks,
                    this.original.getBbWidth() * 0.5D,
                    (x, z) -> ground.isClear(x, feetY, z));
        } finally {
            ground.stopLooking();
        }
    }

    private void giveTheChargeUp() {
        this.gameTimeOfTheLastSpecialMove = this.original.level().getGameTime();
        this.endTheChargeUnused();
    }

    private void endTheChargeUnused() {
        EpicFightSpecialMoves.SpecialMove move = this.moveBeingCharged;
        this.moveBeingCharged = null;
        this.specialMoveUnderWay = null;
        if (this.getServerAnimator().isPlaying(move.charging())) {
            this.stopPlaying(move.charging());
        }
    }

    private void strikeWith(EpicFightSpecialMoves.SpecialMove move, int power) {
        AnimationManager.AnimationAccessor<? extends AttackAnimation> strike = move.strikeAfter(this.specialMovesStruck);
        this.specialMovesStruck++;
        this.specialMoveUnderWay = move;
        this.strikeOfTheSpecialMoveUnderWay = strike;
        this.owesTheSecondStrike = move.hasASecondStrike();
        if (this.owesTheSecondStrike) {
            this.removeHurtEntities();
        }
        this.hitsLandedSinceTheLastSpecialMove = 0;
        this.gameTimeOfTheLastSpecialMove = this.original.level().getGameTime();
        if (move.charging() != null) {
            this.getServerAnimator().getVariables().put(EpicFightSynchedAnimationVariableKeys.CHARGING_TICKS.get(), strike, power);
        }
        this.playAnimationSynchronized(strike, 0.0F);
        this.updateEntityState();
    }

    private void keepTheChargeSlowDownInStep() {
        AttributeInstance speed = this.original.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed == null) {
            return;
        }
        if (this.moveBeingCharged == null) {
            if (speed.hasModifier(CHARGE_SLOW_DOWN)) {
                speed.removeModifier(CHARGE_SLOW_DOWN);
            }
            return;
        }
        speed.addOrUpdateTransientModifier(new AttributeModifier(
                CHARGE_SLOW_DOWN, -SpecialMoveRules.slowDownAfter(this.ticksCharged), AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }

    public void creditLandedHits(int hits) {
        this.hitsLandedSinceTheLastSpecialMove += hits;
    }

    public int hitsLandedTowardsTheNextSpecialMove() {
        return this.hitsLandedSinceTheLastSpecialMove;
    }

    public int specialMovesBegun() {
        return this.specialMovesBegun;
    }

    public int quickChargesBegun() {
        return this.quickChargesBegun;
    }

    public boolean isChargingASpecialMove() {
        return this.moveBeingCharged != null;
    }

    public int ticksCharged() {
        return this.moveBeingCharged == null ? 0 : this.ticksCharged;
    }

    public double furthestItsNextMoveMayBeginFrom(double furthestAnOrdinaryMoveBeginsFrom) {
        if (!usesSpecialMoves) {
            return furthestAnOrdinaryMoveBeginsFrom;
        }
        try {
            EpicFightSpecialMoves.SpecialMove earned = this.specialMoveThatIsEarned();
            return earned == null ? furthestAnOrdinaryMoveBeginsFrom : Math.max(furthestAnOrdinaryMoveBeginsFrom, earned.furthestItMayBeginFrom());
        } catch (RuntimeException | LinkageError failure) {
            giveUpSpecialMoves(failure);
            return furthestAnOrdinaryMoveBeginsFrom;
        }
    }

    @Override
    public LivingEntity getTarget() {
        LivingEntity aimedAt = this.creatureTheMoveIsAimedAt;
        return aimedAt != null && aimedAt.isAlive() ? aimedAt : this.original.getTarget();
    }

    private void strikeTheAimedTargetTheWeaponSwungOver() {
        LivingEntity aimedAt = this.getTarget();
        AnimationPlayer player = this.getServerAnimator().animationPlayer;
        if (aimedAt == null || !aimedAt.isAlive() || !(player.getRealAnimation().get() instanceof AttackAnimation move)) {
            return;
        }
        AttackAnimation.Phase strike = move.getPhaseByTime(player.getElapsedTime());
        InteractionHand hand = strike.effectiveHand(this);
        boolean owed = AttackMovePhases.owesTheAimedTargetAHit(
                this.getCurrentlyAttackTriedEntities().contains(aimedAt),
                this.getCurrentlyActuallyHitEntities().size(),
                this.getMaxStrikes(hand),
                this.original.isWithinMeleeAttackRange(aimedAt) && this.original.canSeeToStrike(aimedAt));
        if (!owed || this.isTargetInvulnerable(aimedAt)) {
            return;
        }
        EpicFightDamageSource blow = move.getEpicFightDamageSource(this, aimedAt, strike);
        int hurtCooldown = aimedAt.invulnerableTime;
        aimedAt.invulnerableTime = 0;
        AttackResult result = this.attack(blow, aimedAt, hand);
        aimedAt.invulnerableTime = hurtCooldown;
        this.getCurrentlyAttackTriedEntities().add(aimedAt);
        if (result.resultType.shouldCount()) {
            this.getCurrentlyActuallyHitEntities().add(aimedAt);
        }
    }

    public AttackTurn beginTheNextAttackMoveAt(Entity struck) {
        LivingEntity creature = creatureOf(struck);
        if (creature == null) {
            return AttackTurn.NO_MOVE_FITS;
        }
        if (this.moveBeingCharged != null || this.owesTheSecondStrike || this.defence.guardsInsteadOfSwinging()) {
            return AttackTurn.MID_MOVE;
        }
        LivingEntity aimOfTheMoveUnderWay = this.creatureTheMoveIsAimedAt;
        this.creatureTheMoveIsAimedAt = creature;
        AttackTurn turn = AttackTurn.NO_MOVE_FITS;
        try {
            turn = this.beginTheNextAttackMove(creature);
        } finally {
            if (turn != AttackTurn.STARTED) {
                this.creatureTheMoveIsAimedAt = aimOfTheMoveUnderWay;
            }
        }
        return turn;
    }

    private AttackTurn beginTheNextAttackMove(LivingEntity creature) {
        CombatBehaviors<HumanoidMobPatch<?>> moves = this.movesForTheHeldWeapon();
        EntityState state = this.getEntityState();
        boolean mayFollowTheMoveUnderWay = moves.hasActivatedMove() && state.canBasicAttack();
        if (moves.hasActivatedMove() && !mayFollowTheMoveUnderWay) {
            return AttackTurn.MID_MOVE;
        }
        if ((mayFollowTheMoveUnderWay || !state.inaction()) && this.beginASpecialMoveAt(creature)) {
            return AttackTurn.STARTED;
        }
        if (mayFollowTheMoveUnderWay) {
            CombatBehaviors.Behavior<HumanoidMobPatch<?>> nextOfTheSeries = moves.tryProceed();
            if (nextOfTheSeries != null) {
                nextOfTheSeries.execute(this);
                return AttackTurn.STARTED;
            }
        }
        boolean goesOnAfterItsSpecialMove = SpecialMoveRules.mayGoOnWithItsCombo(
                this.specialMoveUnderWay != null && this.specialMoveUnderWay.letsTheComboGoOn(), state.canBasicAttack());
        if (state.inaction() && !goesOnAfterItsSpecialMove) {
            return AttackTurn.MID_MOVE;
        }
        CombatBehaviors.Behavior<HumanoidMobPatch<?>> firstOfASeries = moves.selectRandomBehaviorSeries();
        if (firstOfASeries == null) {
            return AttackTurn.NO_MOVE_FITS;
        }
        firstOfASeries.execute(this);
        return AttackTurn.STARTED;
    }

    private CombatBehaviors<HumanoidMobPatch<?>> movesForTheHeldWeapon() {
        Item mainHand = this.original.getMainHandItem().getItem();
        Item offHand = this.original.getOffhandItem().getItem();
        if (this.attackMoves == null || mainHand != this.mainHandTheMovesSuit || offHand != this.offHandTheMovesSuit) {
            this.attackMoves = this.getHoldingItemWeaponMotionBuilder().build(this);
            this.mainHandTheMovesSuit = mainHand;
            this.offHandTheMovesSuit = offHand;
            this.knowsTheSpecialMoveOfTheHeldWeapon = false;
        }
        return this.attackMoves;
    }

    public boolean isSwingingTowardsContact() {
        return AttackMovePhases.isSwingingTowardsContact(this.getEntityState().getLevel());
    }

    public boolean isHeldByItsAttackMove() {
        return (this.getEntityState().movementLocked() && this.isPlayingAnAttackMove()) || this.defence.holdsTheCompanionStill();
    }

    @Override
    public AttackResult tryHurt(DamageSource blow, float damage) {
        AttackResult result = super.tryHurt(blow, damage);
        if (this.isLogicalClient()) {
            return result;
        }
        if (result.resultType == AttackResult.ResultType.MISSED && this.defence.isDodging()) {
            this.passives.aDodgeAvoidedAHit(this.original.getBoundingBox().getCenter());
        }
        if (result.resultType != AttackResult.ResultType.SUCCESS) {
            return result;
        }
        return this.defence.blocks(blow, damage) ? AttackResult.blocked(damage) : result;
    }

    @Override
    public void onDodgeSuccess(DamageSource blow, Vec3 whereItFell) {
        super.onDodgeSuccess(blow, whereItFell);
        if (!this.isLogicalClient()) {
            this.passives.aDodgeAvoidedAHit(whereItFell);
        }
    }

    EpicFightCompanionPassives passives() {
        return this.passives;
    }

    CompanionStamina staminaPool() {
        return this.defence.stamina();
    }

    public float stamina() {
        return this.defence.stamina().points();
    }

    public float mostStamina() {
        return this.defence.stamina().most();
    }

    public void spendStamina(float points) {
        this.defence.stamina().pay(points);
    }

    public boolean isWindingUpAnAttackMove() {
        return this.getEntityState().getLevel() == PassiveRules.PHASE_OF_A_MOVE_BEFORE_ITS_CONTACT;
    }

    public int blowsParried() {
        return this.defence.blowsParried();
    }

    public int heavyBlowsSoftened() {
        return this.defence.heavyBlowsSoftened();
    }

    public int timesThePassiveTookEffect() {
        return this.passives.timesItTookEffect();
    }

    public void setStamina(float points) {
        this.defence.stamina().setPoints(points);
    }

    public boolean isGuardUp() {
        return this.defence.isGuardUp();
    }

    public int dodgesBegun() {
        return this.defence.dodgesBegun();
    }

    public int blowsBlocked() {
        return this.defence.blowsBlocked();
    }

    public int guardsBroken() {
        return this.defence.guardsBroken();
    }

    boolean isPlayingAnAttackMove() {
        return this.getServerAnimator().animationPlayer.getRealAnimation().get() instanceof AttackAnimation;
    }

    public String nameOfTheMoveUnderWay() {
        if (this.moveBeingCharged != null) {
            return this.moveBeingCharged.name();
        }
        AssetAccessor<? extends DynamicAnimation> move = this.getServerAnimator().animationPlayer.getRealAnimation();
        return move.get() instanceof AttackAnimation ? move.registryName().toString() : "";
    }

    @Override
    public AttackResult attack(EpicFightDamageSource damageSource, Entity target, InteractionHand hand) {
        AttackResult result = EpicFightCombatBridge.whileDeliveringAHit(() -> super.attack(damageSource, target, InteractionHand.MAIN_HAND));
        if (result.resultType.dealtDamage() && this.specialMoveUnderWay == null) {
            this.hitsLandedSinceTheLastSpecialMove++;
        }
        if (result.resultType.dealtDamage()) {
            this.defence.forgetTheRowOfBlocks();
        }
        return result;
    }

    @Override
    public boolean isTargetInvulnerable(Entity target) {
        if (super.isTargetInvulnerable(target)) {
            return true;
        }
        LivingEntity creature = creatureOf(target);
        if (creature == null) {
            return true;
        }
        return creature != this.getTarget() && creature != this.original.getTarget() && !WideSwingTargets.mayCatch(this.original, creature);
    }

    private static LivingEntity creatureOf(Entity struck) {
        if (struck instanceof LivingEntity creature) {
            return creature;
        }
        return struck instanceof PartEntity<?> part && part.getParent() instanceof LivingEntity whole ? whole : null;
    }

    private void measureTheLastStep() {
        CompanionEntity companion = this.original;
        if (this.tracksItsSteps) {
            double crossedX = companion.getX() - this.lastX;
            double crossedZ = companion.getZ() - this.lastZ;
            this.stride.record(Math.sqrt(crossedX * crossedX + crossedZ * crossedZ));
            this.blocksFallenThisTick = this.lastY - companion.getY();
        }
        this.tracksItsSteps = true;
        this.lastX = companion.getX();
        this.lastY = companion.getY();
        this.lastZ = companion.getZ();
    }

    @Override
    public void updateMotion(boolean considerInaction) {
        boolean defeated = this.original.getHealth() <= 0.0F;
        if (!defeated && considerInaction && this.getEntityState().inaction()) {
            this.currentLivingMotion = LivingMotions.INACTION;
            this.currentCompositeMotion = LivingMotions.NONE;
            return;
        }
        if (!defeated && this.isShownHoldingACharge()) {
            return;
        }
        CompanionBodyMotion.Body body = CompanionBodyMotion.bodyOf(this.bodySnapshot(defeated));
        this.running = body == CompanionBodyMotion.Body.RUNNING;
        this.currentLivingMotion = livingMotionOf(body);
        if (!defeated && this.original.isGuardingWithItsWeapon()) {
            this.currentCompositeMotion = LivingMotions.BLOCK;
            return;
        }
        if (this.isReleasingAShot()) {
            this.currentCompositeMotion = LivingMotions.SHOT;
            return;
        }
        CompanionBodyMotion.Hands hands = CompanionBodyMotion.handsOf(this.handsSnapshot(defeated));
        this.currentCompositeMotion = hands == CompanionBodyMotion.Hands.FOLLOWING_THE_BODY ? this.currentLivingMotion : compositeMotionOf(hands);
    }

    private boolean isShownHoldingACharge() {
        return usesSpecialMoves && EpicFightSpecialMoves.isAChargingPose(this.<Animator>getAnimator().getPlayerFor(null).getRealAnimation());
    }

    public CompanionBodyMotion.BodySnapshot bodySnapshot(boolean defeated) {
        CompanionEntity companion = this.original;
        Entity vehicle = companion.getVehicle();
        return new CompanionBodyMotion.BodySnapshot(
                defeated,
                companion.isSleeping(),
                vehicle != null,
                vehicle instanceof LivingEntity,
                companion.onGround(),
                companion.onClimbable(),
                companion.isInWater() || companion.isInLava(),
                this.isAirborneState(),
                this.blocksFallenThisTick,
                this.stride.isUnderWay(),
                this.stride.usualBlocksPerTick(),
                this.running);
    }

    public CompanionBodyMotion.HandsSnapshot handsSnapshot(boolean defeated) {
        CompanionEntity companion = this.original;
        return new CompanionBodyMotion.HandsSnapshot(
                defeated,
                companion.isSleeping(),
                companion.isUsingItem() ? itemInUseOf(companion.getUseItem().getUseAnimation()) : CompanionBodyMotion.ItemInUse.NOTHING,
                CrossbowItem.isCharged(companion.getMainHandItem()),
                companion.swinging);
    }

    private boolean isReleasingAShot() {
        return this.getClientAnimator().getCompositeLayer(Layer.Priority.MIDDLE).animationPlayer.getRealAnimation().get().isReboundAnimation();
    }

    static CompanionBodyMotion.ItemInUse itemInUseOf(UseAnim useAnimation) {
        switch (useAnimation) {
            case BLOCK:
                return CompanionBodyMotion.ItemInUse.SHIELD;
            case BOW:
                return CompanionBodyMotion.ItemInUse.BOW;
            case CROSSBOW:
                return CompanionBodyMotion.ItemInUse.CROSSBOW;
            case DRINK:
                return CompanionBodyMotion.ItemInUse.DRINK;
            case EAT:
                return CompanionBodyMotion.ItemInUse.FOOD;
            case NONE:
                return CompanionBodyMotion.ItemInUse.NOTHING;
            default:
                return CompanionBodyMotion.ItemInUse.SOMETHING_ELSE;
        }
    }

    static LivingMotion livingMotionOf(CompanionBodyMotion.Body body) {
        switch (body) {
            case DEFEATED:
                return LivingMotions.DEATH;
            case ASLEEP:
                return LivingMotions.SLEEP;
            case RIDING_A_MOUNT:
                return LivingMotions.MOUNT;
            case SEATED_IN_A_VEHICLE:
                return LivingMotions.SIT;
            case CLIMBING:
                return LivingMotions.CLIMB;
            case AFLOAT:
                return LivingMotions.FLOAT;
            case FALLING:
                return LivingMotions.FALL;
            case RUNNING:
                return LivingMotions.RUN;
            case WALKING:
                return LivingMotions.WALK;
            default:
                return LivingMotions.IDLE;
        }
    }

    static LivingMotion compositeMotionOf(CompanionBodyMotion.Hands hands) {
        switch (hands) {
            case GUARDING:
                return LivingMotions.BLOCK_SHIELD;
            case DRAWING_A_BOW:
            case AIMING_A_LOADED_CROSSBOW:
                return LivingMotions.AIM;
            case LOADING_A_CROSSBOW:
                return LivingMotions.RELOAD;
            case DRINKING:
                return LivingMotions.DRINK;
            case EATING:
                return LivingMotions.EAT;
            case SWINGING:
                return LivingMotions.DIGGING;
            default:
                return LivingMotions.NONE;
        }
    }

    @Override
    public boolean overrideRender() {
        return !drawnTheUsualWay.test(this.original);
    }

    @Override
    public boolean isOutlineVisible(LocalPlayer viewer) {
        return markedAsATarget.test(this.original);
    }

    @Override
    public OpenMatrix4f getModelMatrix(float partialTicks) {
        CompanionEntity companion = this.original;
        float scale = companion.getScale();
        Direction bedFacing = companion.isSleeping() ? companion.getBedOrientation() : null;
        if (bedFacing == null) {
            OpenMatrix4f upright = super.getModelMatrix(partialTicks);
            return scale == 1.0F ? upright : upright.scale(scale, scale, scale);
        }
        float lyingYaw = bedFacing.getOpposite().toYRot();
        return MathUtils.getModelMatrixIntegral(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, lyingYaw, lyingYaw, partialTicks, scale, scale, scale);
    }
}
