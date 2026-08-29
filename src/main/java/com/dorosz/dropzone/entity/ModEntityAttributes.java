package com.dorosz.dropzone.entity;

import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;

public class ModEntityAttributes {
    public static void registerAttributes(EntityAttributeCreationEvent event) {
        event.put(ModEntityTypes.COMPANION.get(), CompanionEntity.createAttributes().build());
        event.put(ModEntityTypes.SPIDER_COMPANION.get(), CompanionEntity.createAttributes().build());
    }
}
