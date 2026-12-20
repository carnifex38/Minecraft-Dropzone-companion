package com.dorosz.dropzone.growth.data;

import java.util.List;
import java.util.Optional;

public record PerkDefinition(String id, String icon, Optional<String> requiresMod, List<String> effectTypes) {
    public PerkDefinition {
        requiresMod = requiresMod.filter(mod -> !mod.isBlank());
        effectTypes = List.copyOf(effectTypes);
    }
}
