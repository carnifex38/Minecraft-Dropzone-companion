package com.dorosz.dropzone.ai.husbandry;

import com.dorosz.dropzone.ai.work.CompanionBreakController;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.homebase.AssignedStorage;
import com.dorosz.dropzone.homebase.ChestTripController;
import com.dorosz.dropzone.homebase.ChestVisit;

import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class HusbandrySupplyController {
    private HusbandrySupplyController() {}

    private static final int WITHDRAW_TIMEOUT_TICKS = 600;
    private static final int BUCKETS_CARRIED = 64;
    public static final int FEED_CARRIED = 16;

    private static final Item[] BREEDING_FEED_ITEMS = {Items.WHEAT, Items.CARROT, Items.WHEAT_SEEDS};

    public static boolean tick(CompanionEntity companion, int ticksElapsed, ChestVisit visit) {
        return ChestTripController.tick(companion, ticksElapsed, WITHDRAW_TIMEOUT_TICKS, visit, chest -> {
            CompanionBreakController.depositCargoAtStop(companion, visit, chest);
            if (CompanionHusbandryController.isMilkingEnabled(companion)) {
                withdrawIfAvailable(companion, chest, Items.BUCKET, BUCKETS_CARRIED);
            }
            if (CompanionHusbandryController.isBreedAnimalsEnabled(companion)) {
                for (Item food : BREEDING_FEED_ITEMS) {
                    withdrawIfAvailable(companion, chest, food, FEED_CARRIED);
                }
            }
        });
    }

    private static void withdrawIfAvailable(CompanionEntity companion, Container chest, Item item, int carried) {
        int wanted = carried - AssignedStorage.cargoCounts(companion).getOrDefault(item, 0);
        if (wanted <= 0) {
            return;
        }
        ItemStack extracted = AssignedStorage.extract(chest, item, wanted);
        if (extracted.isEmpty()) {
            return;
        }
        ItemStack remainder = AssignedStorage.insertIntoCargo(companion, extracted);
        if (!remainder.isEmpty()) {
            AssignedStorage.insert(chest, remainder);
        }
    }
}
