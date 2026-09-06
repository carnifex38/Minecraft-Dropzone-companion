package com.dorosz.dropzone.ai.cooking;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import javax.annotation.Nullable;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.ai.work.CompanionBreakController;
import com.dorosz.dropzone.ai.work.ControlLossReason;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.WorkJob;
import com.dorosz.dropzone.homebase.AssignedStorage;
import com.dorosz.dropzone.homebase.ChestTripController;
import com.dorosz.dropzone.homebase.StandingSpots;
import com.dorosz.dropzone.homebase.StorageNetwork;
import com.dorosz.dropzone.worksite.CraftingBill;
import com.dorosz.dropzone.worksite.KitchenGeometry;
import com.dorosz.dropzone.worksite.WorkSiteFinder;
import com.dorosz.dropzone.worksite.WorkSiteMarkerBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;

public final class CompanionCookingController {
    private CompanionCookingController() {}

    public static final int MAX_ITEMS_PER_BATCH = 16;
    public static final int BILL_BLOCKED_TICKS = 600;
    public static final int STALL_TICKS = 400;
    private static final int TEND_GRACE_TICKS = 1200;
    private static final double STATION_PATH_RANGE_SQR = 6.25D;
    private static final double STATION_ARRIVAL_SQR = 3.0625D;
    private static final double SPEED_MODIFIER = 1.0D;
    private static final int APPROACH_TIMEOUT_TICKS = 200;
    private static final int SUPPLY_TIMEOUT_TICKS = 600;
    private static final int STATION_FAILED_TICKS = 600;
    private static final int RECURRING_LOG_SAMPLE_TICKS = 100;
    private static final int INPUT_SLOT = 0;
    private static final int FUEL_SLOT = 1;
    private static final int OUTPUT_SLOT = KitchenGeometry.OUTPUT_SLOT;

