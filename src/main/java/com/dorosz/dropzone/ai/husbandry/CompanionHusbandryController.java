package com.dorosz.dropzone.ai.husbandry;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;

import javax.annotation.Nullable;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.ai.CompanionFakePlayer;
import com.dorosz.dropzone.ai.work.CompanionBreakController;
import com.dorosz.dropzone.ai.work.ControlLossReason;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.WorkJob;
import com.dorosz.dropzone.homebase.AssignedStorage;
import com.dorosz.dropzone.homebase.ChestTripController;
import com.dorosz.dropzone.homebase.StorageNetwork;
import com.dorosz.dropzone.worksite.HusbandryGeometry;
import com.dorosz.dropzone.worksite.WorkSiteMarkerBlockEntity;
import com.dorosz.dropzone.worksite.WorkSiteRegistry;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.Chicken;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ShearsItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import net.neoforged.neoforge.common.IShearable;
import net.neoforged.neoforge.common.util.FakePlayer;

public final class CompanionHusbandryController {
    private CompanionHusbandryController() {}

    private static final int RECURRING_LOG_SAMPLE_TICKS = 100;
    private static final String MILKER_LABEL = "dropzone-milker";
    private static final String BREEDER_LABEL = "dropzone-breeder";
    private static final double SPEED_MODIFIER = 1.0D;
    private static final double WORK_RANGE_SQR = 25.0D;
    private static final double TIGHT_RANGE_SQR = 4.0D;
    private static final int APPROACH_TIMEOUT_TICKS = 100;
    public static final int MILK_TICKS = 16;
    public static final int SHEAR_TICKS = 16;
    public static final int SLAUGHTER_TICKS = 16;
    public static final int FEED_TICKS = 10;
    public static final int COAX_AN_EGG_TICKS = 10;
    public static final int EGG_PICKUP_PATIENCE_TICKS = 40;
    private static final int TICKS_BETWEEN_ARM_SWINGS = 8;
    public static final long MILK_AGAIN_AFTER_TICKS = 6000L;
    public static final long COAX_AN_EGG_AGAIN_AFTER_TICKS = 3000L;
    private static final String MILKED_AT_TAG = "dropzone_milked_at";
    private static final String COAXED_AN_EGG_AT_TAG = "dropzone_coaxed_an_egg_at";
    private static final int DROPS_TRAVEL_TIMEOUT_TICKS = 60;
    private static final int DROPS_SETTLE_TICKS = 10;
    private static final long SLAUGHTER_STARVATION_TICKS = 200L;
    private static final long CARGO_DEPOSIT_CHECK_INTERVAL_TICKS = 1200L;

    public static final int[] SLAUGHTER_THRESHOLD_STEPS = {4, 6, 8, 10, 12};

    private static final int MILK_TOGGLE_INDEX = 0;
    private static final int SHEAR_TOGGLE_INDEX = 1;
    private static final int EGGS_TOGGLE_INDEX = 2;
    private static final int SLAUGHTER_TOGGLE_INDEX = 3;
    private static final int BREED_TOGGLE_INDEX = 4;

    private static final EntityType<?>[] SLAUGHTER_SPECIES = {
            EntityType.COW, EntityType.SHEEP, EntityType.CHICKEN, EntityType.PIG, EntityType.RABBIT
    };

    public static final int MAX_REACHABILITY_PROBES_PER_SEARCH = 5;

    private record TargetAndAction(UUID uuid, CompanionHusbandryState.Action action) {}

    private static final class ProbeBudget {
        private int remaining = MAX_REACHABILITY_PROBES_PER_SEARCH;

        private boolean tryConsume() {
            if (this.remaining <= 0) {
                return false;
            }
            this.remaining--;
            return true;
        }
    }

    public static boolean isActive(CompanionEntity companion) {
        if (!(companion.level() instanceof ServerLevel level)) {
            return false;
        }
        CompanionHusbandryState state = companion.getHusbandryState();
        if (state.isWithdrawing() || state.pendingDropsPos() != null) {
            return true;
        }
        UUID targetUuid = state.targetEntityUuid();
        CompanionHusbandryState.Action action = state.action();
        if (targetUuid != null && action != null) {
            Entity target = level.getEntity(targetUuid);
            if (isStillValidTarget(companion, level, target, action)) {
                return true;
            }
            state.clearTarget();
        }
        Optional<TargetAndAction> found = findTargetAtClaimedSite(companion, level);
        if (found.isPresent()) {
            state.setTarget(found.get().uuid(), found.get().action());
            return true;
        }
        return state.isWithdrawing();
    }

