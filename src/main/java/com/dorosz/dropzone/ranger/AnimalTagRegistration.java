package com.dorosz.dropzone.ranger;

import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.item.ItemStack;

public final class AnimalTagRegistration {
    public enum Outcome {
        REGISTERED,
        NOT_YOURS,
        CANNOT_WALK,
        UNSUPPORTED
    }

    private AnimalTagRegistration() {}

    public static Outcome register(ServerPlayer player, ItemStack tag, Mob animal) {
        if (animal instanceof CompanionEntity || AnimalCopyKeeper.isCopy(animal) || !animal.getType().canSerialize()) {
            return Outcome.UNSUPPORTED;
        }
        if (!(animal instanceof OwnableEntity ownable) || !player.getUUID().equals(ownable.getOwnerUUID())) {
            return Outcome.NOT_YOURS;
        }
        if (!AnimalCopyOwnership.canBeOwnedByAnotherEntity(animal)) {
            return Outcome.UNSUPPORTED;
        }
        if (!walksOnTheGround(animal)) {
            return Outcome.CANNOT_WALK;
        }
        tag.set(ModRangerComponents.REGISTERED_ANIMAL.get(), AnimalSnapshot.capture(animal));
        return Outcome.REGISTERED;
    }

    public static boolean walksOnTheGround(Mob animal) {
        return animal.getNavigation().getClass() == GroundPathNavigation.class
                && animal.getMoveControl().getClass() == MoveControl.class;
    }
}
