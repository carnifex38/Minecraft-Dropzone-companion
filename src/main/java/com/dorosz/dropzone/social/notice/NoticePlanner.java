package com.dorosz.dropzone.social.notice;

import java.util.function.DoubleSupplier;

import com.dorosz.dropzone.entity.Attentiveness;
import com.dorosz.dropzone.social.RelationshipTier;

public final class NoticePlanner {
    public static final String RETURN_BRIEF_KEY = "notice.return.brief";
    public static final String RETURN_LONG_KEY = "notice.return.long";
    public static final String MORNING_KEY = "notice.morning";
    public static final String BEDTIME_KEY = "notice.bedtime";

    public static final long MINIMUM_ABSENCE_TICKS = 2400L;
    public static final long LONG_ABSENCE_TICKS = 24000L;
    public static final int LATE_BEDTIME_TICKS = 2000;
    public static final long TICKS_PER_DAY = 24000L;
    public static final long DAYTIME_END_TICKS = 12000L;

    private static final double GLANCE_SCORE = 0.30D;
    private static final double BUBBLE_SCORE = 0.55D;
    private static final double CHAT_SCORE = 1.00D;
    private static final double NOISE_FLOOR = 0.6D;
    private static final double NOISE_SPAN = 0.8D;
    private static final double FATIGUE_PER_LINE = 0.5D;
    private static final double RESERVED_LONG_RETURN_FACTOR = 0.5D;
    private static final double BRIEF_RETURN_BASE = 0.34D;
    private static final double LONG_RETURN_BASE = 0.90D;
    private static final double LONG_RETURN_PER_EXTRA_DAY = 0.12D;
    private static final long LONG_RETURN_MAX_EXTRA_DAYS = 5L;
    private static final double MUCH_LONGER_ABSENCE_RATIO = 2.0D;
    private static final double MUCH_SHORTER_ABSENCE_RATIO = 0.5D;
    private static final double MUCH_LONGER_ABSENCE_FACTOR = 1.5D;
    private static final double MUCH_SHORTER_ABSENCE_FACTOR = 1.25D;
    private static final double ROUTINE_ABSENCE_FACTOR = 0.75D;
    private static final double MORNING_BASE = 0.20D;
    private static final double MORNING_PITY_PER_DAY = 0.10D;
    private static final long MORNING_PITY_GRACE_DAYS = 1L;
    private static final double BEDTIME_BASE = 0.20D;
    private static final double BEDTIME_PITY_PER_DAY = 0.06D;
    private static final long BEDTIME_PITY_GRACE_DAYS = 2L;
    private static final double LATE_BEDTIME_FACTOR = 1.6D;
    private static final double EARLY_BEDTIME_FACTOR = 0.8D;

    private NoticePlanner() {}

    public static NoticePlan plan(NoticeSituation situation, DoubleSupplier random) {
        NoticePlan plan = switch (situation.moment()) {
            case RETURN -> planReturn(situation, random);
            case MORNING -> planMorning(situation, random);
            case BEDTIME -> planBedtime(situation, random);
        };
        if (plan.level().isSpoken() && situation.linesToday() >= dailyLineCap(situation.attentiveness())) {
            return plan.withLevel(NoticeLevel.GLANCE);
        }
        return plan;
    }

    public static boolean isDaytime(long dayTime) {
        return Math.floorMod(dayTime, TICKS_PER_DAY) < DAYTIME_END_TICKS;
    }

    public static long dayIndex(long dayTime) {
        return Math.floorDiv(dayTime, TICKS_PER_DAY);
    }

    public static int dailyLineCap(Attentiveness attentiveness) {
        return switch (attentiveness) {
            case RESERVED -> 1;
            case NORMAL -> 2;
            case ATTENTIVE -> 4;
        };
    }

    private static NoticePlan planReturn(NoticeSituation situation, DoubleSupplier random) {
        long absence = situation.absenceTicks();
        if (absence < MINIMUM_ABSENCE_TICKS) {
            return NoticePlan.SILENT;
        }
        boolean longAbsence = absence >= LONG_ABSENCE_TICKS;
        RelationshipTier minimumTier = longAbsence ? RelationshipTier.ACQUAINTANCE : RelationshipTier.FRIEND;
        if (situation.tier().compareTo(minimumTier) < 0) {
            return NoticePlan.SILENT;
        }
        double attentiveness = longAbsence && situation.attentiveness() == Attentiveness.RESERVED
                ? RESERVED_LONG_RETURN_FACTOR
                : attentivenessFactor(situation.attentiveness());
        if (attentiveness <= 0.0D) {
            return NoticePlan.SILENT;
        }
        long days = absence / LONG_ABSENCE_TICKS;
        double base = longAbsence
                ? LONG_RETURN_BASE + LONG_RETURN_PER_EXTRA_DAY * Math.min(days - 1L, LONG_RETURN_MAX_EXTRA_DAYS)
                : BRIEF_RETURN_BASE;
        double score = base
                * tierFactor(situation.tier())
                * attentiveness
                * absenceNovelty(absence, situation.usualAbsenceTicks())
                * fatigue(situation.linesToday())
                * noise(random);
        NoticeLevel ceiling = longAbsence ? NoticeLevel.BUBBLE_AND_CHAT : NoticeLevel.BUBBLE;
        NoticeLevel level = levelFor(score).cappedAt(ceiling);
        return new NoticePlan(
                level,
                longAbsence ? RETURN_LONG_KEY : RETURN_BRIEF_KEY,
                longAbsence ? NoticeDurations.describeDays(days) : ""
        );
    }

