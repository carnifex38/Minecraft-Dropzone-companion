package com.dorosz.dropzone.growth.effect;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

import com.dorosz.dropzone.growth.GrowthMeter;
import com.dorosz.dropzone.growth.data.GrowthDefinitions;
import com.dorosz.dropzone.growth.data.PerkDefinition;
import com.dorosz.dropzone.growth.data.TreeDefinition;
import com.dorosz.dropzone.growth.state.CompanionGrowth;
import com.dorosz.dropzone.social.RelationshipTier;

public final class ActiveGrowthCompiler {
    public static final int MASTERY_LAST_TIER_INDEX = 3;

    private ActiveGrowthCompiler() {}

    public record Inputs(
            GrowthDefinitions definitions,
            Optional<TreeDefinition> tree,
            CompanionGrowth growth,
            int combatLevel,
            RelationshipTier bondTier,
            Predicate<String> attributeKnown
    ) {}

    private record PickedPerk(PerkDefinition perk, int tierIndex) {}

    public static ActiveGrowth compile(Inputs inputs) {
        return compile(inputs, meter -> true);
    }

    public static ActiveGrowth compile(Inputs inputs, Predicate<GrowthMeter> metersInForce) {
        if (!inputs.definitions().rules().enabled() || inputs.tree().isEmpty() || inputs.growth().pickCount() == 0) {
            return ActiveGrowth.NONE;
        }
        List<PickedPerk> picked = pickedPerks(inputs, metersInForce);
        double masteryFactor = masteryFactor(picked);
        ActiveGrowth.Builder builder = new ActiveGrowth.Builder();
        for (PickedPerk entry : picked) {
            double strength = entry.tierIndex() <= MASTERY_LAST_TIER_INDEX ? masteryFactor : 1.0D;
            for (GrowthEffect effect : entry.perk().effects()) {
                if (effect instanceof GrowthEffect.Mastery) {
                    continue;
                }
                GrowthEffect scaled = strength == 1.0D ? effect : effect.withStrength(strength);
                add(builder, scaled, ActiveGrowth.NO_WINDOW, inputs);
            }
        }
        ActiveGrowth compiled = builder.build();
        return compiled.isInert() ? ActiveGrowth.NONE : compiled;
    }

    private static List<PickedPerk> pickedPerks(Inputs inputs, Predicate<GrowthMeter> metersInForce) {
        List<PickedPerk> picked = new ArrayList<>();
        for (TreeDefinition.Track track : inputs.tree().get().tracks()) {
            if (!metersInForce.test(track.meter())) {
                continue;
            }
            for (int tierIndex = 0; tierIndex < track.tiers().size(); tierIndex++) {
                Optional<String> perkId = inputs.growth().pickAt(track.id(), tierIndex);
                if (perkId.isEmpty()) {
                    continue;
                }
                TreeDefinition.Tier tier = track.tiers().get(tierIndex);
                if (!tier.unlock().isReached(track.meter(), inputs.combatLevel(), inputs.bondTier())
                        || !offers(tier, perkId.get())
                        || !inputs.definitions().isPerkUsable(perkId.get())) {
                    continue;
                }
                PickedPerk entry = new PickedPerk(inputs.definitions().perk(perkId.get()).orElseThrow(), tierIndex);
                picked.add(entry);
            }
        }
        return picked;
    }

