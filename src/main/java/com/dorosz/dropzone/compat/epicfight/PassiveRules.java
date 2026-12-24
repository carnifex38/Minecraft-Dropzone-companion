package com.dorosz.dropzone.compat.epicfight;

import com.dorosz.dropzone.entity.CompanionPassive;
import java.util.List;

public final class PassiveRules {
    public enum DamageKind {
        MELEE,
        SHOT,
        FIRE,
        MAGIC,
        BLAST
    }

    public record Skin(DamageKind resisted, int layers) {
        public static final Skin BARE = new Skin(null, 0);
    }

    public record SkinAfterAHit(Skin skin, float shareOfTheDamageTaken, boolean hardenedAgainstTheHit) {}

    public record HitsInARow(int idOfTheEnemy, int hits) {
        public static final HitsInARow NONE_YET = new HitsInARow(NO_ONE, 0);
    }

    public record HitInARow(HitsInARow after, float damageFactor) {}

    public static final int NO_ONE = -1;
    public static final float BERSERKER_SHARE_OF_SPEED_AT_NO_HEALTH = 0.5F;
    public static final float BERSERKER_SHARE_OF_DAMAGE_AT_NO_HEALTH = 0.3F;
    public static final float FASTEST_A_BERSERKER_ATTACKS = 5.0F;
    public static final float SWORDMASTER_SHARE_OF_SPEED = 0.3F;
    public static final float BONEBREAKER_SHARE_OF_DAMAGE_EACH_HIT_ADDS = 0.1F;
    public static final int BONEBREAKER_MOST_HITS_COUNTED = 8;
    public static final float VENGEANCE_SHARE_OF_DAMAGE = 0.3F;
    public static final long VENGEANCE_TICKS_A_MARK_LASTS = 160L;
    public static final long VENGEANCE_TICKS_BEFORE_ANOTHER_IS_MARKED = 80L;
    public static final long VENGEANCE_TICKS_ITS_BONUS_AFTER_A_DEFEAT_LASTS = 200L;
    public static final float ADAPTIVE_SKIN_SHARE_EACH_LAYER_TAKES_OFF = 0.15F;
    public static final int ADAPTIVE_SKIN_MOST_LAYERS = 3;
    public static final long ADAPTIVE_SKIN_TICKS_ITS_LAYERS_LAST = 300L;
    public static final float ENDURANCE_SHARE_OF_STAMINA_SPENT = 0.3F;
    public static final float ENDURANCE_LEAST_STAMINA_SPENT = 1.5F;
    public static final long ENDURANCE_TICKS_BETWEEN_USES = 240L;
    public static final long ENDURANCE_TICKS_ITS_SHIELD_LASTS = 160L;
    public static final int PHASE_OF_A_MOVE_BEFORE_ITS_CONTACT = 1;
    public static final float STAMINA_PILLAGER_SHARE_OF_THE_MISSING_GIVEN_BACK = 0.3F;
    public static final float STAMINA_PILLAGER_MOST_GIVEN_BACK = 2.0F;
    public static final float HYPER_VITALITY_SHARE_OF_THE_CHARGE_PAID_IN_STAMINA = 0.1F;
    public static final float HYPER_VITALITY_SECONDS_RESTED_FOR_EACH_POINT_OF_CHARGE = 0.2F;
    public static final long EMERGENCY_ESCAPE_TICKS_BETWEEN_FREE_DODGES = 100L;
    public static final float FORBIDDEN_STRENGTH_SHARE_OF_HEALTH_KEPT = 0.5F;
    public static final int HITS_A_DODGE_OR_A_DEFEAT_COUNTS_AS = 1;

    private PassiveRules() {}

    public static float staminaMostWith(CompanionPassive passive) {
        switch (passive) {
            case BERSERKER:
                return CompanionStamina.MOST + 6.0F;
            case ENDURANCE:
                return CompanionStamina.MOST + 4.0F;
            case STAMINA_PILLAGER:
                return CompanionStamina.MOST + 3.0F;
            case SWORDMASTER:
            case HYPER_VITALITY:
                return CompanionStamina.MOST + 2.0F;
            default:
                return CompanionStamina.MOST;
        }
    }

    public static float staminaRefillRateWith(CompanionPassive passive) {
        switch (passive) {
            case TECHNICIAN:
                return 1.4F;
            case EMERGENCY_ESCAPE:
                return 1.3F;
            case SWORDMASTER:
                return 1.2F;
            case CATHARSIS:
                return 1.15F;
            default:
                return 1.0F;
        }
    }

    public static double healthAddedBy(CompanionPassive passive) {
        switch (passive) {
            case ADAPTIVE_SKIN:
                return 6.0D;
            case FORBIDDEN_STRENGTH:
            case HYPER_VITALITY:
                return 4.0D;
            case VENGEANCE:
                return 3.0D;
            case ENDURANCE:
                return 2.0D;
            default:
                return 0.0D;
        }
    }

    public static double shareOfAttackDamageAddedBy(CompanionPassive passive) {
        switch (passive) {
            case DEATH_HARVEST:
                return 0.15D;
            case STAMINA_PILLAGER:
            case CATHARSIS:
                return 0.1D;
            case ADRENALINE_FIEND:
            case VENGEANCE:
                return 0.075D;
            case FORBIDDEN_STRENGTH:
                return 0.05D;
            default:
                return 0.0D;
        }
    }

    public static double shareOfAttackSpeedAddedBy(CompanionPassive passive) {
        switch (passive) {
            case BONEBREAKER:
                return 0.15D;
            case ADRENALINE_FIEND:
                return 0.1D;
            default:
                return 0.0D;
        }
    }

