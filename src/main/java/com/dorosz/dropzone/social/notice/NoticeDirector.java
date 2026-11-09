package com.dorosz.dropzone.social.notice;

import java.util.function.DoubleSupplier;

import com.dorosz.dropzone.entity.Attentiveness;
import com.dorosz.dropzone.social.RelationshipTier;

public final class NoticeDirector {
    public static final long RETURN_COOLDOWN_TICKS = 12000L;

    private NoticeDirector() {}

    public static NoticePlan decideReturn(
            NoticeLedger ledger, RelationshipTier tier, Attentiveness attentiveness,
            long absenceTicks, long now, long day, DoubleSupplier random
    ) {
        if (absenceTicks < NoticePlanner.MINIMUM_ABSENCE_TICKS) {
            return NoticePlan.SILENT;
        }
        long usualAbsence = ledger.usualAbsenceTicks();
        ledger.recordAbsence(absenceTicks);
        if (ledger.ticksSinceFired(NoticeMoment.RETURN, now) < RETURN_COOLDOWN_TICKS) {
            return NoticePlan.SILENT;
        }
        return NoticePlanner.plan(
                NoticeSituation.returning(tier, attentiveness, absenceTicks, usualAbsence, ledger.linesOn(day)), random);
    }

    public static NoticePlan decideMorning(
            NoticeLedger ledger, RelationshipTier tier, Attentiveness attentiveness, long day, DoubleSupplier random
    ) {
        if (ledger.wasEvaluatedOn(NoticeMoment.MORNING, day)) {
            return NoticePlan.SILENT;
        }
        ledger.markEvaluated(NoticeMoment.MORNING, day);
        return NoticePlanner.plan(
                NoticeSituation.morning(
                        tier, attentiveness, ledger.daysSinceLastSpoken(NoticeMoment.MORNING, day), ledger.linesOn(day)),
                random);
    }

    public static NoticePlan decideBedtime(
            NoticeLedger ledger, RelationshipTier tier, Attentiveness attentiveness,
            long bedtimeTicks, long day, DoubleSupplier random
    ) {
        if (ledger.wasEvaluatedOn(NoticeMoment.BEDTIME, day)) {
            return NoticePlan.SILENT;
        }
        int lateness = ledger.bedtimeLatenessTicks(bedtimeTicks);
        ledger.recordBedtime(bedtimeTicks);
        ledger.markEvaluated(NoticeMoment.BEDTIME, day);
        return NoticePlanner.plan(
                NoticeSituation.bedtime(
                        tier, attentiveness, lateness, ledger.daysSinceLastSpoken(NoticeMoment.BEDTIME, day), ledger.linesOn(day)),
                random);
    }

    public static void commit(NoticeLedger ledger, NoticeMoment moment, NoticeLevel delivered, long day, long now) {
        if (delivered.isSpoken()) {
            ledger.markSpoken(moment, day, now);
        } else if (delivered == NoticeLevel.GLANCE) {
            ledger.markGlanced(moment, now);
        }
    }
}
