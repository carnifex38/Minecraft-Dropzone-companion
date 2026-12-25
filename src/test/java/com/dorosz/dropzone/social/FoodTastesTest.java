package com.dorosz.dropzone.social;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;

class FoodTastesTest {
    private static final List<String> FOODS = List.of("apple", "bread", "carrot", "cod", "cookie", "pie", "salmon", "steak", "stew");

    @Test
    void aCompanionHasOneFavouriteSomeLikedFoodsAndOneDislikedFoodAllDifferent() {
        FoodTastes<String> tastes = FoodTastes.pickedFor(new UUID(11L, 29L), FOODS, 3);
        Set<String> ranked = new HashSet<>(tastes.liked());
        ranked.add(tastes.favourite().orElseThrow());
        ranked.add(tastes.disliked().orElseThrow());
        assertEquals(3, tastes.liked().size());
        assertEquals(5, ranked.size());
    }

    @Test
    void theSameCompanionAlwaysHasTheSameTastes() {
        UUID companion = new UUID(4L, 99L);
        assertEquals(FoodTastes.pickedFor(companion, FOODS, 3), FoodTastes.pickedFor(companion, FOODS, 3));
    }

    @Test
    void companionsDoNotAllShareOneFavourite() {
        Set<String> favourites = new HashSet<>();
        for (long id = 0; id < 40; id++) {
            favourites.add(FoodTastes.pickedFor(new UUID(id * 7919L, id), FOODS, 3).favourite().orElseThrow());
        }
        assertTrue(favourites.size() > 3);
    }

    @Test
    void eachRankGivesItsOwnFeeling() {
        FoodTastes<String> tastes = FoodTastes.pickedFor(new UUID(11L, 29L), FOODS, 3);
        assertEquals(GiftAffinity.LOVED, tastes.affinityFor(tastes.favourite().orElseThrow()));
        assertEquals(GiftAffinity.LIKED, tastes.affinityFor(tastes.liked().get(0)));
        assertEquals(GiftAffinity.DISLIKED, tastes.affinityFor(tastes.disliked().orElseThrow()));
        assertEquals(GiftAffinity.NEUTRAL, tastes.affinityFor("a food nobody ranked"));
    }

    @Test
    void aPersonalityThatLovesFoodLikesMoreFoods() {
        assertTrue(FoodTastes.likedFoodsFor(GiftAffinity.LOVED) > FoodTastes.likedFoodsFor(GiftAffinity.LIKED));
        assertTrue(FoodTastes.likedFoodsFor(GiftAffinity.LIKED) > FoodTastes.likedFoodsFor(GiftAffinity.NEUTRAL));
    }

    @Test
    void aShortListStillGivesSensibleTastes() {
        assertFalse(FoodTastes.pickedFor(new UUID(1L, 2L), List.<String>of(), 3).favourite().isPresent());
        FoodTastes<String> two = FoodTastes.pickedFor(new UUID(1L, 2L), List.of("bread", "cod"), 3);
        assertTrue(two.liked().isEmpty());
        assertNotEquals(two.favourite(), two.disliked());
    }
}