    public static void onGainControl(CompanionEntity companion) {
    }

    public static void tick(CompanionEntity companion) {
        if (!(companion.level() instanceof ServerLevel level)) {
            return;
        }
        CompanionHusbandryState state = companion.getHusbandryState();

        BlockPos dropsPos = state.pendingDropsPos();
        if (dropsPos != null) {
            tickDropsLoiter(companion, state, dropsPos);
            return;
        }

        if (state.isWithdrawing()) {
            int ticks = state.incrementWithdrawTicks();
            boolean tripOver = HusbandrySupplyController.tick(companion, ticks, state.chestVisit());
            if (tripOver) {
                state.setWithdrawing(false);
                state.setLastWithdrawAttemptTick(level.getGameTime());
                companion.markWorkCheckpoint();
            }
            return;
        }

        UUID targetUuid = state.targetEntityUuid();
        CompanionHusbandryState.Action action = state.action();
        if (targetUuid == null || action == null) {
            return;
        }
        Entity target = level.getEntity(targetUuid);
        if (!isStillValidTarget(companion, level, target, action)) {
            state.failedTargets().recordFailure(targetUuid);
            state.clearTarget();
            return;
        }

        double rangeSqr = rangeSqrFor(action);
        if (companion.distanceToSqr(target) > rangeSqr) {
            int ticks = state.incrementApproachTicks();
            if (ChestTripController.readyToRepath(companion, ticks)) {
                companion.getNavigation().moveTo(companion.getNavigation().createPath(target, 1), SPEED_MODIFIER);
            }
            companion.getLookControl().setLookAt(target);
            if (ticks >= APPROACH_TIMEOUT_TICKS) {
                state.failedTargets().recordFailure(targetUuid);
                state.clearTarget();
                companion.markWorkCheckpoint();
            }
            return;
        }

        int handsOnTicks = state.incrementHandsOnTicks();
        if (action == CompanionHusbandryState.Action.COLLECT_EGG) {
            if (handsOnTicks < EGG_PICKUP_PATIENCE_TICKS) {
                if (ChestTripController.readyToRepath(companion, handsOnTicks)) {
                    companion.getNavigation().moveTo(target.getX(), target.getY(), target.getZ(), SPEED_MODIFIER);
                }
                return;
            }
            state.failedTargets().recordFailure(targetUuid);
            state.clearTarget();
            companion.markWorkCheckpoint();
            return;
        }
        if (handsOnTicks < ticksToFinish(action)) {
            companion.getNavigation().stop();
            companion.getLookControl().setLookAt(target);
            if (handsOnTicks % TICKS_BETWEEN_ARM_SWINGS == 1) {
                companion.swing(InteractionHand.MAIN_HAND);
            }
            return;
        }

        boolean succeeded = switch (action) {
            case MILK -> target instanceof Cow cow && tryMilk(companion, level, cow);
            case SHEAR -> target instanceof Sheep sheep && tryShear(companion, level, sheep);
            case COLLECT_EGG -> true;
            case FORCE_LAY -> target instanceof Chicken chicken && tryForceLay(level, chicken);
            case BREED -> target instanceof Animal animal && tryBreed(companion, level, animal);
            case SLAUGHTER -> target instanceof Animal animal && trySlaughter(companion, level, animal, state);
        };
        state.clearTarget();
        if (!succeeded) {
            state.failedTargets().recordFailure(targetUuid);
        }
        if (state.pendingDropsPos() == null) {
            companion.markWorkCheckpoint();
        }
    }

    public static int ticksToFinish(CompanionHusbandryState.Action action) {
        return switch (action) {
            case MILK -> MILK_TICKS;
            case SHEAR -> SHEAR_TICKS;
            case SLAUGHTER -> SLAUGHTER_TICKS;
            case BREED -> FEED_TICKS;
            case FORCE_LAY -> COAX_AN_EGG_TICKS;
            case COLLECT_EGG -> EGG_PICKUP_PATIENCE_TICKS;
        };
    }

    public static void tickThroughTheTargetInHand(CompanionEntity companion) {
        tick(companion);
        while (companion.getHusbandryState().isWorkingTheTarget()) {
            tick(companion);
        }
    }

    private static boolean isRestedSince(Entity animal, String tag, long now, long restTicks) {
        return !animal.getPersistentData().contains(tag) || now - animal.getPersistentData().getLong(tag) >= restTicks;
    }

