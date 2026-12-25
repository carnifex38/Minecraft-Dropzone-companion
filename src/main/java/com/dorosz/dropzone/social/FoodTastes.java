package com.dorosz.dropzone.social;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;

public record FoodTastes<T>(Optional<T> favourite, List<T> liked, Optional<T> disliked) {
    public FoodTastes {
        liked = List.copyOf(liked);
    }

    public static <T> FoodTastes<T> none() {
        return new FoodTastes<>(Optional.empty(), List.of(), Optional.empty());
    }

    public static <T> FoodTastes<T> pickedFor(UUID companionId, List<T> foodsInAFixedOrder, int likedFoods) {
        List<T> shuffled = new ArrayList<>(foodsInAFixedOrder);
        Collections.shuffle(shuffled, new Random(companionId.getMostSignificantBits() ^ companionId.getLeastSignificantBits()));
        if (shuffled.isEmpty()) {
            return none();
        }
        T favourite = shuffled.get(0);
        Optional<T> disliked = shuffled.size() > 1 ? Optional.of(shuffled.get(shuffled.size() - 1)) : Optional.empty();
        int lastLiked = Math.min(1 + Math.max(0, likedFoods), shuffled.size() - 1);
        List<T> liked = shuffled.size() > 2 ? shuffled.subList(1, Math.max(1, lastLiked)) : List.of();
        return new FoodTastes<>(Optional.of(favourite), liked, disliked);
    }

    public static int likedFoodsFor(GiftAffinity personalityFeelingAboutFood) {
        return switch (personalityFeelingAboutFood) {
            case LOVED -> 4;
            case LIKED -> 3;
            default -> 2;
        };
    }

    public GiftAffinity affinityFor(T food) {
        if (this.favourite.isPresent() && this.favourite.get().equals(food)) {
            return GiftAffinity.LOVED;
        }
        if (this.liked.contains(food)) {
            return GiftAffinity.LIKED;
        }
        if (this.disliked.isPresent() && this.disliked.get().equals(food)) {
            return GiftAffinity.DISLIKED;
        }
        return GiftAffinity.NEUTRAL;
    }
}
