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
                    .sized(CompanionBody.WIDTH, CompanionBody.HEIGHT)
                    .eyeHeight(CompanionBody.EYE_HEIGHT)
                    .nameTagOffset(CompanionBody.DRAWN_FIGURE_HEIGHT)
                    .clientTrackingRange(10)
                    .build("companion"));
}