    private static void tickDropsLoiter(CompanionEntity companion, CompanionHusbandryState state, BlockPos dropsPos) {
        if (companion.position().distanceToSqr(Vec3.atCenterOf(dropsPos)) > TIGHT_RANGE_SQR) {
            int ticks = state.incrementDropsTravelTicks();
            if (ChestTripController.readyToRepath(companion, ticks)) {
                companion.getNavigation().moveTo(dropsPos.getX() + 0.5D, dropsPos.getY(), dropsPos.getZ() + 0.5D, SPEED_MODIFIER);
            }
            if (ticks >= DROPS_TRAVEL_TIMEOUT_TICKS) {
                state.clearPendingDrops();
                companion.markWorkCheckpoint();
            }
            return;
        }
        if (state.incrementDropsSettleTicks() >= DROPS_SETTLE_TICKS) {
            state.clearPendingDrops();
            companion.markWorkCheckpoint();
        }
    }

    public static void onLoseControl(CompanionEntity companion, ControlLossReason reason) {
        CompanionHusbandryState state = companion.getHusbandryState();
        ChestTripController.abandon(companion, state.chestVisit());
        state.clearTarget();
        if (reason != ControlLossReason.INTERRUPTED) {
            WorkSiteMarkerBlockEntity site = resolveActiveHusbandrySite(companion, companion.level());
            if (site != null) {
                site.release(companion);
            }
            state.clearActiveSite();
            state.clearPendingDrops();
            state.setWithdrawing(false);
        }
    }

    public static void debugReset(CompanionEntity companion) {
        CompanionHusbandryState state = companion.getHusbandryState();
        ChestTripController.abandon(companion, state.chestVisit());
        state.reset();
    }

    private static double rangeSqrFor(CompanionHusbandryState.Action action) {
        return switch (action) {
            case MILK, SHEAR, BREED, SLAUGHTER -> WORK_RANGE_SQR;
            case COLLECT_EGG, FORCE_LAY -> TIGHT_RANGE_SQR;
        };
    }

    private static boolean isStillValidTarget(
            CompanionEntity companion, ServerLevel level, @Nullable Entity target, @Nullable CompanionHusbandryState.Action action
    ) {
        if (action == null || target == null || !target.isAlive()) {
            return false;
        }
        WorkSiteMarkerBlockEntity site = resolveActiveHusbandrySite(companion, level);
        if (site == null) {
            return false;
        }
        if (!HusbandryGeometry.penBounds(site).contains(target.position())) {
            return false;
        }
        return switch (action) {
            case MILK -> target instanceof Cow cow && isMilkable(level, cow);
            case SHEAR -> target instanceof Sheep sheep && isEligibleAnimal(sheep) && sheep.readyForShearing();
            case COLLECT_EGG -> target instanceof ItemEntity itemEntity && itemEntity.getItem().is(Items.EGG);
            case FORCE_LAY -> target instanceof Chicken chicken && canBeCoaxedToLay(level, chicken);
            case BREED -> target instanceof Animal animal && isBreedable(animal);
            case SLAUGHTER -> target instanceof Animal animal && isEligibleAnimal(animal);
        };
    }

    private static boolean isEligibleAnimal(Animal animal) {
        return animal.isAlive() && !animal.isBaby() && !animal.hasCustomName() && !animal.isLeashed();
    }

    private static boolean isMilkable(ServerLevel level, Cow cow) {
        return cow.getType() == EntityType.COW && isEligibleAnimal(cow)
                && isRestedSince(cow, MILKED_AT_TAG, level.getGameTime(), MILK_AGAIN_AFTER_TICKS);
    }

    private static boolean canBeCoaxedToLay(ServerLevel level, Chicken chicken) {
        return !chicken.isChickenJockey() && isEligibleAnimal(chicken)
                && isRestedSince(chicken, COAXED_AN_EGG_AT_TAG, level.getGameTime(), COAX_AN_EGG_AGAIN_AFTER_TICKS);
    }

    public static boolean isMilkingEnabled(CompanionEntity companion) {
        return companion.mayWork(WorkJob.HUSBANDRY) && isTaskEnabled(companion, MILK_TOGGLE_INDEX);
    }

    private static boolean isBreedable(Animal animal) {
        return isEligibleAnimal(animal) && animal.getAge() == 0 && animal.canFallInLove();
    }

