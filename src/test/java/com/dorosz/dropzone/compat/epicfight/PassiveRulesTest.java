package com.dorosz.dropzone.compat.epicfight;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.dorosz.dropzone.compat.epicfight.PassiveRules.DamageKind;
import com.dorosz.dropzone.compat.epicfight.PassiveRules.HitInARow;
import com.dorosz.dropzone.compat.epicfight.PassiveRules.HitsInARow;
import com.dorosz.dropzone.compat.epicfight.PassiveRules.Skin;
import com.dorosz.dropzone.compat.epicfight.PassiveRules.SkinAfterAHit;
import com.dorosz.dropzone.entity.CompanionPassive;
import java.util.List;
import org.junit.jupiter.api.Test;

class PassiveRulesTest {
    private static final float TOLERANCE = 1.0E-4F;
    private static final double FINE = 1.0E-9D;
    private static final int ZOMBIE = 7;
    private static final int SKELETON = 8;
    private static final boolean THE_MOVE_HIT_OTHERS_BUT_NOT_THE_MARKED = true;
    private static final boolean THE_MARKED_IS_STILL_IN_THE_MOVE = false;

    @Test
    void onlyFivePassivesEnlargeTheStaminaPool() {
        assertEquals(21.0F, PassiveRules.staminaMostWith(CompanionPassive.BERSERKER), TOLERANCE);
        assertEquals(19.0F, PassiveRules.staminaMostWith(CompanionPassive.ENDURANCE), TOLERANCE);
        assertEquals(18.0F, PassiveRules.staminaMostWith(CompanionPassive.STAMINA_PILLAGER), TOLERANCE);
        assertEquals(17.0F, PassiveRules.staminaMostWith(CompanionPassive.SWORDMASTER), TOLERANCE);
        assertEquals(17.0F, PassiveRules.staminaMostWith(CompanionPassive.HYPER_VITALITY), TOLERANCE);
        int enlarging = 0;
        for (CompanionPassive passive : CompanionPassive.values()) {
            if (PassiveRules.staminaMostWith(passive) > CompanionStamina.MOST) {
                enlarging++;
            }
        }
        assertEquals(5, enlarging);
        assertEquals(CompanionStamina.MOST, PassiveRules.staminaMostWith(CompanionPassive.NONE), TOLERANCE);
    }

    @Test
    void onlyFourPassivesSpeedUpTheStaminaRefill() {
        assertEquals(1.4F, PassiveRules.staminaRefillRateWith(CompanionPassive.TECHNICIAN), TOLERANCE);
        assertEquals(1.3F, PassiveRules.staminaRefillRateWith(CompanionPassive.EMERGENCY_ESCAPE), TOLERANCE);
        assertEquals(1.2F, PassiveRules.staminaRefillRateWith(CompanionPassive.SWORDMASTER), TOLERANCE);
        assertEquals(1.15F, PassiveRules.staminaRefillRateWith(CompanionPassive.CATHARSIS), TOLERANCE);
        int faster = 0;
        for (CompanionPassive passive : CompanionPassive.values()) {
            if (PassiveRules.staminaRefillRateWith(passive) > CompanionStamina.PLAIN_REFILL_RATE) {
                faster++;
            }
        }
        assertEquals(4, faster);
    }

    @Test
    void fivePassivesAddHealth() {
        assertEquals(6.0D, PassiveRules.healthAddedBy(CompanionPassive.ADAPTIVE_SKIN), FINE);
        assertEquals(4.0D, PassiveRules.healthAddedBy(CompanionPassive.FORBIDDEN_STRENGTH), FINE);
        assertEquals(4.0D, PassiveRules.healthAddedBy(CompanionPassive.HYPER_VITALITY), FINE);
        assertEquals(3.0D, PassiveRules.healthAddedBy(CompanionPassive.VENGEANCE), FINE);
        assertEquals(2.0D, PassiveRules.healthAddedBy(CompanionPassive.ENDURANCE), FINE);
        double total = 0.0D;
        for (CompanionPassive passive : CompanionPassive.values()) {
            total += PassiveRules.healthAddedBy(passive);
        }
        assertEquals(19.0D, total, FINE);
    }

