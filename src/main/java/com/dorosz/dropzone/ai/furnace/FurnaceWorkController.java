package com.dorosz.dropzone.ai.furnace;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import javax.annotation.Nullable;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.ai.crafting.CraftPlanner;
import com.dorosz.dropzone.ai.crafting.CraftingRecipes;
import com.dorosz.dropzone.ai.crafting.TableCrafting;
import com.dorosz.dropzone.ai.work.CompanionBreakController;
import com.dorosz.dropzone.ai.work.ControlLossReason;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.homebase.AssignedStorage;
import com.dorosz.dropzone.homebase.ChestTripController;
import com.dorosz.dropzone.homebase.StandingSpots;
import com.dorosz.dropzone.homebase.StorageNetwork;
import com.dorosz.dropzone.worksite.CraftingBill;
import com.dorosz.dropzone.worksite.FurnaceSiteGeometry;
import com.dorosz.dropzone.worksite.StationKind;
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
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.phys.Vec3;

public final class FurnaceWorkController {
    public static final int BILL_BLOCKED_TICKS = 600;
    public static final int WAITING_FOR_MATERIALS_TICKS = 100;
    private static final double STILL_AT_THE_STATION_SQR = 9.0D;
    private static final int CLAIM_RENEWAL_INTERVAL_TICKS = 200;
    public static final int STALL_TICKS = 400;
    public static final int COLLECT_TIMEOUT_TICKS = 100;
    private static final int TEND_GRACE_TICKS = 1200;
    private static final double STATION_ARRIVAL_SQR = 3.0625D;
    private static final double SPEED_MODIFIER = 1.0D;
    private static final int APPROACH_TIMEOUT_TICKS = 200;
    private static final int SUPPLY_TIMEOUT_TICKS = 600;
    private static final int STATION_FAILED_TICKS = 600;
    private static final int RECURRING_LOG_SAMPLE_TICKS = 100;
    private static final int INPUT_SLOT = FurnaceSiteGeometry.INPUT_SLOT;
    private static final int FUEL_SLOT = FurnaceSiteGeometry.FUEL_SLOT;
    private static final int OUTPUT_SLOT = FurnaceSiteGeometry.OUTPUT_SLOT;

    private record Batch(FurnacePlanner.Plan plan, FurnacePlanner.Fuel fuel, BlockPos stationPos, int items) {}

    private record TableBatch(CraftPlanner.Plan plan, BlockPos tablePos) {}

    private record BillPlan(@Nullable Batch furnaceBatch, @Nullable TableBatch tableBatch, String failureReason) {
        static BillPlan furnace(Batch batch) {
            return new BillPlan(batch, null, "");
        }

        static BillPlan table(TableBatch batch) {
            return new BillPlan(null, batch, "");
        }

        static BillPlan failed(String reason) {
            return new BillPlan(null, null, reason);
        }

        boolean isPlanned() {
            return this.furnaceBatch != null || this.tableBatch != null;
        }
    }

    private final FurnaceWorkProfile profile;
    private final String logPrefix;

    public FurnaceWorkController(FurnaceWorkProfile profile) {
        this.profile = profile;
        this.logPrefix = "[" + profile.logTag() + "]";
    }

    public FurnaceWorkState state(CompanionEntity companion) {
        return companion.getFurnaceWorkState(this.profile.job());
    }

