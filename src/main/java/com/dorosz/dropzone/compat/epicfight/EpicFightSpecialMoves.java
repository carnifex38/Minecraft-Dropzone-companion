package com.dorosz.dropzone.compat.epicfight;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import yesman.epicfight.api.animation.AnimationManager;
import yesman.epicfight.api.animation.Keyframe;
import yesman.epicfight.api.animation.types.AttackAnimation;
import yesman.epicfight.api.animation.types.DynamicAnimation;
import yesman.epicfight.api.animation.types.StaticAnimation;
import yesman.epicfight.api.asset.AssetAccessor;
import yesman.epicfight.api.ex_cap.data.Moveset;
import yesman.epicfight.gameasset.Animations;
import yesman.epicfight.skill.Skill;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;
import yesman.epicfight.world.capabilities.item.WeaponCapability;

public final class EpicFightSpecialMoves {
    public record SpecialMove(
            SpecialMoveRules.Timing timing,
            List<AnimationManager.AnimationAccessor<? extends AttackAnimation>> strikesThatTakeTurns,
            AnimationManager.AnimationAccessor<? extends StaticAnimation> charging,
            double reach,
            AnimationManager.AnimationAccessor<? extends AttackAnimation> secondStrike,
            boolean letsTheComboGoOn) {
        public AnimationManager.AnimationAccessor<? extends AttackAnimation> strike() {
            return this.strikesThatTakeTurns.get(0);
        }

        public AnimationManager.AnimationAccessor<? extends AttackAnimation> strikeAfter(int specialMovesStruckBefore) {
            return this.strikesThatTakeTurns.get(SpecialMoveRules.turnAmong(this.strikesThatTakeTurns.size(), specialMovesStruckBefore));
        }

        public boolean hasASecondStrike() {
            return this.secondStrike != null;
        }

        public boolean isItsSecondStrike(AssetAccessor<? extends DynamicAnimation> playing) {
            return this.secondStrike != null && this.secondStrike.get() == playing.get();
        }

        public double furthestItMayBeginFrom() {
            return SpecialMoveRules.furthestItMayBeginFrom(this.timing, this.reach);
        }

        public double blocksItsStrikeTravelsAt(int power) {
            if (this.timing == SpecialMoveRules.Timing.QUICK) {
                return 0.0D;
            }
            Keyframe[] travel = this.strike().get().getCoord().getKeyframes();
            if (this.charging == null) {
                double[] forward = new double[travel.length];
                for (int keyframe = 0; keyframe < travel.length; keyframe++) {
                    forward[keyframe] = travel[keyframe].transform().translation().z;
                }
                return SpecialMoveRules.furthestAStrikeCarriesItsUser(forward);
            }
            if (travel.length <= LAST_KEYFRAME_A_WHIRLWIND_CHARGE_STRETCHES) {
                return 0.0D;
            }
            return SpecialMoveRules.blocksAStretchedDashTravels(
                    travel[0].transform().translation().z,
                    travel[LAST_KEYFRAME_A_WHIRLWIND_CHARGE_STRETCHES].transform().translation().z,
                    travel[travel.length - 1].transform().translation().z,
                    STRETCH_OF_A_WHIRLWIND_WITHOUT_A_CHARGE + power / POWER_THAT_ADDS_ONE_TO_THE_STRETCH);
        }

        public String name() {
            return this.strike().registryName().toString();
        }
    }

    public record HeldMove(SpecialMove move, float chargeItNeeds) {}

    private static final String EPIC_FIGHT = "epicfight";
    private static final int LAST_KEYFRAME_A_WHIRLWIND_CHARGE_STRETCHES = 2;
    private static final double STRETCH_OF_A_WHIRLWIND_WITHOUT_A_CHARGE = 0.6666D;
    private static final double POWER_THAT_ADDS_ONE_TO_THE_STRETCH = 5.0D;

    private static Map<ResourceLocation, SpecialMove> bySkill;

    private EpicFightSpecialMoves() {}

    public static HeldMove ofTheWeaponHeldBy(LivingEntityPatch<?> body) {
        if (!(body.getHoldingItemCapability(InteractionHand.MAIN_HAND) instanceof WeaponCapability weapon) || weapon.isEmpty()) {
            return null;
        }
        Moveset moves = weapon.getCurrentSet(body);
        if (moves == null || moves.getWeaponInnateSkill() == null) {
            return null;
        }
        Skill skill = skillThatNeedsNoPlayer(moves, body.getOriginal().getMainHandItem());
        SpecialMove move = skill == null ? null : table().get(skill.getRegistryName());
        return move == null ? null : new HeldMove(move, skill.getConsumption());
    }

    public static boolean isAChargingPose(AssetAccessor<? extends StaticAnimation> playing) {
        for (SpecialMove move : table().values()) {
            if (move.charging() != null && move.charging().get() == playing.get()) {
                return true;
            }
        }
        return false;
    }

    private static Skill skillThatNeedsNoPlayer(Moveset moves, ItemStack held) {
        try {
            return moves.getWeaponInnateSkill().apply(held, null);
        } catch (NullPointerException chosenByThePlayerHoldingIt) {
            return null;
        }
    }

    private static synchronized Map<ResourceLocation, SpecialMove> table() {
        if (bySkill == null) {
            Map<ResourceLocation, SpecialMove> moves = new HashMap<>();
            moves.put(skill("sweeping_edge"), quick(Animations.SWEEPING_EDGE, 2.5D));
            moves.put(skill("dancing_edge"), quick(Animations.DANCING_EDGE, 2.5D));
            moves.put(skill("heartpiercer"), quick(Animations.HEARTPIERCER, 3.0D));
            moves.put(skill("the_guillotine"), slow(Animations.THE_GUILLOTINE, 2.0D));
            moves.put(skill("battojutsu"), slow(Animations.BATTOJUTSU, 3.0D));
            moves.put(skill("steel_whirlwind"), new SpecialMove(
                    SpecialMoveRules.Timing.CHARGED, List.of(Animations.STEEL_WHIRLWIND), Animations.STEEL_WHIRLWIND_CHARGING, 2.0D, null, false));
            moves.put(skill("eviscerate"), new SpecialMove(
                    SpecialMoveRules.Timing.QUICK, List.of(Animations.EVISCERATE_FIRST), null, 1.75D, Animations.EVISCERATE_SECOND, false));
            moves.put(skill("rushing_tempo"), new SpecialMove(
                    SpecialMoveRules.Timing.QUICK, List.of(Animations.RUSHING_TEMPO1, Animations.RUSHING_TEMPO2), null, 2.5D, null, true));
            bySkill = moves;
        }
        return bySkill;
    }

    private static ResourceLocation skill(String path) {
        return ResourceLocation.fromNamespaceAndPath(EPIC_FIGHT, path);
    }

    private static SpecialMove quick(AnimationManager.AnimationAccessor<? extends AttackAnimation> strike, double reach) {
        return new SpecialMove(SpecialMoveRules.Timing.QUICK, List.of(strike), null, reach, null, false);
    }

    private static SpecialMove slow(AnimationManager.AnimationAccessor<? extends AttackAnimation> strike, double reach) {
        return new SpecialMove(SpecialMoveRules.Timing.SLOW, List.of(strike), null, reach, null, false);
    }
}
