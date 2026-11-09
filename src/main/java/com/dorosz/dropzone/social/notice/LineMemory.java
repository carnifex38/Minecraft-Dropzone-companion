package com.dorosz.dropzone.social.notice;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntUnaryOperator;

public final class LineMemory {
    private static final int MAX_REMEMBERED_LINES = 2;

    private final Map<String, Deque<String>> recentLinesByPool = new HashMap<>();

    public String pick(String poolKey, List<String> lines, IntUnaryOperator randomBelow) {
        Deque<String> recent = this.recentLinesByPool.computeIfAbsent(poolKey, key -> new ArrayDeque<>());
        List<String> fresh = new ArrayList<>(lines.size());
        for (String line : lines) {
            if (!recent.contains(line)) {
                fresh.add(line);
            }
        }
        List<String> candidates = fresh.isEmpty() ? lines : fresh;
        String chosen = candidates.get(randomBelow.applyAsInt(candidates.size()));
        recent.addLast(chosen);
        int remembered = Math.min(MAX_REMEMBERED_LINES, lines.size() - 1);
        while (recent.size() > remembered) {
            recent.removeFirst();
        }
        return chosen;
    }
}
