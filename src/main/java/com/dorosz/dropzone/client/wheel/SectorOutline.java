package com.dorosz.dropzone.client.wheel;

final class SectorOutline {
    static final double STEP_DEGREES = 4.0D;
    static final int VALUES_PER_STEP = 4;
    static final int VALUES_PER_BORDER_EDGE = 12;
    private static final double MIN_EDGE_LENGTH = 1.0E-9D;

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

    static double[] borderTriangles(
            double centerX,
            double centerY,
            double innerRadius,
            double outerRadius,
            double startDegrees,
            double endDegrees,
            double gapPixels,
            double thickness
    ) {
        double[] strip = vertices(centerX, centerY, innerRadius, outerRadius, startDegrees, endDegrees, gapPixels);
        int pairs = strip.length / VALUES_PER_STEP;
        int points = pairs * 2;
        double[] loopX = new double[points];
        double[] loopY = new double[points];
        for (int pair = 0; pair < pairs; pair++) {
            loopX[pair] = strip[pair * VALUES_PER_STEP + 2];
            loopY[pair] = strip[pair * VALUES_PER_STEP + 3];
            loopX[points - 1 - pair] = strip[pair * VALUES_PER_STEP];
            loopY[points - 1 - pair] = strip[pair * VALUES_PER_STEP + 1];
        }
        double twiceArea = 0.0D;
        for (int point = 0; point < points; point++) {
            int next = (point + 1) % points;
            twiceArea += loopX[point] * loopY[next] - loopX[next] * loopY[point];
        }
        double inwardSide = twiceArea >= 0.0D ? 1.0D : -1.0D;
        double[] triangles = new double[points * VALUES_PER_BORDER_EDGE];
        int written = 0;
        for (int point = 0; point < points; point++) {
            int next = (point + 1) % points;
            double edgeX = loopX[next] - loopX[point];
            double edgeY = loopY[next] - loopY[point];
            double length = Math.hypot(edgeX, edgeY);
            if (length < MIN_EDGE_LENGTH) {
                continue;
            }
            double inwardX = -edgeY / length * inwardSide * thickness;
            double inwardY = edgeX / length * inwardSide * thickness;
            double[] quad = {
                    loopX[point], loopY[point],
                    loopX[next], loopY[next],
                    loopX[next] + inwardX, loopY[next] + inwardY,
                    loopX[point], loopY[point],
                    loopX[next] + inwardX, loopY[next] + inwardY,
                    loopX[point] + inwardX, loopY[point] + inwardY
            };
            System.arraycopy(quad, 0, triangles, written, VALUES_PER_BORDER_EDGE);
            written += VALUES_PER_BORDER_EDGE;
        }
        return java.util.Arrays.copyOf(triangles, written);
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
