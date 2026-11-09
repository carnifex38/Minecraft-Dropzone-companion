package com.dorosz.dropzone.social.notice;

import com.dorosz.dropzone.entity.Attentiveness;
import com.dorosz.dropzone.social.RelationshipTier;

public record NoticeSituation(
        NoticeMoment moment,
        RelationshipTier tier,
        Attentiveness attentiveness,
        long absenceTicks,
        long usualAbsenceTicks,
        int bedtimeLatenessTicks,
        long daysSinceLastSpoken,
        int linesToday
) {
    public static NoticeSituation returning(
            RelationshipTier tier, Attentiveness attentiveness, long absenceTicks, long usualAbsenceTicks, int linesToday
    ) {
        return new NoticeSituation(NoticeMoment.RETURN, tier, attentiveness, absenceTicks, usualAbsenceTicks, 0, 0L, linesToday);
    }

    public static NoticeSituation morning(
            RelationshipTier tier, Attentiveness attentiveness, long daysSinceLastSpoken, int linesToday
    ) {
        return new NoticeSituation(NoticeMoment.MORNING, tier, attentiveness, 0L, 0L, 0, daysSinceLastSpoken, linesToday);
    }

    public static NoticeSituation bedtime(
            RelationshipTier tier, Attentiveness attentiveness, int bedtimeLatenessTicks, long daysSinceLastSpoken, int linesToday
    ) {
        return new NoticeSituation(NoticeMoment.BEDTIME, tier, attentiveness, 0L, 0L, bedtimeLatenessTicks, daysSinceLastSpoken, linesToday);
    }
}
