package com.dorosz.dropzone.client.debug;

import java.util.Collections;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Client-local set of companion entity ids currently toggled to show their Home Base radius as
 * an in-world outline (see HomeRadiusDebugRenderer) - Peter's own follow-up ask: "a debug setting
 * in this tab that would enable the player to see the Home radius." Styled after DebugSettings'
 * own "plain in-memory static holder, not persisted, resets" shape - this is a debug aid, not
 * gameplay state, and HomePos/HomeRadius are already real synced entity data (M1), so no network
 * payload or server involvement is needed for this toggle at all; it's pure client-side rendering
 * preference. A Set (not a single companion id) since a player could reasonably want to see more
 * than one companion's home boundary at once - toggling one companion's visibility doesn't affect
 * any other's.
 */
public final class HomeRadiusDebugState {
    private HomeRadiusDebugState() {}

    private static final Set<Integer> visible = ConcurrentHashMap.newKeySet();

    public static boolean isVisible(int companionEntityId) {
        return visible.contains(companionEntityId);
    }

    /** @return the new state (true = now visible) */
    public static boolean toggle(int companionEntityId) {
        if (!visible.add(companionEntityId)) {
            visible.remove(companionEntityId);
            return false;
        }
        return true;
    }

    /** Read-only view for HomeRadiusDebugRenderer to iterate every frame. */
    public static Set<Integer> visibleIds() {
        return Collections.unmodifiableSet(visible);
    }
}
