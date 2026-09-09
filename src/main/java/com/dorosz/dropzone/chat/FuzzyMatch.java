package com.dorosz.dropzone.chat;

public final class FuzzyMatch {
    private FuzzyMatch() {}

    public static boolean matches(String word, String keyword) {
        if (word.equals(keyword)) {
            return true;
        }
        int tolerance = toleranceFor(keyword);
        return tolerance > 0 && levenshteinDistance(word, keyword) <= tolerance;
    }

    private static int toleranceFor(String keyword) {
        if (keyword.length() <= 3) {
            return 0;
        }
        return keyword.length() <= 6 ? 1 : 2;
    }

    public static int levenshteinDistance(String a, String b) {
        int[][] distance = new int[a.length() + 1][b.length() + 1];
        for (int i = 0; i <= a.length(); i++) {
            distance[i][0] = i;
        }
        for (int j = 0; j <= b.length(); j++) {
            distance[0][j] = j;
        }
        for (int i = 1; i <= a.length(); i++) {
            for (int j = 1; j <= b.length(); j++) {
                int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                distance[i][j] = Math.min(Math.min(distance[i - 1][j] + 1, distance[i][j - 1] + 1), distance[i - 1][j - 1] + cost);
            }
        }
        return distance[a.length()][b.length()];
    }
}
