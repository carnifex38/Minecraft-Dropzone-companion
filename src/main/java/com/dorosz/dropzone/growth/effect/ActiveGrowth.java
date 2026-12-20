package com.dorosz.dropzone.growth.effect;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import javax.annotation.Nullable;

public record ActiveGrowth(
        DealtTerm[] dealtTerms,
        TakenTerm[] takenTerms,
        AttributeTerm[] attributeTerms,
        WindowSpec[] windows,
        @Nullable StreakSpec streak,
        @Nullable StackSpec stacks,
        @Nullable SurviveSpec surviveLethal,
        @Nullable RegenSpec regen,
        @Nullable MarkSpec mark,
        @Nullable AuraSpec aura,
        double healOnHitFraction,
        double arrowSpeedMultiplier,
        int arrowPierceLevel,
        int bowMinAttackInterval,
        Map<String, Double> dialogueWeights
) {
    public static final int NO_WINDOW = -1;
    public static final int NO_BOW_INTERVAL = Integer.MAX_VALUE;
    public static final ActiveGrowth NONE = new Builder().build();

    public record DealtTerm(double bonus, EffectConditions when, double enemyRadius, int enemyMax, int windowSlot) {
        public boolean countsEnemies() {
            return this.enemyMax > 0;
        }
    }

    public record TakenTerm(double reduction, EffectConditions when, String damageTag, int windowSlot) {
        public boolean hasDamageTag() {
            return !this.damageTag.isEmpty();
        }
    }

    public record AttributeTerm(String attributeId, AttributeOperation operation, double amount, double nearOwnerRadius, int windowSlot) {
        public boolean isConditional() {
            return this.nearOwnerRadius != EffectConditions.UNSET || this.windowSlot != NO_WINDOW;
        }
    }

    public record WindowSpec(double ownerBelow, int durationTicks, int cooldownTicks) {}

    public record StreakSpec(double bonus, int hits, int windowTicks, int durationTicks) {}

    public record StackSpec(double bonus, int maxStacks, int durationTicks) {}

    public record SurviveSpec(double leaveHealth, int cooldownTicks) {}

    public record RegenSpec(double healthPerInterval, int intervalTicks, EffectConditions when) {}

    public record MarkSpec(double bonus, int durationTicks) {}

    public record AuraSpec(double reduction, double radius) {}

    public interface TagMatcher {
        boolean matches(String tagId);
    }

    public boolean isInert() {
        return this == NONE
                || this.dealtTerms.length == 0 && this.takenTerms.length == 0 && this.attributeTerms.length == 0
                && this.windows.length == 0 && this.streak == null && this.stacks == null && this.surviveLethal == null
                && this.regen == null && this.mark == null && this.aura == null && this.healOnHitFraction == 0.0D
                && this.arrowSpeedMultiplier == 1.0D && this.arrowPierceLevel == 0
                && this.bowMinAttackInterval == NO_BOW_INTERVAL && this.dialogueWeights.isEmpty();
    }

    public boolean needsPeriodicTick() {
        if (this.windows.length > 0 || this.regen != null) {
            return true;
        }
        for (AttributeTerm term : this.attributeTerms) {
            if (term.isConditional()) {
                return true;
            }
        }
        return false;
    }

    public boolean needsTargetTracking() {
        for (DealtTerm term : this.dealtTerms) {
            if (term.when().firstHitOnTarget()) {
                return true;
            }
        }
        return false;
    }

    public double enemyScanRadius() {
        double radius = 0.0D;
        for (DealtTerm term : this.dealtTerms) {
            if (term.countsEnemies()) {
                radius = Math.max(radius, term.enemyRadius());
            }
        }
        return radius;
    }

    public double dealtBonus(ConditionFacts facts, int enemiesNearby, GrowthTimers timers, long now) {
        double total = 0.0D;
        for (DealtTerm term : this.dealtTerms) {
            if (!timers.isWindowOpen(term.windowSlot(), now) || !term.when().holds(facts)) {
                continue;
            }
            total += term.countsEnemies() ? term.bonus() * Math.min(enemiesNearby, term.enemyMax()) : term.bonus();
        }
        if (this.streak != null) {
            total += timers.streakBonus(this.streak, now);
        }
        if (this.stacks != null) {
            total += timers.stackBonus(this.stacks, now);
        }
        return total;
    }

    public double takenReduction(ConditionFacts facts, TagMatcher tags, GrowthTimers timers, long now) {
        double total = 0.0D;
        for (TakenTerm term : this.takenTerms) {
            if (!timers.isWindowOpen(term.windowSlot(), now) || !term.when().holds(facts)) {
                continue;
            }
            if (term.hasDamageTag() && !tags.matches(term.damageTag())) {
                continue;
            }
            total += term.reduction();
        }
        return total;
    }

    public double dialogueWeight(String key) {
        return this.dialogueWeights.getOrDefault(key, 1.0D);
    }

    public int bowIntervalOr(int vanillaInterval) {
        return Math.min(vanillaInterval, this.bowMinAttackInterval);
    }

    public static final class Builder {
        private final List<DealtTerm> dealtTerms = new ArrayList<>();
        private final List<TakenTerm> takenTerms = new ArrayList<>();
        private final List<AttributeTerm> attributeTerms = new ArrayList<>();
        private final List<WindowSpec> windows = new ArrayList<>();
        private StreakSpec streak;
        private StackSpec stacks;
        private SurviveSpec surviveLethal;
        private RegenSpec regen;
        private MarkSpec mark;
        private AuraSpec aura;
        private double healOnHitFraction;
        private double arrowSpeedMultiplier = 1.0D;
        private int arrowPierceLevel;
        private int bowMinAttackInterval = NO_BOW_INTERVAL;
        private final Map<String, Double> dialogueWeights = new LinkedHashMap<>();

        public int addWindow(WindowSpec spec) {
            this.windows.add(spec);
            return this.windows.size() - 1;
        }

        public void addDealt(DealtTerm term) {
            this.dealtTerms.add(term);
        }

        public void addTaken(TakenTerm term) {
            this.takenTerms.add(term);
        }

        public void addAttribute(AttributeTerm term) {
            this.attributeTerms.add(term);
        }

        public void addHealOnHit(double fraction) {
            this.healOnHitFraction += fraction;
        }

        public void setStreak(StreakSpec spec) {
            if (this.streak == null) {
                this.streak = spec;
            }
        }

        public void setStacks(StackSpec spec) {
            if (this.stacks == null) {
                this.stacks = spec;
            }
        }

        public void setSurviveLethal(SurviveSpec spec) {
            if (this.surviveLethal == null) {
                this.surviveLethal = spec;
            }
        }

        public void setRegen(RegenSpec spec) {
            if (this.regen == null) {
                this.regen = spec;
            }
        }

        public void setMark(MarkSpec spec) {
            if (this.mark == null) {
                this.mark = spec;
            }
        }

        public void setAura(AuraSpec spec) {
            if (this.aura == null) {
                this.aura = spec;
            }
        }

        public void addArrow(double speedMultiplier, int pierceLevel) {
            this.arrowSpeedMultiplier = Math.max(this.arrowSpeedMultiplier, speedMultiplier);
            this.arrowPierceLevel = Math.max(this.arrowPierceLevel, pierceLevel);
        }

        public void addBowInterval(int minAttackInterval) {
            this.bowMinAttackInterval = Math.min(this.bowMinAttackInterval, minAttackInterval);
        }

        public void addDialogueWeights(Map<String, Double> weights) {
            weights.forEach((key, weight) -> this.dialogueWeights.merge(key, weight, Math::max));
        }

        public ActiveGrowth build() {
            return new ActiveGrowth(
                    this.dealtTerms.toArray(new DealtTerm[0]),
                    this.takenTerms.toArray(new TakenTerm[0]),
                    this.attributeTerms.toArray(new AttributeTerm[0]),
                    this.windows.toArray(new WindowSpec[0]),
                    this.streak,
                    this.stacks,
                    this.surviveLethal,
                    this.regen,
                    this.mark,
                    this.aura,
                    this.healOnHitFraction,
                    this.arrowSpeedMultiplier,
                    this.arrowPierceLevel,
                    this.bowMinAttackInterval,
                    Map.copyOf(this.dialogueWeights)
            );
        }
    }
}
