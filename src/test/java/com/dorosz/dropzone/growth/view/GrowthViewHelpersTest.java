package com.dorosz.dropzone.growth.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.dorosz.dropzone.social.RelationshipTier;

class GrowthViewHelpersTest {
    @Test
    void romanNumeralsCoverTheTierRange() {
        assertEquals("I", RomanNumerals.of(1));
        assertEquals("IV", RomanNumerals.of(4));
        assertEquals("V", RomanNumerals.of(5));
        assertEquals("IX", RomanNumerals.of(9));
        assertEquals("XIV", RomanNumerals.of(14));
        assertEquals("0", RomanNumerals.of(0));
    }

    @Test
    void bondProgressMeasuresIntoTheCurrentTier() {
        BondProgress fresh = BondProgress.of(0);
        assertEquals(RelationshipTier.STRANGER, fresh.tier());
        assertEquals(0, fresh.pointsIntoTier());
        assertEquals(50, fresh.pointsForNextTier());

        BondProgress friend = BondProgress.of(200);
        assertEquals(RelationshipTier.FRIEND, friend.tier());
        assertEquals(50, friend.pointsIntoTier());
        assertEquals(200, friend.pointsForNextTier());
        assertEquals(0.25D, friend.fractionToNextTier(), 1.0E-9D);
        assertFalse(friend.atTopTier());
    }

    @Test
    void theTopBondTierIsAFullBar() {
        BondProgress bonded = BondProgress.of(900);
        assertEquals(RelationshipTier.BONDED, bonded.tier());
        assertTrue(bonded.atTopTier());
        assertEquals(1.0D, bonded.fractionToNextTier(), 1.0E-9D);
        assertEquals(RelationshipTier.STRANGER, BondProgress.of(-30).tier());
    }

    @Test
    void perkTextKeysFollowTheNamespaceThenPath() {
        assertEquals("dropzone.growth.perk.fierce.name", PerkText.nameKey("dropzone:fierce"));
        assertEquals("dropzone.growth.perk.fierce.description", PerkText.descriptionKey("dropzone:fierce"));
        assertEquals("dropzone.growth.perk.fierce.suits", PerkText.suitsKey("dropzone:fierce"));
        assertEquals("pack.growth.perk.fire.walker.name", PerkText.nameKey("pack:fire/walker"));
        assertEquals("minecraft.growth.perk.bare.name", PerkText.nameKey("bare"));
    }

    @Test
    void aVowBarkKeyIsBuiltFromThePerkPath() {
        assertEquals("event.growth_vow_spouse", PerkText.vowBarkKey("dropzone:spouse"));
        assertEquals("event.growth_vow_sworn_friend", PerkText.vowBarkKey("dropzone:sworn_friend"));
        assertEquals("event.growth_vow_grove_oath", PerkText.vowBarkKey("addon:grove/oath"));
        assertEquals("event.growth_vow_bare", PerkText.vowBarkKey("bare"));
    }
}
