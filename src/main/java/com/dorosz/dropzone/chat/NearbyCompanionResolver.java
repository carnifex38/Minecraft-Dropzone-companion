package com.dorosz.dropzone.chat;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.AABB;

public final class NearbyCompanionResolver {
    private static final double NEARBY_RADIUS = 16.0;

    private NearbyCompanionResolver() {}

    public static List<CompanionEntity> ownedNearby(ServerPlayer player) {
        AABB area = player.getBoundingBox().inflate(NEARBY_RADIUS);
        return player.level().getEntitiesOfClass(CompanionEntity.class, area).stream()
                .filter(candidate -> candidate.isOwnedBy(player) && !candidate.isAwayRecovering())
                .sorted(Comparator.comparingDouble(player::distanceToSqr))
                .toList();
    }

    public static Optional<CompanionEntity> resolveNamedAddressee(ServerPlayer player, List<String> words) {
        for (CompanionEntity companion : ownedNearby(player)) {
            if (companion.getCustomName() == null) {
                continue;
            }
            String name = companion.getCustomName().getString().toLowerCase(Locale.ROOT);
            for (String word : words) {
                if (FuzzyMatch.matches(word, name)) {
                    return Optional.of(companion);
                }
            }
        }
        return Optional.empty();
    }

    public static Optional<CompanionEntity> nearest(ServerPlayer player) {
        List<CompanionEntity> nearby = ownedNearby(player);
        return nearby.isEmpty() ? Optional.empty() : Optional.of(nearby.get(0));
    }
}
