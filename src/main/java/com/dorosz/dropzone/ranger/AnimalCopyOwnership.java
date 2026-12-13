package com.dorosz.dropzone.ranger;

import java.util.UUID;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.horse.AbstractHorse;

final class AnimalCopyOwnership {
    private AnimalCopyOwnership() {}

    static boolean canBeOwnedByAnotherEntity(Mob animal) {
        return animal instanceof TamableAnimal || animal instanceof AbstractHorse;
    }

    static void pointAt(Mob animal, UUID ownerId) {
        if (animal instanceof TamableAnimal tamable) {
            tamable.setOwnerUUID(ownerId);
        } else if (animal instanceof AbstractHorse horse) {
            horse.setOwnerUUID(ownerId);
        }
    }
}
