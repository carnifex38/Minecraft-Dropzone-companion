package com.dorosz.dropzone.client;

public final class SwallowedUseClick {
    public enum Aim {
        COMPANION,
        OWN_BLOCK,
        BLOCK_WHILE_MOVING_THE_ARENA,
        SOMETHING_ELSE
    }

    private SwallowedUseClick() {
    }

    public static boolean isGivenBack(boolean swallowedByThePartyWheel, boolean withTheMainHand, boolean mainHandEmpty, Aim aim) {
        if (swallowedByThePartyWheel || !withTheMainHand) {
            return false;
        }
        return switch (aim) {
            case BLOCK_WHILE_MOVING_THE_ARENA -> true;
            case COMPANION, OWN_BLOCK -> mainHandEmpty;
            case SOMETHING_ELSE -> false;
        };
    }
}
