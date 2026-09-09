package com.dorosz.dropzone.social;

public enum PersonalityCompatibility {
    FRIENDLY,
    NEUTRAL,
    RIVAL;

    private static final double FRIENDLY_MAX_DIFFERENCE = 0.2;
    private static final double RIVAL_MIN_DIFFERENCE = 0.5;

    public static PersonalityCompatibility between(PersonalityDefinition a, PersonalityDefinition b) {
        double difference = (
                Math.abs(a.earnestness() - b.earnestness())
                        + Math.abs(a.dangerSeeking() - b.dangerSeeking())
                        + Math.abs(a.sentimentality() - b.sentimentality())
        ) / 3.0;
        if (difference <= FRIENDLY_MAX_DIFFERENCE) {
            return FRIENDLY;
        }
        return difference >= RIVAL_MIN_DIFFERENCE ? RIVAL : NEUTRAL;
    }
}
