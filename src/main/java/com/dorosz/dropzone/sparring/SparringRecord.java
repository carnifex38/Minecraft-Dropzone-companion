package com.dorosz.dropzone.sparring;

public record SparringRecord(int wins, int losses, int draws, int streak, int bestStreak) {
    public static final SparringRecord EMPTY = new SparringRecord(0, 0, 0, 0, 0);
    private static final String SEPARATOR = ",";
    private static final int FIELDS = 5;

    public SparringRecord {
        wins = Math.max(0, wins);
        losses = Math.max(0, losses);
        draws = Math.max(0, draws);
        streak = Math.max(0, Math.min(streak, wins));
        bestStreak = Math.max(streak, Math.min(bestStreak, wins));
    }

    public SparringRecord afterAWin() {
        return new SparringRecord(this.wins + 1, this.losses, this.draws, this.streak + 1, Math.max(this.bestStreak, this.streak + 1));
    }

    public SparringRecord afterALoss() {
        return new SparringRecord(this.wins, this.losses + 1, this.draws, 0, this.bestStreak);
    }

    public SparringRecord afterADraw() {
        return new SparringRecord(this.wins, this.losses, this.draws + 1, this.streak, this.bestStreak);
    }

    public int matches() {
        return this.wins + this.losses + this.draws;
    }

    public boolean isEmpty() {
        return this.matches() == 0;
    }

    public String encoded() {
        return this.isEmpty() ? "" : String.join(SEPARATOR, Integer.toString(this.wins), Integer.toString(this.losses),
                Integer.toString(this.draws), Integer.toString(this.streak), Integer.toString(this.bestStreak));
    }

    public static SparringRecord decoded(String encoded) {
        String[] parts = encoded.split(SEPARATOR, -1);
        if (parts.length != FIELDS) {
            return EMPTY;
        }
        try {
            return new SparringRecord(Integer.parseInt(parts[0]), Integer.parseInt(parts[1]), Integer.parseInt(parts[2]),
                    Integer.parseInt(parts[3]), Integer.parseInt(parts[4]));
        } catch (NumberFormatException malformed) {
            return EMPTY;
        }
    }
}
