package com.dorosz.dropzone.growth.data;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import com.dorosz.dropzone.growth.GrowthLane;
import com.dorosz.dropzone.growth.GrowthMeter;
import com.dorosz.dropzone.social.RelationshipTier;

public record TreeDefinition(String id, List<Track> tracks) {
    public static final int MAX_ID_LENGTH = 64;

    public TreeDefinition {
        tracks = List.copyOf(tracks);
    }

    public Optional<Track> track(String trackId) {
        for (Track track : this.tracks) {
            if (track.id().equals(trackId)) {
                return Optional.of(track);
            }
        }
        return Optional.empty();
    }

    public Set<String> perkIds() {
        Set<String> ids = new LinkedHashSet<>();
        for (Track track : this.tracks) {
            for (Tier tier : track.tiers()) {
                for (Slot slot : tier.slots()) {
                    for (Option option : slot.options()) {
                        ids.add(option.perkId());
                    }
                }
            }
        }
        return ids;
    }

    public record Track(String id, GrowthMeter meter, List<Tier> tiers) {
        public Track {
            tiers = List.copyOf(tiers);
        }
    }

    public record Unlock(int level, Optional<RelationshipTier> tier) {
        public static Unlock atLevel(int level) {
            return new Unlock(level, Optional.empty());
        }

        public static Unlock atTier(RelationshipTier tier) {
            return new Unlock(0, Optional.of(tier));
        }

        public boolean isReached(GrowthMeter meter, int combatLevel, RelationshipTier bondTier) {
            return switch (meter) {
                case COMBAT_LEVEL -> combatLevel >= this.level;
                case BOND -> this.tier.map(required -> bondTier.ordinal() >= required.ordinal()).orElse(false);
            };
        }

        public int sortKey() {
            return this.tier.map(RelationshipTier::ordinal).orElse(this.level);
        }
    }

    public record Tier(Unlock unlock, boolean secret, List<Slot> slots) {
        public Tier {
            slots = List.copyOf(slots);
        }
    }

    public record Slot(GrowthLane lane, Optional<String> group, List<Option> options) {
        public static final int OPTIONS_PER_SLOT = 2;

        public Slot {
            group = group.filter(name -> !name.isBlank());
            options = List.copyOf(options);
        }
    }

    public record Option(String perkId, Optional<Offer> offer) {}

    public record Offer(String itemTag, String riddleKey) {}
}