    public static boolean isActive(CompanionEntity companion) {
        if (!(companion.level() instanceof ServerLevel level)) {
            return false;
        }
        CompanionCookingState state = companion.getCookingState();
        if (state.phase() != CompanionCookingState.Phase.IDLE) {
            return true;
        }
        long now = level.getGameTime();
        if (state.stationFailedUntilTick() > now) {
            releaseKitchen(companion, level, state);
            return false;
        }

        WorkSiteMarkerBlockEntity claimed = resolveActiveKitchen(companion, level);
        List<WorkSiteMarkerBlockEntity> kitchens = claimed != null
                ? List.of(claimed)
                : WorkSiteFinder.claimableSites(companion, level, WorkJob.COOKING, null, companion.getWorkRadius());
        if (kitchens.isEmpty()) {
            return false;
        }

        state.pruneExpiredBlockedBills(now);
        Map<Item, Integer> cargoCounts = AssignedStorage.cargoCounts(companion);
        CookingRecipes recipes = CookingRecipes.of(level);

        for (WorkSiteMarkerBlockEntity kitchen : kitchens) {
            KitchenGeometry.Stations stations = KitchenGeometry.findStations(level, kitchen);
            Optional<BlockPos> station = stations.cookingStation();
            if (station.isEmpty()) {
                logIdle(companion, level, "[dropzone-cooking] {} kitchen at {} has no smoker or furnace within reach of the marker", kitchen.getBlockPos());
                continue;
            }
            Optional<BlockPos> waiting = stations.stationWithOutput(level);
            if (waiting.isPresent()) {
                if (!claimKitchen(companion, state, kitchen, claimed)) {
                    break;
                }
                state.beginCollect(waiting.get());
                state.setPhase(CompanionCookingState.Phase.APPROACH);
                Dropzone.LOGGER.info("[dropzone-cooking] {} collecting finished food left in the station at {}", companion.getUUID(), waiting.get());
                return true;
            }
            List<CraftingBill> bills = kitchen.craftingBills();
            if (bills.isEmpty()) {
                continue;
            }
            List<StorageNetwork.Source> sources = StorageNetwork.sources(companion, level, kitchen);
            Map<Item, Integer> available = new HashMap<>(cargoCounts);
            StorageNetwork.counts(sources).forEach((item, count) -> available.merge(item, count, Integer::sum));
            RecipeType<?> stationType = KitchenGeometry.recipeTypeAt(level, station.get());
            boolean smoker = KitchenGeometry.isSmoker(level, station.get());
            if (stationType == null) {
                continue;
            }
            for (CraftingBill bill : bills) {
                if (state.isBillBlocked(bill.item(), now)) {
                    continue;
                }
                Item item = BuiltInRegistries.ITEM.get(bill.item());
                if (item == Items.AIR) {
                    continue;
                }
                int wanted = wantedItems(bill, available.getOrDefault(item, 0));
                if (wanted <= 0) {
                    continue;
                }
                Optional<CookPlanner.Plan> plan = CookPlanner.plan(recipes, level.registryAccess(), item, available, wanted, MAX_ITEMS_PER_BATCH, stationType);
                if (plan.isEmpty()) {
                    blockBill(companion, state, bill.item(), now, "no recipe this station can run is satisfiable from cargo and storage");
                    continue;
                }
                Optional<CookPlanner.Fuel> fuel = CookPlanner.chooseFuel(kitchen.kitchenFuel(), available, stationType, smoker, plan.get().items(), plan.get().cookTime());
                if (fuel.isEmpty() || fuel.get().itemsCovered() <= 0) {
                    blockBill(companion, state, bill.item(), now, "none of the kitchen's listed fuels is in cargo or storage");
                    continue;
                }
                if (!claimKitchen(companion, state, kitchen, claimed)) {
                    break;
                }
                int items = Math.min(plan.get().items(), fuel.get().itemsCovered());
                state.beginBatch(bill.item(), plan.get(), items, station.get(), smoker, fuel.get());
                List<BlockPos> supplyRoute = StorageNetwork.planWithdrawalRoute(sources, missingSupplies(state, cargoCounts));
                boolean needsSupply = !supplyRoute.isEmpty();
                state.setPhase(needsSupply ? CompanionCookingState.Phase.SUPPLY : CompanionCookingState.Phase.APPROACH);
                if (needsSupply) {
                    state.chestVisit().beginRoute(supplyRoute);
                }
                Dropzone.LOGGER.info(
                        "[dropzone-cooking] {} starting a batch of {} x {} via {} at {} with {} x {} as fuel (supply trip: {})",
                        companion.getUUID(), items, bill.item(), plan.get().recipe().id(), station.get(), fuel.get().units(),
                        BuiltInRegistries.ITEM.getKey(fuel.get().item()), needsSupply
                );
                return true;
            }
        }

        if (claimed != null) {
            logIdle(companion, level, "[dropzone-cooking] {} has nothing to cook right now at kitchen {}, releasing it", claimed.getBlockPos());
            releaseKitchen(companion, level, state);
        }
        return false;
    }

    private static boolean claimKitchen(
            CompanionEntity companion, CompanionCookingState state, WorkSiteMarkerBlockEntity kitchen, @Nullable WorkSiteMarkerBlockEntity claimed
    ) {
        if (kitchen == claimed) {
            kitchen.renewClaim(companion);
            return true;
        }
        if (!kitchen.tryClaim(companion)) {
            return false;
        }
        state.setActiveSite(kitchen.getBlockPos());
        Dropzone.LOGGER.info("[dropzone-cooking] {} claimed kitchen at {}", companion.getUUID(), kitchen.getBlockPos());
        return true;
    }