    public boolean isActive(CompanionEntity companion) {
        if (!(companion.level() instanceof ServerLevel level)) {
            return false;
        }
        FurnaceWorkState state = this.state(companion);
        if (state.phase() != FurnaceWorkState.Phase.IDLE) {
            return companion.mayWork(this.profile.job());
        }
        long now = level.getGameTime();

        WorkSiteMarkerBlockEntity claimed = this.resolveActiveSite(companion, level);
        List<WorkSiteMarkerBlockEntity> sites = claimed != null
                ? List.of(claimed)
                : WorkSiteFinder.claimableSites(companion, level, this.profile.job(), null, companion.getWorkRadius());
        if (sites.isEmpty()) {
            return false;
        }

        state.pruneExpiredBlockedBills(now);
        Map<Item, Integer> cargoCounts = AssignedStorage.cargoMaterialCounts(companion);
        FurnaceRecipeIndex recipes = FurnaceRecipeIndex.of(level, this.profile);

        for (WorkSiteMarkerBlockEntity site : sites) {
            FurnaceSiteGeometry.Stations found = FurnaceSiteGeometry.findStations(level, site, this.profile.stations(), this.profile.usesCraftingTable());
            if (!found.hasProcessingStation() && found.craftingTable() == null) {
                this.logIdle(companion, level, "{} {} {} at {} has no station of its kind within reach of the marker", site.getBlockPos());
                continue;
            }
            FurnaceSiteGeometry.Stations stations = withoutFailedStations(found, state, now);
            Optional<BlockPos> waiting = stations.stationNeedingCollection(level);
            if (waiting.isPresent()) {
                StationKind kind = FurnaceSiteGeometry.kindAt(level, waiting.get(), this.profile.stations());
                if (kind == null) {
                    continue;
                }
                if (!this.claimSite(companion, state, site, claimed)) {
                    break;
                }
                state.beginCollect(waiting.get(), kind);
                state.setPhase(FurnaceWorkState.Phase.APPROACH);
                Dropzone.LOGGER.info("{} {} collecting what was left in the station at {}", this.logPrefix, companion.getUUID(), waiting.get());
                return true;
            }
            List<CraftingBill> bills = site.craftingBills();
            if (bills.isEmpty()) {
                continue;
            }
            List<StorageNetwork.Source> sources = StorageNetwork.sources(companion, level, site);
            Map<Item, Integer> available = new HashMap<>(cargoCounts);
            StorageNetwork.materialCounts(sources).forEach((item, count) -> available.merge(item, count, Integer::sum));
            for (CraftingBill bill : bills) {
                if (state.isBillBlocked(bill.item(), now)) {
                    continue;
                }
                Item item = BuiltInRegistries.ITEM.get(bill.item());
                if (item == Items.AIR) {
                    continue;
                }
                int wanted = wantedItems(bill, available.getOrDefault(item, 0));
                if (bill.mode() == CraftingBill.Mode.TIMES) {
                    wanted -= alreadyCooking(level, recipes, found, item);
                }
                if (wanted <= 0) {
                    continue;
                }
                BillPlan planned = this.planBill(recipes, level, stations, item, available, wanted, site.stationFuel());
                if (!planned.isPlanned()) {
                    if (state.startWaitingForMaterials(bill.item(), now + WAITING_FOR_MATERIALS_TICKS)) {
                        Dropzone.LOGGER.info(
                                "{} {} cannot make {}: {}, looking again every {} ticks",
                                this.logPrefix, companion.getUUID(), bill.item(), planned.failureReason(), WAITING_FOR_MATERIALS_TICKS
                        );
                    }
                    continue;
                }
                state.stopWaitingForMaterials(bill.item());
                if (!this.claimSite(companion, state, site, claimed)) {
                    break;
                }
                beginBatch(state, bill.item(), planned);
                List<BlockPos> supplyRoute = StorageNetwork.planMaterialWithdrawalRoute(sources, missingSupplies(state, cargoCounts));
                boolean needsSupply = !supplyRoute.isEmpty();
                state.setPhase(needsSupply ? FurnaceWorkState.Phase.SUPPLY : FurnaceWorkState.Phase.APPROACH);
                if (needsSupply) {
                    state.chestVisit().beginRoute(supplyRoute);
                }
                this.logBatchStart(companion, bill.item(), planned, needsSupply);
                return true;
            }
        }

        if (claimed != null) {
            this.logIdle(companion, level, "{} {} has nothing to do right now at the {} at {}, releasing it", claimed.getBlockPos());
            this.releaseSite(companion, level, state);
        }
        return false;
    }

    private static int alreadyCooking(ServerLevel level, FurnaceRecipeIndex recipes, FurnaceSiteGeometry.Stations stations, Item product) {
        int cooking = 0;
        for (BlockPos pos : stations.positions().values()) {
            boolean lit = level.getBlockState(pos).getOptionalValue(AbstractFurnaceBlock.LIT).orElse(false);
            if (!lit || !(level.getBlockEntity(pos) instanceof Container station)) {
                continue;
            }
            ItemStack input = station.getItem(INPUT_SLOT);
            if (input.isEmpty()) {
                continue;
            }
            boolean becomesTheProduct = recipes.recipesFor(product).stream()
                    .anyMatch(option -> option.holder().value().getIngredients().stream().anyMatch(ingredient -> ingredient.test(input)));
            if (becomesTheProduct) {
                cooking += input.getCount();
            }
        }
        return cooking;
    }

