package com.dorosz.dropzone.client.speech;

public record BubbleStyle(
        int panelColor,
        int borderColor,
        int borderShadowColor,
        int cornerAccentColor,
        int tailColor,
        int tailShadowColor,
        int textColor) {

    public static final BubbleStyle DEFAULT = new BubbleStyle(
            0xFF141D2B,
            0xFFC9A86A,
            0xFF7A6338,
            0xFFC9A86A,
            0xFFC9A86A,
            0xFF7A6338,
            0xFFF4EAD8);
}
