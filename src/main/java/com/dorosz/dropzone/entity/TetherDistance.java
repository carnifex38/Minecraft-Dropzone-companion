package com.dorosz.dropzone.entity;

/**
 * How far the companion is allowed to fall behind its owner in FOLLOW mode before it's
 * teleported back, rather than pathing the rest of the way - Peter's own ask, a player-facing
 * dial on a real, already-existing vanilla mechanism (see CompanionEntity.shouldTryTeleportToOwner()'s
 * own doc comment for the full real-source verification). DEFAULT(12) is real vanilla's own
 * hardcoded TamableAnimal.TELEPORT_WHEN_DISTANCE_IS_SQ value (144 = 12&sup2;) - an unconfigured
 * companion behaves exactly as it always has. LARGE/MAX scale up from there; MAX (64) matches this
 * project's own existing 64-block ceilings (MAX_HOME_RADIUS, the FOLLOW_RANGE attribute) rather
 * than an arbitrary new number.
 */
public enum TetherDistance {
    DEFAULT(12.0D),
    LARGE(32.0D),
    MAX(64.0D);

    private final double blocks;

    TetherDistance(double blocks) {
        this.blocks = blocks;
    }

    public double blocks() {
        return this.blocks;
    }
}