    @Test
    void sixPassivesAddAShareOfAttackDamageAndTwoAShareOfAttackSpeed() {
        assertEquals(0.15D, PassiveRules.shareOfAttackDamageAddedBy(CompanionPassive.DEATH_HARVEST), FINE);
        assertEquals(0.1D, PassiveRules.shareOfAttackDamageAddedBy(CompanionPassive.STAMINA_PILLAGER), FINE);
        assertEquals(0.1D, PassiveRules.shareOfAttackDamageAddedBy(CompanionPassive.CATHARSIS), FINE);
        assertEquals(0.075D, PassiveRules.shareOfAttackDamageAddedBy(CompanionPassive.ADRENALINE_FIEND), FINE);
        assertEquals(0.075D, PassiveRules.shareOfAttackDamageAddedBy(CompanionPassive.VENGEANCE), FINE);
        assertEquals(0.05D, PassiveRules.shareOfAttackDamageAddedBy(CompanionPassive.FORBIDDEN_STRENGTH), FINE);
        assertEquals(0.15D, PassiveRules.shareOfAttackSpeedAddedBy(CompanionPassive.BONEBREAKER), FINE);
        assertEquals(0.1D, PassiveRules.shareOfAttackSpeedAddedBy(CompanionPassive.ADRENALINE_FIEND), FINE);
        double damage = 0.0D;
        double speed = 0.0D;
        for (CompanionPassive passive : CompanionPassive.values()) {
            damage += PassiveRules.shareOfAttackDamageAddedBy(passive);
            speed += PassiveRules.shareOfAttackSpeedAddedBy(passive);
        }
        assertEquals(0.55D, damage, FINE);
        assertEquals(0.25D, speed, FINE);
    }

    @Test
    void noPassiveChangesAnythingWhenNoneIsChosen() {
        assertEquals(CompanionStamina.PLAIN_REFILL_RATE, PassiveRules.staminaRefillRateWith(CompanionPassive.NONE), TOLERANCE);
        assertEquals(0.0D, PassiveRules.healthAddedBy(CompanionPassive.NONE), FINE);
        assertEquals(0.0D, PassiveRules.shareOfAttackDamageAddedBy(CompanionPassive.NONE), FINE);
        assertEquals(0.0D, PassiveRules.shareOfAttackSpeedAddedBy(CompanionPassive.NONE), FINE);
    }

    @Test
    void aBerserkerAttacksFasterAndHarderTheMoreHealthIsLost() {
        assertEquals(1.6F, PassiveRules.berserkerAttackSpeed(1.6F, 20.0F, 20.0F), TOLERANCE);
        assertEquals(2.0F, PassiveRules.berserkerAttackSpeed(1.6F, 10.0F, 20.0F), TOLERANCE);
        assertEquals(2.4F, PassiveRules.berserkerAttackSpeed(1.6F, 0.0F, 20.0F), TOLERANCE);
        assertEquals(1.0F, PassiveRules.berserkerDamageFactor(20.0F, 20.0F), TOLERANCE);
        assertEquals(1.15F, PassiveRules.berserkerDamageFactor(10.0F, 20.0F), TOLERANCE);
        assertEquals(1.225F, PassiveRules.berserkerDamageFactor(5.0F, 20.0F), TOLERANCE);
    }

    @Test
    void aBerserkerNeverAttacksFasterThanFiveTimesASecond() {
        assertEquals(5.0F, PassiveRules.berserkerAttackSpeed(4.0F, 1.0F, 20.0F), TOLERANCE);
    }

    @Test
    void aBerserkerCountsLostHealthInWholeHundredths() {
        assertEquals(1.0F + 0.33F * 0.3F, PassiveRules.berserkerDamageFactor(20.0F, 30.0F), TOLERANCE);
    }

    @Test
    void aSwordmasterSwingsAThirdFaster() {
        assertEquals(2.08F, PassiveRules.swordmasterAttackSpeed(1.6F), TOLERANCE);
    }

    @Test
    void theFirstHitOfABonebreakerMarksItsEnemyWithoutABonus() {
        HitInARow first = PassiveRules.bonebreakerHit(HitsInARow.NONE_YET, ZOMBIE, THE_MARKED_IS_STILL_IN_THE_MOVE, ZOMBIE);

        assertEquals(1.0F, first.damageFactor(), TOLERANCE);
        assertEquals(new HitsInARow(ZOMBIE, 1), first.after());
    }

