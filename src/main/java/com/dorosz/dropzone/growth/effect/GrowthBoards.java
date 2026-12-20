package com.dorosz.dropzone.growth.effect;

public final class GrowthBoards {
    public static final MarkBoard MARKS = new MarkBoard();
    public static final AuraBoard AURAS = new AuraBoard();

    private GrowthBoards() {}

    public static void clear() {
        MARKS.clear();
        AURAS.clear();
    }
}
