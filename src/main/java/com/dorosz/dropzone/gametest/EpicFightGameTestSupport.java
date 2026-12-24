package com.dorosz.dropzone.gametest;

import com.dorosz.dropzone.compat.epicfight.EpicFightCompanionPatch;
import com.dorosz.dropzone.compat.epicfight.EpicFightDodges;
import com.dorosz.dropzone.compat.epicfight.EpicFightWeapons;
import com.dorosz.dropzone.entity.CompanionEntity;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.item.ItemStack;
import yesman.epicfight.api.animation.Animator;
import yesman.epicfight.gameasset.Animations;
import yesman.epicfight.registry.entries.EpicFightAttributes;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;
import yesman.epicfight.world.damagesource.EpicFightDamageSources;
import yesman.epicfight.world.damagesource.StunType;
import yesman.epicfight.world.entity.ai.goal.AnimatedAttackGoal;
import yesman.epicfight.world.entity.ai.goal.TargetChasingGoal;

final class EpicFightGameTestSupport {
    private static final float STAGGER_SECONDS = 0.3F;

    private EpicFightGameTestSupport() {}

    static boolean hasTheCompanionBody(CompanionEntity companion) {
        return bodyOf(companion) != null;
    }

    static boolean hasAnEpicFightBody(Mob mob) {
        return EpicFightCapabilities.getEntityPatch(mob, LivingEntityPatch.class) != null;
    }

    static boolean hasAnEpicFightAttackGoal(Mob mob) {
        for (WrappedGoal wrapped : mob.goalSelector.getAvailableGoals()) {
            Goal goal = wrapped.getGoal();
            if (goal instanceof AnimatedAttackGoal || goal instanceof TargetChasingGoal) {
                return true;
            }
        }
        return false;
    }

    static boolean needsBothHandsByEpicFightsRule(ItemStack weapon) {
        return EpicFightWeapons.occupiesBothHands(weapon);
    }

    static boolean stagger(CompanionEntity companion) {
        EpicFightCompanionPatch body = bodyOf(companion);
        return body != null && body.applyStun(StunType.SHORT, STAGGER_SECONDS);
    }

    static boolean isStaggering(CompanionEntity companion) {
        EpicFightCompanionPatch body = bodyOf(companion);
        return body != null && body.isStunned();
    }

    static void creditLandedHits(CompanionEntity companion, int hits) {
        bodyOf(companion).creditLandedHits(hits);
    }

    static boolean knockDown(Mob mob) {
        LivingEntityPatch<?> body = EpicFightCapabilities.getEntityPatch(mob, LivingEntityPatch.class);
        return body != null && body.applyStun(StunType.KNOCKDOWN, 0.0F);
    }

    static boolean isDown(Mob mob) {
        LivingEntityPatch<?> body = EpicFightCapabilities.getEntityPatch(mob, LivingEntityPatch.class);
        return body != null && body.getEntityState().knockDown();
    }

    static int specialMovesBegun(CompanionEntity companion) {
        return bodyOf(companion).specialMovesBegun();
    }

    static Map<String, String> animationsTheWeaponInHandGivesAPlayer(CompanionEntity companion) {
        EpicFightCompanionPatch body = bodyOf(companion);
        Map<String, String> byMotion = new TreeMap<>();
        body.getHoldingItemCapability(InteractionHand.MAIN_HAND).getLivingMotionModifier(body, InteractionHand.MAIN_HAND)
                .forEach((motion, animation) -> byMotion.put(motion.toString(), animation.registryName().toString()));
        return byMotion;
    }

    static Map<String, String> animationsTheCompanionMovesWith(CompanionEntity companion) {
        Map<String, String> byMotion = new TreeMap<>();
        bodyOf(companion).<Animator>getAnimator().getLivingAnimations()
                .forEach((motion, animation) -> byMotion.put(motion.toString(), animation.registryName().toString()));
        return byMotion;
    }

