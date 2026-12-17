package com.dorosz.dropzone.worksite;

import java.util.ArrayList;
import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

public final class FieldGeometry {
    private FieldGeometry() {}

    public record FieldCell(BlockPos ground, int side, int forward) {}

    public static int sideMin(int width) {
        return -(width / 2);
    }

    public static int sideMax(int width) {
        return width - 1 - width / 2;
    }

    public static int forwardMin(int length) {
        return -(length / 2);
    }

    public static int forwardMax(int length) {
        return length - 1 - length / 2;
    }

    public static List<FieldCell> cells(WorkSiteMarkerBlockEntity site) {
        Direction forward = TunnelGeometry.forward(site);
        Direction side = TunnelGeometry.side(site);
        BlockPos origin = site.getBlockPos().below();

        List<FieldCell> cells = new ArrayList<>();
        for (int f = forwardMin(site.fieldLength()); f <= forwardMax(site.fieldLength()); f++) {
            for (int s = sideMin(site.fieldWidth()); s <= sideMax(site.fieldWidth()); s++) {
                cells.add(new FieldCell(origin.relative(forward, f).relative(side, s), s, f));
            }
        }
        return cells;
    }

    public static List<BlockPos> footprintColumns(WorkSiteMarkerBlockEntity site) {
        List<BlockPos> columns = new ArrayList<>();
        for (FieldCell cell : cells(site)) {
            columns.add(cell.ground());
        }
        return columns;
    }

    @Nullable
    public static FieldCell cellAt(WorkSiteMarkerBlockEntity site, BlockPos ground) {
        BlockPos origin = site.getBlockPos().below();
        if (ground.getY() != origin.getY()) {
            return null;
        }
        Direction forward = TunnelGeometry.forward(site);
        Direction side = TunnelGeometry.side(site);
        int dx = ground.getX() - origin.getX();
        int dz = ground.getZ() - origin.getZ();
        int f = dx * forward.getStepX() + dz * forward.getStepZ();
        int s = dx * side.getStepX() + dz * side.getStepZ();
        if (f < forwardMin(site.fieldLength()) || f > forwardMax(site.fieldLength())
                || s < sideMin(site.fieldWidth()) || s > sideMax(site.fieldWidth())) {
            return null;
        }
        return new FieldCell(ground, s, f);
    }

    public static TunnelGeometry.Bounds previewBounds(WorkSiteMarkerBlockEntity site) {
        Direction forward = TunnelGeometry.forward(site);
        Direction side = TunnelGeometry.side(site);
        BlockPos origin = site.getBlockPos().below();

        BlockPos corner1 = origin.relative(forward, forwardMin(site.fieldLength())).relative(side, sideMin(site.fieldWidth()));
        BlockPos corner2 = origin.relative(forward, forwardMax(site.fieldLength())).relative(side, sideMax(site.fieldWidth()));

        return TunnelGeometry.Bounds.of(corner1, corner2);
    }
}