    @Nullable
    private static Item breedingFoodFor(EntityType<?> type) {
        if (type == EntityType.COW || type == EntityType.SHEEP) {
            return Items.WHEAT;
        }
        if (type == EntityType.PIG || type == EntityType.RABBIT) {
            return Items.CARROT;
        }
        if (type == EntityType.CHICKEN) {
            return Items.WHEAT_SEEDS;
        }
        return null;
    }

    private static int countEligibleAdults(ServerLevel level, WorkSiteMarkerBlockEntity site, EntityType<?> type) {
        AABB area = HusbandryGeometry.penBounds(site);
        return level.getEntities(
                (Entity) null, area, entity -> entity.getType() == type && entity instanceof Animal animal && animal.isAlive() && !animal.isBaby()
        ).size();
    }

    private static boolean shouldVisitChestForCargo(CompanionEntity companion, ServerLevel level, CompanionHusbandryState state) {
        if (state.lastCargoDepositCheckTick() != Long.MIN_VALUE
                && level.getGameTime() - state.lastCargoDepositCheckTick() < CARGO_DEPOSIT_CHECK_INTERVAL_TICKS) {
            return false;
        }
        state.markCargoDepositChecked(level.getGameTime());
        return CompanionBreakController.hasDepositWork(companion);
    }

    public static boolean isBreedAnimalsEnabled(CompanionEntity companion) {
        return companion.mayWork(WorkJob.HUSBANDRY) && isTaskEnabled(companion, BREED_TOGGLE_INDEX);
    }

    public static boolean isReservedBreedingFeed(CompanionEntity companion, ItemStack stack) {
        if (!isBreedAnimalsEnabled(companion)) {
            return false;
        }
        boolean isFeed = stack.is(Items.WHEAT) || stack.is(Items.CARROT) || stack.is(Items.WHEAT_SEEDS);
        return isFeed && isFirstCargoStackOfItsKind(companion, stack);
    }

    private static boolean isFirstCargoStackOfItsKind(CompanionEntity companion, ItemStack stack) {
        for (int slot = CompanionEntity.HOTBAR_SIZE; slot < companion.getInventory().getContainerSize(); slot++) {
            ItemStack carried = companion.getInventory().getItem(slot);
            if (carried.is(stack.getItem())) {
                return carried == stack;
            }
        }
        return false;
    }

    public static boolean isReservedMilkingBucket(CompanionEntity companion, ItemStack stack) {
        return stack.is(Items.BUCKET) && companion.mayWork(WorkJob.HUSBANDRY) && isTaskEnabled(companion, MILK_TOGGLE_INDEX);
    }

    private static Optional<TargetAndAction> findTargetAtClaimedSite(CompanionEntity companion, ServerLevel level) {
        CompanionHusbandryState state = companion.getHusbandryState();

        if (shouldVisitChestForCargo(companion, level, state)) {
            Dropzone.LOGGER.info("[dropzone-husbandry] {} has cargo to drop off, heading to its home chest", companion.getUUID());
            state.setWithdrawing(true);
            return Optional.empty();
        }

        WorkSiteMarkerBlockEntity site = resolveActiveHusbandrySite(companion, level);

        if (site != null) {
            site.renewClaim(companion);
            Optional<TargetAndAction> target = findTarget(companion, level, site);
            if (target.isPresent() && target.get().action() != CompanionHusbandryState.Action.MILK) {
                site.markHusbandryReady(level.getGameTime());
                return target;
            }
            if (state.isWithdrawing()) {
                return Optional.empty();
            }
            site.clearHusbandryReady();
            logHusbandryIdle(
                    companion, level, "[dropzone-husbandry] {} pen at {} has no queued work left, checking the rest of the queue",
                    site.getBlockPos()
            );
            site.release(companion);
            state.clearActiveSite();
        }

        Optional<SiteAndTarget> queued = findQueuedSite(companion, level);
        if (queued.isEmpty()) {
            return Optional.empty();
        }
        SiteAndTarget picked = queued.get();
        if (!picked.site().tryClaim(companion)) {
            return Optional.empty();
        }
        state.setActiveSite(picked.site().getBlockPos());
        Dropzone.LOGGER.info("[dropzone-husbandry] {} claimed pen at {}", companion.getUUID(), picked.site().getBlockPos());
        return Optional.of(picked.target());
    }

    private record SiteAndTarget(WorkSiteMarkerBlockEntity site, TargetAndAction target) {}

