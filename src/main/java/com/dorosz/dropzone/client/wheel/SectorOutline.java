package com.dorosz.dropzone.client.wheel;

final class SectorOutline {
    static final double STEP_DEGREES = 4.0D;
    static final int VALUES_PER_STEP = 4;

    private SectorOutline() {
    }

    static double[] vertices(
            double centerX,
            double centerY,
            double innerRadius,
            double outerRadius,
            double startDegrees,
            double endDegrees,
            double gapPixels
    ) {
        double halfGap = gapPixels / 2.0D;
        double halfSpanRadians = Math.toRadians((endDegrees - startDegrees) / 2.0D);
        double apexDistance = halfGap / Math.sin(halfSpanRadians);
        boolean pointed = innerRadius <= apexDistance;
        double outerInset = insetDegrees(halfGap, outerRadius);
        double innerInset = pointed ? 0.0D : insetDegrees(halfGap, innerRadius);
        double axisDegrees = (startDegrees + endDegrees) / 2.0D;
        int steps = Math.max(2, (int) Math.ceil((endDegrees - startDegrees) / STEP_DEGREES));
        double[] vertices = new double[(steps + 1) * VALUES_PER_STEP];
        for (int step = 0; step <= steps; step++) {
            double t = (double) step / steps;
            int base = step * VALUES_PER_STEP;
            if (pointed) {
                putPoint(vertices, base, centerX, centerY, apexDistance, axisDegrees);
            } else {
                putPoint(vertices, base, centerX, centerY, innerRadius, lerp(startDegrees + innerInset, endDegrees - innerInset, t));
            }
            putPoint(vertices, base + 2, centerX, centerY, outerRadius, lerp(startDegrees + outerInset, endDegrees - outerInset, t));
        }
        return vertices;
    }

    private static double insetDegrees(double halfGap, double radius) {
        return Math.toDegrees(Math.asin(Math.min(1.0D, halfGap / radius)));
    }

    private static double lerp(double from, double to, double t) {
        return from + (to - from) * t;
    }

    private static void putPoint(double[] vertices, int index, double centerX, double centerY, double radius, double degreesClockwiseFromUp) {
        double radians = Math.toRadians(degreesClockwiseFromUp);
        vertices[index] = centerX + radius * Math.sin(radians);
        vertices[index + 1] = centerY - radius * Math.cos(radians);
    }
}
