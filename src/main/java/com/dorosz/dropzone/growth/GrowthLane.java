package com.dorosz.dropzone.growth;

import java.util.EnumSet;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

import com.dorosz.dropzone.entity.CombatProfile;

public enum GrowthLane {
    ALL,
    MELEE,
    RANGED,
    MAGIC;

    public String jsonName() {
        return this.name().toLowerCase(Locale.ROOT);
    }

    public boolean isActiveFor(CombatProfile profile) {
        return switch (this) {
            case ALL -> true;
            case MELEE -> !profile.fightsFromRange() && !profile.castsFromDistance();
            case RANGED -> profile.fightsFromRange() || profile == CombatProfile.ADAPTIVE || profile == CombatProfile.MELEE_FIRST;
            case MAGIC -> profile.castsSpells();
        };
    }

    public static Set<GrowthLane> activeFor(CombatProfile profile) {
        Set<GrowthLane> active = EnumSet.noneOf(GrowthLane.class);
        for (GrowthLane lane : values()) {
            if (lane.isActiveFor(profile)) {
                active.add(lane);
            }
        }
        return active;
    }

    public static Optional<GrowthLane> fromJsonName(String name) {
        for (GrowthLane lane : values()) {
            if (lane.jsonName().equals(name)) {
                return Optional.of(lane);
            }
        }
        return Optional.empty();
    }
}