    static int quickChargesBegun(CompanionEntity companion) {
        return bodyOf(companion).quickChargesBegun();
    }

    static int hitsLandedTowardsTheNextSpecialMove(CompanionEntity companion) {
        return bodyOf(companion).hitsLandedTowardsTheNextSpecialMove();
    }

    static boolean isChargingASpecialMove(CompanionEntity companion) {
        return bodyOf(companion).isChargingASpecialMove();
    }

    static int ticksCharged(CompanionEntity companion) {
        return bodyOf(companion).ticksCharged();
    }

    static String nameOfTheMoveUnderWay(CompanionEntity companion) {
        return bodyOf(companion).nameOfTheMoveUnderWay();
    }

    static float stamina(CompanionEntity companion) {
        return bodyOf(companion).stamina();
    }

    static void setStamina(CompanionEntity companion, float points) {
        bodyOf(companion).setStamina(points);
    }

    static int dodgesBegun(CompanionEntity companion) {
        return bodyOf(companion).dodgesBegun();
    }

    static int blowsBlocked(CompanionEntity companion) {
        return bodyOf(companion).blowsBlocked();
    }

    static int guardsBroken(CompanionEntity companion) {
        return bodyOf(companion).guardsBroken();
    }

    static boolean isGuardUp(CompanionEntity companion) {
        return bodyOf(companion).isGuardUp();
    }

    static int blowsParried(CompanionEntity companion) {
        return bodyOf(companion).blowsParried();
    }

    static int heavyBlowsSoftened(CompanionEntity companion) {
        return bodyOf(companion).heavyBlowsSoftened();
    }

    static float mostStamina(CompanionEntity companion) {
        return bodyOf(companion).mostStamina();
    }

    static void spendStamina(CompanionEntity companion, float points) {
        bodyOf(companion).spendStamina(points);
    }

    static int timesThePassiveTookEffect(CompanionEntity companion) {
        return bodyOf(companion).timesThePassiveTookEffect();
    }

    static float attackSpeedOfTheBody(CompanionEntity companion) {
        return bodyOf(companion).getAttackSpeed(InteractionHand.MAIN_HAND);
    }

    static boolean isWindingUpAnAttackMove(CompanionEntity companion) {
        return bodyOf(companion).isWindingUpAnAttackMove();
    }

    static void strikeAsAnAttackMoveDoes(CompanionEntity companion, LivingEntity enemy) {
        enemy.invulnerableTime = 0;
        bodyOf(companion).attack(EpicFightDamageSources.mobAttack(companion), enemy, InteractionHand.MAIN_HAND);
    }

    static void strikeWithAnEpicFightBlow(Mob attacker, CompanionEntity companion, float damage) {
        companion.invulnerableTime = 0;
        companion.hurt(EpicFightDamageSources.mobAttack(attacker), damage);
    }

    static String motionOfTheHandsShownNow(CompanionEntity companion) {
        EpicFightCompanionPatch body = bodyOf(companion);
        body.updateMotion(false);
        return body.currentCompositeMotion.toString();
    }

    static String nameOfTheAnimationPlaying(CompanionEntity companion) {
        return bodyOf(companion).<Animator>getAnimator().getPlayerFor(null).getRealAnimation().registryName().toString();
    }

    static void makeItsBlowsHeavy(Mob mob, double impact) {
        mob.getAttribute(EpicFightAttributes.IMPACT).setBaseValue(impact);
    }

    static double blocksAStepBackCarriesItsUser() {
        return EpicFightDodges.blocksTravelledIn(Animations.BIPED_STEP_BACKWARD);
    }

    static double blocksARollBackCarriesItsUser() {
        return EpicFightDodges.blocksTravelledIn(Animations.BIPED_ROLL_BACKWARD);
    }

    private static EpicFightCompanionPatch bodyOf(CompanionEntity companion) {
        return EpicFightCapabilities.getEntityPatch(companion, EpicFightCompanionPatch.class);
    }
}
