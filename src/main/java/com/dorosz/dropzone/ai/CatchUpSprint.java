package com.dorosz.dropzone.ai;

public final class CatchUpSprint {
    public static final double BLOCKS_BEHIND_THE_OWNER_TO_START = 8.0D;
    public static final double BLOCKS_FROM_ITS_PLACE_TO_STOP = 3.0D;

    private CatchUpSprint() {}

    public static boolean keepsSprinting(boolean alreadyCatchingUp, double distanceToOwnerSqr, double distanceToFollowTargetSqr) {
        boolean stillAwayFromItsPlace = distanceToFollowTargetSqr > BLOCKS_FROM_ITS_PLACE_TO_STOP * BLOCKS_FROM_ITS_PLACE_TO_STOP;
        boolean fallenBehind = distanceToOwnerSqr >= BLOCKS_BEHIND_THE_OWNER_TO_START * BLOCKS_BEHIND_THE_OWNER_TO_START;
        return stillAwayFromItsPlace && (alreadyCatchingUp || fallenBehind);
    }
}
