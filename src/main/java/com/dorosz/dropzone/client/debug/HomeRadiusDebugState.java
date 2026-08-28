package com.dorosz.dropzone.client.debug;

import java.util.Collections;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public final class HomeRadiusDebugState {
    private HomeRadiusDebugState() {}

    private static final Set<Integer> visible = ConcurrentHashMap.newKeySet();

    public static boolean isVisible(int companionEntityId) {
        return visible.contains(companionEntityId);
    }

    public static boolean toggle(int companionEntityId) {
        if (!visible.add(companionEntityId)) {
            visible.remove(companionEntityId);
            return false;
        }
        return true;
    }

    public static Set<Integer> visibleIds() {
        return Collections.unmodifiableSet(visible);
    }

    public static void remove(int companionEntityId) {
        visible.remove(companionEntityId);
    }

    public static void clear() {
        visible.clear();
    }
}