    @Test
    void eachFurtherHitOnTheSameEnemyAddsATenthUpToEightHits() {
        HitsInARow row = new HitsInARow(ZOMBIE, 1);
        float[] expected = {1.1F, 1.2F, 1.3F, 1.4F, 1.5F, 1.6F, 1.7F, 1.8F, 1.8F};

        for (float factor : expected) {
            HitInARow hit = PassiveRules.bonebreakerHit(row, ZOMBIE, THE_MARKED_IS_STILL_IN_THE_MOVE, ZOMBIE);
            assertEquals(factor, hit.damageFactor(), TOLERANCE);
            row = hit.after();
        }

        assertEquals(new HitsInARow(ZOMBIE, PassiveRules.BONEBREAKER_MOST_HITS_COUNTED), row);
    }

    @Test
    void aMoveThatAlreadyHitOthersButNotTheMarkedEnemyStartsOverOnTheFirstItHit() {
        HitInARow onAnother = PassiveRules.bonebreakerHit(new HitsInARow(ZOMBIE, 5), SKELETON, THE_MOVE_HIT_OTHERS_BUT_NOT_THE_MARKED, SKELETON);

        assertEquals(1.1F, onAnother.damageFactor(), TOLERANCE);
        assertEquals(new HitsInARow(SKELETON, 2), onAnother.after());
    }

    @Test
    void aBystanderCaughtByTheSameMoveAsTheMarkedEnemyChangesNothing() {
        HitInARow onABystander = PassiveRules.bonebreakerHit(new HitsInARow(ZOMBIE, 5), SKELETON, THE_MARKED_IS_STILL_IN_THE_MOVE, ZOMBIE);

        assertEquals(1.0F, onABystander.damageFactor(), TOLERANCE);
        assertEquals(new HitsInARow(ZOMBIE, 5), onABystander.after());
    }

    @Test
    void aMarkForVengeanceLastsEightSecondsAndYieldsToAnotherAfterFour() {
        assertFalse(PassiveRules.vengeanceMarkHasRunOut(159L));
        assertTrue(PassiveRules.vengeanceMarkHasRunOut(160L));
        assertFalse(PassiveRules.vengeanceMayMarkAnother(79L));
        assertTrue(PassiveRules.vengeanceMayMarkAnother(80L));
    }

    @Test
    void vengeanceAddsThreeTenthsAgainstTheMarkedAndAFadingShareAfterItsDefeat() {
        assertEquals(1.3F, PassiveRules.vengeanceDamageFactor(true, 0L), TOLERANCE);
        assertEquals(1.0F, PassiveRules.vengeanceDamageFactor(false, 0L), TOLERANCE);
        assertEquals(1.3F, PassiveRules.vengeanceDamageFactor(false, 200L), TOLERANCE);
        assertEquals(1.15F, PassiveRules.vengeanceDamageFactor(false, 100L), TOLERANCE);
        assertEquals(1.0F, PassiveRules.vengeanceDamageFactor(false, -5L), TOLERANCE);
    }

    @Test
    void anAdaptiveSkinTakesTheFirstHitInFullAndRemembersItsKind() {
        SkinAfterAHit first = PassiveRules.adaptiveSkinAfterAHit(Skin.BARE, List.of(DamageKind.MELEE));

        assertEquals(1.0F, first.shareOfTheDamageTaken(), TOLERANCE);
        assertEquals(new Skin(DamageKind.MELEE, 1), first.skin());
        assertTrue(first.hardenedAgainstTheHit());
    }

    @Test
    void eachLayerTakesFifteenHundredthsOffTheKindItResistsUpToThreeLayers() {
        Skin skin = new Skin(DamageKind.MELEE, 1);
        float[] expected = {0.85F, 0.7F, 0.55F, 0.55F};

        for (float share : expected) {
            SkinAfterAHit hit = PassiveRules.adaptiveSkinAfterAHit(skin, List.of(DamageKind.MELEE));
            assertEquals(share, hit.shareOfTheDamageTaken(), TOLERANCE);
            skin = hit.skin();
        }

        assertEquals(new Skin(DamageKind.MELEE, PassiveRules.ADAPTIVE_SKIN_MOST_LAYERS), skin);
    }

