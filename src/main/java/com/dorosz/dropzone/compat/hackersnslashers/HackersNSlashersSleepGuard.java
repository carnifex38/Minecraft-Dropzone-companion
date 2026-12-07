package com.dorosz.dropzone.compat.hackersnslashers;

import java.util.function.Consumer;

import com.dorosz.dropzone.entity.CompanionEntity;

import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

public final class HackersNSlashersSleepGuard {
    private static final Consumer<EntityTickEvent.Pre> BEFORE_OTHER_LISTENERS = event -> {
        if (event.getEntity() instanceof CompanionEntity companion) {
            companion.sleep().tickListenersStarted();
        }
    };
    private static final Consumer<EntityTickEvent.Pre> AFTER_OTHER_LISTENERS = event -> {
        if (event.getEntity() instanceof CompanionEntity companion) {
            companion.sleep().tickListenersFinished();
        }
    };

    private static boolean installed;

    private HackersNSlashersSleepGuard() {
    }

    public static void install() {
        if (installed) {
            return;
        }
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, true, EntityTickEvent.Pre.class, BEFORE_OTHER_LISTENERS);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, true, EntityTickEvent.Pre.class, AFTER_OTHER_LISTENERS);
        installed = true;
    }

    public static void uninstall() {
        if (!installed) {
            return;
        }
        NeoForge.EVENT_BUS.unregister(BEFORE_OTHER_LISTENERS);
        NeoForge.EVENT_BUS.unregister(AFTER_OTHER_LISTENERS);
        installed = false;
    }

    public static boolean isInstalled() {
        return installed;
    }
}
