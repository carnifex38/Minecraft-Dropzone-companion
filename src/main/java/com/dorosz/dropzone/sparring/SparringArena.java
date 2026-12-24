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
    public static final double SPECTATORS_STAND_THIS_FAR_OUTSIDE = 1.5D;
    public static final double SPECTATORS_KEEP_THIS_FAR_APART = 2.0D;
    public static final double SPECTATOR_ROWS_STAND_THIS_FAR_APART = 1.5D;
    public static final double WALKERS_GO_ROUND_THIS_FAR_OUTSIDE = 2.25D;
    public static final double WALKERS_KEEP_THIS_CLEAR_OF_THE_ARENA = 0.5D;
    private static final double LONGEST_TURN_ROUND_THE_ARENA_IN_ONE_STEP = Math.PI / 6.0D;
    private static final double CHECKS_A_WALK_EVERY_THIS_MANY_BLOCKS = 0.5D;
    public static final int SPECTATOR_ROWS = 3;

    public record Spot(double east, double south) {}

    public record CrowdPlace(int row, double alongTheOutline) {}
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

    private double reachOfSpectatorRow(int row) {
        return this.edge() + SPECTATORS_STAND_THIS_FAR_OUTSIDE + row * SPECTATOR_ROWS_STAND_THIS_FAR_APART;
    }

    public int roomInSpectatorRow(int row) {
        double reach = this.reachOfSpectatorRow(row);
        double outline = this.shape == Shape.SQUARE ? 8.0D * reach : 2.0D * Math.PI * reach;
        return Math.max(1, (int) Math.floor(outline / SPECTATORS_KEEP_THIS_FAR_APART));
    }

    public int roomForSpectators() {
        int room = 0;
        for (int row = 0; row < SPECTATOR_ROWS; row++) {
            room += this.roomInSpectatorRow(row);
        }
        return room;
    }

    public java.util.List<CrowdPlace> crowdPlaces(int spectators, double firstPlaceAlongTheOutline) {
        java.util.List<CrowdPlace> places = new java.util.ArrayList<>();
        int left = Math.max(0, Math.min(spectators, this.roomForSpectators()));
        for (int row = 0; row < SPECTATOR_ROWS && left > 0; row++) {
            int inThisRow = Math.min(left, this.roomInSpectatorRow(row));
            double shift = row % 2 == 0 ? 0.0D : 0.5D;
            for (int index = 0; index < inThisRow; index++) {
                double along = firstPlaceAlongTheOutline + (index + shift) / inThisRow;
                places.add(new CrowdPlace(row, along - Math.floor(along)));
            }
            left -= inThisRow;
        }
        return places;
    }

    public Spot spectatorSpot(int row, double alongTheOutline) {
        double along = alongTheOutline - Math.floor(alongTheOutline);
        double reach = this.reachOfSpectatorRow(row);
        if (this.shape != Shape.SQUARE) {
            double angle = 2.0D * Math.PI * along;
            return new Spot(Math.cos(angle) * reach, Math.sin(angle) * reach);
        }
        double walked = along * 8.0D;
        if (walked < 1.0D) {
            return new Spot(reach, walked * reach);
        }
        if (walked < 3.0D) {
            return new Spot((2.0D - walked) * reach, reach);
        }
        if (walked < 5.0D) {
            return new Spot(-reach, (4.0D - walked) * reach);
        }
        if (walked < 7.0D) {
            return new Spot((walked - 6.0D) * reach, -reach);
        }
        return new Spot(reach, (walked - 8.0D) * reach);
    }

    public double alongTheOutlineTowards(double east, double south) {
        if (this.shape != Shape.SQUARE) {
            double turns = Math.atan2(south, east) / (2.0D * Math.PI);
            return turns - Math.floor(turns);
        }
        double furthest = Math.max(Math.abs(east), Math.abs(south));
        if (furthest == 0.0D) {
            return 0.0D;
        }
        double x = east / furthest;
        double y = south / furthest;
        double walked;
        if (x == 1.0D) {
            walked = y >= 0.0D ? y : 8.0D + y;
        } else if (y == 1.0D) {
            walked = 2.0D - x;
        } else if (x == -1.0D) {
            walked = 4.0D - y;
        } else {
            walked = 6.0D + x;
        }
        double along = walked / 8.0D;
        return along - Math.floor(along);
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

    public boolean isCrossedByAWalk(double fromEast, double fromSouth, double toEast, double toSouth) {
        double east = toEast - fromEast;
        double south = toSouth - fromSouth;
        int checks = Math.max(1, (int) Math.ceil(Math.sqrt(east * east + south * south) / CHECKS_A_WALK_EVERY_THIS_MANY_BLOCKS));
        for (int check = 0; check <= checks; check++) {
            double walked = (double) check / checks;
            if (this.contains(fromEast + east * walked, fromSouth + south * walked, WALKERS_KEEP_THIS_CLEAR_OF_THE_ARENA)) {
                return true;
            }
        }
        return false;
    }

    public Spot nextStepRoundTheOutside(double fromEast, double fromSouth, double toEast, double toSouth) {
        if (!this.isCrossedByAWalk(fromEast, fromSouth, toEast, toSouth)) {
            return new Spot(toEast, toSouth);
        }
        double reach = this.furthestPointFromTheCentre() + WALKERS_GO_ROUND_THIS_FAR_OUTSIDE;
        double towards = Math.atan2(toSouth, toEast);
        boolean standsOnTheCentre = fromEast == 0.0D && fromSouth == 0.0D;
        double from = standsOnTheCentre ? towards : Math.atan2(fromSouth, fromEast);
        if (this.contains(fromEast, fromSouth, WALKERS_KEEP_THIS_CLEAR_OF_THE_ARENA)) {
            return new Spot(Math.cos(from) * reach, Math.sin(from) * reach);
        }
        double turn = Math.IEEEremainder(towards - from, 2.0D * Math.PI);
        double step = Math.max(-LONGEST_TURN_ROUND_THE_ARENA_IN_ONE_STEP, Math.min(LONGEST_TURN_ROUND_THE_ARENA_IN_ONE_STEP, turn));
        return new Spot(Math.cos(from + step) * reach, Math.sin(from + step) * reach);
    }

    public double furthestPointFromTheCentre() {
        return this.shape == Shape.SQUARE ? this.edge() * Math.sqrt(2.0D) : this.edge();
    }
}