    private static Optional<SiteAndTarget> findQueuedSite(CompanionEntity companion, ServerLevel level) {
        BlockPos origin = companion.blockPosition();
        double radiusSqr = (double) companion.getWorkRadius() * companion.getWorkRadius();

        WorkSiteMarkerBlockEntity bestQueued = null;
        TargetAndAction bestQueuedTarget = null;
        long bestQueuedSince = Long.MAX_VALUE;

        WorkSiteMarkerBlockEntity bestMilkOnly = null;
        TargetAndAction bestMilkOnlyTarget = null;
        double bestMilkOnlyDistSqr = Double.MAX_VALUE;

        for (BlockPos pos : WorkSiteRegistry.sitesIn(level.dimension())) {
            if (origin.distSqr(pos) > radiusSqr || !level.isAreaLoaded(pos, 0) || !(level.getBlockEntity(pos) instanceof WorkSiteMarkerBlockEntity site)
                    || site.isStorehouse() || site.category() != WorkJob.HUSBANDRY || (site.isClaimed() && !site.isClaimedBy(companion))) {
                continue;
            }
            Optional<TargetAndAction> target = findTarget(companion, level, site);
            if (target.isEmpty()) {
                site.clearHusbandryReady();
                continue;
            }
            if (target.get().action() != CompanionHusbandryState.Action.MILK) {
                site.markHusbandryReady(level.getGameTime());
                long readySince = site.husbandryReadySinceTick();
                if (readySince >= 0 && readySince < bestQueuedSince) {
                    bestQueuedSince = readySince;
                    bestQueued = site;
                    bestQueuedTarget = target.get();
                }
            } else {
                site.clearHusbandryReady();
                double distSqr = origin.distSqr(pos);
                if (distSqr < bestMilkOnlyDistSqr) {
                    bestMilkOnlyDistSqr = distSqr;
                    bestMilkOnly = site;
                    bestMilkOnlyTarget = target.get();
                }
            }
        }

        if (bestQueued != null) {
            return Optional.of(new SiteAndTarget(bestQueued, bestQueuedTarget));
        }
        if (bestMilkOnly != null) {
            return Optional.of(new SiteAndTarget(bestMilkOnly, bestMilkOnlyTarget));
        }
        return Optional.empty();
    }

    private static void logHusbandryIdle(CompanionEntity companion, ServerLevel level, String message, BlockPos sitePos) {
        if (level.getGameTime() % RECURRING_LOG_SAMPLE_TICKS != 0) {
            return;
        }
        Dropzone.LOGGER.info(message, companion.getUUID(), sitePos);
    }

