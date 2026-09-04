package com.dorosz.dropzone.worksite;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;

public final class HusbandryGeometry {
    private HusbandryGeometry() {}

    private static final int VERTICAL_SPAN = 6;

    public static AABB penBounds(WorkSiteMarkerBlockEntity site) {
        TunnelGeometry.Bounds footprint = previewBounds(site);
        return new AABB(
                footprint.min().getX(), footprint.min().getY() - VERTICAL_SPAN, footprint.min().getZ(),
                footprint.max().getX() + 1, footprint.max().getY() + VERTICAL_SPAN + 1, footprint.max().getZ() + 1
        );
    }

    public static TunnelGeometry.Bounds previewBounds(WorkSiteMarkerBlockEntity site) {
        Direction forward = TunnelGeometry.forward(site);
        Direction side = TunnelGeometry.side(site);
        BlockPos origin = TunnelGeometry.origin(site);

        BlockPos corner1 = origin.relative(side, -leftSpan(site));
        BlockPos corner2 = origin.relative(side, rightSpan(site)).relative(forward, site.husbandryLength() - 1);

        return TunnelGeometry.Bounds.of(corner1, corner2);
    }

    private static int leftSpan(WorkSiteMarkerBlockEntity site) {
        return site.husbandryWidth() / 2;
    }

    private static int rightSpan(WorkSiteMarkerBlockEntity site) {
        return site.husbandryWidth() - 1 - leftSpan(site);
    }
}
