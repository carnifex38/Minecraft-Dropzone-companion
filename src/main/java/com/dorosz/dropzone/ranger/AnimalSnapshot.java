package com.dorosz.dropzone.ranger;

import java.util.Set;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Mob;

public final class AnimalSnapshot {
    static final Set<String> REMOVED_KEYS = Set.of(
            "UUID", "Pos", "Motion", "Rotation", "FallDistance", "Fire", "Air", "OnGround", "PortalCooldown", "Passengers",
            "leash", "Leash", "Brain", "HurtTime", "HurtByTimestamp", "DeathTime", "active_effects",
            "SleepingX", "SleepingY", "SleepingZ", "InLove", "LoveCause", "AngerTime", "AngryAt", "Sitting",
            "ArmorItems", "HandItems", "ArmorDropChances", "HandDropChances", "body_armor_item", "body_armor_drop_chance",
            "SaddleItem", "Items", "Inventory", "ChestedHorse", "DeathLootTable", "DeathLootTableSeed"
    );

    private AnimalSnapshot() {}

    public static CompoundTag sanitized(CompoundTag saved) {
        CompoundTag copy = saved.copy();
        for (String key : REMOVED_KEYS) {
            copy.remove(key);
        }
        return copy;
    }

    public static RegisteredAnimal capture(Mob animal) {
        CompoundTag saved = new CompoundTag();
        animal.saveWithoutId(saved);
        Component name = animal.hasCustomName() ? animal.getCustomName() : animal.getType().getDescription();
        return new RegisteredAnimal(BuiltInRegistries.ENTITY_TYPE.getKey(animal.getType()), name, sanitized(saved));
    }
}