    private static boolean offers(TreeDefinition.Tier tier, String perkId) {
        for (TreeDefinition.Slot slot : tier.slots()) {
            for (TreeDefinition.Option option : slot.options()) {
                if (option.perkId().equals(perkId)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static double masteryFactor(List<PickedPerk> picked) {
        double factor = 1.0D;
        for (PickedPerk entry : picked) {
            for (GrowthEffect effect : entry.perk().effects()) {
                if (effect instanceof GrowthEffect.Mastery mastery) {
                    factor *= mastery.factor();
                }
            }
        }
        return factor;
    }

    private static void add(ActiveGrowth.Builder builder, GrowthEffect effect, int windowSlot, Inputs inputs) {
        switch (effect) {
            case GrowthEffect.Attribute attribute -> addAttribute(builder, attribute, windowSlot, inputs);
            case GrowthEffect.DamageDealt dealt -> addDealt(builder, dealt, windowSlot, inputs.combatLevel());
            case GrowthEffect.DamageTaken taken -> builder.addTaken(new ActiveGrowth.TakenTerm(
                    taken.reduction(), taken.when(), taken.damageTag().orElse(""), windowSlot));
            case GrowthEffect.HealOnHit heal -> builder.addHealOnHit(heal.fraction());
            case GrowthEffect.SurviveLethal survive -> builder.setSurviveLethal(
                    new ActiveGrowth.SurviveSpec(survive.leaveHealth(), survive.cooldownTicks()));
            case GrowthEffect.Streak streak -> builder.setStreak(new ActiveGrowth.StreakSpec(
                    streak.bonus(), streak.hits(), streak.windowTicks(), streak.durationTicks()));
            case GrowthEffect.KillStacks stacks -> builder.setStacks(new ActiveGrowth.StackSpec(
                    stacks.bonus(), stacks.maxStacks(), stacks.durationTicks()));
            case GrowthEffect.OwnerHurtWindow window -> {
                int slot = builder.addWindow(new ActiveGrowth.WindowSpec(
                        window.ownerBelow(), window.durationTicks(), window.cooldownTicks()));
                for (GrowthEffect nested : window.effects()) {
                    add(builder, nested, slot, inputs);
                }
            }
            case GrowthEffect.Regen regen -> builder.setRegen(new ActiveGrowth.RegenSpec(
                    regen.hearts() * 2.0D, regen.intervalTicks(), regen.when()));
            case GrowthEffect.Arrow arrow -> builder.addArrow(arrow.speedMultiplier(), arrow.pierceLevel());
            case GrowthEffect.BowInterval bow -> builder.addBowInterval(bow.minAttackInterval());
            case GrowthEffect.TargetMark mark -> builder.setMark(new ActiveGrowth.MarkSpec(mark.bonus(), mark.durationTicks()));
            case GrowthEffect.AuraDamageTaken aura -> builder.setAura(new ActiveGrowth.AuraSpec(aura.reduction(), aura.radius()));
            case GrowthEffect.DialogueWeight weight -> builder.addDialogueWeights(weight.weights());
            case GrowthEffect.Mastery mastery -> {
            }
        }
    }

    private static void addAttribute(ActiveGrowth.Builder builder, GrowthEffect.Attribute attribute, int windowSlot, Inputs inputs) {
        if (!inputs.attributeKnown().test(attribute.attributeId())) {
            return;
        }
        double amount = attribute.amount();
        if (attribute.levelScale().isPresent()) {
            amount *= attribute.levelScale().get().levelsPast(inputs.combatLevel());
        }
        if (amount == 0.0D) {
            return;
        }
        builder.addAttribute(new ActiveGrowth.AttributeTerm(
                attribute.attributeId(), attribute.operation(), amount, attribute.when().nearOwnerRadius(), windowSlot));
    }

    private static void addDealt(ActiveGrowth.Builder builder, GrowthEffect.DamageDealt dealt, int windowSlot, int combatLevel) {
        double bonus = dealt.bonus();
        if (dealt.levelScale().isPresent()) {
            bonus *= dealt.levelScale().get().levelsPast(combatLevel);
        }
        if (bonus == 0.0D) {
            return;
        }
        double radius = dealt.perEnemyWithin().map(GrowthEffect.PerEnemy::radius).orElse(0.0D);
        int max = dealt.perEnemyWithin().map(GrowthEffect.PerEnemy::max).orElse(0);
        builder.addDealt(new ActiveGrowth.DealtTerm(bonus, dealt.when(), radius, max, windowSlot));
    }
}
