package com.dorosz.dropzone.profiling;

import java.util.Optional;

import com.dorosz.dropzone.ai.CallerLabelProbe;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AiProfilerTest {
    @AfterEach
    void disable() {
        AiProfiler.setEnabled(false);
    }

    @Test
    void recordsNothingWhileDisabled() {
        AiProfiler.setEnabled(false);
        long started = AiProfiler.start();
        assertEquals(0L, started);
        AiProfiler.record(AiProfiler.GOAL_PREFIX + "Test.canUse", started);
        assertTrue(AiProfiler.endTick(1L).isEmpty());
    }

    @Test
    void reportsOnceEveryReportIntervalAndThenStartsAFreshWindow() {
        AiProfiler.setEnabled(true);
        Optional<String> report = Optional.empty();
        for (int tick = 1; tick <= AiProfiler.REPORT_INTERVAL_TICKS; tick++) {
            long started = AiProfiler.start();
            AiProfiler.record(AiProfiler.GOAL_PREFIX + "Test.tick", started);
            long pathfind = AiProfiler.start();
            AiProfiler.record(AiProfiler.PATHFIND_PREFIX + "Test.moveTo", pathfind, 100L);
            report = AiProfiler.endTick(tick);
            if (tick < AiProfiler.REPORT_INTERVAL_TICKS) {
                assertTrue(report.isEmpty(), "no report expected before the window fills, got one at tick " + tick);
            }
        }
        assertTrue(report.isPresent(), "a report is expected exactly when the window fills");
        String text = report.get();
        assertTrue(text.contains("last " + AiProfiler.REPORT_INTERVAL_TICKS + " ticks"), text);
        assertTrue(text.contains("Test.tick"), text);
        assertTrue(text.contains("Test.moveTo"), text);
        assertTrue(text.contains("avg 100 nodes visited"), text);
        assertTrue(text.contains("pathfinds " + AiProfiler.REPORT_INTERVAL_TICKS + " total, max 1 in one tick"), text);

        long started = AiProfiler.start();
        AiProfiler.record(AiProfiler.GOAL_PREFIX + "Other.tick", started);
        assertTrue(AiProfiler.endTick(AiProfiler.REPORT_INTERVAL_TICKS + 1L).isEmpty(), "the window must restart after a report");
    }

    @Test
    void nestedRecordingsOnlyCountTheOuterCallTowardTheTickTotal() {
        AiProfiler.setEnabled(true);
        long outer = AiProfiler.start();
        long inner = AiProfiler.start();
        AiProfiler.record(AiProfiler.PATHFIND_PREFIX + "Inner.search", inner);
        AiProfiler.record(AiProfiler.GOAL_PREFIX + "Outer.tick", outer);
        for (int tick = 1; tick < AiProfiler.REPORT_INTERVAL_TICKS; tick++) {
            assertTrue(AiProfiler.endTick(tick).isEmpty());
        }
        String text = AiProfiler.endTick(AiProfiler.REPORT_INTERVAL_TICKS).orElseThrow();
        assertTrue(text.contains("Inner.search"), text);
        assertTrue(text.contains("Outer.tick"), text);
        assertTrue(text.contains("worst tick"), text);
        assertFalse(text.contains("max 2 in one tick"), "a single nested pathfind must count once, not per nesting level: " + text);
    }

    @Test
    void callerLabelSkipsProfilingInfrastructureFrames() {
        assertEquals("unknown", AiProfiler.callerLabel(), "every frame above this test lives in the profiling package and must be skipped");
        assertEquals("CallerLabelProbe.label", CallerLabelProbe.label());
    }
}
