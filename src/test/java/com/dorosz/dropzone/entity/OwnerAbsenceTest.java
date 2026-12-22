package com.dorosz.dropzone.entity;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class OwnerAbsenceTest {
    private static final boolean OWNER_ON_THE_SERVER = true;
    private static final boolean OWNER_AWAY = false;
    private static final boolean FOLLOWS_AGAIN_ON_RETURN = true;
    private static final boolean NOT_WAITING = false;
    private static final boolean NEAR_HOME = true;
    private static final boolean FAR_FROM_HOME = false;
    private static final boolean ABLE_TO_HOLD_HERE = true;
    private static final boolean IN_THE_AIR = false;

    @Test
    void theOwnerIsLookedForOnceASecond() {
        assertEquals(20, OwnerAbsence.CHECK_INTERVAL_TICKS);
    }

    @Test
    void aFollowerNearHomeGoesHomeWhenTheOwnerIsAway() {
        assertEquals(OwnerAbsence.Response.GO_HOME,
                OwnerAbsence.responseTo(CompanionMode.FOLLOW, OWNER_AWAY, NOT_WAITING, NEAR_HOME, ABLE_TO_HOLD_HERE));
    }

    @Test
    void aFollowerNearHomeGoesHomeEvenFromTheAir() {
        assertEquals(OwnerAbsence.Response.GO_HOME,
                OwnerAbsence.responseTo(CompanionMode.FOLLOW, OWNER_AWAY, NOT_WAITING, NEAR_HOME, IN_THE_AIR));
    }

    @Test
    void aFollowerFarFromHomeHoldsItsPositionWhenTheOwnerIsAway() {
        assertEquals(OwnerAbsence.Response.HOLD_POSITION,
                OwnerAbsence.responseTo(CompanionMode.FOLLOW, OWNER_AWAY, NOT_WAITING, FAR_FROM_HOME, ABLE_TO_HOLD_HERE));
    }

    @Test
    void aFollowerInTheAirKeepsItsModeUntilItCanHold() {
        assertEquals(OwnerAbsence.Response.KEEP_MODE,
                OwnerAbsence.responseTo(CompanionMode.FOLLOW, OWNER_AWAY, NOT_WAITING, FAR_FROM_HOME, IN_THE_AIR));
    }

    @Test
    void nothingChangesWhileTheOwnerIsOnTheServer() {
        for (CompanionMode mode : CompanionMode.values()) {
            assertEquals(OwnerAbsence.Response.KEEP_MODE,
                    OwnerAbsence.responseTo(mode, OWNER_ON_THE_SERVER, NOT_WAITING, NEAR_HOME, ABLE_TO_HOLD_HERE), mode.name());
            assertEquals(OwnerAbsence.Response.KEEP_MODE,
                    OwnerAbsence.responseTo(mode, OWNER_ON_THE_SERVER, NOT_WAITING, FAR_FROM_HOME, ABLE_TO_HOLD_HERE), mode.name());
        }
    }

    @Test
    void onlyAFollowerIsSwitchedWhenTheOwnerIsAway() {
        for (CompanionMode mode : new CompanionMode[] {CompanionMode.STAY, CompanionMode.WANDER, CompanionMode.HOME}) {
            assertEquals(OwnerAbsence.Response.KEEP_MODE,
                    OwnerAbsence.responseTo(mode, OWNER_AWAY, NOT_WAITING, NEAR_HOME, ABLE_TO_HOLD_HERE), mode.name());
            assertEquals(OwnerAbsence.Response.KEEP_MODE,
                    OwnerAbsence.responseTo(mode, OWNER_AWAY, NOT_WAITING, FAR_FROM_HOME, ABLE_TO_HOLD_HERE), mode.name());
        }
    }

    @Test
    void aWaitingCompanionFollowsAgainOnceTheOwnerIsBack() {
        assertEquals(OwnerAbsence.Response.FOLLOW_AGAIN,
                OwnerAbsence.responseTo(CompanionMode.STAY, OWNER_ON_THE_SERVER, FOLLOWS_AGAIN_ON_RETURN, FAR_FROM_HOME, ABLE_TO_HOLD_HERE));
        assertEquals(OwnerAbsence.Response.FOLLOW_AGAIN,
                OwnerAbsence.responseTo(CompanionMode.HOME, OWNER_ON_THE_SERVER, FOLLOWS_AGAIN_ON_RETURN, NEAR_HOME, ABLE_TO_HOLD_HERE));
    }

    @Test
    void aWaitingCompanionKeepsWaitingWhileTheOwnerIsAway() {
        assertEquals(OwnerAbsence.Response.KEEP_MODE,
                OwnerAbsence.responseTo(CompanionMode.STAY, OWNER_AWAY, FOLLOWS_AGAIN_ON_RETURN, FAR_FROM_HOME, ABLE_TO_HOLD_HERE));
        assertEquals(OwnerAbsence.Response.KEEP_MODE,
                OwnerAbsence.responseTo(CompanionMode.HOME, OWNER_AWAY, FOLLOWS_AGAIN_ON_RETURN, NEAR_HOME, ABLE_TO_HOLD_HERE));
    }
}
