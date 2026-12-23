package com.dorosz.dropzone.ai.hazard;

import java.util.List;

import net.minecraft.world.entity.Mob;

public final class ZonesToRouteAround {
    public static final ZonesToRouteAround NONE = new ZonesToRouteAround(List.of(), new double[0]);
    private static final double NEVER_DEEPER_THAN_IT_STANDS_BY = 0.75D;
    private static final double NOTHING_CLOSED = -1.0D;

    private final List<DangerZone> zones;
    private final double[] closedWithinSqr;

    private ZonesToRouteAround(List<DangerZone> zones, double[] closedWithinSqr) {
        this.zones = zones;
        this.closedWithinSqr = closedWithinSqr;
    }

    public static ZonesToRouteAround seenBy(Mob mob) {
        List<DangerZone> zones = DangerZones.in(mob.level());
        if (zones.isEmpty()) {
            return NONE;
        }
        int cellX = mob.getBlockX();
        int cellY = mob.getBlockY();
        int cellZ = mob.getBlockZ();
        double[] closedWithinSqr = new double[zones.size()];
        for (int index = 0; index < closedWithinSqr.length; index++) {
            DangerZone zone = zones.get(index);
            double closedWithin = zone.radius() + DangerZone.ROUTE_MARGIN;
            if (zone.reachesCell(cellX, cellY, cellZ)) {
                double bodyDistance = Math.sqrt(zone.horizontalDistanceSqr(mob.getX(), mob.getZ()));
                double cellDistance = Math.sqrt(zone.horizontalDistanceSqr(cellX + 0.5D, cellZ + 0.5D));
                closedWithin = Math.min(closedWithin, Math.min(bodyDistance, cellDistance) - NEVER_DEEPER_THAN_IT_STANDS_BY);
            }
            closedWithinSqr[index] = closedWithin > 0.0D ? closedWithin * closedWithin : NOTHING_CLOSED;
        }
        return new ZonesToRouteAround(zones, closedWithinSqr);
    }

    public boolean isEmpty() {
        return this.zones.isEmpty();
    }

    public boolean closes(int cellX, int cellY, int cellZ) {
        for (int index = 0; index < this.closedWithinSqr.length; index++) {
            DangerZone zone = this.zones.get(index);
            if (zone.sharesHeightWithCell(cellY)
                    && zone.horizontalDistanceSqr(cellX + 0.5D, cellZ + 0.5D) <= this.closedWithinSqr[index]) {
                return true;
            }
        }
        return false;
    }
}
