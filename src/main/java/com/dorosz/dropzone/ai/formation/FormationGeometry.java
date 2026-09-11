package com.dorosz.dropzone.ai.formation;

import java.util.Optional;

public final class FormationGeometry {
    private FormationGeometry() {}

    private static final double MIN_HEADING_LENGTH = 1.0E-6D;

    public record Offset(double x, double z) {}

    public record Heading(double dx, double dz) {
        public static Optional<Heading> fromVector(double dx, double dz) {
            double length = Math.sqrt(dx * dx + dz * dz);
            if (length < MIN_HEADING_LENGTH) {
                return Optional.empty();
            }
            return Optional.of(new Heading(dx / length, dz / length));
        }

        public static Heading fromYaw(float yawDegrees) {
            double radians = Math.toRadians(yawDegrees);
            return new Heading(-Math.sin(radians), Math.cos(radians));
        }

        public Offset offsetFor(FormationSlot slot) {
            double rightX = -this.dz;
            double rightZ = this.dx;
            double behindX = -this.dx;
            double behindZ = -this.dz;
            return new Offset(
                    slot.col() * rightX + slot.row() * behindX,
                    slot.col() * rightZ + slot.row() * behindZ);
        }
    }
}
