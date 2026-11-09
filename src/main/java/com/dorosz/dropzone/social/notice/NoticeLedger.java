package com.dorosz.dropzone.social.notice;

import java.util.Arrays;

public final class NoticeLedger {
    public static final long UNKNOWN = -1L;

    private static final int MOMENT_COUNT = NoticeMoment.values().length;
    private static final int SCALAR_FIELDS = 5;
    private static final int SERIALIZED_LENGTH = SCALAR_FIELDS + MOMENT_COUNT * 4;
    private static final long NEW_SAMPLE_WEIGHT_PERCENT = 30L;
    private static final long MAX_LINES_PER_DAY = 1000L;

    private long lastPresentTick = UNKNOWN;
    private long usualAbsenceTicks;
    private long usualBedtimeTicks = UNKNOWN;
    private long linesDay = UNKNOWN;
    private long linesToday;
    private final long[] firstEvaluatedDay = unknownPerMoment();
    private final long[] evaluatedDay = unknownPerMoment();
    private final long[] spokenDay = unknownPerMoment();
    private final long[] firedTick = unknownPerMoment();

    public long lastPresentTick() {
        return this.lastPresentTick;
    }

    public void markPresent(long now) {
        this.lastPresentTick = now;
    }

    public long usualAbsenceTicks() {
        return this.usualAbsenceTicks;
    }

    public void recordAbsence(long absenceTicks) {
        this.usualAbsenceTicks = this.usualAbsenceTicks <= 0L ? absenceTicks : blend(this.usualAbsenceTicks, absenceTicks);
    }

    public int bedtimeLatenessTicks(long bedtimeTicks) {
        return this.usualBedtimeTicks == UNKNOWN ? 0 : (int) (bedtimeTicks - this.usualBedtimeTicks);
    }

    public void recordBedtime(long bedtimeTicks) {
        this.usualBedtimeTicks = this.usualBedtimeTicks == UNKNOWN ? bedtimeTicks : blend(this.usualBedtimeTicks, bedtimeTicks);
    }

    public boolean wasEvaluatedOn(NoticeMoment moment, long day) {
        return this.evaluatedDay[moment.ordinal()] == day;
    }

    public void markEvaluated(NoticeMoment moment, long day) {
        this.evaluatedDay[moment.ordinal()] = day;
        if (this.firstEvaluatedDay[moment.ordinal()] == UNKNOWN) {
            this.firstEvaluatedDay[moment.ordinal()] = day;
        }
    }

    public long daysSinceLastSpoken(NoticeMoment moment, long today) {
        long anchor = this.spokenDay[moment.ordinal()] != UNKNOWN
                ? this.spokenDay[moment.ordinal()]
                : this.firstEvaluatedDay[moment.ordinal()];
        return anchor == UNKNOWN ? 0L : Math.max(0L, today - anchor);
    }

    public long ticksSinceFired(NoticeMoment moment, long now) {
        long fired = this.firedTick[moment.ordinal()];
        return fired == UNKNOWN || fired > now ? Long.MAX_VALUE : now - fired;
    }

    public int linesOn(long day) {
        return this.linesDay == day ? (int) this.linesToday : 0;
    }

    public void markSpoken(NoticeMoment moment, long day, long now) {
        this.spokenDay[moment.ordinal()] = day;
        this.firedTick[moment.ordinal()] = now;
        if (this.linesDay != day) {
            this.linesDay = day;
            this.linesToday = 0L;
        }
        this.linesToday = Math.min(this.linesToday + 1L, MAX_LINES_PER_DAY);
    }

    public void markGlanced(NoticeMoment moment, long now) {
        this.firedTick[moment.ordinal()] = now;
    }

    public void reset() {
        this.lastPresentTick = UNKNOWN;
        this.usualAbsenceTicks = 0L;
        this.usualBedtimeTicks = UNKNOWN;
        this.linesDay = UNKNOWN;
        this.linesToday = 0L;
        Arrays.fill(this.firstEvaluatedDay, UNKNOWN);
        Arrays.fill(this.evaluatedDay, UNKNOWN);
        Arrays.fill(this.spokenDay, UNKNOWN);
        Arrays.fill(this.firedTick, UNKNOWN);
    }

    public long[] toArray() {
        long[] values = new long[SERIALIZED_LENGTH];
        values[0] = this.lastPresentTick;
        values[1] = this.usualAbsenceTicks;
        values[2] = this.usualBedtimeTicks;
        values[3] = this.linesDay;
        values[4] = this.linesToday;
        System.arraycopy(this.firstEvaluatedDay, 0, values, SCALAR_FIELDS, MOMENT_COUNT);
        System.arraycopy(this.evaluatedDay, 0, values, SCALAR_FIELDS + MOMENT_COUNT, MOMENT_COUNT);
        System.arraycopy(this.spokenDay, 0, values, SCALAR_FIELDS + 2 * MOMENT_COUNT, MOMENT_COUNT);
        System.arraycopy(this.firedTick, 0, values, SCALAR_FIELDS + 3 * MOMENT_COUNT, MOMENT_COUNT);
        return values;
    }

    public void restore(long[] values) {
        this.reset();
        if (values.length != SERIALIZED_LENGTH) {
            return;
        }
        this.lastPresentTick = atLeastUnknown(values[0]);
        this.usualAbsenceTicks = Math.max(0L, values[1]);
        this.usualBedtimeTicks = atLeastUnknown(values[2]);
        this.linesDay = atLeastUnknown(values[3]);
        this.linesToday = Math.max(0L, Math.min(values[4], MAX_LINES_PER_DAY));
        for (int i = 0; i < MOMENT_COUNT; i++) {
            this.firstEvaluatedDay[i] = atLeastUnknown(values[SCALAR_FIELDS + i]);
            this.evaluatedDay[i] = atLeastUnknown(values[SCALAR_FIELDS + MOMENT_COUNT + i]);
            this.spokenDay[i] = atLeastUnknown(values[SCALAR_FIELDS + 2 * MOMENT_COUNT + i]);
            this.firedTick[i] = atLeastUnknown(values[SCALAR_FIELDS + 3 * MOMENT_COUNT + i]);
        }
    }

    private static long blend(long usual, long sample) {
        return (usual * (100L - NEW_SAMPLE_WEIGHT_PERCENT) + sample * NEW_SAMPLE_WEIGHT_PERCENT) / 100L;
    }

    private static long atLeastUnknown(long value) {
        return Math.max(UNKNOWN, value);
    }

    private static long[] unknownPerMoment() {
        long[] values = new long[MOMENT_COUNT];
        Arrays.fill(values, UNKNOWN);
        return values;
    }
}
