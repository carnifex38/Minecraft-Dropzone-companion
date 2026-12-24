package com.dorosz.dropzone.client.render;

public final class CompanionPortraitDrawing {
    private static int portraitsUnderWay;

    private CompanionPortraitDrawing() {}

    public static void draw(Runnable portrait) {
        portraitsUnderWay++;
        try {
            portrait.run();
        } finally {
            portraitsUnderWay--;
        }
    }

    public static boolean isUnderWay() {
        return portraitsUnderWay > 0;
    }
}
