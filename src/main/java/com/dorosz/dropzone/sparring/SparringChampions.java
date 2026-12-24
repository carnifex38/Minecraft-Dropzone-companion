package com.dorosz.dropzone.sparring;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public final class SparringChampions {
    public static final int MOST_FIGHTERS_REMEMBERED = 32;

    public record Tally(UUID companionId, String companionName, int wins) {}

    private final List<Tally> tallies = new ArrayList<>();
    private UUID championId;

    public Optional<Tally> champion() {
        return this.championId == null ? Optional.empty() : this.tallyOf(this.championId);
    }

    public List<Tally> tallies() {
        return List.copyOf(this.tallies);
    }

    public boolean recordAWin(UUID companionId, String companionName) {
        int wins = this.tallyOf(companionId).map(Tally::wins).orElse(0) + 1;
        this.tallies.removeIf(tally -> tally.companionId().equals(companionId));
        this.tallies.add(new Tally(companionId, companionName, wins));
        boolean takesTheTitle = !companionId.equals(this.championId)
                && wins > this.champion().map(Tally::wins).orElse(0);
        if (takesTheTitle) {
            this.championId = companionId;
        }
        this.forgetTheLeastSuccessful();
        return takesTheTitle;
    }

    public void restore(List<Tally> saved, UUID savedChampion) {
        this.tallies.clear();
        this.championId = null;
        for (Tally tally : saved) {
            if (tally.wins() > 0 && this.tallyOf(tally.companionId()).isEmpty()) {
                this.tallies.add(tally);
            }
        }
        if (savedChampion != null && this.tallyOf(savedChampion).isPresent()) {
            this.championId = savedChampion;
        }
        this.forgetTheLeastSuccessful();
    }

    private Optional<Tally> tallyOf(UUID companionId) {
        return this.tallies.stream().filter(tally -> tally.companionId().equals(companionId)).findFirst();
    }

    private void forgetTheLeastSuccessful() {
        while (this.tallies.size() > MOST_FIGHTERS_REMEMBERED) {
            this.tallies.stream()
                    .filter(tally -> !tally.companionId().equals(this.championId))
                    .min(Comparator.comparingInt(Tally::wins))
                    .ifPresent(this.tallies::remove);
        }
    }
}