    private static float hundredthsOfHealthLost(float health, float mostHealth) {
        if (mostHealth <= 0.0F) {
            return 0.0F;
        }
        float lost = Math.max(0.0F, Math.min(1.0F, (mostHealth - health) / mostHealth));
        return (float) Math.floor(lost * 100.0F) * 0.01F;
    }

    public static float berserkerAttackSpeed(float attackSpeed, float health, float mostHealth) {
        float faster = attackSpeed * (1.0F + hundredthsOfHealthLost(health, mostHealth) * BERSERKER_SHARE_OF_SPEED_AT_NO_HEALTH);
        return Math.min(FASTEST_A_BERSERKER_ATTACKS, faster);
    }

    public static float berserkerDamageFactor(float health, float mostHealth) {
        return 1.0F + hundredthsOfHealthLost(health, mostHealth) * BERSERKER_SHARE_OF_DAMAGE_AT_NO_HEALTH;
    }

    public static float swordmasterAttackSpeed(float attackSpeed) {
        return attackSpeed * (1.0F + SWORDMASTER_SHARE_OF_SPEED);
    }

    public static HitInARow bonebreakerHit(HitsInARow before, int idOfTheEnemyHit, boolean theMoveAlreadyHitOthersButNotTheMarked, int idOfTheFirstItHit) {
        HitsInARow marked = before.idOfTheEnemy() != NO_ONE && theMoveAlreadyHitOthersButNotTheMarked
                ? new HitsInARow(idOfTheFirstItHit, 1)
                : before;
        if (marked.idOfTheEnemy() == NO_ONE) {
            return new HitInARow(new HitsInARow(idOfTheEnemyHit, 1), 1.0F);
        }
        if (marked.idOfTheEnemy() != idOfTheEnemyHit) {
            return new HitInARow(marked, 1.0F);
        }
        float factor = 1.0F + BONEBREAKER_SHARE_OF_DAMAGE_EACH_HIT_ADDS * marked.hits();
        return new HitInARow(new HitsInARow(idOfTheEnemyHit, Math.min(marked.hits() + 1, BONEBREAKER_MOST_HITS_COUNTED)), factor);
    }

    public static boolean vengeanceMarkHasRunOut(long ticksSinceItWasFed) {
        return ticksSinceItWasFed >= VENGEANCE_TICKS_A_MARK_LASTS;
    }

    public static boolean vengeanceMayMarkAnother(long ticksSinceTheMarkWasFed) {
        return ticksSinceTheMarkWasFed >= VENGEANCE_TICKS_BEFORE_ANOTHER_IS_MARKED;
    }

    public static float vengeanceDamageFactor(boolean hitsTheMarked, long ticksLeftOfTheBonusAfterADefeat) {
        if (hitsTheMarked) {
            return 1.0F + VENGEANCE_SHARE_OF_DAMAGE;
        }
        if (ticksLeftOfTheBonusAfterADefeat <= 0L) {
            return 1.0F;
        }
        float shareLeft = Math.min(1.0F, (float) ticksLeftOfTheBonusAfterADefeat / VENGEANCE_TICKS_ITS_BONUS_AFTER_A_DEFEAT_LASTS);
        return 1.0F + VENGEANCE_SHARE_OF_DAMAGE * shareLeft;
    }

    public static SkinAfterAHit adaptiveSkinAfterAHit(Skin skin, List<DamageKind> kindsOfTheHit) {
        if (skin.layers() > 0 && skin.resisted() != null && kindsOfTheHit.contains(skin.resisted())) {
            float taken = 1.0F - ADAPTIVE_SKIN_SHARE_EACH_LAYER_TAKES_OFF * skin.layers();
            return new SkinAfterAHit(new Skin(skin.resisted(), Math.min(skin.layers() + 1, ADAPTIVE_SKIN_MOST_LAYERS)), taken, true);
        }
        if (kindsOfTheHit.isEmpty()) {
            return new SkinAfterAHit(skin, 1.0F, false);
        }
        if (skin.layers() <= 1) {
            return new SkinAfterAHit(new Skin(kindsOfTheHit.get(0), 1), 1.0F, true);
        }
        return new SkinAfterAHit(new Skin(skin.resisted(), skin.layers() - 1), 1.0F, false);
    }

    public static boolean adaptiveSkinForgets(long ticksSinceItLastHardened) {
        return ticksSinceItLastHardened > ADAPTIVE_SKIN_TICKS_ITS_LAYERS_LAST;
    }

    public static float staminaEnduranceSpends(float stamina) {
        return Math.max(stamina * ENDURANCE_SHARE_OF_STAMINA_SPENT, ENDURANCE_LEAST_STAMINA_SPENT);
    }

    public static float staminaADefeatGivesBack(float stamina, float mostStamina) {
        return Math.min(Math.max(0.0F, mostStamina - stamina) * STAMINA_PILLAGER_SHARE_OF_THE_MISSING_GIVEN_BACK, STAMINA_PILLAGER_MOST_GIVEN_BACK);
    }

    public static float staminaAnUnearnedSpecialMoveCosts(float chargeTheMoveNeeds) {
        return chargeTheMoveNeeds * HYPER_VITALITY_SHARE_OF_THE_CHARGE_PAID_IN_STAMINA;
    }

    public static long ticksHyperVitalityRestsAfter(float chargeTheMoveNeeds) {
        return Math.round(chargeTheMoveNeeds * HYPER_VITALITY_SECONDS_RESTED_FOR_EACH_POINT_OF_CHARGE * 20.0D);
    }

    public static float healthADodgeMaySpend(CompanionPassive passive, float health, float mostHealth) {
        if (passive != CompanionPassive.FORBIDDEN_STRENGTH) {
            return 0.0F;
        }
        return Math.max(0.0F, health - mostHealth * FORBIDDEN_STRENGTH_SHARE_OF_HEALTH_KEPT);
    }
}