    private static FurnaceSiteGeometry.Stations withoutFailedStations(FurnaceSiteGeometry.Stations found, FurnaceWorkState state, long now) {
        Map<StationKind, BlockPos> usable = new HashMap<>();
        found.positions().forEach((kind, pos) -> {
            if (!state.isStationFailed(pos, now)) {
                usable.put(kind, pos);
            }
        });
        BlockPos table = found.craftingTable();
        return new FurnaceSiteGeometry.Stations(found.order(), usable, table != null && state.isStationFailed(table, now) ? null : table);
    }

    private BillPlan planBill(
            FurnaceRecipeIndex recipes, ServerLevel level, FurnaceSiteGeometry.Stations stations, Item target, Map<Item, Integer> available, int wanted,
            Set<ResourceLocation> fuelList
    ) {
        BillPlan furnace = this.planFurnaceBatch(recipes, level, stations, target, available, wanted, fuelList);
        if (furnace.isPlanned() || !this.profile.craftsAtTable(level, target)) {
            return furnace;
        }
        BillPlan table = this.planTableBatch(level, stations.craftingTable(), target, available, wanted);
        return table.isPlanned() || !recipes.isProducible(target) ? table : furnace;
    }

    private BillPlan planFurnaceBatch(
            FurnaceRecipeIndex recipes, ServerLevel level, FurnaceSiteGeometry.Stations stations, Item target, Map<Item, Integer> available, int wanted,
            Set<ResourceLocation> fuelList
    ) {
        boolean recipeFound = false;
        for (StationKind kind : this.profile.stations()) {
            BlockPos stationPos = stations.position(kind);
            if (stationPos == null) {
                continue;
            }
            Optional<FurnacePlanner.Plan> plan = FurnacePlanner.plan(
                    recipes, level.registryAccess(), target, available, wanted, this.profile.maxItemsPerBatch(), kind
            );
            if (plan.isEmpty()) {
                continue;
            }
            recipeFound = true;
            Optional<FurnacePlanner.Fuel> fuel = FurnacePlanner.chooseFuel(fuelList, available, kind, plan.get().items(), plan.get().cookTime());
            if (fuel.isEmpty() || fuel.get().itemsCovered() <= 0) {
                continue;
            }
            int items = Math.min(plan.get().items(), fuel.get().itemsCovered());
            return BillPlan.furnace(new Batch(plan.get(), fuel.get(), stationPos, items));
        }
        return BillPlan.failed(recipeFound
                ? "none of the " + this.profile.siteName() + "'s listed fuels is in cargo or storage"
                : "no recipe a station here can run is satisfiable from cargo and storage");
    }

    private BillPlan planTableBatch(ServerLevel level, @Nullable BlockPos table, Item target, Map<Item, Integer> available, int wanted) {
        if (table == null) {
            return BillPlan.failed("no crafting table is within reach of the " + this.profile.siteName() + "'s marker");
        }
        Optional<CraftPlanner.Plan> plan = CraftPlanner.plan(
                CraftingRecipes.of(level), level.registryAccess(), target, available, wanted, TableCrafting.MAX_CRAFTS_PER_BATCH
        );
        if (plan.isEmpty()) {
            return BillPlan.failed("no crafting-table recipe is satisfiable from cargo and storage");
        }
        return BillPlan.table(new TableBatch(plan.get(), table));
    }

    private static void beginBatch(FurnaceWorkState state, ResourceLocation billItem, BillPlan planned) {
        Batch furnaceBatch = planned.furnaceBatch();
        TableBatch tableBatch = planned.tableBatch();
        if (furnaceBatch != null) {
            state.beginBatch(billItem, furnaceBatch.plan(), furnaceBatch.items(), furnaceBatch.stationPos(), furnaceBatch.fuel());
        } else if (tableBatch != null) {
            state.beginTableBatch(billItem, tableBatch.plan(), tableBatch.tablePos());
        }
    }

