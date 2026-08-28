package com.dorosz.dropzone.ai.pathfinding;

import java.util.concurrent.atomic.AtomicLong;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ExpiringDirectedEdgeSetTest {
    @Test
    void tracksExactDirectedEdgesUntilExpiry() {
        AtomicLong clock = new AtomicLong(1_000L);
        ExpiringDirectedEdgeSet edges = new ExpiringDirectedEdgeSet(clock::get, 15_000L);

        edges.add(123L, 456L);

        assertTrue(edges.contains(123L, 456L));
        assertFalse(edges.contains(456L, 123L));
        clock.addAndGet(15_000L);
        assertFalse(edges.contains(123L, 456L));
    }
}
