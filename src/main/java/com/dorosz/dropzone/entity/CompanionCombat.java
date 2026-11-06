package com.dorosz.dropzone.entity;

import com.dorosz.dropzone.compat.CombatIntegration;

public final class CompanionCombat {

    private static volatile CombatIntegration integration = CombatIntegration.NONE;

    private CompanionCombat() {}

    public static CombatIntegration integration() {
        return integration;
    }

    public static void install(CombatIntegration combatIntegration) {
        integration = combatIntegration;
    }

    public static void uninstall(CombatIntegration combatIntegration) {
        if (integration == combatIntegration) {
            integration = CombatIntegration.NONE;
        }
    }
}
