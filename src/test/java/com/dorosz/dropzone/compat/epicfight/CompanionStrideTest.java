package com.dorosz.dropzone.compat.epicfight;

import com.dorosz.dropzone.compat.epicfight.CompanionBodyMotion.Body;
import com.dorosz.dropzone.compat.epicfight.CompanionBodyMotion.BodySnapshot;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CompanionStrideTest {

    private static final double WALKING_PACE = 0.198D;
    private static final double RUNNING_PACE = 0.285D;
    private static final int SERVER_TICKS_PER_POSITION_UPDATE = 3;
    private static final int CLIENT_TICKS_TO_REACH_AN_UPDATE = 3;
    private static final int UPDATES_BEFORE_THE_LATE_ONE = 8;
    private static final int UPDATES_AFTER_THE_LATE_ONE = 12;
    private static final int LATEST_UPDATE_IN_TICKS = 3;

    private static int[] updatesOnTime(int updates) {
        int[] ticksUntilTheNextUpdate = new int[updates];
        Arrays.fill(ticksUntilTheNextUpdate, SERVER_TICKS_PER_POSITION_UPDATE);
        return ticksUntilTheNextUpdate;
    }

    private static int[] updatesWithOneLate(int ticksLate) {
        int[] ticksUntilTheNextUpdate = updatesOnTime(UPDATES_BEFORE_THE_LATE_ONE + 2 + UPDATES_AFTER_THE_LATE_ONE);
        ticksUntilTheNextUpdate[UPDATES_BEFORE_THE_LATE_ONE] = SERVER_TICKS_PER_POSITION_UPDATE + ticksLate;
        ticksUntilTheNextUpdate[UPDATES_BEFORE_THE_LATE_ONE + 1] = SERVER_TICKS_PER_POSITION_UPDATE - ticksLate;
        return ticksUntilTheNextUpdate;
    }

    private static int[] updatesArrivingUnevenly(int pairs) {
        int[] ticksUntilTheNextUpdate = new int[pairs * 2];
        for (int pair = 0; pair < pairs; pair++) {
            ticksUntilTheNextUpdate[pair * 2] = SERVER_TICKS_PER_POSITION_UPDATE + 1;
            ticksUntilTheNextUpdate[pair * 2 + 1] = SERVER_TICKS_PER_POSITION_UPDATE - 1;
        }
        return ticksUntilTheNextUpdate;
    }

    private static List<Double> stepsSeenByAClient(double serverBlocksPerTick, int[] ticksUntilTheNextUpdate) {
        List<Double> steps = new ArrayList<>();
        double shownAt = 0.0D;
        double reportedAt = 0.0D;
        for (int clientTicks : ticksUntilTheNextUpdate) {
            reportedAt += serverBlocksPerTick * SERVER_TICKS_PER_POSITION_UPDATE;
            int stepsLeft = CLIENT_TICKS_TO_REACH_AN_UPDATE;
            for (int tick = 0; tick < clientTicks; tick++) {
                double step = stepsLeft > 0 ? (reportedAt - shownAt) / stepsLeft : 0.0D;
                shownAt += step;
                stepsLeft = Math.max(0, stepsLeft - 1);
                steps.add(step);
            }
        }
        return steps;
    }

    private static List<Body> bodiesShownFor(List<Double> steps) {
        CompanionStride stride = new CompanionStride();
        List<Body> bodies = new ArrayList<>();
        boolean running = false;
        for (double step : steps) {
            stride.record(step);
            Body body = CompanionBodyMotion.bodyOf(new BodySnapshot(
                    false, false, false, false, true, false, false, false, 0.0D, stride.isUnderWay(), stride.usualBlocksPerTick(), running));
            running = body == Body.RUNNING;
            bodies.add(body);
        }
        return bodies;
    }

    private static CompanionStride afterWalkingFor(int ticks) {
        CompanionStride stride = new CompanionStride();
        for (int tick = 0; tick < ticks; tick++) {
            stride.record(WALKING_PACE);
        }
        return stride;
    }

    @Test
    void aSteadyWalkIsShownAsNothingButAWalk() {
        List<Body> bodies = bodiesShownFor(stepsSeenByAClient(WALKING_PACE, updatesOnTime(20)));
        assertEquals(Set.of(Body.WALKING), Set.copyOf(bodies));
    }

    @Test
    void aLatePositionUpdateAndItsCatchUpAreStillShownAsAWalk() {
        for (int ticksLate = 1; ticksLate <= LATEST_UPDATE_IN_TICKS; ticksLate++) {
            List<Body> bodies = bodiesShownFor(stepsSeenByAClient(WALKING_PACE, updatesWithOneLate(ticksLate)));
            assertEquals(Set.of(Body.WALKING), Set.copyOf(bodies), "an update " + ticksLate + " ticks late");
        }
    }

    @Test
    void positionUpdatesThatKeepArrivingUnevenlyAreStillShownAsAWalk() {
        List<Body> bodies = bodiesShownFor(stepsSeenByAClient(WALKING_PACE, updatesArrivingUnevenly(20)));
        assertEquals(Set.of(Body.WALKING), Set.copyOf(bodies));
    }

    @Test
    void aRunIsShownWithinASecondAndOutlastsALatePositionUpdate() {
        for (int ticksLate = 1; ticksLate <= LATEST_UPDATE_IN_TICKS; ticksLate++) {
            List<Body> bodies = bodiesShownFor(stepsSeenByAClient(RUNNING_PACE, updatesWithOneLate(ticksLate)));
            int firstRunningTick = bodies.indexOf(Body.RUNNING);
            assertEquals(Body.WALKING, bodies.get(0));
            assertTrue(firstRunningTick > 0 && firstRunningTick < 20, "the run starts at tick " + firstRunningTick);
            assertEquals(Set.of(Body.RUNNING), Set.copyOf(bodies.subList(firstRunningTick, bodies.size())), "an update " + ticksLate + " ticks late");
        }
    }

    @Test
    void aCompanionSetsOffWithItsFirstRealStep() {
        CompanionStride stride = new CompanionStride();
        assertFalse(stride.isUnderWay());
        stride.record(CompanionBodyMotion.MOVING_BLOCKS_PER_TICK);
        assertFalse(stride.isUnderWay());
        stride.record(WALKING_PACE);
        assertTrue(stride.isUnderWay());
    }

    @Test
    void aCompanionThatStopsStandsAfterAFewStillTicks() {
        CompanionStride stride = afterWalkingFor(20);
        for (int stillTick = 1; stillTick < CompanionStride.STILL_TICKS_BEFORE_STANDING; stillTick++) {
            stride.record(0.0D);
            assertTrue(stride.isUnderWay(), "still for " + stillTick + " ticks");
        }
        stride.record(0.0D);
        assertFalse(stride.isUnderWay());
    }

    @Test
    void aLeapAcrossTheWorldIsNotCountedAsAStep() {
        CompanionStride stride = afterWalkingFor(20);
        double usualBeforeTheLeap = stride.usualBlocksPerTick();
        stride.record(16.0D);
        stride.record(CompanionStride.FARTHEST_STEP_BLOCKS + 0.01D);
        assertEquals(usualBeforeTheLeap, stride.usualBlocksPerTick(), 1.0E-9D);
        assertTrue(stride.isUnderWay());
    }
}
