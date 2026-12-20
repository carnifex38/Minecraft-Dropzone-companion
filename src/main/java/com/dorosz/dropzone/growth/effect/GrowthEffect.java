package com.dorosz.dropzone.growth.effect;

import java.util.List;
import java.util.Map;
import java.util.Optional;

public sealed interface GrowthEffect {
    String ATTRIBUTE = "attribute";
    String DAMAGE_DEALT = "damage_dealt";
    String DAMAGE_TAKEN = "damage_taken";
    String HEAL_ON_HIT = "heal_on_hit";
    String SURVIVE_LETHAL = "survive_lethal";
    String STREAK = "streak";
    String KILL_STACKS = "kill_stacks";
    String OWNER_HURT_WINDOW = "owner_hurt_window";
    String REGEN = "regen";
    String ARROW = "arrow";
    String BOW_INTERVAL = "bow_interval";
    String TARGET_MARK = "target_mark";
    String AURA_DAMAGE_TAKEN = "aura_damage_taken";
    String DIALOGUE_WEIGHT = "dialogue_weight";
    String MASTERY = "mastery";

    String typeName();

    GrowthEffect withStrength(double factor);

    record Attribute(
            String attributeId,
            AttributeOperation operation,
            double amount,
            EffectConditions when,
            Optional<LevelScale> levelScale
    ) implements GrowthEffect {
        @Override
        public String typeName() {
            return ATTRIBUTE;
        }

        @Override
        public GrowthEffect withStrength(double factor) {
            return new Attribute(this.attributeId, this.operation, this.amount * factor, this.when, this.levelScale);
        }
    }

    record DamageDealt(
            double bonus,
            EffectConditions when,
            Optional<PerEnemy> perEnemyWithin,
            Optional<LevelScale> levelScale
    ) implements GrowthEffect {
        @Override
        public String typeName() {
            return DAMAGE_DEALT;
        }

        @Override
        public GrowthEffect withStrength(double factor) {
            return new DamageDealt(this.bonus * factor, this.when, this.perEnemyWithin, this.levelScale);
        }
    }

    record PerEnemy(double radius, int max) {}

    record DamageTaken(double reduction, EffectConditions when, Optional<String> damageTag) implements GrowthEffect {
        @Override
        public String typeName() {
            return DAMAGE_TAKEN;
        }

        @Override
        public GrowthEffect withStrength(double factor) {
            return new DamageTaken(Math.min(1.0D, this.reduction * factor), this.when, this.damageTag);
        }
    }

    record HealOnHit(double fraction) implements GrowthEffect {
        @Override
        public String typeName() {
            return HEAL_ON_HIT;
        }

        @Override
        public GrowthEffect withStrength(double factor) {
            return new HealOnHit(this.fraction * factor);
        }
    }

    record SurviveLethal(double leaveHealth, int cooldownTicks) implements GrowthEffect {
        @Override
        public String typeName() {
            return SURVIVE_LETHAL;
        }

        @Override
        public GrowthEffect withStrength(double factor) {
            return this;
        }
    }

    record Streak(double bonus, int hits, int windowTicks, int durationTicks) implements GrowthEffect {
        @Override
        public String typeName() {
            return STREAK;
        }

        @Override
        public GrowthEffect withStrength(double factor) {
            return new Streak(this.bonus * factor, this.hits, this.windowTicks, this.durationTicks);
        }
    }

    record KillStacks(double bonus, int maxStacks, int durationTicks) implements GrowthEffect {
        @Override
        public String typeName() {
            return KILL_STACKS;
        }

        @Override
        public GrowthEffect withStrength(double factor) {
            return new KillStacks(this.bonus * factor, this.maxStacks, this.durationTicks);
        }
    }

    record OwnerHurtWindow(double ownerBelow, int durationTicks, int cooldownTicks, List<GrowthEffect> effects) implements GrowthEffect {
        public OwnerHurtWindow {
            effects = List.copyOf(effects);
        }

        @Override
        public String typeName() {
            return OWNER_HURT_WINDOW;
        }

        @Override
        public GrowthEffect withStrength(double factor) {
            return new OwnerHurtWindow(
                    this.ownerBelow,
                    this.durationTicks,
                    this.cooldownTicks,
                    this.effects.stream().map(effect -> effect.withStrength(factor)).toList()
            );
        }
    }

    record Regen(double hearts, int intervalTicks, EffectConditions when) implements GrowthEffect {
        @Override
        public String typeName() {
            return REGEN;
        }

        @Override
        public GrowthEffect withStrength(double factor) {
            return new Regen(this.hearts * factor, this.intervalTicks, this.when);
        }
    }

    record Arrow(double speedMultiplier, int pierceLevel) implements GrowthEffect {
        @Override
        public String typeName() {
            return ARROW;
        }

        @Override
        public GrowthEffect withStrength(double factor) {
            return new Arrow(1.0D + (this.speedMultiplier - 1.0D) * factor, this.pierceLevel);
        }
    }

    record BowInterval(int minAttackInterval) implements GrowthEffect {
        @Override
        public String typeName() {
            return BOW_INTERVAL;
        }

        @Override
        public GrowthEffect withStrength(double factor) {
            return this;
        }
    }

    record TargetMark(double bonus, int durationTicks) implements GrowthEffect {
        @Override
        public String typeName() {
            return TARGET_MARK;
        }

        @Override
        public GrowthEffect withStrength(double factor) {
            return new TargetMark(this.bonus * factor, this.durationTicks);
        }
    }

    record AuraDamageTaken(double reduction, double radius) implements GrowthEffect {
        @Override
        public String typeName() {
            return AURA_DAMAGE_TAKEN;
        }

        @Override
        public GrowthEffect withStrength(double factor) {
            return new AuraDamageTaken(Math.min(1.0D, this.reduction * factor), this.radius);
        }
    }

    record DialogueWeight(Map<String, Double> weights) implements GrowthEffect {
        public DialogueWeight {
            weights = Map.copyOf(weights);
        }

        @Override
        public String typeName() {
            return DIALOGUE_WEIGHT;
        }

        @Override
        public GrowthEffect withStrength(double factor) {
            return this;
        }
    }

    record Mastery(double factor) implements GrowthEffect {
        @Override
        public String typeName() {
            return MASTERY;
        }

        @Override
        public GrowthEffect withStrength(double factor) {
            return this;
        }
    }
}
