package com.dorosz.dropzone.growth.state;

public record CombatXpAward(int xpBefore, int xpAfter, int levelBefore, int levelAfter, int tiersUnlocked) {
    public int xpGained() {
        return this.xpAfter - this.xpBefore;
    }

    public boolean unlockedAnyTier() {
        return this.tiersUnlocked > 0;
    }
}
