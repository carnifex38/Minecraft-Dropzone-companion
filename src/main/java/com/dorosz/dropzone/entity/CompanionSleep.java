package com.dorosz.dropzone.entity;

import java.util.stream.Collectors;

import javax.annotation.Nullable;

import com.dorosz.dropzone.Dropzone;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.level.Level;

public final class CompanionSleep {
    public enum WakeCause {
        NOT_BEDTIME(false),
        BED_REST_OVER(false),
        NOT_IN_BED(true),
        TRAVEL(false),
        PREEMPTED(true),
        MONSTER_IN_VIEW(false),
        UNKNOWN(true);

        private final boolean waitsLongerWhenItKeepsCuttingSleepShort;

        WakeCause(boolean waitsLongerWhenItKeepsCuttingSleepShort) {
            this.waitsLongerWhenItKeepsCuttingSleepShort = waitsLongerWhenItKeepsCuttingSleepShort;
        }
    }

    public static final int NIGHT_START_TICK = 13000;
    public static final int DAY_LENGTH_TICKS = 24000;
    public static final int WAKE_COOLDOWN_TICKS = 100;
    public static final int CALM_BEFORE_BED_TICKS = 200;
    public static final int FIRST_GIVE_UP_COOLDOWN_TICKS = 100;
    public static final int LONGEST_GIVE_UP_COOLDOWN_TICKS = 1600;
    public static final int GIVE_UP_STREAK_FORGOTTEN_AFTER_TICKS = 2400;
    public static final int SHORT_SLEEP_TICKS = 600;
    public static final int GIVE_UP_STREAK_WORTH_A_LOG_LINE = 3;

    private static final long NOT_LYING = -1L;
    private static final int CALLER_FRAMES_IN_LOG = 5;

    private final CompanionEntity companion;
    private long layDownTick = NOT_LYING;
    private boolean layingDownForARest;
    private WakeCause lastWakeCause = WakeCause.UNKNOWN;
    private long restUntilTick;
    private long lastGiveUpTick;
    private int giveUpStreak;
    private WakeCause expectedWake = WakeCause.UNKNOWN;
    @Nullable
    private BlockPos claimedBed;
    private boolean insideTickListeners;
    private int damageDepth;
    private int refusedWakes;

    public CompanionSleep(CompanionEntity companion) {
        this.companion = companion;
    }

    public void tickListenersStarted() {
        this.insideTickListeners = true;
    }

    public void tickListenersFinished() {
        this.insideTickListeners = false;
    }

    public void damageStarted() {
        this.damageDepth++;
    }

    public void damageFinished() {
        this.damageDepth = Math.max(0, this.damageDepth - 1);
    }

    public int refusedWakeCount() {
        return this.refusedWakes;
    }

    public boolean refusesThisWake() {
        boolean askedByTickListener = this.insideTickListeners
                && this.expectedWake == WakeCause.UNKNOWN
                && this.damageDepth == 0
                && !this.companion.isDeadOrDying();
        if (!askedByTickListener) {
            return false;
        }
        this.refusedWakes++;
        if (this.refusedWakes == 1 && this.companion.level().isClientSide()) {
            Dropzone.LOGGER.info("[dropzone-sleep] this client kept companion {} at {} lying down: a tick-event listener tried to stand her up here and it was refused, "
                    + "so she is not drawn standing on her bed while the server has her asleep; later attempts are counted, not logged; caller {}",
                    this.companion.getUUID(), this.companion.blockPosition(), callerSummary());
        } else if (this.refusedWakes == 1) {
            Dropzone.LOGGER.info("[dropzone-sleep] companion {} at {} kept sleeping: a tick-event listener tried to wake her {} after she lay down and it was refused; "
                    + "later attempts in this sleep are counted, not logged; caller {}",
                    this.companion.getUUID(), this.companion.blockPosition(), this.timeSinceLayingDown(), callerSummary());
        }
        return true;
    }

    @Nullable
    public BlockPos claimedBed() {
        return this.claimedBed;
    }

    public void claimBed(BlockPos bed) {
        this.claimedBed = bed;
    }

    public void releaseClaimedBed() {
        this.claimedBed = null;
    }

    public static boolean isBedtime(CompanionEntity companion) {
        return companion.getMode() == CompanionMode.HOME && isNight(companion.level());
    }

    public static boolean wantsToBeInBed(CompanionEntity companion) {
        return isBedtime(companion) || (companion.getMode() == CompanionMode.HOME && companion.bedRest().isRequested());
    }

    public WakeCause lastWakeCause() {
        return this.lastWakeCause;
    }

    public WakeCause causeOfNoLongerWantingBed() {
        return this.layingDownForARest ? WakeCause.BED_REST_OVER : WakeCause.NOT_BEDTIME;
    }

