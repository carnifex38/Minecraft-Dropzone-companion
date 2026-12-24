package com.dorosz.dropzone.compat.epicfight;

import com.dorosz.dropzone.entity.DodgeStyle;
import net.minecraft.util.Mth;
import yesman.epicfight.api.animation.AnimationManager;
import yesman.epicfight.api.animation.Keyframe;
import yesman.epicfight.api.animation.types.DodgeAnimation;
import yesman.epicfight.api.utils.math.Vec3f;
import yesman.epicfight.gameasset.Animations;

public final class EpicFightDodges {
    public record DodgeMove(
            AnimationManager.AnimationAccessor<? extends DodgeAnimation> animation,
            float yawOfTheBody,
            double towardsX,
            double towardsZ,
            double blocks) {}

    private EpicFightDodges() {}

    public static DodgeMove awayFrom(DodgeStyle style, DefenceRules.Side side, double towardsTheThreatX, double towardsTheThreatZ) {
        double towardsX;
        double towardsZ;
        switch (side) {
            case LEFT:
                towardsX = towardsTheThreatZ;
                towardsZ = -towardsTheThreatX;
                break;
            case RIGHT:
                towardsX = -towardsTheThreatZ;
                towardsZ = towardsTheThreatX;
                break;
            default:
                towardsX = -towardsTheThreatX;
                towardsZ = -towardsTheThreatZ;
                break;
        }
        boolean rollsSideways = style == DodgeStyle.ROLL && side != DefenceRules.Side.BACK;
        AnimationManager.AnimationAccessor<? extends DodgeAnimation> animation = animationOf(style, side);
        float yaw = rollsSideways ? yawFacing(towardsX, towardsZ) : yawFacing(towardsTheThreatX, towardsTheThreatZ);
        return new DodgeMove(animation, yaw, towardsX, towardsZ, blocksTravelledIn(animation));
    }

    private static AnimationManager.AnimationAccessor<? extends DodgeAnimation> animationOf(DodgeStyle style, DefenceRules.Side side) {
        if (style == DodgeStyle.ROLL) {
            return side == DefenceRules.Side.BACK ? Animations.BIPED_ROLL_BACKWARD : Animations.BIPED_ROLL_FORWARD;
        }
        switch (side) {
            case LEFT:
                return Animations.BIPED_STEP_LEFT;
            case RIGHT:
                return Animations.BIPED_STEP_RIGHT;
            default:
                return Animations.BIPED_STEP_BACKWARD;
        }
    }

    private static float yawFacing(double towardsX, double towardsZ) {
        return (float) (Mth.atan2(towardsZ, towardsX) * Mth.RAD_TO_DEG) - 90.0F;
    }

    public static double blocksTravelledIn(AnimationManager.AnimationAccessor<? extends DodgeAnimation> animation) {
        double furthest = 0.0D;
        for (Keyframe keyframe : animation.get().getCoord().getKeyframes()) {
            Vec3f place = keyframe.transform().translation();
            furthest = Math.max(furthest, Math.sqrt(place.x * place.x + place.z * place.z));
        }
        return furthest;
    }
}
