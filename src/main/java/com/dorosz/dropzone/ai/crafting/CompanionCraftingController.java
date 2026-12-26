package com.dorosz.dropzone.ai.crafting;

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
import com.dorosz.dropzone.worksite.WorkSiteFinder;
import com.dorosz.dropzone.worksite.WorkSiteMarkerBlockEntity;
import com.dorosz.dropzone.worksite.WorkshopGeometry;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

public final class CompanionCraftingController {
    private CompanionCraftingController() {}

    public static final int BILL_BLOCKED_TICKS = 600;
    public static final int WAITING_FOR_MATERIALS_TICKS = 100;
    private static final double STILL_AT_THE_TABLE_SQR = 9.0D;
    private static final int CLAIM_RENEWAL_INTERVAL_TICKS = 200;
    private static final double TABLE_ARRIVAL_SQR = 3.0625D;
    private static final double SPEED_MODIFIER = 1.0D;
    private static final int APPROACH_TIMEOUT_TICKS = 200;
    private static final int SUPPLY_TIMEOUT_TICKS = 600;
    private static final int TABLE_FAILED_TICKS = 600;
    private static final int RECURRING_LOG_SAMPLE_TICKS = 100;

    public static boolean isActive(CompanionEntity companion) {
        if (!(companion.level() instanceof ServerLevel level)) {
            return false;
        }
        CompanionCraftingState state = companion.getCraftingState();
        if (state.phase() != CompanionCraftingState.Phase.IDLE) {
            return companion.mayWork(WorkJob.CRAFTING);
        }
        long now = level.getGameTime();
        if (state.tableFailedUntilTick() > now) {
            releaseWorkshop(companion, level, state);
            return false;
        }

        WorkSiteMarkerBlockEntity claimed = resolveActiveWorkshop(companion, level);
        List<WorkSiteMarkerBlockEntity> workshops = claimed != null
                ? List.of(claimed)
                : WorkSiteFinder.claimableSites(companion, level, WorkJob.CRAFTING, null, companion.getWorkRadius());
        if (workshops.isEmpty()) {
            return false;
        }

        state.pruneExpiredBlockedBills(now);
        Map<Item, Integer> cargoCounts = AssignedStorage.cargoMaterialCounts(companion);
        CraftingRecipes recipes = CraftingRecipes.of(level);

        for (WorkSiteMarkerBlockEntity workshop : workshops) {
            List<CraftingBill> bills = workshop.craftingBills();
            if (bills.isEmpty()) {
                continue;
            }
            Optional<BlockPos> table = WorkshopGeometry.findCraftingTable(level, workshop);
            if (table.isEmpty()) {
                logIdle(companion, level, "[dropzone-crafting] {} workshop at {} has no crafting table within reach of the marker", workshop.getBlockPos());
                continue;
            }
            List<StorageNetwork.Source> sources = StorageNetwork.sources(companion, level, workshop);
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
                if (wanted <= 0) {
                    continue;
                }
                Optional<CraftPlanner.Plan> plan = CraftPlanner.plan(recipes, level.registryAccess(), item, available, wanted, TableCrafting.MAX_CRAFTS_PER_BATCH);
                if (plan.isEmpty()) {
                    if (state.startWaitingForMaterials(bill.item(), now + WAITING_FOR_MATERIALS_TICKS)) {
                        Dropzone.LOGGER.info(
                                "[dropzone-crafting] {} cannot craft {}: no recipe is satisfiable from cargo and the assigned chest, looking again every {} ticks",
                                companion.getUUID(), bill.item(), WAITING_FOR_MATERIALS_TICKS
                        );
                    }
                    continue;
                }
                state.stopWaitingForMaterials(bill.item());
                if (workshop != claimed) {
                    if (!workshop.tryClaim(companion)) {
                        break;
                    }
                    state.setActiveSite(workshop.getBlockPos());
                    Dropzone.LOGGER.info("[dropzone-crafting] {} claimed workshop at {} (table at {})", companion.getUUID(), workshop.getBlockPos(), table.get());
                } else {
                    workshop.renewClaim(companion);
                }
                state.beginBatch(bill.item(), plan.get(), table.get());
                List<BlockPos> supplyRoute = StorageNetwork.planMaterialWithdrawalRoute(
                        sources, TableCrafting.missingMaterials(plan.get().perCraft(), plan.get().crafts(), cargoCounts)
                );
                boolean needsSupply = !supplyRoute.isEmpty();
                state.setPhase(needsSupply ? CompanionCraftingState.Phase.SUPPLY : CompanionCraftingState.Phase.APPROACH);
                if (needsSupply) {
                    state.chestVisit().beginRoute(supplyRoute);
                }
                Dropzone.LOGGER.info(
                        "[dropzone-crafting] {} starting a batch of {} x {} via {} ({} per craft, supply trip: {})",
                        companion.getUUID(), plan.get().crafts(), bill.item(), plan.get().recipe().id(), plan.get().resultCount(), needsSupply
                );
                return true;
            }
        }