    private static Map<Item, Integer> missingSupplies(CompanionCookingState state, Map<Item, Integer> cargoCounts) {
        Map<Item, Integer> missing = new HashMap<>();
        Item ingredient = state.ingredient();
        Item fuel = state.fuelItem();
        if (ingredient != null) {
            int shortfall = state.itemsToCook() - cargoCounts.getOrDefault(ingredient, 0);
            if (shortfall > 0) {
                missing.put(ingredient, shortfall);
            }
        }
        if (fuel != null) {
            int shortfall = state.fuelUnits() - cargoCounts.getOrDefault(fuel, 0);
            if (shortfall > 0) {
                missing.merge(fuel, shortfall, Integer::sum);
            }
        }
        return missing;
    }

    private static int wantedItems(CraftingBill bill, int stock) {
        return switch (bill.mode()) {
            case TIMES -> bill.count();
            case UNTIL_HAVE -> bill.count() - stock;
        };
    }

    public static void tick(CompanionEntity companion) {
        if (!(companion.level() instanceof ServerLevel level)) {
            return;
        }
        CompanionCookingState state = companion.getCookingState();
        switch (state.phase()) {
            case IDLE -> {
            }
            case SUPPLY -> tickSupply(companion, level, state);
            case APPROACH -> tickApproach(companion, level, state);
            case TEND -> tickTend(companion, level, state);
            case DELIVER -> tickDeliver(companion, state);
        }
    }

    private static void tickSupply(CompanionEntity companion, ServerLevel level, CompanionCookingState state) {
        int ticks = state.incrementTripTicks();
        boolean tripOver = ChestTripController.tick(
                companion, ticks, SUPPLY_TIMEOUT_TICKS, state.chestVisit(), chest -> withdrawSupplies(companion, chest, state)
        );
        if (!tripOver) {
            return;
        }
        Map<Item, Integer> cargo = AssignedStorage.cargoCounts(companion);
        Item ingredient = state.ingredient();
        Item fuel = state.fuelItem();
        int items = ingredient == null ? 0 : Math.min(state.itemsToCook(), cargo.getOrDefault(ingredient, 0));
        int units = fuel == null ? 0 : Math.min(state.fuelUnits(), cargo.getOrDefault(fuel, 0));
        items = Math.min(items, CookPlanner.itemsCoveredBy(units, state.cookTime(), state.fuelBurnTicks()));
        if (items <= 0) {
            blockCurrentBill(companion, level, state, "the supply trip did not yield enough food and fuel");
            finishBatch(companion, state);
            return;
        }
        state.setItemsToCook(items);
        state.setFuelUnits(Math.min(units, CookPlanner.unitsFor(items, state.cookTime(), state.fuelBurnTicks())));
        state.setPhase(CompanionCookingState.Phase.APPROACH);
    }

    private static void withdrawSupplies(CompanionEntity companion, Container chest, CompanionCookingState state) {
        Map<Item, Integer> cargo = AssignedStorage.cargoCounts(companion);
        withdraw(companion, chest, state.ingredient(), state.itemsToCook() - cargo.getOrDefault(state.ingredient(), 0));
        withdraw(companion, chest, state.fuelItem(), state.fuelUnits() - cargo.getOrDefault(state.fuelItem(), 0));
    }

