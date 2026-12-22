package com.dorosz.dropzone.entity;

import net.minecraft.nbt.CompoundTag;

public final class OwnerAbsence {
    public enum Response {
        KEEP_MODE,
        GO_HOME,
        HOLD_POSITION,
        FOLLOW_AGAIN
    }

    public static final int CHECK_INTERVAL_TICKS = 20;
    private static final String FOLLOWS_AGAIN_TAG = "FollowsAgainWhenOwnerReturns";

    private boolean followsAgainWhenTheOwnerReturns;

    public boolean followsAgainWhenTheOwnerReturns() {
        return this.followsAgainWhenTheOwnerReturns;
    }

    public static Response responseTo(CompanionMode mode, boolean ownerOnTheServer, boolean followsAgainWhenTheOwnerReturns,
            boolean nearHome, boolean ableToHoldHere) {
        if (followsAgainWhenTheOwnerReturns) {
            return ownerOnTheServer ? Response.FOLLOW_AGAIN : Response.KEEP_MODE;
        }
        if (ownerOnTheServer || mode != CompanionMode.FOLLOW) {
            return Response.KEEP_MODE;
        }
        if (nearHome) {
            return Response.GO_HOME;
        }
        return ableToHoldHere ? Response.HOLD_POSITION : Response.KEEP_MODE;
    }

    void rememberToFollowAgain() {
        this.followsAgainWhenTheOwnerReturns = true;
    }

    void forget() {
        this.followsAgainWhenTheOwnerReturns = false;
    }

    void save(CompoundTag tag) {
        if (this.followsAgainWhenTheOwnerReturns) {
            tag.putBoolean(FOLLOWS_AGAIN_TAG, true);
        }
    }

    void load(CompoundTag tag) {
        this.followsAgainWhenTheOwnerReturns = tag.getBoolean(FOLLOWS_AGAIN_TAG);
    }
}