    public static long giveUpCooldownTicks(int streak) {
        int doublings = Math.max(0, Math.min(streak - 1, 30));
        return Math.min((long) FIRST_GIVE_UP_COOLDOWN_TICKS << doublings, LONGEST_GIVE_UP_COOLDOWN_TICKS);
    }

    public boolean mayGoToBed(long now) {
        return now >= this.restUntilTick;
    }

    public int giveUpStreak() {
        return this.giveUpStreak;
    }

    public void noteMonsterInView(long now) {
        this.restUntilTick = Math.max(this.restUntilTick, now + CALM_BEFORE_BED_TICKS);
    }

    public int giveUp(long now) {
        boolean followsAnother = this.giveUpStreak > 0 && now - this.lastGiveUpTick <= GIVE_UP_STREAK_FORGOTTEN_AFTER_TICKS;
        this.giveUpStreak = followsAnother ? this.giveUpStreak + 1 : 1;
        this.lastGiveUpTick = now;
        this.restUntilTick = Math.max(this.restUntilTick, now + giveUpCooldownTicks(this.giveUpStreak));
        return this.giveUpStreak;
    }

    public void expectWake(WakeCause cause) {
        this.expectedWake = cause;
    }

    public void onLaidDown(long now) {
        this.layDownTick = now;
        this.layingDownForARest = !isBedtime(this.companion);
        this.refusedWakes = 0;
    }

    public void onWoke(long now) {
        WakeCause cause = this.expectedWake;
        this.lastWakeCause = cause;
        this.expectedWake = WakeCause.UNKNOWN;
        long layingTicks = this.layDownTick == NOT_LYING ? Long.MAX_VALUE : now - this.layDownTick;
        this.layDownTick = NOT_LYING;
        this.layingDownForARest = false;
        this.companion.bedRest().onWoke();
        if (this.refusedWakes > 0) {
            this.companion.debugCombatLog("companion sleep: refused {} wake attempts from tick-event listeners before this wake", this.refusedWakes);
            this.refusedWakes = 0;
        }
        if (cause != WakeCause.TRAVEL) {
            this.restUntilTick = Math.max(this.restUntilTick, now + WAKE_COOLDOWN_TICKS);
        }
        String caller = cause == WakeCause.UNKNOWN ? callerSummary() : "";
        if (cause == WakeCause.UNKNOWN) {
            this.companion.debugCombatLog("companion sleep: woken by something unexpected after lying {} ticks, called from {}", layingTicks, caller);
        } else {
            this.companion.debugCombatLog("companion sleep: woke ({}) after lying {} ticks", cause, layingTicks);
        }
        if (layingTicks < SHORT_SLEEP_TICKS && cause.waitsLongerWhenItKeepsCuttingSleepShort && this.giveUp(now) == GIVE_UP_STREAK_WORTH_A_LOG_LINE) {
            String latestWake = cause == WakeCause.UNKNOWN ? "came from " + caller : "was " + cause + " while these goals ran: " + runningGoalSummary();
            Dropzone.LOGGER.warn("[dropzone-sleep] companion {} at {} has been woken {} times in a row within {} ticks of lying down, so she now waits longer after each; latest wake {}",
                    this.companion.getUUID(), this.companion.blockPosition(), this.giveUpStreak, SHORT_SLEEP_TICKS, latestWake);
        }
    }

    private String timeSinceLayingDown() {
        if (this.layDownTick == NOT_LYING) {
            return "an unknown time";
        }
        long ticks = this.companion.level().getGameTime() - this.layDownTick;
        return ticks + (ticks == 1L ? " tick" : " ticks");
    }

    private String runningGoalSummary() {
        return this.companion.goalSelector.getAvailableGoals().stream()
                .filter(WrappedGoal::isRunning)
                .map(wrapped -> wrapped.getGoal().getClass().getSimpleName() + "@" + wrapped.getPriority())
                .collect(Collectors.joining(", ", "[", "]"));
    }

    public static boolean isNight(Level level) {
        return isNightAt(level.getDayTime());
    }

    public static boolean isNightAt(long dayTime) {
        return dayTime % DAY_LENGTH_TICKS >= NIGHT_START_TICK;
    }

    private static String callerSummary() {
        String ownName = CompanionSleep.class.getName();
        String entityName = CompanionEntity.class.getName();
        return StackWalker.getInstance().walk(frames -> frames
                .filter(frame -> !frame.getClassName().equals(ownName))
                .filter(frame -> !(frame.getClassName().equals(entityName) && frame.getMethodName().equals("stopSleeping")))
                .limit(CALLER_FRAMES_IN_LOG)
                .map(frame -> frame.getClassName().substring(frame.getClassName().lastIndexOf('.') + 1) + "." + frame.getMethodName())
                .collect(Collectors.joining(" <- ")));
    }
}