        if (claimed != null) {
            logIdle(companion, level, "[dropzone-crafting] {} has nothing craftable right now at workshop {}, releasing it", claimed.getBlockPos());
            releaseWorkshop(companion, level, state);
        }
        return false;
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
        CompanionCraftingState state = companion.getCraftingState();
        if (state.phase() != CompanionCraftingState.Phase.IDLE && level.getGameTime() % CLAIM_RENEWAL_INTERVAL_TICKS == 0) {
            WorkSiteMarkerBlockEntity workshop = resolveActiveWorkshop(companion, level);
            if (workshop != null) {
                workshop.renewClaim(companion);
            }
        }
        switch (state.phase()) {
            case IDLE -> {
            }
            case SUPPLY -> tickSupply(companion, level, state);
            case APPROACH -> tickApproach(companion, level, state);
            case CRAFT -> tickCraft(companion, level, state);
            case DELIVER -> tickDeliver(companion, state);
        }
    }

    private static void tickSupply(CompanionEntity companion, ServerLevel level, CompanionCraftingState state) {
        int ticks = state.incrementTripTicks();
        boolean tripOver = ChestTripController.tick(
                companion, ticks, SUPPLY_TIMEOUT_TICKS, state.chestVisit(),
                chest -> TableCrafting.withdrawMaterials(companion, chest, state.perCraft(), state.craftsRemaining())
        );
        if (!tripOver) {
            return;
        }
        int crafts = Math.min(state.craftsRemaining(), CraftPlanner.maxCraftsFor(state.perCraft(), AssignedStorage.cargoMaterialCounts(companion)));
        if (crafts <= 0) {
            blockCurrentBill(companion, level, state, "the supply trip did not yield enough materials");
            finishBatch(companion, state);
            return;
        }
        state.setCraftsRemaining(crafts);
        state.setPhase(CompanionCraftingState.Phase.APPROACH);
    }

    private static void tickApproach(CompanionEntity companion, ServerLevel level, CompanionCraftingState state) {
        BlockPos table = state.tablePos();
        if (table == null || !TableCrafting.isCraftingTable(level, table)) {
            abandonTable(companion, level, state, "the crafting table is gone");
            return;
        }
        if (isBesideTable(companion, table)) {
            companion.getNavigation().stop();
            state.setPhase(CompanionCraftingState.Phase.CRAFT);
            return;
        }
        int ticks = state.incrementApproachTicks();
        if (ChestTripController.readyToRepath(companion, ticks)) {
            BlockPos standPos = BlockPos.containing(StandingSpots.approachTarget(companion, table));
            companion.getNavigation().moveTo(companion.getNavigation().createPath(standPos, 0), SPEED_MODIFIER);
        }
        companion.getLookControl().setLookAt(Vec3.atCenterOf(table));
        if (ticks >= APPROACH_TIMEOUT_TICKS) {
            abandonTable(companion, level, state, "the crafting table could not be reached");
        }
    }

    private static boolean isBesideTable(CompanionEntity companion, BlockPos table) {
        return companion.distanceToSqr(Vec3.atBottomCenterOf(table)) <= TABLE_ARRIVAL_SQR && !StandingSpots.isStandingOnStation(companion);
    }

    private static void tickCraft(CompanionEntity companion, ServerLevel level, CompanionCraftingState state) {
        BlockPos table = state.tablePos();
        if (table == null || !TableCrafting.isCraftingTable(level, table)) {
            abandonTable(companion, level, state, "the crafting table is gone");
            return;
        }
        if (companion.distanceToSqr(Vec3.atBottomCenterOf(table)) > STILL_AT_THE_TABLE_SQR) {
            state.setPhase(CompanionCraftingState.Phase.APPROACH);
            return;
        }
        companion.getLookControl().setLookAt(Vec3.atCenterOf(table));
        if (state.incrementCraftTimer() < TableCrafting.CRAFT_INTERVAL_TICKS) {
            return;
        }
        if (!TableCrafting.craftOnce(companion, level, state.recipeId(), "[dropzone-crafting]")) {
            blockCurrentBill(companion, level, state, "the recipe no longer matched the materials in cargo");
            finishBatch(companion, state);
            return;
        }
        companion.swing(InteractionHand.MAIN_HAND, true);
        level.playSound(null, table, SoundEvents.ITEM_PICKUP, SoundSource.NEUTRAL, 0.5F, 1.1F);
        state.completeCraft();
        applyBillProgress(companion, level, state);
        if (state.craftsRemaining() > 0) {
            return;
        }
        if (CompanionBreakController.hasDepositWork(companion)) {
            state.setPhase(CompanionCraftingState.Phase.DELIVER);
        } else {
            finishBatch(companion, state);
        }
    }

    private static void applyBillProgress(CompanionEntity companion, ServerLevel level, CompanionCraftingState state) {
        ResourceLocation billItem = state.billItem();
        WorkSiteMarkerBlockEntity workshop = resolveActiveWorkshop(companion, level);
        if (billItem == null || workshop == null) {
            return;
        }
        List<CraftingBill> bills = new ArrayList<>(workshop.craftingBills());
        for (int index = 0; index < bills.size(); index++) {
            CraftingBill bill = bills.get(index);
            if (!bill.item().equals(billItem) || bill.mode() != CraftingBill.Mode.TIMES) {
                continue;
            }
            int remaining = bill.count() - state.resultCount();
            if (remaining <= 0) {
                bills.remove(index);
                state.setCraftsRemaining(0);
                Dropzone.LOGGER.info("[dropzone-crafting] {} finished the one-time bill for {} at workshop {}", companion.getUUID(), billItem, workshop.getBlockPos());
            } else {
                bills.set(index, bill.withCount(remaining));
            }
            workshop.setCraftingBills(bills);
            return;
        }
    }

    private static void tickDeliver(CompanionEntity companion, CompanionCraftingState state) {
        int ticks = state.incrementTripTicks();
        if (CompanionBreakController.tickDepositTrip(companion, ticks, state.chestVisit())) {
            finishBatch(companion, state);
        }
    }

    private static void finishBatch(CompanionEntity companion, CompanionCraftingState state) {
        state.clearBatch();
        companion.markWorkCheckpoint();
    }

    private static void abandonTable(CompanionEntity companion, ServerLevel level, CompanionCraftingState state, String reason) {
        Dropzone.LOGGER.info("[dropzone-crafting] {} abandoning its batch: {}", companion.getUUID(), reason);
        state.markTableFailed(level.getGameTime() + TABLE_FAILED_TICKS);
        finishBatch(companion, state);
    }

    private static void blockCurrentBill(CompanionEntity companion, ServerLevel level, CompanionCraftingState state, String reason) {
        ResourceLocation billItem = state.billItem();
        if (billItem == null) {
            return;
        }
        state.blockBill(billItem, level.getGameTime() + BILL_BLOCKED_TICKS);
        Dropzone.LOGGER.info("[dropzone-crafting] {} set the bill for {} aside: {}", companion.getUUID(), billItem, reason);
    }

    public static void onLoseControl(CompanionEntity companion, ControlLossReason reason) {
        CompanionCraftingState state = companion.getCraftingState();
        ChestTripController.abandon(companion, state.chestVisit());
        if (reason == ControlLossReason.INTERRUPTED) {
            if (state.phase() == CompanionCraftingState.Phase.SUPPLY) {
                state.clearBatch();
            }
            return;
        }
        if (companion.level() instanceof ServerLevel level) {
            releaseWorkshop(companion, level, state);
        }
        state.clearBatch();
    }

    public static void debugReset(CompanionEntity companion) {
        CompanionCraftingState state = companion.getCraftingState();
        ChestTripController.abandon(companion, state.chestVisit());
        state.reset();
    }

    public static boolean isReservedMaterial(CompanionEntity companion, ItemStack stack) {
        CompanionCraftingState state = companion.getCraftingState();
        if (!companion.mayWork(WorkJob.CRAFTING)) {
            return false;
        }
        return switch (state.phase()) {
            case SUPPLY, APPROACH, CRAFT -> state.perCraft().containsKey(stack.getItem());
            case IDLE, DELIVER -> false;
        };
    }

    @Nullable
    private static WorkSiteMarkerBlockEntity resolveActiveWorkshop(CompanionEntity companion, ServerLevel level) {
        CompanionCraftingState state = companion.getCraftingState();
        BlockPos sitePos = state.activeSitePos();
        if (sitePos == null) {
            return null;
        }
        if (!level.isAreaLoaded(sitePos, 0) || !(level.getBlockEntity(sitePos) instanceof WorkSiteMarkerBlockEntity site)) {
            state.clearActiveSite();
            return null;
        }
        if (site.category() != WorkJob.CRAFTING) {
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

    private static void releaseWorkshop(CompanionEntity companion, ServerLevel level, CompanionCraftingState state) {
        WorkSiteMarkerBlockEntity site = resolveActiveWorkshop(companion, level);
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
