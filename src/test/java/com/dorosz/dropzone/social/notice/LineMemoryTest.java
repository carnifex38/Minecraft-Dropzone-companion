package com.dorosz.dropzone.social.notice;

import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

class LineMemoryTest {
    private static String pick(LineMemory memory, String pool, List<String> lines, Random random) {
        return memory.pick(pool, lines, random::nextInt);
    }

    @Test
    void aTwoLinePoolAlternates() {
        LineMemory memory = new LineMemory();
        Random random = new Random(1L);
        String previous = pick(memory, "greeting", List.of("a", "b"), random);

        for (int i = 0; i < 200; i++) {
            String next = pick(memory, "greeting", List.of("a", "b"), random);
            assertNotEquals(previous, next, "the same line was said twice in a row");
            previous = next;
        }
    }

    @Test
    void aThreeLinePoolNeverRepeatsInsideAWindowOfThree() {
        LineMemory memory = new LineMemory();
        Random random = new Random(2L);
        String first = pick(memory, "morning", List.of("a", "b", "c"), random);
        String second = pick(memory, "morning", List.of("a", "b", "c"), random);

        for (int i = 0; i < 300; i++) {
            String third = pick(memory, "morning", List.of("a", "b", "c"), random);
            assertEquals(3, new HashSet<>(List.of(first, second, third)).size(), "a line came back before the others were used");
            first = second;
            second = third;
        }
    }

    @Test
    void aSingleLinePoolJustKeepsSayingItsLine() {
        LineMemory memory = new LineMemory();
        Random random = new Random(3L);

        for (int i = 0; i < 5; i++) {
            assertEquals("only", pick(memory, "day", List.of("only"), random));
        }
    }

    @Test
    void everyLineOfAPoolEventuallyGetsUsed() {
        LineMemory memory = new LineMemory();
        Random random = new Random(4L);
        Set<String> seen = new HashSet<>();

        for (int i = 0; i < 100; i++) {
            seen.add(pick(memory, "return", List.of("a", "b", "c", "d"), random));
        }

        assertEquals(4, seen.size());
    }

    @Test
    void poolsDoNotShareTheirMemory() {
        LineMemory memory = new LineMemory();
        Random random = new Random(5L);
        pick(memory, "first", List.of("a", "b"), random);

        String other = memory.pick("second", List.of("a", "b"), bound -> 0);

        assertEquals("a", other, "a line used in one pool was held against another pool");
    }

    @Test
    void aPoolOfIdenticalLinesStillAnswers() {
        LineMemory memory = new LineMemory();
        Random random = new Random(6L);

        assertEquals("same", pick(memory, "twins", List.of("same", "same"), random));
        assertEquals("same", pick(memory, "twins", List.of("same", "same"), random));
    }
}
