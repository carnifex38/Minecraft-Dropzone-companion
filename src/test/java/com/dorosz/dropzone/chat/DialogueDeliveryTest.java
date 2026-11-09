package com.dorosz.dropzone.chat;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DialogueDeliveryTest {
    @Test
    void ordinaryDialogueGoesToChatAndToTheBubbleWhenOneIsAvailable() {
        assertEquals(new DialogueDelivery(true, true), DialogueDelivery.of(false, true));
        assertEquals(new DialogueDelivery(true, false), DialogueDelivery.of(false, false));
    }

    @Test
    void bubbleOnlyDialogueNeverTouchesChat() {
        assertEquals(new DialogueDelivery(false, true), DialogueDelivery.of(true, true));
    }

    @Test
    void bubbleOnlyDialogueIsDroppedForAListenerWhoCannotSeeBubbles() {
        assertTrue(DialogueDelivery.of(true, false).isSilent(), "a bubble-only line reached a listener who has bubbles off");
        assertFalse(DialogueDelivery.of(false, false).isSilent(), "an ordinary line was dropped for a listener who has bubbles off");
    }
}
