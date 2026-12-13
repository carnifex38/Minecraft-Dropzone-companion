package com.dorosz.dropzone.ranger;

import com.dorosz.dropzone.Dropzone;

import net.minecraft.core.component.DataComponentType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModRangerComponents {
    public static final DeferredRegister.DataComponents DATA_COMPONENTS = DeferredRegister.createDataComponents(Dropzone.MODID);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<RegisteredAnimal>> REGISTERED_ANIMAL =
            DATA_COMPONENTS.registerComponentType(
                    "registered_animal",
                    builder -> builder.persistent(RegisteredAnimal.CODEC).networkSynchronized(RegisteredAnimal.STREAM_CODEC)
            );

    private ModRangerComponents() {}
}
