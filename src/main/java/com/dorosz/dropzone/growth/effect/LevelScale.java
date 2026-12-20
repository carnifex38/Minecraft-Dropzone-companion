package com.dorosz.dropzone.growth.effect;

public record LevelScale(int after, int cap) {
    public int levelsPast(int combatLevel) {
        return Math.max(0, Math.min(combatLevel, this.cap) - this.after);
    }
}
