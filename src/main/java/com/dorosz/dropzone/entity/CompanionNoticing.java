package com.dorosz.dropzone.entity;

import java.util.Optional;
import java.util.OptionalLong;
import java.util.function.DoubleSupplier;

import javax.annotation.Nullable;

import com.dorosz.dropzone.social.RelationshipTier;
import com.dorosz.dropzone.social.notice.NoticeDirector;
import com.dorosz.dropzone.social.notice.NoticeFloor;
import com.dorosz.dropzone.social.notice.NoticeLedger;
import com.dorosz.dropzone.social.notice.NoticeLevel;
import com.dorosz.dropzone.social.notice.NoticeMoment;
import com.dorosz.dropzone.social.notice.NoticePlan;
import com.dorosz.dropzone.social.notice.NoticePlanner;
import com.dorosz.dropzone.social.notice.OwnerPresence;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

public final class CompanionNoticing {
    public static final long GLANCE_TICKS = 60L;
    private static final long PENDING_MORNING_TICKS = 600L;

    private final CompanionEntity companion;
    private final NoticeLedger ledger = new NoticeLedger();
    private OwnerPresence presence = new OwnerPresence();
    private long pendingMorningUntilTick = -1L;

    public CompanionNoticing(CompanionEntity companion) {
        this.companion = companion;
    }

    public NoticeLedger ledger() {
        return this.ledger;
    }

    public void reset() {
        this.ledger.reset();
        this.presence = new OwnerPresence();
        this.pendingMorningUntilTick = -1L;
    }

    public void tickPresence() {
        if (!(this.companion.level() instanceof ServerLevel level) || !this.companion.isTame()) {
            return;
        }
        long now = level.getGameTime();
        this.resolvePendingMorning(level, now);
        ServerPlayer owner = this.onlineOwner();
        double distance = owner != null && owner.level() == level
                ? Math.sqrt(owner.distanceToSqr(this.companion))
                : Double.POSITIVE_INFINITY;
        OptionalLong arrival = this.presence.observe(this.ledger, distance, now);
        if (arrival.isPresent() && owner != null) {
            this.onOwnerReturned(arrival.getAsLong(), this.companion.getRandom()::nextDouble);
        }
    }

    public NoticeLevel onOwnerReturned(long absenceTicks, DoubleSupplier random) {
        if (!(this.companion.level() instanceof ServerLevel level)) {
            return NoticeLevel.SILENT;
        }
        ServerPlayer owner = this.onlineOwner();
        if (owner == null || this.companion.getMode() == CompanionMode.FOLLOW) {
            return NoticeLevel.SILENT;
        }
        long now = level.getGameTime();
        if (!this.canNotice()) {
            if (absenceTicks >= NoticePlanner.MINIMUM_ABSENCE_TICKS) {
                this.ledger.recordAbsence(absenceTicks);
            }
            return NoticeLevel.SILENT;
        }
        RelationshipTier tier = this.tierFor(owner);
        long day = dayIndex(level);
        NoticePlan plan = NoticeDirector.decideReturn(this.ledger, tier, this.companion.getAttentiveness(), absenceTicks, now, day, random);
        return this.deliver(owner, tier, NoticeMoment.RETURN, plan, day, now);
    }

    public void onOwnerWokeUp() {
        this.onOwnerWokeUp(this.companion.getRandom()::nextDouble);
    }

    public NoticeLevel onOwnerWokeUp(DoubleSupplier random) {
        if (!(this.companion.level() instanceof ServerLevel level) || !this.companion.isTame() || this.onlineOwner() == null) {
            return NoticeLevel.SILENT;
        }
        long now = level.getGameTime();
        if (this.ledger.wasEvaluatedOn(NoticeMoment.MORNING, dayIndex(level))) {
            return NoticeLevel.SILENT;
        }
        if (this.companion.isSleeping()) {
            this.pendingMorningUntilTick = now + PENDING_MORNING_TICKS;
            return NoticeLevel.SILENT;
        }
        return this.evaluateMorning(level, now, random);
    }

    public void onOwnerWentToBed() {
        this.onOwnerWentToBed(this.companion.getRandom()::nextDouble);
    }

    public NoticeLevel onOwnerWentToBed(DoubleSupplier random) {
        if (!(this.companion.level() instanceof ServerLevel level) || !this.companion.isTame()) {
            return NoticeLevel.SILENT;
        }
        ServerPlayer owner = this.onlineOwner();
        if (owner == null || !this.canNotice()) {
            return NoticeLevel.SILENT;
        }
        long now = level.getGameTime();
        long day = dayIndex(level);
        RelationshipTier tier = this.tierFor(owner);
        NoticePlan plan = NoticeDirector.decideBedtime(
                this.ledger, tier, this.companion.getAttentiveness(), Math.floorMod(level.getDayTime(), NoticePlanner.TICKS_PER_DAY), day, random);
        return this.deliver(owner, tier, NoticeMoment.BEDTIME, plan, day, now);
    }

    private void resolvePendingMorning(ServerLevel level, long now) {
        if (this.pendingMorningUntilTick < 0L) {
            return;
        }
        if (now >= this.pendingMorningUntilTick) {
            this.pendingMorningUntilTick = -1L;
            return;
        }
        if (!this.companion.isSleeping()) {
            this.pendingMorningUntilTick = -1L;
            this.evaluateMorning(level, now, this.companion.getRandom()::nextDouble);
        }
    }

    private NoticeLevel evaluateMorning(ServerLevel level, long now, DoubleSupplier random) {
        ServerPlayer owner = this.onlineOwner();
        if (owner == null || !this.canNotice()) {
            return NoticeLevel.SILENT;
        }
        long day = dayIndex(level);
        RelationshipTier tier = this.tierFor(owner);
        NoticePlan plan = NoticeDirector.decideMorning(this.ledger, tier, this.companion.getAttentiveness(), day, random);
        return this.deliver(owner, tier, NoticeMoment.MORNING, plan, day, now);
    }

    private NoticeLevel deliver(ServerPlayer owner, RelationshipTier tier, NoticeMoment moment, NoticePlan plan, long day, long now) {
        NoticeLevel level = plan.level();
        if (level.isSpoken()) {
            Optional<String> line = this.companion.chooseNoticeLine(tier, plan.triggerKey(), plan.detail());
            if (line.isPresent() && NoticeFloor.tryClaim(owner.getUUID(), now)) {
                this.companion.deliverNoticeLine(line.get(), level == NoticeLevel.BUBBLE_AND_CHAT);
                NoticeDirector.commit(this.ledger, moment, level, day, now);
                return level;
            }
            level = NoticeLevel.GLANCE;
        }
        if (level == NoticeLevel.GLANCE) {
            this.companion.attention().glanceAtOwner(now + GLANCE_TICKS);
        }
        NoticeDirector.commit(this.ledger, moment, level, day, now);
        return level;
    }

    private boolean canNotice() {
        return this.companion.isTame()
                && !this.companion.level().isClientSide()
                && !this.companion.isSleeping()
                && this.companion.getTarget() == null;
    }

    private RelationshipTier tierFor(ServerPlayer owner) {
        return this.companion.getRelationship(owner.getUUID()).tier();
    }

    @Nullable
    private ServerPlayer onlineOwner() {
        return this.companion.getOwner() instanceof ServerPlayer owner ? owner : null;
    }

    private static long dayIndex(ServerLevel level) {
        return NoticePlanner.dayIndex(level.getDayTime());
    }
}
