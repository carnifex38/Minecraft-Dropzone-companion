package com.dorosz.dropzone.profiling;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public final class AiProfiler {
    public static final int REPORT_INTERVAL_TICKS = 200;
    public static final String GOAL_PREFIX = "goal:";
    public static final String PATHFIND_PREFIX = "pathfind:";
    public static final String SCAN_PREFIX = "scan:";
    public static final String SKIPPED_PREFIX = "skipped:";
    public static final String PROBE_LABEL = "probe ";
    public static final String DEGRADED_LABEL = "degraded ";

    private static final int TOP_ENTRIES = 8;
    private static final String OWN_PACKAGE = "com.dorosz.dropzone.";
    private static final String[] INFRASTRUCTURE_PREFIXES = {
            "com.dorosz.dropzone.profiling.",
            "com.dorosz.dropzone.ai.pathfinding.",
            "com.dorosz.dropzone.ai.combat.CompanionThreatSensor",
    };
    private static final Set<String> INFRASTRUCTURE_LABELS = Set.of(
            "CompanionEntity.probePath",
            "CompanionEntity.isWorkTargetReachable"
    );

    private static final Map<String, Bucket> BUCKETS = new ConcurrentHashMap<>();
    private static volatile boolean enabled;
    private static int depth;
    private static long tickNanos;
    private static int tickPathfinds;
    private static long worstTickNanos;
    private static long worstTick;
    private static int worstTickPathfinds;
    private static long windowNanos;
    private static int windowTicks;
    private static int windowPathfinds;
    private static int windowMaxPathfindsInOneTick;

    private AiProfiler() {}

    private static final class Bucket {
        private long totalNanos;
        private long calls;
        private long maxNanos;
        private long units;
    }

    public static boolean isEnabled() {
        return enabled;
    }

    public static long callCount(String bucket) {
        Bucket entry = BUCKETS.get(bucket);
        return entry == null ? 0L : entry.calls;
    }

    public static boolean toggle() {
        setEnabled(!enabled);
        return enabled;
    }

    public static void setEnabled(boolean value) {
        enabled = value;
        reset();
    }

    public static void reset() {
        BUCKETS.clear();
        depth = 0;
        tickNanos = 0L;
        tickPathfinds = 0;
        resetWindow();
    }

    private static void resetWindow() {
        worstTickNanos = 0L;
        worstTick = 0L;
        worstTickPathfinds = 0;
        windowNanos = 0L;
        windowTicks = 0;
        windowPathfinds = 0;
        windowMaxPathfindsInOneTick = 0;
    }

    public static long start() {
        if (!enabled) {
            return 0L;
        }
        depth++;
        return System.nanoTime();
    }

    public static void record(String bucket, long startNanos) {
        record(bucket, startNanos, 0L);
    }

    public static void record(String bucket, long startNanos, long units) {
        if (startNanos == 0L) {
            return;
        }
        depth = Math.max(0, depth - 1);
        if (!enabled) {
            return;
        }
        long elapsed = System.nanoTime() - startNanos;
        Bucket entry = BUCKETS.computeIfAbsent(bucket, ignored -> new Bucket());
        entry.totalNanos += elapsed;
        entry.calls++;
        entry.units += units;
        if (elapsed > entry.maxNanos) {
            entry.maxNanos = elapsed;
        }
        if (depth == 0) {
            tickNanos += elapsed;
        }
        if (bucket.startsWith(PATHFIND_PREFIX)) {
            tickPathfinds++;
        }
    }

    public static Optional<String> endTick(long tick) {
        if (!enabled) {
            return Optional.empty();
        }
        windowNanos += tickNanos;
        windowTicks++;
        windowPathfinds += tickPathfinds;
        windowMaxPathfindsInOneTick = Math.max(windowMaxPathfindsInOneTick, tickPathfinds);
        if (tickNanos > worstTickNanos) {
            worstTickNanos = tickNanos;
            worstTick = tick;
            worstTickPathfinds = tickPathfinds;
        }
        tickNanos = 0L;
        tickPathfinds = 0;
        if (windowTicks < REPORT_INTERVAL_TICKS) {
            return Optional.empty();
        }
        String report = buildReport();
        BUCKETS.clear();
        resetWindow();
        return Optional.of(report);
    }

    public static String callerLabel() {
        return StackWalker.getInstance()
                .walk(frames -> frames
                        .filter(frame -> isAttributableClass(frame.getClassName()))
                        .map(frame -> simpleName(frame.getClassName()) + "." + frame.getMethodName())
                        .filter(label -> !INFRASTRUCTURE_LABELS.contains(label))
                        .findFirst())
                .orElse("unknown");
    }

    private static boolean isAttributableClass(String className) {
        if (!className.startsWith(OWN_PACKAGE)) {
            return false;
        }
        for (String prefix : INFRASTRUCTURE_PREFIXES) {
            if (className.startsWith(prefix)) {
                return false;
            }
        }
        return true;
    }

    private static String simpleName(String className) {
        int lastDot = className.lastIndexOf('.');
        String simple = lastDot >= 0 ? className.substring(lastDot + 1) : className;
        int dollar = simple.indexOf('$');
        return dollar >= 0 ? simple.substring(0, dollar) : simple;
    }

    private static String buildReport() {
        StringBuilder report = new StringBuilder();
        report.append(String.format(Locale.ROOT,
                "[dropzone-profile] last %d ticks: companion AI %s total, avg %s/tick, worst tick %s at tick %d (%d pathfinds); pathfinds %d total, max %d in one tick, %d probes, %d degraded by the tick budget",
                windowTicks, millis(windowNanos), millis(windowNanos / Math.max(1, windowTicks)),
                millis(worstTickNanos), worstTick, worstTickPathfinds, windowPathfinds, windowMaxPathfindsInOneTick,
                callsWithPrefix(PATHFIND_PREFIX + PROBE_LABEL), callsWithPrefix(PATHFIND_PREFIX + DEGRADED_LABEL)));
        appendCategory(report, "goals", GOAL_PREFIX, false);
        appendCategory(report, "pathfinds", PATHFIND_PREFIX, true);
        appendCategory(report, "scans", SCAN_PREFIX, false);
        appendCategory(report, "searches skipped by failure memory", SKIPPED_PREFIX, false);
        appendWorstSingleCalls(report);
        return report.toString();
    }

    private static long callsWithPrefix(String prefix) {
        long calls = 0L;
        for (Map.Entry<String, Bucket> entry : BUCKETS.entrySet()) {
            if (entry.getKey().startsWith(prefix)) {
                calls += entry.getValue().calls;
            }
        }
        return calls;
    }

    private static void appendCategory(StringBuilder report, String label, String prefix, boolean showUnits) {
        List<Map.Entry<String, Bucket>> entries = new ArrayList<>();
        for (Map.Entry<String, Bucket> entry : BUCKETS.entrySet()) {
            if (entry.getKey().startsWith(prefix)) {
                entries.add(entry);
            }
        }
        if (entries.isEmpty()) {
            return;
        }
        entries.sort(Comparator.comparingLong((Map.Entry<String, Bucket> entry) -> entry.getValue().totalNanos).reversed());
        report.append("\n[dropzone-profile]   ").append(label).append(" by total time:");
        for (Map.Entry<String, Bucket> entry : entries.subList(0, Math.min(TOP_ENTRIES, entries.size()))) {
            Bucket bucket = entry.getValue();
            report.append("\n[dropzone-profile]     ")
                    .append(entry.getKey().substring(prefix.length()))
                    .append(' ').append(millis(bucket.totalNanos))
                    .append(" over ").append(bucket.calls).append(" calls (avg ")
                    .append(micros(bucket.totalNanos / Math.max(1, bucket.calls)))
                    .append(", max ").append(millis(bucket.maxNanos)).append(')');
            if (showUnits && bucket.units > 0) {
                report.append(", avg ").append(bucket.units / Math.max(1, bucket.calls)).append(" nodes visited");
            }
        }
    }

    private static void appendWorstSingleCalls(StringBuilder report) {
        List<Map.Entry<String, Bucket>> entries = new ArrayList<>(BUCKETS.entrySet());
        entries.sort(Comparator.comparingLong((Map.Entry<String, Bucket> entry) -> entry.getValue().maxNanos).reversed());
        if (entries.isEmpty()) {
            return;
        }
        report.append("\n[dropzone-profile]   worst single calls:");
        for (Map.Entry<String, Bucket> entry : entries.subList(0, Math.min(5, entries.size()))) {
            report.append("\n[dropzone-profile]     ").append(entry.getKey()).append(' ').append(millis(entry.getValue().maxNanos));
        }
    }

    private static String millis(long nanos) {
        return String.format(Locale.ROOT, "%.2fms", nanos / 1_000_000.0D);
    }

    private static String micros(long nanos) {
        return String.format(Locale.ROOT, "%.0fus", nanos / 1_000.0D);
    }
}
