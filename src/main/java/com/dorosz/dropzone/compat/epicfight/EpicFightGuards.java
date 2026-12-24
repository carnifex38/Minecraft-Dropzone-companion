package com.dorosz.dropzone.compat.epicfight;

import java.util.List;
import net.minecraft.world.InteractionHand;
import yesman.epicfight.api.animation.AnimationManager;
import yesman.epicfight.api.animation.LivingMotions;
import yesman.epicfight.api.animation.types.StaticAnimation;
import yesman.epicfight.api.asset.AssetAccessor;
import yesman.epicfight.gameasset.Animations;
import yesman.epicfight.world.capabilities.item.CapabilityItem;
import yesman.epicfight.world.capabilities.item.WeaponCapability;

public final class EpicFightGuards {
    public record GuardMoves(
            boolean withAShield,
            AnimationManager.AnimationAccessor<? extends StaticAnimation> whenABlowIsBlocked,
            AnimationManager.AnimationAccessor<? extends StaticAnimation> whenTheGuardBreaks,
            List<AnimationManager.AnimationAccessor<? extends StaticAnimation>> whenABlowIsParried,
            boolean takesHeavyBlows) {
        public boolean parries() {
            return !this.whenABlowIsParried.isEmpty();
        }

        public AnimationManager.AnimationAccessor<? extends StaticAnimation> whenABlowIsParried(int parriesBefore) {
            return this.whenABlowIsParried.get(Math.floorMod(parriesBefore, this.whenABlowIsParried.size()));
        }
    }

    private EpicFightGuards() {}

    public static GuardMoves ofWhatIsHeldBy(EpicFightCompanionPatch body) {
        if (body.getOriginal().hasShieldInOffhand()) {
            return new GuardMoves(true, Animations.BIPED_HIT_SHIELD, Animations.BIPED_COMMON_NEUTRALIZED, List.of(), false);
        }
        if (!(body.getHoldingItemCapability(InteractionHand.MAIN_HAND) instanceof WeaponCapability weapon) || weapon.isEmpty()) {
            return null;
        }
        AssetAccessor<? extends StaticAnimation> guardPose = weapon.getLivingMotionModifier(body, InteractionHand.MAIN_HAND).get(LivingMotions.BLOCK);
        if (guardPose == null) {
            return null;
        }
        CapabilityItem.WeaponCategories kind = weapon.getWeaponCategory() instanceof CapabilityItem.WeaponCategories known ? known : null;
        boolean inOneHand = weapon.getStyle(body) == CapabilityItem.Styles.ONE_HAND;
        boolean inTwoHands = weapon.getStyle(body) == CapabilityItem.Styles.TWO_HAND;
        GuardMoves plain = ofTheGuardPose(guardPose);
        if (plain == null) {
            plain = kind == null ? null : ofTheKind(kind, inOneHand);
        }
        if (plain == null || kind == null) {
            return plain;
        }
        return new GuardMoves(
                false, plain.whenABlowIsBlocked(), plain.whenTheGuardBreaks(), parriesOf(kind, inOneHand), takesHeavyBlowsWith(kind, inTwoHands));
    }

    private static List<AnimationManager.AnimationAccessor<? extends StaticAnimation>> parriesOf(
            CapabilityItem.WeaponCategories kind, boolean inOneHand) {
        switch (kind) {
            case SWORD:
                return inOneHand
                        ? List.of(Animations.SWORD_GUARD_ACTIVE_HIT1, Animations.SWORD_GUARD_ACTIVE_HIT2)
                        : List.of(Animations.SWORD_GUARD_ACTIVE_HIT2, Animations.SWORD_GUARD_ACTIVE_HIT3);
            case LONGSWORD:
            case TACHI:
                return List.of(Animations.LONGSWORD_GUARD_ACTIVE_HIT1, Animations.LONGSWORD_GUARD_ACTIVE_HIT2);
            case UCHIGATANA:
                return List.of(Animations.SWORD_GUARD_ACTIVE_HIT1, Animations.SWORD_GUARD_ACTIVE_HIT2);
            default:
                return List.of();
        }
    }

    private static boolean takesHeavyBlowsWith(CapabilityItem.WeaponCategories kind, boolean inTwoHands) {
        switch (kind) {
            case LONGSWORD:
            case TACHI:
            case GREATSWORD:
                return true;
            case SPEAR:
                return inTwoHands;
            default:
                return false;
        }
    }

    private static GuardMoves ofTheKind(CapabilityItem.WeaponCategories kind, boolean inOneHand) {
        switch (kind) {
            case AXE:
                return withTheWeapon(Animations.SWORD_GUARD_HIT, Animations.BIPED_COMMON_NEUTRALIZED);
            case SWORD:
                return withTheWeapon(inOneHand ? Animations.SWORD_GUARD_HIT : Animations.SWORD_DUAL_GUARD_HIT, Animations.BIPED_COMMON_NEUTRALIZED);
            case LONGSWORD:
            case TACHI:
                return withTheWeapon(Animations.LONGSWORD_GUARD_HIT, Animations.BIPED_COMMON_NEUTRALIZED);
            case UCHIGATANA:
                return withTheWeapon(Animations.UCHIGATANA_GUARD_HIT, Animations.BIPED_COMMON_NEUTRALIZED);
            case GREATSWORD:
                return withTheWeapon(Animations.GREATSWORD_GUARD_HIT, Animations.GREATSWORD_GUARD_BREAK);
            case SPEAR:
                return withTheWeapon(Animations.SPEAR_GUARD_HIT, Animations.BIPED_COMMON_NEUTRALIZED);
            default:
                return null;
        }
    }

    private static GuardMoves ofTheGuardPose(AssetAccessor<? extends StaticAnimation> guardPose) {
        if (guardPose.equals(Animations.SWORD_GUARD)) {
            return withTheWeapon(Animations.SWORD_GUARD_HIT, Animations.BIPED_COMMON_NEUTRALIZED);
        }
        if (guardPose.equals(Animations.SWORD_DUAL_GUARD)) {
            return withTheWeapon(Animations.SWORD_DUAL_GUARD_HIT, Animations.BIPED_COMMON_NEUTRALIZED);
        }
        if (guardPose.equals(Animations.LONGSWORD_GUARD)) {
            return withTheWeapon(Animations.LONGSWORD_GUARD_HIT, Animations.BIPED_COMMON_NEUTRALIZED);
        }
        if (guardPose.equals(Animations.UCHIGATANA_GUARD)) {
            return withTheWeapon(Animations.UCHIGATANA_GUARD_HIT, Animations.BIPED_COMMON_NEUTRALIZED);
        }
        if (guardPose.equals(Animations.GREATSWORD_GUARD)) {
            return withTheWeapon(Animations.GREATSWORD_GUARD_HIT, Animations.GREATSWORD_GUARD_BREAK);
        }
        if (guardPose.equals(Animations.SPEAR_GUARD)) {
            return withTheWeapon(Animations.SPEAR_GUARD_HIT, Animations.BIPED_COMMON_NEUTRALIZED);
        }
        return null;
    }

    private static GuardMoves withTheWeapon(
            AnimationManager.AnimationAccessor<? extends StaticAnimation> whenABlowIsBlocked,
            AnimationManager.AnimationAccessor<? extends StaticAnimation> whenTheGuardBreaks) {
        return new GuardMoves(false, whenABlowIsBlocked, whenTheGuardBreaks, List.of(), false);
    }
}
