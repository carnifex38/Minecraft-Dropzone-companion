package com.dorosz.dropzone.sparring;

import java.util.Optional;
import java.util.UUID;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.chat.DialogueCategory;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.social.RelationshipTier;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

@EventBusSubscriber(modid = Dropzone.MODID)
public final class SparringDialogue {
    public static final String SALUTE_KEY = "event.sparring_salute";
    public static final String YIELD_KEY = "event.sparring_yield";
    public static final String WIN_KEY = "event.sparring_win";
    public static final String CHEER_KEY = "event.sparring_cheer";

    private SparringDialogue() {}

    public static Optional<String> salute(CompanionEntity speaker, CompanionEntity opponent) {
        return speak(speaker, SALUTE_KEY, opponent.getName().getString());
    }

    public static Optional<String> yieldTo(CompanionEntity speaker, CompanionEntity opponent) {
        return speak(speaker, YIELD_KEY, opponent.getName().getString());
    }

    public static Optional<String> cheer(CompanionEntity spectator, CompanionEntity whoLandedTheBlow) {
        return speak(spectator, CHEER_KEY, whoLandedTheBlow.getName().getString());
    }

    public static Optional<String> win(CompanionEntity speaker) {
        return speak(speaker, WIN_KEY, "");
    }

    @SubscribeEvent
    static void onYield(SparringYieldEvent event) {
        if (event.cause() != SparringYieldEvent.Cause.KNOCKED_DOWN) {
            return;
        }
        CompanionEntity fighter = event.fighter().orElse(null);
        if (fighter != null && event.broughtDownBy().orElse(null) instanceof CompanionEntity opponent) {
            yieldTo(fighter, opponent);
        }
    }

    private static Optional<String> speak(CompanionEntity speaker, String key, String detail) {
        UUID ownerId = speaker.getOwnerUUID();
        RelationshipTier tier = ownerId == null ? RelationshipTier.STRANGER : speaker.getRelationship(ownerId).tier();
        return speaker.speakLineAtTier(DialogueCategory.EVENT_BARK, key, detail, tier);
    }
}
