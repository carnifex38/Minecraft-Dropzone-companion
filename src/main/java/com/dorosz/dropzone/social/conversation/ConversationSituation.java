package com.dorosz.dropzone.social.conversation;

import java.util.Optional;

public record ConversationSituation(
        String ownerName,
        String partnerName,
        boolean ownerSurvival,
        double ownerHealthFraction,
        int ownerFoodLevel,
        long ticksSinceRest,
        int ownerArmorValue,
        int blocksBrokenRecently,
        double partnerHealthFraction,
        int partnerDefeatCount,
        Weather weather,
        boolean underground,
        Optional<Place> biome,
        Optional<Place> dimension,
        Optional<Place> structure,
        Optional<Recap> recap,
        Optional<String> workKey
) {
    public enum Weather {
        CLEAR(""),
        RAIN("rain"),
        THUNDER("thunder");

        private final String word;

        Weather(String word) {
            this.word = word;
        }

        public String word() {
            return this.word;
        }

        public static Weather of(boolean raining, boolean thundering) {
            if (!raining) {
                return CLEAR;
            }
            return thundering ? THUNDER : RAIN;
        }
    }

    public static final int UNDERGROUND_DEPTH_BELOW_SEA_LEVEL = 12;

    public static boolean isUnderground(boolean canSeeSky, int y, int seaLevel) {
        return !canSeeSky && y <= seaLevel - UNDERGROUND_DEPTH_BELOW_SEA_LEVEL;
    }

    public record Place(String key, String name) {}

    public record Recap(AdventureEvent.Kind kind, String eventId, String subject) {}

    public static Builder builder(String ownerName, String partnerName) {
        return new Builder(ownerName, partnerName);
    }

    public static final class Builder {
        private final String ownerName;
        private final String partnerName;
        private boolean ownerSurvival = true;
        private double ownerHealthFraction = 1.0;
        private int ownerFoodLevel = 20;
        private long ticksSinceRest = 0L;
        private int ownerArmorValue = 0;
        private int blocksBrokenRecently = 0;
        private double partnerHealthFraction = 1.0;
        private int partnerDefeatCount = 0;
        private Weather weather = Weather.CLEAR;
        private boolean underground = false;
        private Optional<Place> biome = Optional.empty();
        private Optional<Place> dimension = Optional.empty();
        private Optional<Place> structure = Optional.empty();
        private Optional<Recap> recap = Optional.empty();
        private Optional<String> workKey = Optional.empty();

        private Builder(String ownerName, String partnerName) {
            this.ownerName = ownerName;
            this.partnerName = partnerName;
        }

        public Builder ownerSurvival(boolean value) {
            this.ownerSurvival = value;
            return this;
        }

        public Builder ownerHealthFraction(double value) {
            this.ownerHealthFraction = value;
            return this;
        }

        public Builder ownerFoodLevel(int value) {
            this.ownerFoodLevel = value;
            return this;
        }

        public Builder ticksSinceRest(long value) {
            this.ticksSinceRest = value;
            return this;
        }

        public Builder ownerArmorValue(int value) {
            this.ownerArmorValue = value;
            return this;
        }

        public Builder blocksBrokenRecently(int value) {
            this.blocksBrokenRecently = value;
            return this;
        }

        public Builder partnerHealthFraction(double value) {
            this.partnerHealthFraction = value;
            return this;
        }

        public Builder partnerDefeatCount(int value) {
            this.partnerDefeatCount = value;
            return this;
        }

        public Builder weather(Weather value) {
            this.weather = value;
            return this;
        }

        public Builder underground(boolean value) {
            this.underground = value;
            return this;
        }

        public Builder biome(String key, String name) {
            this.biome = Optional.of(new Place(key, name));
            return this;
        }

        public Builder dimension(String key, String name) {
            this.dimension = Optional.of(new Place(key, name));
            return this;
        }

        public Builder structure(String key, String name) {
            this.structure = Optional.of(new Place(key, name));
            return this;
        }

        public Builder recap(AdventureEvent.Kind kind, String eventId, String subject) {
            this.recap = Optional.of(new Recap(kind, eventId, subject));
            return this;
        }

        public Builder work(String workKey) {
            this.workKey = Optional.of(workKey);
            return this;
        }

        public ConversationSituation build() {
            return new ConversationSituation(
                    this.ownerName, this.partnerName, this.ownerSurvival, this.ownerHealthFraction, this.ownerFoodLevel,
                    this.ticksSinceRest, this.ownerArmorValue, this.blocksBrokenRecently, this.partnerHealthFraction,
                    this.partnerDefeatCount, this.weather, this.underground, this.biome, this.dimension, this.structure, this.recap, this.workKey);
        }
    }
}