    private void logBatchStart(CompanionEntity companion, ResourceLocation billItem, BillPlan planned, boolean needsSupply) {
        Batch furnaceBatch = planned.furnaceBatch();
        TableBatch tableBatch = planned.tableBatch();
        if (furnaceBatch != null) {
            Dropzone.LOGGER.info(
                    "{} {} starting a batch of {} x {} via {} in the {} at {} with {} x {} as fuel (supply trip: {})",
                    this.logPrefix, companion.getUUID(), furnaceBatch.items(), billItem, furnaceBatch.plan().recipe().id(),
                    furnaceBatch.plan().stationKind().displayName(), furnaceBatch.stationPos(), furnaceBatch.fuel().units(),
                    BuiltInRegistries.ITEM.getKey(furnaceBatch.fuel().item()), needsSupply
            );
        } else if (tableBatch != null) {
            Dropzone.LOGGER.info(
                    "{} {} starting a batch of {} x {} via {} at the crafting table at {} ({} per craft, supply trip: {})",
                    this.logPrefix, companion.getUUID(), tableBatch.plan().crafts(), billItem, tableBatch.plan().recipe().id(), tableBatch.tablePos(),
                    tableBatch.plan().resultCount(), needsSupply
            );
        }
    }

    private boolean claimSite(CompanionEntity companion, FurnaceWorkState state, WorkSiteMarkerBlockEntity site, @Nullable WorkSiteMarkerBlockEntity claimed) {
        if (site == claimed) {
            site.renewClaim(companion);
            return true;
        }
        if (!site.tryClaim(companion)) {
            return false;
        }
        state.setActiveSite(site.getBlockPos());
        Dropzone.LOGGER.info("{} {} claimed the {} at {}", this.logPrefix, companion.getUUID(), this.profile.siteName(), site.getBlockPos());
        return true;
    }

