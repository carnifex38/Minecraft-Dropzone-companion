package com.dorosz.dropzone.client.wheel;

import java.util.List;

import javax.annotation.Nullable;

import com.dorosz.dropzone.entity.CombatStance;

public record StanceReadout(Kind kind, @Nullable CombatStance stance) {
    public enum Kind {
        NONE,
        SHARED,
        MIXED
    }

    private static final StanceReadout NOBODY = new StanceReadout(Kind.NONE, null);
    private static final StanceReadout DIFFERENT = new StanceReadout(Kind.MIXED, null);

    public static StanceReadout of(List<CombatStance> stances) {
        if (stances.isEmpty()) {
            return NOBODY;
        }
        CombatStance first = stances.get(0);
        for (CombatStance stance : stances) {
            if (stance != first) {
                return DIFFERENT;
            }
        }
        return new StanceReadout(Kind.SHARED, first);
    }
}