    @Nullable
    private static WorkSiteMarkerBlockEntity resolveActiveHusbandrySite(CompanionEntity companion, Level level) {
        CompanionHusbandryState state = companion.getHusbandryState();
        BlockPos sitePos = state.activeSitePos();
        if (sitePos == null) {
            return null;
        }
        if (!level.isAreaLoaded(sitePos, 0) || !(level.getBlockEntity(sitePos) instanceof WorkSiteMarkerBlockEntity site)) {
            state.clearActiveSite();
            return null;
        }
        if (site.category() != WorkJob.HUSBANDRY) {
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

    private static Optional<TargetAndAction> findTarget(CompanionEntity companion, ServerLevel level, WorkSiteMarkerBlockEntity site) {
        CompanionHusbandryState state = companion.getHusbandryState();
        ProbeBudget budget = new ProbeBudget();
        boolean slaughterEnabled = isTaskEnabled(companion, SLAUGHTER_TOGGLE_INDEX);
        boolean slaughterStarved = slaughterEnabled
                && (state.lastSlaughterConsiderationTick() == Long.MIN_VALUE
                        || level.getGameTime() - state.lastSlaughterConsiderationTick() >= SLAUGHTER_STARVATION_TICKS);

        if (slaughterStarved) {
            state.markSlaughterConsidered(level.getGameTime());
            Optional<TargetAndAction> slaughter = findSlaughterTarget(companion, level, site, budget);
            if (slaughter.isPresent()) {
                return slaughter;
            }
        }
        if (isTaskEnabled(companion, EGGS_TOGGLE_INDEX)) {
            Optional<TargetAndAction> egg = findEggPickupTarget(companion, level, site, budget);
            if (egg.isPresent()) {
                return egg;
            }
        }
        if (isTaskEnabled(companion, MILK_TOGGLE_INDEX)) {
            Optional<TargetAndAction> milk = findMilkTarget(companion, level, site, budget);
            if (milk.isPresent()) {
                return milk;
            }
        }
        if (isTaskEnabled(companion, SHEAR_TOGGLE_INDEX)) {
            Optional<TargetAndAction> shear = findShearTarget(companion, level, site, budget);
            if (shear.isPresent()) {
                return shear;
            }
        }
        if (isTaskEnabled(companion, EGGS_TOGGLE_INDEX)) {
            Optional<TargetAndAction> forceLay = findForceLayTarget(companion, level, site, budget);
            if (forceLay.isPresent()) {
                return forceLay;
            }
        }
        if (isTaskEnabled(companion, BREED_TOGGLE_INDEX)) {
            Optional<TargetAndAction> breed = findBreedTarget(companion, level, site, budget);
            if (breed.isPresent()) {
                return breed;
            }
        }
        if (slaughterEnabled && !slaughterStarved) {
            state.markSlaughterConsidered(level.getGameTime());
            Optional<TargetAndAction> slaughter = findSlaughterTarget(companion, level, site, budget);
            if (slaughter.isPresent()) {
                return slaughter;
            }
        }
        return Optional.empty();
    }

    private static Optional<TargetAndAction> findMilkTarget(
            CompanionEntity companion, ServerLevel level, WorkSiteMarkerBlockEntity site, ProbeBudget budget
    ) {
        CompanionHusbandryState state = companion.getHusbandryState();
        if (level.getEntitiesOfClass(Cow.class, HusbandryGeometry.penBounds(site), cow -> isMilkable(level, cow)).isEmpty()) {
            return Optional.empty();
        }
        if (triggerWithdrawIfMissing(companion, level, state, site, Items.BUCKET)) {
            return Optional.empty();
        }
        return findTargetInPen(companion, state, level, site, budget, Cow.class,
                cow -> isMilkable(level, cow), CompanionHusbandryState.Action.MILK);
    }

    private static Optional<TargetAndAction> findShearTarget(
            CompanionEntity companion, ServerLevel level, WorkSiteMarkerBlockEntity site, ProbeBudget budget
    ) {
        if (!companion.trySwapToToolType(ShearsItem.class)) {
            return Optional.empty();
        }
        CompanionHusbandryState state = companion.getHusbandryState();
        return findTargetInPen(companion, state, level, site, budget, Sheep.class,
                sheep -> sheep.readyForShearing() && isEligibleAnimal(sheep), CompanionHusbandryState.Action.SHEAR);
    }

    private static Optional<TargetAndAction> findEggPickupTarget(
            CompanionEntity companion, ServerLevel level, WorkSiteMarkerBlockEntity site, ProbeBudget budget
    ) {
        CompanionHusbandryState state = companion.getHusbandryState();
        return findTargetInPen(companion, state, level, site, budget, ItemEntity.class,
                itemEntity -> itemEntity.isAlive() && itemEntity.getItem().is(Items.EGG), CompanionHusbandryState.Action.COLLECT_EGG);
    }

    private static Optional<TargetAndAction> findForceLayTarget(
            CompanionEntity companion, ServerLevel level, WorkSiteMarkerBlockEntity site, ProbeBudget budget
    ) {
        CompanionHusbandryState state = companion.getHusbandryState();
        return findTargetInPen(companion, state, level, site, budget, Chicken.class,
                chicken -> canBeCoaxedToLay(level, chicken), CompanionHusbandryState.Action.FORCE_LAY);
    }

    private static Optional<TargetAndAction> findBreedTarget(
            CompanionEntity companion, ServerLevel level, WorkSiteMarkerBlockEntity site, ProbeBudget budget
    ) {
        CompanionHusbandryState state = companion.getHusbandryState();
        AABB area = HusbandryGeometry.penBounds(site);
        for (EntityType<?> type : SLAUGHTER_SPECIES) {
            Item food = breedingFoodFor(type);
            if (food == null) {
                continue;
            }
            List<Animal> pool = eligibleAnimalsOfType(level, area, type, animal -> isEligibleAnimal(animal) && animal.getAge() == 0);
            if (pool.size() < 2) {
                continue;
            }
            List<Animal> feedable = new ArrayList<>();
            for (Animal animal : pool) {
                if (animal.canFallInLove() && !state.failedTargets().isRecentlyFailed(animal.getUUID())) {
                    feedable.add(animal);
                }
            }
            if (feedable.isEmpty()) {
                continue;
            }
            if (triggerWithdrawIfMissing(companion, level, state, site, food)) {
                continue;
            }
            Optional<TargetAndAction> result = findNearestReachable(companion, state, budget, feedable, CompanionHusbandryState.Action.BREED);
            if (result.isPresent()) {
                return result;
            }
        }
        return Optional.empty();
    }

    private static Optional<TargetAndAction> findSlaughterTarget(
            CompanionEntity companion, ServerLevel level, WorkSiteMarkerBlockEntity site, ProbeBudget budget
    ) {
        CompanionHusbandryState state = companion.getHusbandryState();
        int threshold = slaughterThreshold(companion);
        AABB area = HusbandryGeometry.penBounds(site);
        for (EntityType<?> type : SLAUGHTER_SPECIES) {
            if (countEligibleAdults(level, site, type) <= threshold) {
                continue;
            }
            List<Animal> candidates = eligibleAnimalsOfType(level, area, type,
                    animal -> isEligibleAnimal(animal) && !state.failedTargets().isRecentlyFailed(animal.getUUID()));
            Optional<TargetAndAction> result = findNearestReachable(companion, state, budget, candidates, CompanionHusbandryState.Action.SLAUGHTER);
            if (result.isPresent()) {
                return result;
            }
        }
        return Optional.empty();
    }

    private static <T extends Entity> Optional<TargetAndAction> findTargetInPen(
            CompanionEntity companion, CompanionHusbandryState state, ServerLevel level, WorkSiteMarkerBlockEntity site,
            ProbeBudget budget, Class<T> entityClass, Predicate<T> eligible, CompanionHusbandryState.Action action
    ) {
        AABB area = HusbandryGeometry.penBounds(site);
        List<T> candidates = new ArrayList<>();
        for (T entity : level.getEntitiesOfClass(entityClass, area)) {
            if (eligible.test(entity) && !state.failedTargets().isRecentlyFailed(entity.getUUID())) {
                candidates.add(entity);
            }
        }
        return findNearestReachable(companion, state, budget, candidates, action);
    }

    private static List<Animal> eligibleAnimalsOfType(ServerLevel level, AABB area, EntityType<?> type, Predicate<Animal> eligible) {
        List<Animal> candidates = new ArrayList<>();
        for (Entity entity : level.getEntities((Entity) null, area, e -> e.getType() == type)) {
            if (entity instanceof Animal animal && eligible.test(animal)) {
                candidates.add(animal);
            }
        }
        return candidates;
    }

    private static boolean triggerWithdrawIfMissing(
            CompanionEntity companion, ServerLevel level, CompanionHusbandryState state, WorkSiteMarkerBlockEntity site, Item item
    ) {
        if (AssignedStorage.hasInCargo(companion, item)) {
            return false;
        }
        if (!ChestTripController.isOnCooldown(level, state.lastWithdrawAttemptTick())
                && !ChestTripController.isOnCooldown(level, state.lastTickStorageHadNone(item))) {
            if (StorageNetwork.beginWithdrawRoute(companion, level, state.chestVisit(), item, site)) {
                Dropzone.LOGGER.info(
                        "[dropzone-husbandry] {} has no {} in cargo, fetching some from storage", companion.getUUID(), item.getDescriptionId()
                );
                state.setWithdrawing(true);
            } else {
                state.markStorageHadNone(item, level.getGameTime());
                if (level.getGameTime() % RECURRING_LOG_SAMPLE_TICKS == 0) {
                    Dropzone.LOGGER.info(
                            "[dropzone-husbandry] {} has no {} in cargo and none in storage", companion.getUUID(), item.getDescriptionId()
                    );
                }
            }
        }
        return true;
    }

    private static <T extends Entity> Optional<TargetAndAction> findNearestReachable(
            CompanionEntity companion, CompanionHusbandryState state, ProbeBudget budget, List<T> candidates,
            CompanionHusbandryState.Action action
    ) {
        candidates.sort(Comparator.comparingDouble(companion::distanceToSqr));
        double rangeSqr = rangeSqrFor(action);
        for (T candidate : candidates) {
            if (companion.distanceToSqr(candidate) <= rangeSqr || !companion.canProbePathNow()) {
                return Optional.of(new TargetAndAction(candidate.getUUID(), action));
            }
            if (!budget.tryConsume()) {
                return Optional.empty();
            }
            state.recordReachabilityProbe();
            if (companion.isWorkTargetReachable(candidate, rangeSqr)) {
                return Optional.of(new TargetAndAction(candidate.getUUID(), action));
            }
            state.failedTargets().recordFailure(candidate.getUUID());
        }
        return Optional.empty();
    }

    private static int slaughterThreshold(CompanionEntity companion) {
        int[] sliders = companion.getWorkJobSettings(WorkJob.HUSBANDRY).sliderIndices();
        int index = sliders.length > 0 ? Mth.clamp(sliders[0], 0, SLAUGHTER_THRESHOLD_STEPS.length - 1) : SLAUGHTER_THRESHOLD_STEPS.length / 2;
        return SLAUGHTER_THRESHOLD_STEPS[index];
    }

    private static boolean isTaskEnabled(CompanionEntity companion, int toggleIndex) {
        return companion.isWorkToggleOn(WorkJob.HUSBANDRY, toggleIndex);
    }

    private static boolean tryMilk(CompanionEntity companion, ServerLevel level, Cow cow) {
        ItemStack bucket = AssignedStorage.extractFromCargo(companion, Items.BUCKET, 1);
        if (bucket.isEmpty()) {
            return false;
        }
        FakePlayer milker = CompanionFakePlayer.resolve(companion, level, MILKER_LABEL);
        milker.setItemInHand(InteractionHand.MAIN_HAND, bucket);
        cow.mobInteract(milker, InteractionHand.MAIN_HAND);
        ItemStack result = milker.getItemInHand(InteractionHand.MAIN_HAND);
        milker.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        if (!result.is(Items.MILK_BUCKET)) {
            AssignedStorage.insertIntoCargo(companion, bucket);
            return false;
        }
        cow.getPersistentData().putLong(MILKED_AT_TAG, level.getGameTime());
        ItemStack remainder = AssignedStorage.insertIntoCargo(companion, result);
        if (!remainder.isEmpty()) {
            Block.popResource(level, companion.blockPosition(), remainder);
        }
        return true;
    }

    private static boolean tryShear(CompanionEntity companion, ServerLevel level, Sheep sheep) {
        if (!companion.trySwapToToolType(ShearsItem.class)) {
            return false;
        }
        ItemStack shears = companion.getItemBySlot(EquipmentSlot.MAINHAND);
        if (!(sheep instanceof IShearable shearable) || !shearable.isShearable(null, shears, level, sheep.blockPosition())) {
            return false;
        }
        List<ItemStack> drops = shearable.onSheared(null, shears, level, sheep.blockPosition());
        sheep.gameEvent(GameEvent.SHEAR, companion);
        if (shears.isDamageableItem()) {
            shears.hurtAndBreak(1, companion, EquipmentSlot.MAINHAND);
        }
        for (ItemStack drop : drops) {
            ItemStack remainder = AssignedStorage.insertIntoCargo(companion, drop);
            if (!remainder.isEmpty()) {
                Block.popResource(level, companion.blockPosition(), remainder);
            }
        }
        return true;
    }

    private static boolean tryForceLay(ServerLevel level, Chicken chicken) {
        chicken.eggTime = 1;
        chicken.getPersistentData().putLong(COAXED_AN_EGG_AT_TAG, level.getGameTime());
        return true;
    }

    private static boolean tryBreed(CompanionEntity companion, ServerLevel level, Animal animal) {
        Item food = breedingFoodFor(animal.getType());
        if (food == null) {
            return false;
        }
        ItemStack feed = AssignedStorage.extractFromCargo(companion, food, 1);
        if (feed.isEmpty()) {
            return false;
        }
        FakePlayer breeder = CompanionFakePlayer.resolve(companion, level, BREEDER_LABEL);
        breeder.setItemInHand(InteractionHand.MAIN_HAND, feed);
        animal.mobInteract(breeder, InteractionHand.MAIN_HAND);
        ItemStack remaining = breeder.getItemInHand(InteractionHand.MAIN_HAND);
        breeder.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        if (!remaining.isEmpty()) {
            ItemStack remainder = AssignedStorage.insertIntoCargo(companion, remaining);
            if (!remainder.isEmpty()) {
                Block.popResource(level, companion.blockPosition(), remainder);
            }
        }
        return animal.isInLove();
    }

    private static boolean trySlaughter(CompanionEntity companion, ServerLevel level, Animal animal, CompanionHusbandryState state) {
        WorkSiteMarkerBlockEntity site = resolveActiveHusbandrySite(companion, level);
        if (site == null || countEligibleAdults(level, site, animal.getType()) <= slaughterThreshold(companion)) {
            return false;
        }
        BlockPos deathPos = animal.blockPosition().immutable();
        animal.kill();
        state.setPendingDropsPos(deathPos);
        return true;
    }
}
