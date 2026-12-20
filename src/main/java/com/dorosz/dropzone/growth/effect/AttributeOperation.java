package com.dorosz.dropzone.growth.effect;

import java.util.Optional;

public enum AttributeOperation {
    ADD_VALUE("add_value"),
    ADD_MULTIPLIED_BASE("add_multiplied_base"),
    ADD_MULTIPLIED_TOTAL("add_multiplied_total");

    private final String jsonName;

    AttributeOperation(String jsonName) {
        this.jsonName = jsonName;
    }

    public String jsonName() {
        return this.jsonName;
    }

    public static Optional<AttributeOperation> fromJsonName(String name) {
        for (AttributeOperation operation : values()) {
            if (operation.jsonName.equals(name)) {
                return Optional.of(operation);
            }
        }
        return Optional.empty();
    }
}