    @Test
    void aHitOfAnotherKindPeelsOneLayerOffAThickSkinAndTurnsAThinOne() {
        SkinAfterAHit onAThickSkin = PassiveRules.adaptiveSkinAfterAHit(new Skin(DamageKind.MELEE, 3), List.of(DamageKind.SHOT));
        SkinAfterAHit onAThinSkin = PassiveRules.adaptiveSkinAfterAHit(new Skin(DamageKind.MELEE, 1), List.of(DamageKind.SHOT));

        assertEquals(new Skin(DamageKind.MELEE, 2), onAThickSkin.skin());
        assertEquals(1.0F, onAThickSkin.shareOfTheDamageTaken(), TOLERANCE);
        assertFalse(onAThickSkin.hardenedAgainstTheHit());
        assertEquals(new Skin(DamageKind.SHOT, 1), onAThinSkin.skin());
        assertTrue(onAThinSkin.hardenedAgainstTheHit());
    }

    @Test
    void aHitOfNoKnownKindLeavesTheSkinAsItIs() {
        SkinAfterAHit fromAFall = PassiveRules.adaptiveSkinAfterAHit(new Skin(DamageKind.FIRE, 2), List.of());

        assertEquals(new Skin(DamageKind.FIRE, 2), fromAFall.skin());
        assertEquals(1.0F, fromAFall.shareOfTheDamageTaken(), TOLERANCE);
    }

    @Test
    void aHitOfSeveralKindsCountsAsTheResistedOneWhenItIsAmongThem() {
        SkinAfterAHit fireArrow = PassiveRules.adaptiveSkinAfterAHit(new Skin(DamageKind.FIRE, 2), List.of(DamageKind.SHOT, DamageKind.FIRE));

        assertEquals(0.7F, fireArrow.shareOfTheDamageTaken(), TOLERANCE);
        assertEquals(new Skin(DamageKind.FIRE, 3), fireArrow.skin());
    }

    @Test
    void anAdaptiveSkinForgetsFifteenSecondsAfterItLastHardened() {
        assertFalse(PassiveRules.adaptiveSkinForgets(300L));
        assertTrue(PassiveRules.adaptiveSkinForgets(301L));
    }

    @Test
    void enduranceSpendsThreeTenthsOfTheStaminaHeldButNeverLessThanOneAndAHalf() {
        assertEquals(4.5F, PassiveRules.staminaEnduranceSpends(15.0F), TOLERANCE);
        assertEquals(1.5F, PassiveRules.staminaEnduranceSpends(5.0F), TOLERANCE);
        assertEquals(1.5F, PassiveRules.staminaEnduranceSpends(0.5F), TOLERANCE);
    }

    @Test
    void aDefeatGivesAPillagerBackThreeTenthsOfTheMissingStaminaUpToTwo() {
        assertEquals(1.5F, PassiveRules.staminaADefeatGivesBack(13.0F, 18.0F), TOLERANCE);
        assertEquals(2.0F, PassiveRules.staminaADefeatGivesBack(3.0F, 18.0F), TOLERANCE);
        assertEquals(0.0F, PassiveRules.staminaADefeatGivesBack(18.0F, 18.0F), TOLERANCE);
    }

    @Test
    void hyperVitalityBuysASpecialMoveForATenthOfItsChargeAndRestsAFifthOfItInSeconds() {
        assertEquals(2.4F, PassiveRules.staminaAnUnearnedSpecialMoveCosts(24.0F), TOLERANCE);
        assertEquals(6.0F, PassiveRules.staminaAnUnearnedSpecialMoveCosts(60.0F), TOLERANCE);
        assertEquals(96L, PassiveRules.ticksHyperVitalityRestsAfter(24.0F));
        assertEquals(240L, PassiveRules.ticksHyperVitalityRestsAfter(60.0F));
    }

    @Test
    void onlyForbiddenStrengthLetsADodgeSpendHealthAndOnlyTheHealthAboveHalf() {
        assertEquals(4.0F, PassiveRules.healthADodgeMaySpend(CompanionPassive.FORBIDDEN_STRENGTH, 16.0F, 24.0F), TOLERANCE);
        assertEquals(0.0F, PassiveRules.healthADodgeMaySpend(CompanionPassive.FORBIDDEN_STRENGTH, 12.0F, 24.0F), TOLERANCE);
        assertEquals(0.0F, PassiveRules.healthADodgeMaySpend(CompanionPassive.FORBIDDEN_STRENGTH, 5.0F, 24.0F), TOLERANCE);
        assertEquals(0.0F, PassiveRules.healthADodgeMaySpend(CompanionPassive.TECHNICIAN, 20.0F, 20.0F), TOLERANCE);
    }
}