    private static void withdraw(CompanionEntity companion, Container chest, @Nullable Item item, int wanted) {
        if (item == null || wanted <= 0) {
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

    private static void tickApproach(CompanionEntity companion, ServerLevel level, CompanionCookingState state) {
        BlockPos station = state.stationPos();
        if (station == null || !KitchenGeometry.isCookingStation(level, station)) {
            abandonStation(companion, level, state, "the smoker or furnace is gone");
            return;
        }
        if (isBesideStation(companion, station)) {
            companion.getNavigation().stop();
            state.setPhase(CompanionCookingState.Phase.TEND);
            return;
        }
        int ticks = state.incrementApproachTicks();
        if (companion.getNavigation().isDone() && (ticks - 1) % ChestTripController.REPATH_INTERVAL_TICKS == 0) {
            Vec3 stand = StandingSpots.approachTarget(companion, station);
            BlockPos standPos = BlockPos.containing(stand);
            Path path = companion.getNavigation().createPath(standPos, 0);
            if (CompanionEntity.isPathUsable(path, standPos, STATION_PATH_RANGE_SQR)) {
                companion.getNavigation().moveTo(path, SPEED_MODIFIER);
            } else {
                companion.getNavigation().moveTo(stand.x, stand.y, stand.z, SPEED_MODIFIER);
            }
        }
        companion.getLookControl().setLookAt(Vec3.atCenterOf(station));
        if (ticks >= APPROACH_TIMEOUT_TICKS) {
            abandonStation(companion, level, state, "the smoker or furnace could not be reached");
        }
    }

    private static boolean isBesideStation(CompanionEntity companion, BlockPos station) {
        return companion.distanceToSqr(Vec3.atBottomCenterOf(station)) <= STATION_ARRIVAL_SQR && !StandingSpots.isStandingOnStation(companion);
    }

    private static void tickTend(CompanionEntity companion, ServerLevel level, CompanionCookingState state) {
        BlockPos station = state.stationPos();
        if (station == null || !KitchenGeometry.isCookingStation(level, station) || !(level.getBlockEntity(station) instanceof Container furnace)) {
            abandonStation(companion, level, state, "the smoker or furnace is gone");
            return;
        }
        companion.getLookControl().setLookAt(Vec3.atCenterOf(station));
        int ticks = state.incrementTendTicks();
        collectOutput(companion, level, furnace, state);
        if (state.isCollectOnly()) {
            if (furnace.getItem(OUTPUT_SLOT).isEmpty()) {
                finishTending(companion, level, state);
            }
            return;
        }
        ItemStack input = furnace.getItem(INPUT_SLOT);
        Item ingredient = state.ingredient();
        if (ingredient == null || (!input.isEmpty() && !input.is(ingredient))) {
            abandonStation(companion, level, state, "the station is busy with someone else's food");
            return;
        }
        loadStation(companion, furnace, state);
        int inputCount = furnace.getItem(INPUT_SLOT).getCount();
        if (inputCount != state.lastInputCount()) {
            state.markInputProgress(inputCount, ticks);
        }
        if (state.loaded() >= state.itemsToCook() && inputCount == 0 && furnace.getItem(OUTPUT_SLOT).isEmpty()) {
            finishTending(companion, level, state);
            return;
        }
        boolean lit = level.getBlockState(station).getOptionalValue(AbstractFurnaceBlock.LIT).orElse(false);
        boolean stalled = !lit && inputCount > 0 && ticks - state.lastProgressTendTick() > STALL_TICKS;
        boolean overdue = ticks > state.itemsToCook() * state.cookTime() + TEND_GRACE_TICKS;
        if (stalled || overdue) {
            takeBackSupplies(companion, furnace, state);
            blockCurrentBill(companion, level, state, stalled ? "the station stopped burning" : "the batch took far longer than it should");
            finishTending(companion, level, state);
        }
    }

    private static void collectOutput(CompanionEntity companion, ServerLevel level, Container furnace, CompanionCookingState state) {
        ItemStack output = furnace.getItem(OUTPUT_SLOT);
        if (output.isEmpty()) {
            return;
        }
        ItemStack taken = output.copy();
        furnace.setItem(OUTPUT_SLOT, ItemStack.EMPTY);
        ItemStack remainder = AssignedStorage.insertIntoCargo(companion, taken);
        int moved = taken.getCount() - remainder.getCount();
        if (!remainder.isEmpty()) {
            furnace.setItem(OUTPUT_SLOT, remainder);
        }
        furnace.setChanged();
        if (moved <= 0) {
            return;
        }
        companion.swing(InteractionHand.MAIN_HAND, true);
        level.playSound(null, state.stationPos(), SoundEvents.ITEM_PICKUP, SoundSource.NEUTRAL, 0.5F, 1.1F);
        if (taken.is(state.result())) {
            state.addCooked(moved);
            applyBillProgress(companion, level, state, moved);
        }
    }

    private static void loadStation(CompanionEntity companion, Container furnace, CompanionCookingState state) {
        Item ingredient = state.ingredient();
        if (ingredient != null && state.loaded() < state.itemsToCook()) {
            ItemStack input = furnace.getItem(INPUT_SLOT);
            int want = Math.min(state.itemsToCook() - state.loaded(), furnace.getMaxStackSize() - input.getCount());
            state.addLoaded(moveFromCargo(companion, furnace, ingredient, want, INPUT_SLOT));
        }
        Item fuel = state.fuelItem();
        if (fuel != null && state.fuelInserted() < state.fuelUnits()) {
            ItemStack fuelSlot = furnace.getItem(FUEL_SLOT);
            if (fuelSlot.isEmpty() || fuelSlot.is(fuel)) {
                int want = Math.min(state.fuelUnits() - state.fuelInserted(), furnace.getMaxStackSize() - fuelSlot.getCount());
                state.addFuelInserted(moveFromCargo(companion, furnace, fuel, want, FUEL_SLOT));
            }
        }
    }

    private static int moveFromCargo(CompanionEntity companion, Container furnace, Item item, int want, int slot) {
        if (want <= 0) {
            return 0;
        }
        ItemStack extracted = AssignedStorage.extractFromCargo(companion, item, want);
        if (extracted.isEmpty()) {
            return 0;
        }
        int count = extracted.getCount();
        ItemStack remainder = AssignedStorage.insert(furnace, extracted, slot, slot + 1);
        if (!remainder.isEmpty()) {
            AssignedStorage.insertIntoCargo(companion, remainder);
        }
        return count - remainder.getCount();
    }

    private static void takeBackSupplies(CompanionEntity companion, Container furnace, CompanionCookingState state) {
        Item ingredient = state.ingredient();
        Item fuel = state.fuelItem();
        if (ingredient != null && furnace.getItem(INPUT_SLOT).is(ingredient)) {
            AssignedStorage.insertIntoCargo(companion, AssignedStorage.extract(furnace, ingredient, furnace.getItem(INPUT_SLOT).getCount(), INPUT_SLOT, INPUT_SLOT + 1));
        }
        if (fuel != null && furnace.getItem(FUEL_SLOT).is(fuel)) {
            AssignedStorage.insertIntoCargo(companion, AssignedStorage.extract(furnace, fuel, furnace.getItem(FUEL_SLOT).getCount(), FUEL_SLOT, FUEL_SLOT + 1));
        }
    }

    private static void finishTending(CompanionEntity companion, ServerLevel level, CompanionCookingState state) {
        boolean canDeliver = StorageNetwork.hasDepositTarget(companion, level)
                && AssignedStorage.hasCargoToDeposit(companion, stack -> CompanionBreakController.isReservedCargo(companion, stack));
        if (canDeliver) {
            state.setPhase(CompanionCookingState.Phase.DELIVER);
        } else {
            finishBatch(companion, state);
        }
    }

    private static void applyBillProgress(CompanionEntity companion, ServerLevel level, CompanionCookingState state, int produced) {
        ResourceLocation billItem = state.billItem();
        WorkSiteMarkerBlockEntity kitchen = resolveActiveKitchen(companion, level);
        if (billItem == null || kitchen == null) {
            return;
        }
        List<CraftingBill> bills = new ArrayList<>(kitchen.craftingBills());
        for (int index = 0; index < bills.size(); index++) {
            CraftingBill bill = bills.get(index);
            if (!bill.item().equals(billItem) || bill.mode() != CraftingBill.Mode.TIMES) {
                continue;
            }
            int remaining = bill.count() - produced;
            if (remaining <= 0) {
                bills.remove(index);
                Dropzone.LOGGER.info("[dropzone-cooking] {} finished the one-time bill for {} at kitchen {}", companion.getUUID(), billItem, kitchen.getBlockPos());
            } else {
                bills.set(index, bill.withCount(remaining));
            }
            kitchen.setCraftingBills(bills);
            return;
        }
    }

    private static void tickDeliver(CompanionEntity companion, CompanionCookingState state) {
        int ticks = state.incrementTripTicks();
        if (CompanionBreakController.tickDepositTrip(companion, ticks, state.chestVisit())) {
            finishBatch(companion, state);
        }
    }

    private static void finishBatch(CompanionEntity companion, CompanionCookingState state) {
        state.clearBatch();
        companion.markWorkCheckpoint();
    }

    private static void abandonStation(CompanionEntity companion, ServerLevel level, CompanionCookingState state, String reason) {
        Dropzone.LOGGER.info("[dropzone-cooking] {} abandoning its batch: {}", companion.getUUID(), reason);
        state.markStationFailed(level.getGameTime() + STATION_FAILED_TICKS);
        finishBatch(companion, state);
    }

    private static void blockBill(CompanionEntity companion, CompanionCookingState state, ResourceLocation billItem, long now, String reason) {
        state.blockBill(billItem, now + BILL_BLOCKED_TICKS);
        Dropzone.LOGGER.info("[dropzone-cooking] {} cannot cook {}: {}, retrying in {} ticks", companion.getUUID(), billItem, reason, BILL_BLOCKED_TICKS);
    }

    private static void blockCurrentBill(CompanionEntity companion, ServerLevel level, CompanionCookingState state, String reason) {
        ResourceLocation billItem = state.billItem();
        if (billItem != null) {
            blockBill(companion, state, billItem, level.getGameTime(), reason);
        }
    }

    public static void onLoseControl(CompanionEntity companion, ControlLossReason reason) {
        CompanionCookingState state = companion.getCookingState();
        ChestTripController.abandon(companion, state.chestVisit());
        if (reason == ControlLossReason.INTERRUPTED) {
            return;
        }
        if (reason == ControlLossReason.YIELDED && companion.level() instanceof ServerLevel level) {
            releaseKitchen(companion, level, state);
        }
        state.clearBatch();
    }

    public static void debugReset(CompanionEntity companion) {
        CompanionCookingState state = companion.getCookingState();
        ChestTripController.abandon(companion, state.chestVisit());
        state.reset();
    }

    public static boolean isReservedSupply(CompanionEntity companion, ItemStack stack) {
        CompanionCookingState state = companion.getCookingState();
        if (state.isCollectOnly()) {
            return false;
        }
        return switch (state.phase()) {
            case SUPPLY, APPROACH, TEND -> stack.is(state.ingredient()) || (state.fuelItem() != null && stack.is(state.fuelItem()));
            case IDLE, DELIVER -> false;
        };
    }

    @Nullable
    private static WorkSiteMarkerBlockEntity resolveActiveKitchen(CompanionEntity companion, ServerLevel level) {
        CompanionCookingState state = companion.getCookingState();
        BlockPos sitePos = state.activeSitePos();
        if (sitePos == null) {
            return null;
        }
        if (!level.isAreaLoaded(sitePos, 0) || !(level.getBlockEntity(sitePos) instanceof WorkSiteMarkerBlockEntity site)) {
            state.clearActiveSite();
            return null;
        }
        if (site.category() != WorkJob.COOKING) {
            site.release(companion);
            state.clearActiveSite();
            return null;
        }
        if (!site.isClaimedBy(companion)) {
            state.clearActiveSite();
            return null;
        }
        return site;
    }

    private static void releaseKitchen(CompanionEntity companion, ServerLevel level, CompanionCookingState state) {
        WorkSiteMarkerBlockEntity site = resolveActiveKitchen(companion, level);
        if (site != null) {
            site.release(companion);
        }
        state.clearActiveSite();
    }

    private static void logIdle(CompanionEntity companion, ServerLevel level, String message, BlockPos sitePos) {
        if (level.getGameTime() % RECURRING_LOG_SAMPLE_TICKS != 0) {
            return;
        }
        Dropzone.LOGGER.info(message, companion.getUUID(), sitePos);
    }
}