    private static NoticePlan planMorning(NoticeSituation situation, DoubleSupplier random) {
        if (situation.tier().compareTo(RelationshipTier.FRIEND) < 0) {
            return NoticePlan.SILENT;
        }
        double attentiveness = attentivenessFactor(situation.attentiveness());
        if (attentiveness <= 0.0D) {
            return NoticePlan.SILENT;
        }
        double pity = MORNING_PITY_PER_DAY * Math.max(0L, situation.daysSinceLastSpoken() - MORNING_PITY_GRACE_DAYS);
        double score = (MORNING_BASE + pity)
                * tierFactor(situation.tier())
                * attentiveness
                * fatigue(situation.linesToday())
                * noise(random);
        return new NoticePlan(levelFor(score).cappedAt(NoticeLevel.BUBBLE), MORNING_KEY, "");
    }

    private static NoticePlan planBedtime(NoticeSituation situation, DoubleSupplier random) {
        if (situation.tier().compareTo(RelationshipTier.FRIEND) < 0) {
            return NoticePlan.SILENT;
        }
        double attentiveness = attentivenessFactor(situation.attentiveness());
        if (attentiveness <= 0.0D) {
            return NoticePlan.SILENT;
        }
        double pity = BEDTIME_PITY_PER_DAY * Math.max(0L, situation.daysSinceLastSpoken() - BEDTIME_PITY_GRACE_DAYS);
        double score = (BEDTIME_BASE + pity)
                * tierFactor(situation.tier())
                * attentiveness
                * bedtimeLatenessFactor(situation.bedtimeLatenessTicks())
                * fatigue(situation.linesToday())
                * noise(random);
        return new NoticePlan(levelFor(score).cappedAt(NoticeLevel.BUBBLE), BEDTIME_KEY, "");
    }

    private static double tierFactor(RelationshipTier tier) {
        return switch (tier) {
            case STRANGER -> 0.0D;
            case ACQUAINTANCE -> 0.4D;
            case FRIEND -> 0.6D;
            case CLOSE -> 1.0D;
            case BONDED -> 1.3D;
        };
    }

    private static double attentivenessFactor(Attentiveness attentiveness) {
        return switch (attentiveness) {
            case RESERVED -> 0.0D;
            case NORMAL -> 0.7D;
            case ATTENTIVE -> 1.5D;
        };
    }

    private static double absenceNovelty(long absenceTicks, long usualAbsenceTicks) {
        if (usualAbsenceTicks <= 0L) {
            return 1.0D;
        }
        double ratio = (double) absenceTicks / (double) usualAbsenceTicks;
        if (ratio >= MUCH_LONGER_ABSENCE_RATIO) {
            return MUCH_LONGER_ABSENCE_FACTOR;
        }
        if (ratio <= MUCH_SHORTER_ABSENCE_RATIO) {
            return MUCH_SHORTER_ABSENCE_FACTOR;
        }
        return ROUTINE_ABSENCE_FACTOR;
    }

    private static double bedtimeLatenessFactor(int latenessTicks) {
        if (latenessTicks >= LATE_BEDTIME_TICKS) {
            return LATE_BEDTIME_FACTOR;
        }
        if (latenessTicks <= -LATE_BEDTIME_TICKS) {
            return EARLY_BEDTIME_FACTOR;
        }
        return 1.0D;
    }

    private static double fatigue(int linesToday) {
        return 1.0D / (1.0D + FATIGUE_PER_LINE * linesToday);
    }

    private static double noise(DoubleSupplier random) {
        return NOISE_FLOOR + NOISE_SPAN * random.getAsDouble();
    }

    private static NoticeLevel levelFor(double score) {
        if (score >= CHAT_SCORE) {
            return NoticeLevel.BUBBLE_AND_CHAT;
        }
        if (score >= BUBBLE_SCORE) {
            return NoticeLevel.BUBBLE;
        }
        if (score >= GLANCE_SCORE) {
            return NoticeLevel.GLANCE;
        }
        return NoticeLevel.SILENT;
    }
}