    private static Map<Item, Integer> missingSupplies(FurnaceWorkState state, Map<Item, Integer> cargoCounts) {
        if (state.isTableBatch()) {
            return TableCrafting.missingMaterials(state.perCraft(), state.craftsRemaining(), cargoCounts);
        }
        Map<Item, Integer> missing = new HashMap<>();
        Item ingredient = state.ingredient();
        Item fuel = state.fuelItem();
        if (ingredient != null) {
            int shortfall = state.itemsPlanned() - cargoCounts.getOrDefault(ingredient, 0);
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

    public void tick(CompanionEntity companion) {
        if (!(companion.level() instanceof ServerLevel level)) {
            return;
        }
        FurnaceWorkState state = this.state(companion);
        if (state.phase() != FurnaceWorkState.Phase.IDLE && level.getGameTime() % CLAIM_RENEWAL_INTERVAL_TICKS == 0) {
            WorkSiteMarkerBlockEntity site = this.resolveActiveSite(companion, level);
            if (site != null) {
                site.renewClaim(companion);
            }
        }
        switch (state.phase()) {
            case IDLE -> {
            }
            case SUPPLY -> this.tickSupply(companion, level, state);
            case APPROACH -> this.tickApproach(companion, level, state);
            case TEND -> this.tickTend(companion, level, state);
            case CRAFT -> this.tickCraft(companion, level, state);
            case DELIVER -> this.tickDeliver(companion, state);
        }
    }

    private void tickSupply(CompanionEntity companion, ServerLevel level, FurnaceWorkState state) {
        int ticks = state.incrementTripTicks();
        boolean tripOver = ChestTripController.tick(
                companion, ticks, SUPPLY_TIMEOUT_TICKS, state.chestVisit(), chest -> withdrawSupplies(companion, chest, state)
        );
        if (!tripOver) {
            return;
        }
        if (state.isTableBatch()) {
            this.finishTableSupplyTrip(companion, level, state);
            return;
        }
        Map<Item, Integer> cargo = AssignedStorage.cargoMaterialCounts(companion);
        Item ingredient = state.ingredient();
        Item fuel = state.fuelItem();
        int items = ingredient == null ? 0 : Math.min(state.itemsPlanned(), cargo.getOrDefault(ingredient, 0));
        int units = fuel == null ? 0 : Math.min(state.fuelUnits(), cargo.getOrDefault(fuel, 0));
        items = Math.min(items, FurnacePlanner.itemsCoveredBy(units, state.cookTime(), state.fuelBurnTicks()));
        if (items <= 0) {
            this.blockCurrentBill(companion, level, state, "the supply trip did not yield enough material and fuel");
            finishBatch(companion, state);
            return;
        }
        state.setItemsPlanned(items);
        state.setFuelUnits(Math.min(units, FurnacePlanner.unitsFor(items, state.cookTime(), state.fuelBurnTicks())));
        state.setPhase(FurnaceWorkState.Phase.APPROACH);
    }

    private void finishTableSupplyTrip(CompanionEntity companion, ServerLevel level, FurnaceWorkState state) {
        int crafts = Math.min(state.craftsRemaining(), CraftPlanner.maxCraftsFor(state.perCraft(), AssignedStorage.cargoMaterialCounts(companion)));
        if (crafts <= 0) {
            this.blockCurrentBill(companion, level, state, "the supply trip did not yield enough materials");
            finishBatch(companion, state);
            return;
        }
        state.setCraftsRemaining(crafts);
        state.setPhase(FurnaceWorkState.Phase.APPROACH);
    }

    private static void withdrawSupplies(CompanionEntity companion, Container chest, FurnaceWorkState state) {
        if (state.isTableBatch()) {
            TableCrafting.withdrawMaterials(companion, chest, state.perCraft(), state.craftsRemaining());
            return;
        }
        Map<Item, Integer> cargo = AssignedStorage.cargoMaterialCounts(companion);
        withdraw(companion, chest, state.ingredient(), state.itemsPlanned() - cargo.getOrDefault(state.ingredient(), 0));
        withdraw(companion, chest, state.fuelItem(), state.fuelUnits() - cargo.getOrDefault(state.fuelItem(), 0));
    }

    private static void withdraw(CompanionEntity companion, Container chest, @Nullable Item item, int wanted) {
        if (item == null || wanted <= 0) {
            return;
        }
        ItemStack extracted = AssignedStorage.extractMaterial(chest, item, wanted);
        if (extracted.isEmpty()) {
            return;
        }
        ItemStack remainder = AssignedStorage.insertIntoCargo(companion, extracted);
        if (!remainder.isEmpty()) {
            AssignedStorage.insert(chest, remainder);
        }
    }

    private void tickApproach(CompanionEntity companion, ServerLevel level, FurnaceWorkState state) {
        BlockPos station = state.stationPos();
        if (station == null || !this.isStationIntact(level, state)) {
            this.abandonStation(companion, level, state, state.isTableBatch() ? "the crafting table is gone" : "the station is gone");
            return;
        }
        if (isBesideStation(companion, station)) {
            companion.getNavigation().stop();
            state.setPhase(state.isTableBatch() ? FurnaceWorkState.Phase.CRAFT : FurnaceWorkState.Phase.TEND);
            return;
        }
        int ticks = state.incrementApproachTicks();
        if (ChestTripController.readyToRepath(companion, ticks)) {
            BlockPos standPos = BlockPos.containing(StandingSpots.approachTarget(companion, station));
            companion.getNavigation().moveTo(companion.getNavigation().createPath(standPos, 0), SPEED_MODIFIER);
        }
        companion.getLookControl().setLookAt(Vec3.atCenterOf(station));
        if (ticks >= APPROACH_TIMEOUT_TICKS) {
            this.abandonStation(companion, level, state, state.isTableBatch() ? "the crafting table could not be reached" : "the station could not be reached");
        }
    }

    private boolean isStationIntact(ServerLevel level, FurnaceWorkState state) {
        BlockPos station = state.stationPos();
        if (station == null) {
            return false;
        }
        if (state.isTableBatch()) {
            return TableCrafting.isCraftingTable(level, station);
        }
        StationKind kind = state.stationKind();
        return kind != null && FurnaceSiteGeometry.kindAt(level, station, this.profile.stations()) == kind;
    }

    private static boolean isBesideStation(CompanionEntity companion, BlockPos station) {
        return companion.distanceToSqr(Vec3.atBottomCenterOf(station)) <= STATION_ARRIVAL_SQR && !StandingSpots.isStandingOnStation(companion);
    }

    private void tickTend(CompanionEntity companion, ServerLevel level, FurnaceWorkState state) {
        BlockPos station = state.stationPos();
        StationKind kind = state.stationKind();
        if (station == null || kind == null || !this.isStationIntact(level, state) || !(level.getBlockEntity(station) instanceof Container furnace)) {
            this.abandonStation(companion, level, state, "the station is gone");
            return;
        }
        if (companion.distanceToSqr(Vec3.atBottomCenterOf(station)) > STILL_AT_THE_STATION_SQR) {
            state.setPhase(FurnaceWorkState.Phase.APPROACH);
            return;
        }
        companion.getLookControl().setLookAt(Vec3.atCenterOf(station));
        int ticks = state.incrementTendTicks();
        this.collectOutput(companion, level, furnace, state);
        collectSpentFuelContainer(companion, level, furnace, kind, state);
        if (state.isCollectOnly()) {
            if (!FurnaceSiteGeometry.needsCollection(furnace, kind)) {
                this.finishTending(companion, level, state);
            } else if (ticks > COLLECT_TIMEOUT_TICKS) {
                state.markStationFailed(station, level.getGameTime() + STATION_FAILED_TICKS);
                this.finishTending(companion, level, state);
            }
            return;
        }
        ItemStack input = furnace.getItem(INPUT_SLOT);
        Item ingredient = state.ingredient();
        if (ingredient == null || (!input.isEmpty() && !input.is(ingredient))) {
            this.abandonStation(companion, level, state, "the station is busy with someone else's work");
            return;
        }
        loadStation(companion, furnace, state);
        int inputCount = furnace.getItem(INPUT_SLOT).getCount();
        if (inputCount != state.lastInputCount()) {
            state.markInputProgress(inputCount, ticks);
        }
        if (state.loaded() >= state.itemsPlanned() && inputCount == 0 && furnace.getItem(OUTPUT_SLOT).isEmpty()) {
            this.finishTending(companion, level, state);
            return;
        }
        boolean lit = level.getBlockState(station).getOptionalValue(AbstractFurnaceBlock.LIT).orElse(false);
        boolean stalled = !lit && inputCount > 0 && ticks - state.lastProgressTendTick() > STALL_TICKS;
        boolean overdue = ticks > state.itemsPlanned() * state.cookTime() + TEND_GRACE_TICKS;
        if (stalled || overdue) {
            takeBackSupplies(companion, furnace, state);
            this.blockCurrentBill(companion, level, state, stalled ? "the station stopped burning" : "the batch took far longer than it should");
            this.finishTending(companion, level, state);
        }
    }

    private void tickCraft(CompanionEntity companion, ServerLevel level, FurnaceWorkState state) {
        BlockPos table = state.stationPos();
        if (table == null || !this.isStationIntact(level, state)) {
            this.abandonStation(companion, level, state, "the crafting table is gone");
            return;
        }
        if (companion.distanceToSqr(Vec3.atBottomCenterOf(table)) > STILL_AT_THE_STATION_SQR) {
            state.setPhase(FurnaceWorkState.Phase.APPROACH);
            return;
        }
        companion.getLookControl().setLookAt(Vec3.atCenterOf(table));
        if (state.incrementCraftTimer() < TableCrafting.CRAFT_INTERVAL_TICKS) {
            return;
        }
        if (!TableCrafting.craftOnce(companion, level, state.recipeId(), this.logPrefix)) {
            this.blockCurrentBill(companion, level, state, "the recipe no longer matched the materials in cargo");
            finishBatch(companion, state);
            return;
        }
        companion.swing(InteractionHand.MAIN_HAND, true);
        level.playSound(null, table, SoundEvents.ITEM_PICKUP, SoundSource.NEUTRAL, 0.5F, 1.1F);
        state.completeCraft();
        this.applyBillProgress(companion, level, state.billItem(), state, state.resultCount());
        if (state.craftsRemaining() > 0) {
            return;
        }
        this.deliverOrFinish(companion, level, state);
    }

    private void collectOutput(CompanionEntity companion, ServerLevel level, Container furnace, FurnaceWorkState state) {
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
        if (state.isCollectOnly()) {
            this.applyBillProgress(companion, level, BuiltInRegistries.ITEM.getKey(taken.getItem()), state, moved);
        } else if (taken.is(state.result())) {
            this.applyBillProgress(companion, level, state.billItem(), state, moved);
        }
    }

    private static void collectSpentFuelContainer(CompanionEntity companion, ServerLevel level, Container furnace, StationKind kind, FurnaceWorkState state) {
        if (!FurnaceSiteGeometry.holdsSpentFuelContainer(furnace, kind)) {
            return;
        }
        ItemStack spent = furnace.getItem(FUEL_SLOT).copy();
        furnace.setItem(FUEL_SLOT, ItemStack.EMPTY);
        ItemStack remainder = AssignedStorage.insertIntoCargo(companion, spent);
        if (!remainder.isEmpty()) {
            furnace.setItem(FUEL_SLOT, remainder);
        }
        furnace.setChanged();
        if (remainder.getCount() < spent.getCount()) {
            companion.swing(InteractionHand.MAIN_HAND, true);
            level.playSound(null, state.stationPos(), SoundEvents.ITEM_PICKUP, SoundSource.NEUTRAL, 0.5F, 1.1F);
        }
    }

    private static void loadStation(CompanionEntity companion, Container furnace, FurnaceWorkState state) {
        Item ingredient = state.ingredient();
        if (ingredient != null && state.loaded() < state.itemsPlanned()) {
            ItemStack input = furnace.getItem(INPUT_SLOT);
            int want = Math.min(state.itemsPlanned() - state.loaded(), furnace.getMaxStackSize() - input.getCount());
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
        ItemStack extracted = AssignedStorage.extractMaterialFromCargo(companion, item, want);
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

    private static void takeBackSupplies(CompanionEntity companion, Container furnace, FurnaceWorkState state) {
        Item ingredient = state.ingredient();
        Item fuel = state.fuelItem();
        if (ingredient != null && furnace.getItem(INPUT_SLOT).is(ingredient)) {
            takeBackWhatFits(companion, furnace, INPUT_SLOT);
        }
        if (fuel != null && furnace.getItem(FUEL_SLOT).is(fuel)) {
            takeBackWhatFits(companion, furnace, FUEL_SLOT);
        }
    }

    private static void takeBackWhatFits(CompanionEntity companion, Container furnace, int slot) {
        ItemStack taken = furnace.getItem(slot).copy();
        furnace.setItem(slot, AssignedStorage.insertIntoCargo(companion, taken));
        furnace.setChanged();
    }

    private void finishTending(CompanionEntity companion, ServerLevel level, FurnaceWorkState state) {
        popStoredExperience(companion, level, state.stationPos());
        this.deliverOrFinish(companion, level, state);
    }

    private void deliverOrFinish(CompanionEntity companion, ServerLevel level, FurnaceWorkState state) {
        if (CompanionBreakController.hasDepositWork(companion)) {
            state.setPhase(FurnaceWorkState.Phase.DELIVER);
        } else {
            finishBatch(companion, state);
        }
    }

    private static void popStoredExperience(CompanionEntity companion, ServerLevel level, @Nullable BlockPos station) {
        if (station == null || !(level.getBlockEntity(station) instanceof AbstractFurnaceBlockEntity furnace)) {
            return;
        }
        furnace.getRecipesToAwardAndPopExperience(level, companion.position());
        furnace.recipesUsed.clear();
    }

    private void applyBillProgress(CompanionEntity companion, ServerLevel level, @Nullable ResourceLocation billItem, FurnaceWorkState state, int produced) {
        WorkSiteMarkerBlockEntity site = this.resolveActiveSite(companion, level);
        if (billItem == null || site == null) {
            return;
        }
        List<CraftingBill> bills = new ArrayList<>(site.craftingBills());
        for (int index = 0; index < bills.size(); index++) {
            CraftingBill bill = bills.get(index);
            if (!bill.item().equals(billItem) || bill.mode() != CraftingBill.Mode.TIMES) {
                continue;
            }
            int remaining = bill.count() - produced;
            if (remaining <= 0) {
                bills.remove(index);
                if (state.isTableBatch()) {
                    state.setCraftsRemaining(0);
                }
                Dropzone.LOGGER.info(
                        "{} {} finished the one-time bill for {} at the {} at {}", this.logPrefix, companion.getUUID(), billItem, this.profile.siteName(),
                        site.getBlockPos()
                );
            } else {
                bills.set(index, bill.withCount(remaining));
            }
            site.setCraftingBills(bills);
            return;
        }
    }

    private void tickDeliver(CompanionEntity companion, FurnaceWorkState state) {
        int ticks = state.incrementTripTicks();
        if (CompanionBreakController.tickDepositTrip(companion, ticks, state.chestVisit())) {
            finishBatch(companion, state);
        }
    }

    private static void finishBatch(CompanionEntity companion, FurnaceWorkState state) {
        state.clearBatch();
        companion.markWorkCheckpoint();
    }

    private void abandonStation(CompanionEntity companion, ServerLevel level, FurnaceWorkState state, String reason) {
        Dropzone.LOGGER.info("{} {} abandoning its batch: {}", this.logPrefix, companion.getUUID(), reason);
        BlockPos station = state.stationPos();
        if (station != null) {
            state.markStationFailed(station, level.getGameTime() + STATION_FAILED_TICKS);
        }
        finishBatch(companion, state);
    }

    private void blockBill(CompanionEntity companion, FurnaceWorkState state, ResourceLocation billItem, long now, String reason) {
        state.blockBill(billItem, now + BILL_BLOCKED_TICKS);
        Dropzone.LOGGER.info("{} {} cannot make {}: {}, retrying in {} ticks", this.logPrefix, companion.getUUID(), billItem, reason, BILL_BLOCKED_TICKS);
    }

    private void blockCurrentBill(CompanionEntity companion, ServerLevel level, FurnaceWorkState state, String reason) {
        ResourceLocation billItem = state.billItem();
        if (billItem != null) {
            this.blockBill(companion, state, billItem, level.getGameTime(), reason);
        }
    }

    public void onLoseControl(CompanionEntity companion, ControlLossReason reason) {
        FurnaceWorkState state = this.state(companion);
        ChestTripController.abandon(companion, state.chestVisit());
        if (reason == ControlLossReason.INTERRUPTED) {
            if (state.phase() == FurnaceWorkState.Phase.SUPPLY) {
                state.clearBatch();
            }
            return;
        }
        if (companion.level() instanceof ServerLevel level) {
            this.releaseSite(companion, level, state);
        }
        state.clearBatch();
    }

    public void debugReset(CompanionEntity companion) {
        FurnaceWorkState state = this.state(companion);
        ChestTripController.abandon(companion, state.chestVisit());
        state.reset();
    }

    public boolean isReservedSupply(CompanionEntity companion, ItemStack stack) {
        FurnaceWorkState state = this.state(companion);
        if (state.isCollectOnly() || !companion.mayWork(this.profile.job())) {
            return false;
        }
        return switch (state.phase()) {
            case SUPPLY, APPROACH, TEND, CRAFT -> state.isTableBatch()
                    ? state.perCraft().containsKey(stack.getItem())
                    : stack.is(state.ingredient()) || (state.fuelItem() != null && stack.is(state.fuelItem()));
            case IDLE, DELIVER -> false;
        };
    }

    @Nullable
    private WorkSiteMarkerBlockEntity resolveActiveSite(CompanionEntity companion, ServerLevel level) {
        FurnaceWorkState state = this.state(companion);
        BlockPos sitePos = state.activeSitePos();
        if (sitePos == null) {
            return null;
        }
        if (!level.isAreaLoaded(sitePos, 0) || !(level.getBlockEntity(sitePos) instanceof WorkSiteMarkerBlockEntity site)) {
            state.clearActiveSite();
            return null;
        }
        if (site.category() != this.profile.job()) {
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

    private void releaseSite(CompanionEntity companion, ServerLevel level, FurnaceWorkState state) {
        WorkSiteMarkerBlockEntity site = this.resolveActiveSite(companion, level);
        if (site != null) {
            site.release(companion);
        }
        state.clearActiveSite();
    }

    private void logIdle(CompanionEntity companion, ServerLevel level, String message, BlockPos sitePos) {
        if (level.getGameTime() % RECURRING_LOG_SAMPLE_TICKS != 0) {
            return;
        }
        Dropzone.LOGGER.info(message, this.logPrefix, companion.getUUID(), this.profile.siteName(), sitePos);
    }
}
