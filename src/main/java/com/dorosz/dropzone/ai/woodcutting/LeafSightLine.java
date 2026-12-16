package com.dorosz.dropzone.ai.woodcutting;

final class LeafSightLine {
    private LeafSightLine() {}

    private static final double STEP = 0.25D;

    interface Obstruction {
        boolean blocksSightAt(int x, int y, int z);
    }

    static boolean isClear(
            double fromX, double fromY, double fromZ, double toX, double toY, double toZ, Obstruction obstruction
    ) {
        double dx = toX - fromX;
        double dy = toY - fromY;
        double dz = toZ - fromZ;
        int steps = Math.max(1, (int) Math.ceil(Math.sqrt(dx * dx + dy * dy + dz * dz) / STEP));
        int targetX = (int) Math.floor(toX);
        int targetY = (int) Math.floor(toY);
        int targetZ = (int) Math.floor(toZ);
        int lastX = Integer.MIN_VALUE;
        int lastY = Integer.MIN_VALUE;
        int lastZ = Integer.MIN_VALUE;
        for (int step = 0; step <= steps; step++) {
            double progress = (double) step / steps;
            int x = (int) Math.floor(fromX + dx * progress);
            int y = (int) Math.floor(fromY + dy * progress);
            int z = (int) Math.floor(fromZ + dz * progress);
            if (x == lastX && y == lastY && z == lastZ) {
                continue;
            }
            lastX = x;
            lastY = y;
            lastZ = z;
            if (x == targetX && y == targetY && z == targetZ) {
                return true;
            }
            if (obstruction.blocksSightAt(x, y, z)) {
                return false;
            }
        }
        return true;
    }
}
