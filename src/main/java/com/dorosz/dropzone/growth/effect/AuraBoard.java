package com.dorosz.dropzone.growth.effect;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class AuraBoard {
    public interface CarrierDistances {
        double distanceSquaredTo(int carrierEntityId);
    }

    private final Map<UUID, Map<Integer, ActiveGrowth.AuraSpec>> carriersByOwner = new HashMap<>();

    public void register(UUID owner, int carrierEntityId, ActiveGrowth.AuraSpec spec) {
        this.carriersByOwner.computeIfAbsent(owner, id -> new HashMap<>()).put(carrierEntityId, spec);
    }

    public void unregister(UUID owner, int carrierEntityId) {
        Map<Integer, ActiveGrowth.AuraSpec> carriers = this.carriersByOwner.get(owner);
        if (carriers == null) {
            return;
        }
        carriers.remove(carrierEntityId);
        if (carriers.isEmpty()) {
            this.carriersByOwner.remove(owner);
        }
    }

    public boolean hasCarriers(UUID owner) {
        return this.carriersByOwner.containsKey(owner);
    }

    public double reductionFor(UUID owner, CarrierDistances distances) {
        Map<Integer, ActiveGrowth.AuraSpec> carriers = this.carriersByOwner.get(owner);
        if (carriers == null) {
            return 0.0D;
        }
        double total = 0.0D;
        for (Map.Entry<Integer, ActiveGrowth.AuraSpec> carrier : carriers.entrySet()) {
            double distanceSquared = distances.distanceSquaredTo(carrier.getKey());
            double radius = carrier.getValue().radius();
            if (distanceSquared <= radius * radius) {
                total = Math.max(total, carrier.getValue().reduction());
            }
        }
        return total;
    }

    public int carrierCount() {
        int count = 0;
        for (Map<Integer, ActiveGrowth.AuraSpec> carriers : this.carriersByOwner.values()) {
            count += carriers.size();
        }
        return count;
    }

    public void clear() {
        this.carriersByOwner.clear();
    }
}
