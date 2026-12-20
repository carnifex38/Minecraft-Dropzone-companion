package com.dorosz.dropzone.growth.effect;

import java.util.List;
import java.util.Optional;

import com.dorosz.dropzone.Dropzone;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;

public final class GrowthAttributeModifiers {
    public static final String ID_PATH_PREFIX = "growth/";

    private GrowthAttributeModifiers() {}

    public static ResourceLocation modifierId(int termIndex) {
        return ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, ID_PATH_PREFIX + termIndex);
    }

    public static Optional<Holder.Reference<Attribute>> resolve(String attributeId) {
        ResourceLocation id = ResourceLocation.tryParse(attributeId);
        return id == null ? Optional.empty() : BuiltInRegistries.ATTRIBUTE.getHolder(id);
    }

    public static boolean isKnown(String attributeId) {
        return resolve(attributeId).isPresent();
    }

    public static void sweep(LivingEntity entity) {
        BuiltInRegistries.ATTRIBUTE.holders().forEach(holder -> {
            AttributeInstance instance = entity.getAttributes().getInstance(holder);
            if (instance == null) {
                return;
            }
            List<ResourceLocation> stale = instance.getModifiers().stream()
                    .map(AttributeModifier::id)
                    .filter(GrowthAttributeModifiers::isGrowthModifierId)
                    .toList();
            stale.forEach(instance::removeModifier);
        });
    }

    public static boolean isGrowthModifierId(ResourceLocation id) {
        return id.getNamespace().equals(Dropzone.MODID) && id.getPath().startsWith(ID_PATH_PREFIX);
    }

    public static void apply(LivingEntity entity, Holder<Attribute> attribute, int termIndex, ActiveGrowth.AttributeTerm term) {
        AttributeInstance instance = entity.getAttributes().getInstance(attribute);
        if (instance == null) {
            return;
        }
        instance.addOrUpdateTransientModifier(new AttributeModifier(modifierId(termIndex), term.amount(), toVanilla(term.operation())));
    }

    public static void remove(LivingEntity entity, Holder<Attribute> attribute, int termIndex) {
        AttributeInstance instance = entity.getAttributes().getInstance(attribute);
        if (instance != null) {
            instance.removeModifier(modifierId(termIndex));
        }
    }

    private static AttributeModifier.Operation toVanilla(AttributeOperation operation) {
        return switch (operation) {
            case ADD_VALUE -> AttributeModifier.Operation.ADD_VALUE;
            case ADD_MULTIPLIED_BASE -> AttributeModifier.Operation.ADD_MULTIPLIED_BASE;
            case ADD_MULTIPLIED_TOTAL -> AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL;
        };
    }
}
