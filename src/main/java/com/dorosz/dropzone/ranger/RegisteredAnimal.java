package com.dorosz.dropzone.ranger;

import java.util.Optional;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;

public record RegisteredAnimal(ResourceLocation type, Component name, CompoundTag data) {
    public static final Codec<RegisteredAnimal> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ResourceLocation.CODEC.fieldOf("type").forGetter(RegisteredAnimal::type),
            ComponentSerialization.CODEC.fieldOf("name").forGetter(RegisteredAnimal::name),
            CompoundTag.CODEC.fieldOf("data").forGetter(RegisteredAnimal::data)
    ).apply(instance, RegisteredAnimal::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, RegisteredAnimal> STREAM_CODEC = StreamCodec.composite(
            ResourceLocation.STREAM_CODEC, RegisteredAnimal::type,
            ComponentSerialization.STREAM_CODEC, RegisteredAnimal::name,
            ByteBufCodecs.COMPOUND_TAG, RegisteredAnimal::data,
            RegisteredAnimal::new
    );

    public RegisteredAnimal {
        data = data.copy();
    }

    @Override
    public CompoundTag data() {
        return this.data.copy();
    }

    public Optional<EntityType<?>> entityType() {
        return BuiltInRegistries.ENTITY_TYPE.getOptional(this.type);
    }

    public Component typeName() {
        return this.entityType().map(EntityType::getDescription).orElseGet(() -> Component.literal(this.type.toString()));
    }
}
