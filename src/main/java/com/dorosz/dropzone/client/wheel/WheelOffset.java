package com.dorosz.dropzone.client.wheel;

public record WheelOffset(double dx, double dy) {
    public static final WheelOffset ZERO = new WheelOffset(0.0D, 0.0D);

    public double length() {
        return Math.hypot(this.dx, this.dy);
    }

    public WheelOffset plus(double deltaX, double deltaY) {
        return new WheelOffset(this.dx + deltaX, this.dy + deltaY);
    }

    public WheelOffset clampedTo(double maxLength) {
        double length = this.length();
        if (length <= maxLength || length == 0.0D) {
            return this;
        }
        double scale = maxLength / length;
        return new WheelOffset(this.dx * scale, this.dy * scale);
    }
}
