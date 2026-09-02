package com.dorosz.dropzone.worksite;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

public final class FieldGeometry {
    private FieldGeometry() {}

    public static List<BlockPos> footprintColumns(WorkSiteMarkerBlockEntity site) {
        Direction forward = TunnelGeometry.forward(site);
        Direction side = TunnelGeometry.side(site);
        BlockPos origin = site.getBlockPos().below();
        int leftSpan = leftSpan(site);
        int rightSpan = rightSpan(site);
        int backSpan = backSpan(site);
        int frontSpan = frontSpan(site);

        List<BlockPos> columns = new ArrayList<>();
        for (int f = -backSpan; f <= frontSpan; f++) {
            for (int s = -leftSpan; s <= rightSpan; s++) {
                columns.add(origin.relative(forward, f).relative(side, s));
            }
        }
        return columns;
    }

    public static TunnelGeometry.Bounds previewBounds(WorkSiteMarkerBlockEntity site) {
        Direction forward = TunnelGeometry.forward(site);
        Direction side = TunnelGeometry.side(site);
        BlockPos origin = site.getBlockPos().below();

        BlockPos corner1 = origin.relative(forward, -backSpan(site)).relative(side, -leftSpan(site));
        BlockPos corner2 = origin.relative(forward, frontSpan(site)).relative(side, rightSpan(site));

        return TunnelGeometry.Bounds.of(corner1, corner2);
    }

    private static int leftSpan(WorkSiteMarkerBlockEntity site) {
        return site.fieldWidth() / 2;
    }

    private static int rightSpan(WorkSiteMarkerBlockEntity site) {
        return site.fieldWidth() - 1 - leftSpan(site);
    }

    private static int backSpan(WorkSiteMarkerBlockEntity site) {
        return site.fieldLength() / 2;
    }

    private static int frontSpan(WorkSiteMarkerBlockEntity site) {
        return site.fieldLength() - 1 - backSpan(site);
    }
}
