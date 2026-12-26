package com.dorosz.dropzone.interaction;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.dorosz.dropzone.interaction.CompanionClick.Action;

class CompanionClickTest {
    private static final InteractionStyle NEW = InteractionStyle.RIGHT_CLICK_OPENS;
    private static final InteractionStyle OLD = InteractionStyle.SNEAK_RIGHT_CLICK_OPENS;

    @Test
    void aPlainRightClickOpensTheWindowWhateverIsHeldUnlessItIsAGift() {
        assertEquals(Action.OPEN_WINDOW, CompanionClick.byTheOwner(NEW, false, true, false));
        assertEquals(Action.OPEN_WINDOW, CompanionClick.byTheOwner(NEW, false, false, false));
        assertEquals(Action.GIVE, CompanionClick.byTheOwner(NEW, false, false, true));
    }

    @Test
    void sneakingMakesTheCompanionTalkAndNeverGivesTheHeldGift() {
        assertEquals(Action.TALK, CompanionClick.byTheOwner(NEW, true, true, false));
        assertEquals(Action.TALK, CompanionClick.byTheOwner(NEW, true, false, false));
        assertEquals(Action.TALK, CompanionClick.byTheOwner(NEW, true, false, true));
    }

    @Test
    void theEarlierStyleKeepsEveryClickAsItWas() {
        assertEquals(Action.TALK, CompanionClick.byTheOwner(OLD, false, true, false));
        assertEquals(Action.TALK, CompanionClick.byTheOwner(OLD, false, false, false));
        assertEquals(Action.GIVE, CompanionClick.byTheOwner(OLD, false, false, true));
        assertEquals(Action.OPEN_WINDOW, CompanionClick.byTheOwner(OLD, true, true, false));
        assertEquals(Action.NOTHING, CompanionClick.byTheOwner(OLD, true, false, false));
        assertEquals(Action.NOTHING, CompanionClick.byTheOwner(OLD, true, false, true));
    }

    @Test
    void aWorkSiteOpensOnAPlainRightClickWithAnythingHeld() {
        assertTrue(CompanionClick.opensAWorkSite(NEW, false, true, true));
        assertTrue(CompanionClick.opensAWorkSite(NEW, false, true, false));
        assertFalse(CompanionClick.opensAWorkSite(NEW, true, true, true));
        assertFalse(CompanionClick.opensAWorkSite(NEW, false, false, true));
    }

    @Test
    void theEarlierStyleOpensAWorkSiteOnlyWithAnEmptyHand() {
        assertTrue(CompanionClick.opensAWorkSite(OLD, false, true, true));
        assertTrue(CompanionClick.opensAWorkSite(OLD, true, true, true));
        assertTrue(CompanionClick.opensAWorkSite(OLD, false, false, true));
        assertFalse(CompanionClick.opensAWorkSite(OLD, false, true, false));
    }

    @Test
    void theHomeSpotIsPickedWithAPlainRightClickUnlessTheEarlierStyleIsChosen() {
        assertTrue(CompanionClick.picksTheHomeSpot(NEW, false));
        assertTrue(CompanionClick.picksTheHomeSpot(NEW, true));
        assertTrue(CompanionClick.picksTheHomeSpot(OLD, true));
        assertFalse(CompanionClick.picksTheHomeSpot(OLD, false));
    }

    @Test
    void aPlayerWhoseGameHasNotSaidYetGetsTheEarlierStyle() {
        assertEquals(OLD, InteractionStyles.of(java.util.UUID.randomUUID()));
    }
}
