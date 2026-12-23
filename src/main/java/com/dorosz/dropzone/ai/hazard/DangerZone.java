package com.dorosz.dropzone.ai.hazard;

public record DangerZone(double x, double floorY, double z, double radius, double height) {
    public static final double ROUTE_MARGIN = 1.0D;
    public static final double BODY_MARGIN = 0.5D;
    public static final double STANDING_BODY_HEIGHT = 1.8D;

    public boolean reaches(double atX, double feetY, double atZ, double bodyHeight, double margin) {
        if (feetY + bodyHeight <= this.floorY || feetY >= this.floorY + this.height) {
            return false;
        }
        double reach = this.radius + margin;
        return this.horizontalDistanceSqr(atX, atZ) <= reach * reach;
    }

    public boolean reachesCell(int cellX, int cellY, int cellZ) {
        return this.reaches(cellX + 0.5D, cellY, cellZ + 0.5D, STANDING_BODY_HEIGHT, ROUTE_MARGIN);
    }

    public boolean sharesHeightWithCell(int cellY) {
        return cellY + STANDING_BODY_HEIGHT > this.floorY && cellY < this.floorY + this.height;
    }

    public double horizontalDistanceSqr(double atX, double atZ) {
        double dx = atX - this.x;
        double dz = atZ - this.z;
        return dx * dx + dz * dz;
    }
}
