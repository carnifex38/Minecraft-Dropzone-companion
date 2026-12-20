package com.dorosz.dropzone.growth.view;

public final class RomanNumerals {
    private static final int[] VALUES = {1000, 900, 500, 400, 100, 90, 50, 40, 10, 9, 5, 4, 1};
    private static final String[] SYMBOLS = {"M", "CM", "D", "CD", "C", "XC", "L", "XL", "X", "IX", "V", "IV", "I"};

    private RomanNumerals() {}

    public static String of(int number) {
        if (number <= 0) {
            return Integer.toString(number);
        }
        StringBuilder text = new StringBuilder();
        int remaining = number;
        for (int index = 0; index < VALUES.length; index++) {
            while (remaining >= VALUES[index]) {
                text.append(SYMBOLS[index]);
                remaining -= VALUES[index];
            }
        }
        return text.toString();
    }
}
