package com.dorosz.dropzone.client.wheel;

import javax.annotation.Nullable;

public record WheelHit(Region region, int hubSegment, @Nullable PartyOrder order) {
    public enum Region {
        NONE,
        HUB,
        ORDER
    }

    public static final WheelHit NONE = new WheelHit(Region.NONE, -1, null);

    public static WheelHit hub(int hubSegment) {
        return new WheelHit(Region.HUB, hubSegment, null);
    }

    public static WheelHit order(PartyOrder order) {
        return new WheelHit(Region.ORDER, -1, order);
    }
}
