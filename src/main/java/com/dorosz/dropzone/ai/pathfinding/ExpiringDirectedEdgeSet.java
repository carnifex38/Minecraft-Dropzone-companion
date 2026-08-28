package com.dorosz.dropzone.ai.pathfinding;

import java.util.HashMap;
import java.util.Map;
import java.util.function.LongSupplier;

final class ExpiringDirectedEdgeSet {
    private record Edge(long from, long to) {}

    private final Map<Edge, Long> expirations = new HashMap<>();
    private final LongSupplier clock;
    private final long lifetime;

    ExpiringDirectedEdgeSet(LongSupplier clock, long lifetime) {
        this.clock = clock;
        this.lifetime = lifetime;
    }

    void add(long from, long to) {
        long now = this.clock.getAsLong();
        this.expirations.entrySet().removeIf(entry -> entry.getValue() <= now);
        this.expirations.put(new Edge(from, to), now + this.lifetime);
    }

    boolean contains(long from, long to) {
        Edge edge = new Edge(from, to);
        Long expiration = this.expirations.get(edge);
        if (expiration == null) {
            return false;
        }
        if (expiration <= this.clock.getAsLong()) {
            this.expirations.remove(edge);
            return false;
        }
        return true;
    }
}
