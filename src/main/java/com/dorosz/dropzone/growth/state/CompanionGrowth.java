package com.dorosz.dropzone.growth.state;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

public final class CompanionGrowth {
    public static final int CURRENT_VERSION = 1;

    private int version = CURRENT_VERSION;
    private int combatXp;
    private String treeOverride = "";
    private int structureRevision;
    private final Map<String, TreeMap<Integer, String>> picks = new LinkedHashMap<>();

    public int version() {
        return this.version;
    }

    public int combatXp() {
        return this.combatXp;
    }

    public int addCombatXp(int amount, int maxXp) {
        long updated = (long) this.combatXp + amount;
        this.combatXp = (int) Math.max(0L, Math.min(updated, Math.max(0, maxXp)));
        return this.combatXp;
    }

    public void setCombatXp(int xp) {
        this.combatXp = Math.max(0, xp);
    }

    public String treeOverride() {
        return this.treeOverride;
    }

    public void setTreeOverride(String treeId) {
        this.treeOverride = treeId == null ? "" : treeId;
        this.structureRevision++;
    }

    public int structureRevision() {
        return this.structureRevision;
    }

    public Optional<String> pickAt(String trackId, int tierIndex) {
        TreeMap<Integer, String> track = this.picks.get(trackId);
        return track == null ? Optional.empty() : Optional.ofNullable(track.get(tierIndex));
    }

    public void recordPick(String trackId, int tierIndex, String perkId) {
        this.picks.computeIfAbsent(trackId, id -> new TreeMap<>()).put(tierIndex, perkId);
        this.structureRevision++;
    }

    public int pickCount() {
        int count = 0;
        for (TreeMap<Integer, String> track : this.picks.values()) {
            count += track.size();
        }
        return count;
    }

    public Map<String, Map<Integer, String>> picksView() {
        Map<String, Map<Integer, String>> copy = new LinkedHashMap<>();
        for (Map.Entry<String, TreeMap<Integer, String>> entry : this.picks.entrySet()) {
            copy.put(entry.getKey(), Collections.unmodifiableMap(new TreeMap<>(entry.getValue())));
        }
        return Collections.unmodifiableMap(copy);
    }

    public void clearPicks() {
        this.picks.clear();
        this.structureRevision++;
    }

    public boolean clearPick(String trackId, int tierIndex) {
        TreeMap<Integer, String> track = this.picks.get(trackId);
        if (track == null || track.remove(tierIndex) == null) {
            return false;
        }
        if (track.isEmpty()) {
            this.picks.remove(trackId);
        }
        this.structureRevision++;
        return true;
    }

    public void clearAll() {
        this.picks.clear();
        this.combatXp = 0;
        this.treeOverride = "";
        this.structureRevision++;
    }

    public boolean isEmpty() {
        return this.combatXp == 0 && this.treeOverride.isEmpty() && this.picks.isEmpty();
    }
}
