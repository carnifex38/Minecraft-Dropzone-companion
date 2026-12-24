package com.dorosz.dropzone.sparring;

public record SparringArena(Shape shape, int size) {
    public enum Shape {
        CIRCLE,
        SQUARE;

        public Shape next() {
            return this == CIRCLE ? SQUARE : CIRCLE;
        }

        public static Shape byName(String name) {
            for (Shape shape : values()) {
                if (shape.name().equals(name)) {
                    return shape;
                }
            }
            return CIRCLE;
        }

        public static Shape byIndex(int index) {
            return index == SQUARE.ordinal() ? SQUARE : CIRCLE;
        }
    }

    public static final int MIN_SIZE = 4;
    public static final int MAX_SIZE = SparringRules.BELL_RADIUS;
    public static final int SIZE_STEP = 2;
    public static final int DEFAULT_SIZE = 8;
    public static final int FURTHEST_CENTRE_FROM_THE_BELL = 24;
    public static final int CENTRE_HEIGHT_LIMIT = 8;
    public static final int SPECTATOR_SPOTS = 16;
    public static final double SPECTATORS_STAND_THIS_FAR_OUTSIDE = 1.5D;

    public record Spot(double east, double south) {}
    public static final SparringArena DEFAULT = new SparringArena(Shape.CIRCLE, DEFAULT_SIZE);

    public SparringArena {
        size = clampSize(size);
    }

    public static int clampSize(int size) {
        return Math.max(MIN_SIZE, Math.min(MAX_SIZE, size));
    }

    public static boolean isAllowedSize(int size) {
        return size >= MIN_SIZE && size <= MAX_SIZE;
    }

    public static boolean mayCentreAt(int blocksEastOfTheBell, int blocksAboveTheBell, int blocksSouthOfTheBell) {
        return Math.abs(blocksAboveTheBell) <= CENTRE_HEIGHT_LIMIT
                && blocksEastOfTheBell * blocksEastOfTheBell + blocksSouthOfTheBell * blocksSouthOfTheBell
                        <= FURTHEST_CENTRE_FROM_THE_BELL * FURTHEST_CENTRE_FROM_THE_BELL;
    }

    public int nextSize() {
        int next = this.size + SIZE_STEP;
        return next > MAX_SIZE ? MIN_SIZE : next;
    }

    public Spot spectatorSpot(int index) {
        double angle = 2.0D * Math.PI * Math.floorMod(index, SPECTATOR_SPOTS) / SPECTATOR_SPOTS;
        double east = Math.cos(angle);
        double south = Math.sin(angle);
        double reach = this.edge() + SPECTATORS_STAND_THIS_FAR_OUTSIDE;
        double distance = this.shape == Shape.SQUARE ? reach / Math.max(Math.abs(east), Math.abs(south)) : reach;
        return new Spot(east * distance, south * distance);
    }

    public double edge() {
        return this.size + 0.5D;
    }

    public boolean containsBlock(int blocksEast, int blocksSouth) {
        return this.contains(blocksEast, blocksSouth, -0.5D);
    }

    public boolean contains(double east, double south, double margin) {
        double reach = this.edge() + margin;
        if (reach < 0.0D) {
            return false;
        }
        if (this.shape == Shape.SQUARE) {
            return Math.abs(east) <= reach && Math.abs(south) <= reach;
        }
        return east * east + south * south <= reach * reach;
    }

    public double furthestPointFromTheCentre() {
        return this.shape == Shape.SQUARE ? this.edge() * Math.sqrt(2.0D) : this.edge();
    }
}
