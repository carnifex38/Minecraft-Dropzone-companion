package com.dorosz.dropzone.entity;

import com.dorosz.dropzone.Dropzone;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModEntityTypes {
    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES =
            DeferredRegister.create(Registries.ENTITY_TYPE, Dropzone.MODID);

    public static final DeferredHolder<EntityType<?>, EntityType<CompanionEntity>> COMPANION =
            ENTITY_TYPES.register("companion", () -> EntityType.Builder.of(CompanionEntity::new, MobCategory.CREATURE)
                    .sized(0.6F, 1.95F)
                    .clientTrackingRange(10)
                    .build("companion"));

    public static final DeferredHolder<EntityType<?>, EntityType<SpiderCompanionEntity>> SPIDER_COMPANION =
            ENTITY_TYPES.register("spider_companion", () -> EntityType.Builder.of(SpiderCompanionEntity::new, MobCategory.CREATURE)
                    .sized(1.4F, 0.9F)
                    .eyeHeight(0.65F)
                    .clientTrackingRange(10)
                    .build("spider_companion"));
}
