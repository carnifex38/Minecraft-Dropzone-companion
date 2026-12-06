package com.dorosz.dropzone.entity;

import java.util.stream.Collectors;

import com.dorosz.dropzone.Dropzone;

import net.minecraft.world.level.Level;

public final class CompanionSleep {
    public enum WakeCause {
        NOT_BEDTIME,
        NOT_IN_BED,
        TRAVEL,
        PREEMPTED,
        MONSTER_IN_VIEW,
        UNKNOWN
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
    private long restUntilTick;
    private long lastGiveUpTick;
    private int giveUpStreak;
    private WakeCause expectedWake = WakeCause.UNKNOWN;

    public CompanionSleep(CompanionEntity companion) {
        this.companion = companion;
    }

    public static boolean isBedtime(CompanionEntity companion) {
        return companion.getMode() == CompanionMode.HOME && isNight(companion.level());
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
    }

    public void onWoke(long now) {
        WakeCause cause = this.expectedWake;
        this.expectedWake = WakeCause.UNKNOWN;
        long layingTicks = this.layDownTick == NOT_LYING ? Long.MAX_VALUE : now - this.layDownTick;
        this.layDownTick = NOT_LYING;
        this.restUntilTick = Math.max(this.restUntilTick, now + WAKE_COOLDOWN_TICKS);
        if (cause != WakeCause.UNKNOWN) {
            this.companion.debugCombatLog("companion sleep: woke ({}) after lying {} ticks", cause, layingTicks);
            return;
        }
        String caller = callerSummary();
        this.companion.debugCombatLog("companion sleep: woken by something unexpected after lying {} ticks, called from {}", layingTicks, caller);
        if (layingTicks < SHORT_SLEEP_TICKS && this.giveUp(now) == GIVE_UP_STREAK_WORTH_A_LOG_LINE) {
            Dropzone.LOGGER.warn("[dropzone-sleep] companion {} at {} has been woken {} times in a row within {} ticks of lying down, so she now waits longer after each; latest wake came from {}",
                    this.companion.getUUID(), this.companion.blockPosition(), this.giveUpStreak, SHORT_SLEEP_TICKS, caller);
        }
    }

    private static boolean isNight(Level level) {
        return level.getDayTime() % DAY_LENGTH_TICKS >= NIGHT_START_TICK;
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
