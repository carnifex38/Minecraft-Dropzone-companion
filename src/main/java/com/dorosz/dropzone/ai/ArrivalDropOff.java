package com.dorosz.dropzone.ai;

import java.util.List;
import java.util.Optional;

import com.dorosz.dropzone.ai.food.FoodRestock;
import com.dorosz.dropzone.ai.work.CompanionBreakController;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionWeapons;
import com.dorosz.dropzone.homebase.AssignedStorage;
import com.dorosz.dropzone.homebase.StorageNetwork;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PotionItem;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public final class ArrivalDropOff {
    private ArrivalDropOff() {}

    public static boolean isHomeAndFree(CompanionEntity companion) {
        return FoodRestock.isHomeAndFree(companion);
    }

    public static boolean isInsideHomeRadius(CompanionEntity companion) {
        Optional<BlockPos> home = companion.getHomePos();
        ResourceKey<Level> homeDimension = companion.getHomeDimension();
        if (home.isEmpty() || homeDimension == null || !companion.level().dimension().equals(homeDimension)) {
            return false;
        }
        double radius = companion.getHomeRadius();
        return companion.distanceToSqr(Vec3.atCenterOf(home.get())) <= radius * radius;
    }

    public static boolean keepsInBag(CompanionEntity companion, ItemStack stack) {
        return CompanionBreakController.isReservedCargo(companion, stack) || isSpareGear(stack);
    }

    public static boolean isSpareGear(ItemStack stack) {
        return CompanionWeapons.isMeleeWeapon(stack)
                || CompanionWeapons.isRangedWeapon(stack)
                || stack.getItem() instanceof ArmorItem
                || stack.getItem() instanceof ShieldItem
                || stack.getItem() instanceof PotionItem;
    }

    public static List<BlockPos> route(CompanionEntity companion, ServerLevel level) {
        return StorageNetwork.storehouseDepositRoute(companion, level, stack -> keepsInBag(companion, stack));
    }

    public static void deposit(CompanionEntity companion, Container chest) {
        AssignedStorage.depositCargo(companion, chest, stack -> keepsInBag(companion, stack));
    }
}
