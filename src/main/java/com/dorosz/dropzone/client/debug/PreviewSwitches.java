package com.dorosz.dropzone.client.debug;

import java.util.Collections;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

final class PreviewSwitches<K> {
    private final Set<K> previewOn = ConcurrentHashMap.newKeySet();
    private final Set<K> chestReachOn = ConcurrentHashMap.newKeySet();

    boolean isPreviewOn(K key) {
        return this.previewOn.contains(key);
    }

    boolean togglePreview(K key) {
        return toggle(this.previewOn, key);
    }

    boolean isChestReachSwitchOn(K key) {
        return this.chestReachOn.contains(key);
    }

    boolean toggleChestReach(K key) {
        return toggle(this.chestReachOn, key);
    }

    boolean showsChestReach(K key) {
        return this.previewOn.contains(key) && this.chestReachOn.contains(key);
    }

    Set<K> previewKeys() {
        return Collections.unmodifiableSet(this.previewOn);
    }

    void clear() {
        this.previewOn.clear();
        this.chestReachOn.clear();
    }

    private static <K> boolean toggle(Set<K> switches, K key) {
        if (!switches.add(key)) {
            switches.remove(key);
            return false;
        }
        return true;
    }
}
