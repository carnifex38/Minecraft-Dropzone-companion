package com.dorosz.dropzone.gametest;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.ai.CompanionHomeWanderGoal;
import com.dorosz.dropzone.ai.mining.CompanionMiningController;
import com.dorosz.dropzone.ai.mining.FailedTargetTracker;
import com.dorosz.dropzone.ai.work.CompanionJobGoal;
import com.dorosz.dropzone.ai.work.ControlLossReason;
import com.dorosz.dropzone.ai.work.WorkJobBehavior;
import com.dorosz.dropzone.ai.work.WorkJobBehaviorRegistry;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionMode;
import com.dorosz.dropzone.entity.ModEntityTypes;
import com.dorosz.dropzone.entity.WorkJob;
import com.dorosz.dropzone.entity.WorkJobSettings;
import com.dorosz.dropzone.entity.WorkSiteJobType;
import com.dorosz.dropzone.homebase.AssignedStorage;
import com.dorosz.dropzone.homebase.HomePositioning;
import com.dorosz.dropzone.homebase.PendingAssignmentState;
import com.dorosz.dropzone.inventory.CompanionMenu;
import com.dorosz.dropzone.network.CompanionPathDebugPayload;
import com.dorosz.dropzone.worksite.BranchGeometry;
import com.dorosz.dropzone.worksite.ModWorkSiteBlocks;
import com.dorosz.dropzone.worksite.TunnelGeometry;
import com.dorosz.dropzone.worksite.WorkSiteFinder;
import com.dorosz.dropzone.worksite.WorkSiteIntField;
import com.dorosz.dropzone.worksite.WorkSiteMarkerBlock;
import com.dorosz.dropzone.worksite.WorkSiteMarkerBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Dropzone.MODID)
@PrefixGameTestTemplate(false)
public final class DropzoneGameTests {
    private DropzoneGameTests() {}

    @GameTest(template = "empty")
    public static void companionStateRoundTrips(GameTestHelper helper) {
        CompanionEntity classic = createCompanion(helper);
        classic.setSkinId("classic/alpha");
        classic.setMode(CompanionMode.FOLLOW);
        classic.setCustomName(Component.literal("Alpha"));
        classic.setCustomNameVisible(true);
        classic.setArmorHidden(EquipmentSlot.HEAD, true);

        CompanionEntity loadedClassic = loadCopy(helper, classic);
        helper.assertValueEqual(loadedClassic.getSkinId(), "classic/alpha", "classic skin id");
        helper.assertValueEqual(loadedClassic.getMode(), CompanionMode.FOLLOW, "mode");
        helper.assertValueEqual(loadedClassic.getCustomName().getString(), "Alpha", "name");
        helper.assertTrue(loadedClassic.isArmorHidden(EquipmentSlot.HEAD), "armor visibility did not round-trip");

        CompanionEntity slim = createCompanion(helper);
        slim.setSkinId("slim/bravo");
        CompanionEntity loadedSlim = loadCopy(helper, slim);
        helper.assertValueEqual(loadedSlim.getSkinId(), "slim/bravo", "slim skin id");

        CompoundTag olderSave = classic.saveWithoutId(new CompoundTag());
        olderSave.remove("SkinId");
        olderSave.remove("Mode");
        CompanionEntity loadedOlderSave = createCompanion(helper);
        loadedOlderSave.load(olderSave);
        helper.assertValueEqual(loadedOlderSave.getSkinId(), "", "missing skin default");
        helper.assertValueEqual(loadedOlderSave.getMode(), CompanionMode.WANDER, "missing mode default");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void workJobSettingsRoundTrip(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        List<WorkJob> order = List.of(
                WorkJob.FARMING, WorkJob.MINING, WorkJob.CRAFTING, WorkJob.FISHING,
                WorkJob.HUSBANDRY, WorkJob.WOOD_CUTTING, WorkJob.COOKING
        );
        companion.setWorkJobOrder(order);
        companion.setJobEnabled(WorkJob.MINING, true);
        companion.setJobEnabled(WorkJob.FARMING, false);
        WorkJobSettings miningSettings = new WorkJobSettings(2, new int[] {1, 3}, new boolean[0]);
        companion.setWorkJobSettings(WorkJob.MINING, miningSettings);
        Set<ResourceLocation> whitelist = Set.of(
                ResourceLocation.withDefaultNamespace("iron_ore"), ResourceLocation.withDefaultNamespace("diamond_ore")
        );
        companion.setWorkJobWhitelist(WorkJob.MINING, whitelist);
        Set<ResourceLocation> blacklist = Set.of(ResourceLocation.withDefaultNamespace("stone"));
        companion.setWorkJobBlacklist(WorkJob.MINING, blacklist);

        CompanionEntity loaded = loadCopy(helper, companion);

        helper.assertValueEqual(loaded.getWorkJobOrder(), order, "work job order");
        helper.assertTrue(loaded.isJobEnabled(WorkJob.MINING), "mining enabled did not round-trip");
        helper.assertFalse(loaded.isJobEnabled(WorkJob.FARMING), "farming disabled did not round-trip");
        WorkJobSettings loadedMiningSettings = loaded.getWorkJobSettings(WorkJob.MINING);
        helper.assertValueEqual(loadedMiningSettings.fieldIndex(), miningSettings.fieldIndex(), "mining field index");
        helper.assertTrue(
                Arrays.equals(loadedMiningSettings.sliderIndices(), miningSettings.sliderIndices()), "mining slider indices"
        );
        helper.assertTrue(
                Arrays.equals(loadedMiningSettings.taskToggles(), miningSettings.taskToggles()), "mining task toggles"
        );
        helper.assertValueEqual(loaded.getWorkJobWhitelist(WorkJob.MINING), whitelist, "mining whitelist");
        helper.assertValueEqual(loaded.getWorkJobBlacklist(WorkJob.MINING), blacklist, "mining blacklist");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void workRadiusAppliesWhileJobRunsAndReverts(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        BlockPos home = helper.absolutePos(new BlockPos(0, 2, 0));
        companion.setPos(home.getX() + 0.5, home.getY(), home.getZ() + 0.5);
        companion.setHomePos(home, helper.getLevel().dimension());
        companion.setMode(CompanionMode.HOME);
        companion.setHomeRadius(20);
        companion.setWorkRadius(70);

        companion.aiStep();
        helper.assertValueEqual((int) companion.getRestrictRadius(), 20, "home radius applied while no job is running");

        companion.setWorkJobRunning(true);
        companion.aiStep();
        helper.assertValueEqual((int) companion.getRestrictRadius(), 70, "work radius did not apply while a job runs");

        companion.setWorkJobRunning(false);
        companion.aiStep();
        helper.assertValueEqual((int) companion.getRestrictRadius(), 20, "home radius was not restored after the job stopped");

        CompanionEntity loaded = loadCopy(helper, companion);
        helper.assertValueEqual(loaded.getWorkRadius(), 70, "work radius did not round-trip");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void jobGoalDistinguishesInterruptedFromReleased(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        companion.setMode(CompanionMode.HOME);
        companion.setJobEnabled(WorkJob.MINING, true);

        List<ControlLossReason> reasons = new ArrayList<>();
        var probe = new WorkJobBehavior() {
            boolean active = true;

            @Override
            public boolean isActive(CompanionEntity c) {
                return this.active;
            }

            @Override
            public void onGainControl(CompanionEntity c) {}

            @Override
            public void tick(CompanionEntity c) {}

            @Override
            public void onLoseControl(CompanionEntity c, ControlLossReason reason) {
                reasons.add(reason);
            }
        };
        WorkJobBehavior previousMiningBehavior = WorkJobBehaviorRegistry.get(WorkJob.MINING);
        WorkJobBehaviorRegistry.register(WorkJob.MINING, probe);
        CompanionJobGoal goal = new CompanionJobGoal(companion);

        helper.runAfterDelay(45, () -> {
            helper.assertTrue(goal.canUse(), "goal did not want to start with an active enabled job");
            goal.start();
            goal.stop();
            helper.assertValueEqual(reasons.size(), 1, "expected exactly one control-loss notification");
            helper.assertValueEqual(
                    reasons.get(0), ControlLossReason.INTERRUPTED,
                    "a still-active job stopped externally was not reported as interrupted"
            );
            helper.assertFalse(companion.isOnBreak(), "an interrupted job incorrectly started a break");

            helper.runAfterDelay(45, () -> {
                helper.assertTrue(goal.canUse(), "goal did not want to restart with an active enabled job");
                goal.start();
                probe.active = false;
                goal.stop();
                helper.assertValueEqual(reasons.size(), 2, "expected a second control-loss notification");
                helper.assertValueEqual(
                        reasons.get(1), ControlLossReason.RELEASED,
                        "a job that finished on its own was not reported as released"
                );
                helper.assertTrue(companion.isOnBreak(), "a released job with breaks enabled did not start a break");
                WorkJobBehaviorRegistry.register(WorkJob.MINING, previousMiningBehavior);
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty")
    public static void breakSettingsClampAndRoundTrip(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        companion.setBreaksEnabled(false);
        companion.setBreakDurationTicks(2500);
        helper.assertValueEqual(companion.getBreakDurationTicks(), 2400, "break duration did not snap to the nearest step");

        companion.setBreakDurationTicks(50);
        helper.assertValueEqual(companion.getBreakDurationTicks(), CompanionEntity.MIN_BREAK_DURATION_TICKS, "break duration did not clamp to the minimum");

        companion.setBreakDurationTicks(999999);
        helper.assertValueEqual(companion.getBreakDurationTicks(), CompanionEntity.MAX_BREAK_DURATION_TICKS, "break duration did not clamp to the maximum");

        companion.setBreakDurationTicks(1800);
        CompanionEntity loaded = loadCopy(helper, companion);
        helper.assertFalse(loaded.isBreaksEnabled(), "breaksEnabled did not round-trip");
        helper.assertValueEqual(loaded.getBreakDurationTicks(), 1800, "break duration did not round-trip");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void jobTimerSnapsToNearestStepAndRoundTrips(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);

        companion.setJobTimerTicks(7000);
        helper.assertValueEqual(companion.getJobTimerTicks(), 6000, "job timer did not snap to the nearest step below");

        companion.setJobTimerTicks(16000);
        helper.assertValueEqual(companion.getJobTimerTicks(), 18000, "job timer did not snap to the nearest step above");

        companion.setJobTimerTicks(0);
        helper.assertValueEqual(companion.getJobTimerTicks(), 6000, "job timer did not clamp to the smallest step for an out-of-range value");

        companion.setJobTimerTicks(999999);
        helper.assertValueEqual(companion.getJobTimerTicks(), 36000, "job timer did not clamp to the largest step for an out-of-range value");

        companion.setJobTimerTicks(12000);
        CompanionEntity loaded = loadCopy(helper, companion);
        helper.assertValueEqual(loaded.getJobTimerTicks(), 12000, "job timer did not round-trip");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void assignedStorageDepositsCargoNotHotbar(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        BlockPos chestPos = helper.absolutePos(new BlockPos(1, 2, 1));
        helper.getLevel().setBlockAndUpdate(chestPos, Blocks.CHEST.defaultBlockState());
        companion.setHomePos(helper.absolutePos(new BlockPos(0, 2, 0)), helper.getLevel().dimension());
        companion.setHomeChestPos(chestPos);

        companion.getInventory().setItem(0, new ItemStack(Items.DIAMOND_PICKAXE));
        companion.getInventory().setItem(CompanionEntity.HOTBAR_SIZE, new ItemStack(Items.IRON_ORE, 40));

        Container chest = AssignedStorage.resolveChest(companion).orElseThrow();
        boolean depositedAny = AssignedStorage.depositCargo(companion, chest);

        helper.assertTrue(depositedAny, "expected cargo to be deposited");
        helper.assertTrue(companion.getInventory().getItem(0).is(Items.DIAMOND_PICKAXE), "hotbar item should not be touched");
        helper.assertTrue(companion.getInventory().getItem(CompanionEntity.HOTBAR_SIZE).isEmpty(), "cargo slot should be emptied into the chest");

        int totalIronOre = 0;
        for (int slot = 0; slot < chest.getContainerSize(); slot++) {
            if (chest.getItem(slot).is(Items.IRON_ORE)) {
                totalIronOre += chest.getItem(slot).getCount();
            }
        }
        helper.assertValueEqual(totalIronOre, 40, "iron ore was not fully deposited into the chest");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void assignedStorageLeavesRemainderWhenDestinationIsFull(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        BlockPos chestPos = helper.absolutePos(new BlockPos(1, 2, 1));
        helper.getLevel().setBlockAndUpdate(chestPos, Blocks.CHEST.defaultBlockState());
        companion.setHomePos(helper.absolutePos(new BlockPos(0, 2, 0)), helper.getLevel().dimension());
        companion.setHomeChestPos(chestPos);

        Container chest = AssignedStorage.resolveChest(companion).orElseThrow();
        for (int slot = 0; slot < chest.getContainerSize(); slot++) {
            chest.setItem(slot, new ItemStack(Items.COBBLESTONE, 64));
        }
        companion.getInventory().setItem(CompanionEntity.HOTBAR_SIZE, new ItemStack(Items.COBBLESTONE, 32));

        boolean depositedAny = AssignedStorage.depositCargo(companion, chest);

        helper.assertFalse(depositedAny, "nothing should have been deposited into a full chest");
        helper.assertValueEqual(companion.getInventory().getItem(CompanionEntity.HOTBAR_SIZE).getCount(), 32, "cargo should be unchanged when storage is full");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void assignedStorageInsertIntoCargoSkipsHotbar(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        companion.getInventory().setItem(0, new ItemStack(Items.DIAMOND_PICKAXE));

        ItemStack remainder = AssignedStorage.insertIntoCargo(companion, new ItemStack(Items.RAW_IRON, 5));

        helper.assertTrue(remainder.isEmpty(), "expected the full stack to be inserted into cargo");
        helper.assertTrue(companion.getInventory().getItem(0).is(Items.DIAMOND_PICKAXE), "hotbar slot should not receive cargo insertions");
        boolean foundInCargo = false;
        for (int slot = CompanionEntity.HOTBAR_SIZE; slot < companion.getInventory().getContainerSize(); slot++) {
            ItemStack stack = companion.getInventory().getItem(slot);
            if (stack.is(Items.RAW_IRON) && stack.getCount() == 5) {
                foundInCargo = true;
            }
        }
        helper.assertTrue(foundInCargo, "raw iron was not inserted into a cargo slot");
        helper.succeed();
    }

    private static CompanionEntity setUpHomeMiner(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        BlockPos home = helper.absolutePos(new BlockPos(0, 2, 0));
        companion.setPos(home.getX() + 0.5, home.getY(), home.getZ() + 0.5);
        companion.setHomePos(home, helper.getLevel().dimension());
        companion.setMode(CompanionMode.HOME);
        companion.setJobEnabled(WorkJob.MINING, true);
        // Pin Scout's free-roam search to the smallest configured radius (searchRadiusBlocks would
        // otherwise default to 48). GameTest's "empty" template only guarantees a clear footprint
        // right at the structure origin - everything else, including the ground a block or two over,
        // is real, normally-generated terrain shared with every other GameTest structure in the same
        // batch (they're packed only ~5-6 blocks apart, see vanilla's StructureGridSpawner), and
        // several other Mining GameTests in this file place their own real IRON_ORE/DIAMOND_ORE
        // nearby too. A 48-block search reaches other structures' ore often enough to occasionally
        // pick one of those instead of whatever this test placed on purpose; keeping the radius small
        // keeps the search close to home without changing what any of these tests actually verify.
        companion.setWorkJobSettings(WorkJob.MINING, new WorkJobSettings(0, new int[] {0}, new boolean[0]));
        return companion;
    }

    /**
     * Places an ore block with every neighboring face forced to AIR (except any position passed in
     * {@code keepIntact}) so the placement is deterministically exposed and reachable regardless of
     * whatever real terrain happens to already be there - see the comment on {@link #setUpHomeMiner}
     * for why that terrain can't be assumed to already be open.
     */
    private static void placeExposedOre(GameTestHelper helper, BlockPos pos, BlockState ore, BlockPos... keepIntact) {
        Set<BlockPos> keep = Set.of(keepIntact);
        for (Direction face : Direction.values()) {
            BlockPos neighbor = pos.relative(face);
            if (!keep.contains(neighbor)) {
                helper.getLevel().setBlockAndUpdate(neighbor, Blocks.AIR.defaultBlockState());
            }
        }
        helper.getLevel().setBlockAndUpdate(pos, ore);
    }

    @GameTest(template = "empty")
    public static void miningFindsAndMinesExposedOreIntoCargo(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeMiner(helper);
        companion.getInventory().setItem(0, new ItemStack(Items.IRON_PICKAXE));

        BlockPos orePos = helper.absolutePos(new BlockPos(1, 2, 0));
        placeExposedOre(helper, orePos, Blocks.IRON_ORE.defaultBlockState());

        helper.assertTrue(CompanionMiningController.isActive(companion), "expected mining to find the exposed ore");
        helper.assertValueEqual(companion.getMiningState().targetPos(), orePos, "wrong mining target chosen");

        CompanionMiningController.tick(companion);

        helper.assertTrue(helper.getLevel().getBlockState(orePos).isAir(), "ore block was not mined");
        helper.assertTrue(companion.getItemBySlot(EquipmentSlot.MAINHAND).is(Items.IRON_PICKAXE), "pickaxe was not equipped from hotbar");
        boolean gotRawIron = false;
        for (int slot = CompanionEntity.HOTBAR_SIZE; slot < companion.getInventory().getContainerSize(); slot++) {
            if (companion.getInventory().getItem(slot).is(Items.RAW_IRON)) {
                gotRawIron = true;
            }
        }
        helper.assertTrue(gotRawIron, "mined ore drops were not deposited into cargo");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void miningNeverTargetsOreOnlyExposedToLava(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeMiner(helper);

        BlockPos orePos = helper.absolutePos(new BlockPos(2, 2, 0));
        for (Direction face : Direction.values()) {
            helper.getLevel().setBlockAndUpdate(orePos.relative(face), Blocks.STONE.defaultBlockState());
        }
        helper.getLevel().setBlockAndUpdate(orePos.relative(Direction.UP), Blocks.LAVA.defaultBlockState());
        helper.getLevel().setBlockAndUpdate(orePos, Blocks.IRON_ORE.defaultBlockState());

        CompanionMiningController.isActive(companion);
        helper.assertTrue(
                !orePos.equals(companion.getMiningState().targetPos()), "ore exposed only via lava should never be targeted"
        );
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void miningTargetsOreWithAtLeastOneSafeFace(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeMiner(helper);

        BlockPos orePos = helper.absolutePos(new BlockPos(2, 2, 0));
        for (Direction face : Direction.values()) {
            helper.getLevel().setBlockAndUpdate(orePos.relative(face), Blocks.STONE.defaultBlockState());
        }
        helper.getLevel().setBlockAndUpdate(orePos.relative(Direction.NORTH), Blocks.WATER.defaultBlockState());
        helper.getLevel().setBlockAndUpdate(orePos.relative(Direction.UP), Blocks.AIR.defaultBlockState());
        helper.getLevel().setBlockAndUpdate(orePos, Blocks.IRON_ORE.defaultBlockState());

        helper.assertTrue(CompanionMiningController.isActive(companion), "ore with a safe open face should be targeted despite an adjacent fluid");
        helper.assertValueEqual(companion.getMiningState().targetPos(), orePos, "wrong mining target chosen");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void miningIdleWhenMobGriefingDisabled(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeMiner(helper);
        BlockPos orePos = helper.absolutePos(new BlockPos(1, 2, 0));
        helper.getLevel().setBlockAndUpdate(orePos, Blocks.IRON_ORE.defaultBlockState());

        GameRules.BooleanValue mobGriefing = helper.getLevel().getGameRules().getRule(GameRules.RULE_MOBGRIEFING);
        mobGriefing.set(false, helper.getLevel().getServer());
        try {
            helper.assertFalse(CompanionMiningController.isActive(companion), "mining should respect mobGriefing being disabled");
        } finally {
            mobGriefing.set(true, helper.getLevel().getServer());
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void miningSkipsExposedOreWithNoReachablePath(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeMiner(helper);

        BlockPos orePos = helper.absolutePos(new BlockPos(10, 2, 10));
        BlockPos bubble = orePos.above();
        for (int dx = -3; dx <= 3; dx++) {
            for (int dy = -3; dy <= 3; dy++) {
                for (int dz = -3; dz <= 3; dz++) {
                    BlockPos pos = orePos.offset(dx, dy, dz);
                    if (pos.equals(orePos) || pos.equals(bubble)) {
                        continue;
                    }
                    helper.getLevel().setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
                }
            }
        }
        helper.getLevel().setBlockAndUpdate(bubble, Blocks.AIR.defaultBlockState());
        helper.getLevel().setBlockAndUpdate(orePos, Blocks.IRON_ORE.defaultBlockState());

        helper.assertFalse(
                CompanionMiningController.isActive(companion),
                "ore exposed only into a sealed pocket with no external opening should never be reachable"
        );
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void miningBlacklistExcludesConfiguredOre(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeMiner(helper);
        companion.setWorkJobBlacklist(WorkJob.MINING, Set.of(BuiltInRegistries.ITEM.getKey(Items.IRON_ORE)));

        BlockPos orePos = helper.absolutePos(new BlockPos(1, 2, 0));
        helper.getLevel().setBlockAndUpdate(orePos, Blocks.IRON_ORE.defaultBlockState());

        CompanionMiningController.isActive(companion);
        helper.assertTrue(!orePos.equals(companion.getMiningState().targetPos()), "blacklisted ore should never be targeted");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void miningWhitelistRestrictsToConfiguredOres(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeMiner(helper);
        companion.setWorkJobWhitelist(WorkJob.MINING, Set.of(BuiltInRegistries.ITEM.getKey(Items.DIAMOND_ORE)));

        BlockPos ironPos = helper.absolutePos(new BlockPos(1, 2, 0));
        placeExposedOre(helper, ironPos, Blocks.IRON_ORE.defaultBlockState());
        CompanionMiningController.isActive(companion);
        helper.assertTrue(
                !ironPos.equals(companion.getMiningState().targetPos()), "non-whitelisted ore should be skipped when a whitelist is set"
        );
        // The whitelist (diamond only) means the scan above may have legitimately found and cached
        // some real, naturally-generated diamond ore elsewhere within the search radius (confirmed by
        // reproduction - it isn't ambient Overworld terrain that's the risk here, since isMinable's
        // whitelist filter already excludes anything else, but real diamond veins do occasionally
        // exist within range). isActive() only re-scans when there is no cached target or the cached
        // one is no longer valid, so without clearing it here, the assertions below could keep
        // matching that unrelated real ore instead of ever considering the ore this test places next.
        CompanionMiningController.debugReset(companion);

        BlockPos diamondPos = helper.absolutePos(new BlockPos(2, 2, 0));
        placeExposedOre(helper, diamondPos, Blocks.DIAMOND_ORE.defaultBlockState(), ironPos);
        helper.assertTrue(CompanionMiningController.isActive(companion), "whitelisted ore should be targeted");
        helper.assertValueEqual(companion.getMiningState().targetPos(), diamondPos, "whitelisted ore was not selected as the target");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void miningFreeRoamToggleGatesOnlyNewTargetSelection(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeMiner(helper);

        BlockPos orePos = helper.absolutePos(new BlockPos(1, 2, 0));
        placeExposedOre(helper, orePos, Blocks.IRON_ORE.defaultBlockState());

        WorkJobSettings defaultSettings = companion.getWorkJobSettings(WorkJob.MINING);
        companion.setWorkJobSettings(
                WorkJob.MINING, new WorkJobSettings(defaultSettings.fieldIndex(), defaultSettings.sliderIndices(), new boolean[] {false})
        );
        helper.assertFalse(CompanionMiningController.isActive(companion), "disabling free-roam mining should stop Scout from selecting loose ore");

        companion.setWorkJobSettings(
                WorkJob.MINING, new WorkJobSettings(defaultSettings.fieldIndex(), defaultSettings.sliderIndices(), new boolean[] {true})
        );
        helper.assertTrue(CompanionMiningController.isActive(companion), "re-enabling free-roam mining should let Scout target ore again");
        helper.assertValueEqual(companion.getMiningState().targetPos(), orePos, "ore should be selected once free-roam mining is re-enabled");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void tunnelStillWorksWhenFreeRoamMiningIsDisabled(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeMiner(helper);
        WorkJobSettings defaultSettings = companion.getWorkJobSettings(WorkJob.MINING);
        companion.setWorkJobSettings(
                WorkJob.MINING, new WorkJobSettings(defaultSettings.fieldIndex(), defaultSettings.sliderIndices(), new boolean[] {false})
        );

        BlockPos markerPos = helper.absolutePos(new BlockPos(1, 2, 1));
        var placed = ModWorkSiteBlocks.WORK_SITE_MARKER.get().defaultBlockState().setValue(WorkSiteMarkerBlock.FACING, Direction.SOUTH);
        helper.getLevel().setBlockAndUpdate(markerPos, placed);

        helper.runAfterDelay(1, () -> {
            WorkSiteMarkerBlockEntity site = (WorkSiteMarkerBlockEntity) helper.getLevel().getBlockEntity(markerPos);
            site.setWidth(1);
            site.setHeight(1);
            site.setLength(1);
            // MIN_HEIGHT is 2, so height silently clamps up from 1 and the scan also checks the row
            // above target - clear it explicitly rather than leaving it to whatever real terrain is
            // there, or this test's outcome would depend on where GameTest places its structure.
            BlockPos target = helper.absolutePos(new BlockPos(1, 2, 0));
            helper.getLevel().setBlockAndUpdate(target, Blocks.STONE.defaultBlockState());
            helper.getLevel().setBlockAndUpdate(target.above(), Blocks.AIR.defaultBlockState());

            helper.assertTrue(
                    CompanionMiningController.isActive(companion), "a claimable Tunnel Work Site should still be worked with free-roam mining disabled"
            );
            helper.assertValueEqual(
                    companion.getMiningState().activeSitePos(), markerPos, "companion should target the Tunnel site, not free-roam ore"
            );
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void miningSearchRadiusSliderMapsToConfiguredDistance(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);

        companion.setWorkJobSettings(WorkJob.MINING, new WorkJobSettings(0, new int[] {0}, new boolean[0]));
        helper.assertValueEqual(
                CompanionMiningController.searchRadiusBlocks(companion),
                CompanionMiningController.SEARCH_RADIUS_STEPS[0],
                "search radius slider index 0 did not map to the smallest step"
        );

        companion.setWorkJobSettings(WorkJob.MINING, new WorkJobSettings(0, new int[] {3}, new boolean[0]));
        helper.assertValueEqual(
                CompanionMiningController.searchRadiusBlocks(companion),
                CompanionMiningController.SEARCH_RADIUS_STEPS[3],
                "search radius slider index 3 did not map to the largest step"
        );

        companion.setWorkJobSettings(WorkJob.MINING, new WorkJobSettings(0, new int[] {99}, new boolean[0]));
        helper.assertValueEqual(
                CompanionMiningController.searchRadiusBlocks(companion),
                CompanionMiningController.SEARCH_RADIUS_STEPS[CompanionMiningController.SEARCH_RADIUS_STEPS.length - 1],
                "an out-of-range slider index did not clamp to the largest step"
        );
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void tunnelDiscoversClaimsDigsAndReleasesWorkSite(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeMiner(helper);
        companion.getInventory().setItem(0, new ItemStack(Items.IRON_PICKAXE));

        BlockPos markerPos = helper.absolutePos(new BlockPos(1, 2, 1));
        var placed = ModWorkSiteBlocks.WORK_SITE_MARKER.get().defaultBlockState().setValue(WorkSiteMarkerBlock.FACING, Direction.SOUTH);
        helper.getLevel().setBlockAndUpdate(markerPos, placed);

        // WorkSiteMarkerBlockEntity.onLoad() (and therefore WorkSiteRegistry registration) is only invoked
        // from Level.tickBlockEntities() on the next tick, not synchronously from setBlockAndUpdate.
        helper.runAfterDelay(1, () -> {
            WorkSiteMarkerBlockEntity site = (WorkSiteMarkerBlockEntity) helper.getLevel().getBlockEntity(markerPos);
            site.setWidth(1);
            site.setHeight(2);
            site.setLength(2);

            BlockPos[] targets = {
                    helper.absolutePos(new BlockPos(1, 2, 0)),
                    helper.absolutePos(new BlockPos(1, 3, 0)),
                    helper.absolutePos(new BlockPos(1, 2, -1)),
                    helper.absolutePos(new BlockPos(1, 3, -1))
            };
            for (BlockPos pos : targets) {
                helper.getLevel().setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
            }

            for (int i = 0; i < targets.length; i++) {
                helper.assertTrue(CompanionMiningController.isActive(companion), "expected the companion to claim and target the tunnel");
                helper.assertValueEqual(
                        companion.getMiningState().activeSitePos(), markerPos, "companion should be tracking the claimed work site while digging"
                );
                helper.assertTrue(site.isClaimedBy(companion), "site should remain claimed by this companion while it is being dug");
                CompanionMiningController.tick(companion);
            }

            for (BlockPos pos : targets) {
                helper.assertTrue(helper.getLevel().getBlockState(pos).isAir(), "tunnel position was not cleared: " + pos);
            }
            boolean gotCobblestone = false;
            for (int slot = CompanionEntity.HOTBAR_SIZE; slot < companion.getInventory().getContainerSize(); slot++) {
                if (companion.getInventory().getItem(slot).is(Items.COBBLESTONE)) {
                    gotCobblestone = true;
                }
            }
            helper.assertTrue(gotCobblestone, "mined stone spoil was not deposited into cargo");

            helper.assertTrue(companion.getMiningState().activeSitePos() == null, "the finished site should no longer be tracked as active");
            helper.assertFalse(site.isClaimed(), "a fully-dug site should release its claim rather than holding it indefinitely");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void tunnelSwitchesToolToMatchEachBlock(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeMiner(helper);
        companion.getInventory().setItem(0, new ItemStack(Items.IRON_PICKAXE));
        companion.getInventory().setItem(1, new ItemStack(Items.IRON_SHOVEL));

        BlockPos markerPos = helper.absolutePos(new BlockPos(1, 2, 1));
        var placed = ModWorkSiteBlocks.WORK_SITE_MARKER.get().defaultBlockState().setValue(WorkSiteMarkerBlock.FACING, Direction.SOUTH);
        helper.getLevel().setBlockAndUpdate(markerPos, placed);

        helper.runAfterDelay(1, () -> {
            WorkSiteMarkerBlockEntity site = (WorkSiteMarkerBlockEntity) helper.getLevel().getBlockEntity(markerPos);
            site.setWidth(1);
            site.setHeight(1);
            site.setLength(2);

            // MIN_HEIGHT is 2, so height silently clamps up from 1 and the scan also checks the row
            // above each position - clear both explicitly rather than leaving them to whatever real
            // terrain is there.
            BlockPos dirtPos = helper.absolutePos(new BlockPos(1, 2, 0));
            BlockPos stonePos = helper.absolutePos(new BlockPos(1, 2, -1));
            helper.getLevel().setBlockAndUpdate(dirtPos, Blocks.DIRT.defaultBlockState());
            helper.getLevel().setBlockAndUpdate(stonePos, Blocks.STONE.defaultBlockState());
            helper.getLevel().setBlockAndUpdate(dirtPos.above(), Blocks.AIR.defaultBlockState());
            helper.getLevel().setBlockAndUpdate(stonePos.above(), Blocks.AIR.defaultBlockState());

            helper.assertTrue(CompanionMiningController.isActive(companion), "expected the companion to claim and target the tunnel");
            CompanionMiningController.tick(companion);
            helper.assertTrue(helper.getLevel().getBlockState(dirtPos).isAir(), "dirt block was not cleared");
            helper.assertTrue(
                    companion.getItemBySlot(EquipmentSlot.MAINHAND).is(Items.IRON_SHOVEL), "expected a shovel equipped for a dirt block"
            );

            helper.assertTrue(CompanionMiningController.isActive(companion), "expected the companion to keep targeting the tunnel");
            CompanionMiningController.tick(companion);
            helper.assertTrue(helper.getLevel().getBlockState(stonePos).isAir(), "stone block was not cleared");
            helper.assertTrue(
                    companion.getItemBySlot(EquipmentSlot.MAINHAND).is(Items.IRON_PICKAXE),
                    "expected the companion to switch back to a pickaxe for stone"
            );
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void workSiteMarkerPersistsFacingAndJobType(GameTestHelper helper) {
        BlockPos pos = helper.absolutePos(new BlockPos(1, 2, 1));
        var placed = ModWorkSiteBlocks.WORK_SITE_MARKER.get().defaultBlockState().setValue(WorkSiteMarkerBlock.FACING, Direction.EAST);
        helper.getLevel().setBlockAndUpdate(pos, placed);

        helper.assertValueEqual(
                helper.getLevel().getBlockState(pos).getValue(WorkSiteMarkerBlock.FACING), Direction.EAST, "facing was not preserved on placement"
        );
        helper.assertTrue(
                helper.getLevel().getBlockState(pos).getRenderShape() != RenderShape.INVISIBLE,
                "a BaseEntityBlock defaults to RenderShape.INVISIBLE and must override getRenderShape() or the block never renders"
        );

        WorkSiteMarkerBlockEntity site = (WorkSiteMarkerBlockEntity) helper.getLevel().getBlockEntity(pos);
        helper.assertTrue(site != null, "block entity was not created");
        helper.assertValueEqual(site.miningTask(), WorkSiteJobType.TUNNEL, "default mining task should be Tunnel");

        site.cycleMiningTask();
        helper.assertValueEqual(site.miningTask(), WorkSiteJobType.BRANCH, "mining task did not cycle to Branch");
        site.cycleMiningTask();
        helper.assertValueEqual(site.miningTask(), WorkSiteJobType.QUARRY, "mining task did not cycle to Quarry");
        site.cycleMiningTask();
        helper.assertValueEqual(site.miningTask(), WorkSiteJobType.TUNNEL, "mining task did not wrap back to Tunnel");

        CompoundTag saved = site.saveWithoutMetadata(helper.getLevel().registryAccess());
        site.cycleMiningTask();
        WorkSiteMarkerBlockEntity reloaded = new WorkSiteMarkerBlockEntity(pos, placed);
        reloaded.loadCustomOnly(saved, helper.getLevel().registryAccess());
        helper.assertValueEqual(reloaded.miningTask(), WorkSiteJobType.TUNNEL, "mining task did not round-trip through save/load");

        // The live site (not reloaded) is left at Job=Mining, Mining Task=Branch, with real terrain
        // around it - now that Branch excavation dispatch exists, that makes it a genuinely claimable,
        // minable site for the rest of this GameTest run. Switch it away from Mining so it doesn't
        // become a leftover contamination source for other tests' broad-Work-Radius companions, the
        // same class of issue already tracked for leftover default-Tunnel markers.
        site.setCategory(WorkJob.WOOD_CUTTING);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void workSiteMarkerCyclesCategoryAndGatesAccessToPlacer(GameTestHelper helper) {
        BlockPos pos = helper.absolutePos(new BlockPos(1, 2, 1));
        helper.getLevel().setBlockAndUpdate(pos, ModWorkSiteBlocks.WORK_SITE_MARKER.get().defaultBlockState());
        WorkSiteMarkerBlockEntity site = (WorkSiteMarkerBlockEntity) helper.getLevel().getBlockEntity(pos);

        helper.assertValueEqual(site.category(), WorkJob.MINING, "default category should be Mining");
        site.cycleCategory();
        helper.assertValueEqual(site.category(), WorkJob.WOOD_CUTTING, "category did not cycle to Wood Cutting");
        site.cycleCategory();
        helper.assertValueEqual(site.category(), WorkJob.FARMING, "category did not cycle to Farming");
        site.cycleCategory();
        helper.assertValueEqual(site.category(), WorkJob.HUSBANDRY, "category did not cycle to Husbandry");
        site.cycleCategory();
        helper.assertValueEqual(site.category(), WorkJob.MINING, "category did not wrap back to Mining");

        Player placer = helper.makeMockPlayer(GameType.CREATIVE);
        Player stranger = helper.makeMockPlayer(GameType.CREATIVE);
        helper.assertTrue(site.isPlacedBy(placer), "a site with no recorded placer should be open to anyone");

        site.setPlacedBy(placer.getUUID());
        helper.assertTrue(site.isPlacedBy(placer), "the recorded placer should be recognized");
        helper.assertFalse(site.isPlacedBy(stranger), "a different player should not be recognized as the placer");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void workSiteMarkerClampsIntFieldsAndPersistsThemAcrossSaveLoad(GameTestHelper helper) {
        BlockPos pos = helper.absolutePos(new BlockPos(1, 2, 1));
        var placed = ModWorkSiteBlocks.WORK_SITE_MARKER.get().defaultBlockState();
        helper.getLevel().setBlockAndUpdate(pos, placed);
        WorkSiteMarkerBlockEntity site = (WorkSiteMarkerBlockEntity) helper.getLevel().getBlockEntity(pos);

        helper.assertValueEqual(site.width(), WorkSiteMarkerBlockEntity.MIN_WIDTH, "default width should be the minimum");
        helper.assertValueEqual(site.height(), WorkSiteMarkerBlockEntity.MIN_HEIGHT, "default height should be the minimum");
        helper.assertValueEqual(site.length(), 16, "default length should be 16");
        helper.assertValueEqual(site.offsetForward(), WorkSiteMarkerBlockEntity.MIN_OFFSET_FORWARD, "default forward offset should start clear of the marker, not inside it");
        helper.assertValueEqual(site.offsetSide(), 0, "default side offset should be 0");
        helper.assertValueEqual(site.offsetVertical(), 0, "default vertical offset should be 0");
        helper.assertValueEqual(site.floorCount(), WorkSiteMarkerBlockEntity.MIN_FLOOR_COUNT, "default floor count should be the minimum");
        helper.assertValueEqual(site.branchesPerFloor(), WorkSiteMarkerBlockEntity.MIN_BRANCHES_PER_FLOOR, "default branches per floor should be the minimum");

        site.setWidth(99);
        helper.assertValueEqual(site.width(), WorkSiteMarkerBlockEntity.MAX_WIDTH, "width did not clamp to its maximum");
        site.setHeight(-5);
        helper.assertValueEqual(site.height(), WorkSiteMarkerBlockEntity.MIN_HEIGHT, "height did not clamp to its minimum");
        site.setLength(1000);
        helper.assertValueEqual(site.length(), WorkSiteMarkerBlockEntity.MAX_LENGTH, "length did not clamp to its maximum");
        site.setOffsetForward(-5);
        helper.assertValueEqual(site.offsetForward(), WorkSiteMarkerBlockEntity.MIN_OFFSET_FORWARD, "forward offset did not clamp to its minimum");
        site.setOffsetSide(-99);
        helper.assertValueEqual(site.offsetSide(), WorkSiteMarkerBlockEntity.MIN_OFFSET_SIDE, "side offset did not clamp to its minimum");
        site.setOffsetVertical(99);
        helper.assertValueEqual(site.offsetVertical(), WorkSiteMarkerBlockEntity.MAX_OFFSET_VERTICAL, "vertical offset did not clamp to its maximum");
        site.setFloorCount(99);
        helper.assertValueEqual(site.floorCount(), WorkSiteMarkerBlockEntity.MAX_FLOOR_COUNT, "floor count did not clamp to its maximum");
        site.setFloorCount(-5);
        helper.assertValueEqual(site.floorCount(), WorkSiteMarkerBlockEntity.MIN_FLOOR_COUNT, "floor count did not clamp to its minimum");
        site.setBranchesPerFloor(99);
        helper.assertValueEqual(site.branchesPerFloor(), WorkSiteMarkerBlockEntity.MAX_BRANCHES_PER_FLOOR, "branches per floor did not clamp to its maximum");
        site.setBranchesPerFloor(-5);
        helper.assertValueEqual(site.branchesPerFloor(), WorkSiteMarkerBlockEntity.MIN_BRANCHES_PER_FLOOR, "branches per floor did not clamp to its minimum");

        site.setIntField(WorkSiteIntField.WIDTH, 3);
        helper.assertValueEqual(site.getIntField(WorkSiteIntField.WIDTH), 3, "setIntField/getIntField dispatch did not round-trip for WIDTH");

        site.setWidth(2);
        site.setHeight(3);
        site.setLength(20);
        site.setOffsetForward(4);
        site.setOffsetSide(-2);
        site.setOffsetVertical(1);
        site.setFloorCount(3);
        site.setBranchesPerFloor(2);

        CompoundTag saved = site.saveWithoutMetadata(helper.getLevel().registryAccess());
        WorkSiteMarkerBlockEntity reloaded = new WorkSiteMarkerBlockEntity(pos, placed);
        reloaded.loadCustomOnly(saved, helper.getLevel().registryAccess());
        helper.assertValueEqual(reloaded.width(), 2, "width did not round-trip through save/load");
        helper.assertValueEqual(reloaded.height(), 3, "height did not round-trip through save/load");
        helper.assertValueEqual(reloaded.length(), 20, "length did not round-trip through save/load");
        helper.assertValueEqual(reloaded.offsetForward(), 4, "forward offset did not round-trip through save/load");
        helper.assertValueEqual(reloaded.offsetSide(), -2, "side offset did not round-trip through save/load");
        helper.assertValueEqual(reloaded.offsetVertical(), 1, "vertical offset did not round-trip through save/load");
        helper.assertValueEqual(reloaded.floorCount(), 3, "floor count did not round-trip through save/load");
        helper.assertValueEqual(reloaded.branchesPerFloor(), 2, "branches per floor did not round-trip through save/load");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void tunnelGeometryComputesExpectedBounds(GameTestHelper helper) {
        BlockPos markerPos = helper.absolutePos(new BlockPos(1, 2, 1));
        // FACING follows furnace convention (points back at the placer), so a marker facing
        // SOUTH digs toward NORTH - forward() flips it before any of the math below runs.
        var placed = ModWorkSiteBlocks.WORK_SITE_MARKER.get().defaultBlockState().setValue(WorkSiteMarkerBlock.FACING, Direction.SOUTH);
        helper.getLevel().setBlockAndUpdate(markerPos, placed);
        WorkSiteMarkerBlockEntity site = (WorkSiteMarkerBlockEntity) helper.getLevel().getBlockEntity(markerPos);

        site.setOffsetForward(2);
        site.setOffsetSide(1);
        site.setOffsetVertical(1);
        site.setWidth(2);
        site.setHeight(3);
        site.setLength(4);

        TunnelGeometry.Bounds bounds = TunnelGeometry.compute(site);
        BlockPos expectedMin = helper.absolutePos(new BlockPos(1, 3, -4));
        BlockPos expectedMax = helper.absolutePos(new BlockPos(2, 5, -1));
        helper.assertValueEqual(bounds.min(), expectedMin, "tunnel bounds minimum corner did not match the expected geometry");
        helper.assertValueEqual(bounds.max(), expectedMax, "tunnel bounds maximum corner did not match the expected geometry");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void branchGeometryComputesShaftBranchesAndStaircase(GameTestHelper helper) {
        BlockPos markerPos = helper.absolutePos(new BlockPos(1, 2, 1));
        var placed = ModWorkSiteBlocks.WORK_SITE_MARKER.get().defaultBlockState().setValue(WorkSiteMarkerBlock.FACING, Direction.SOUTH);
        helper.getLevel().setBlockAndUpdate(markerPos, placed);
        WorkSiteMarkerBlockEntity site = (WorkSiteMarkerBlockEntity) helper.getLevel().getBlockEntity(markerPos);
        // This test only exercises BranchGeometry's static methods directly, never real companion
        // dispatch - switch category away from Mining so this marker (left claimable-by-default at
        // Job=Mining, Mining Task=Tunnel) can't be found and mined into by another test's companion.
        site.setCategory(WorkJob.WOOD_CUTTING);

        site.setOffsetForward(2);
        site.setOffsetSide(1);
        site.setOffsetVertical(1);
        site.setWidth(2);
        site.setHeight(3);
        site.setLength(4);
        site.setFloorCount(2);

        TunnelGeometry.Bounds shaftFloor0 = BranchGeometry.shaftBounds(site, 0);
        helper.assertValueEqual(shaftFloor0.min(), helper.absolutePos(new BlockPos(1, 3, -5)), "floor 0 shaft chamber minimum corner did not match the expected geometry");
        helper.assertValueEqual(shaftFloor0.max(), helper.absolutePos(new BlockPos(3, 5, -1)), "floor 0 shaft chamber maximum corner did not match the expected geometry");

        TunnelGeometry.Bounds shaftFloor1 = BranchGeometry.shaftBounds(site, 1);
        helper.assertValueEqual(shaftFloor1.min(), helper.absolutePos(new BlockPos(1, -2, -5)), "floor 1 shaft chamber minimum corner did not match the expected geometry");
        helper.assertValueEqual(shaftFloor1.max(), helper.absolutePos(new BlockPos(3, 0, -1)), "floor 1 shaft chamber maximum corner did not match the expected geometry");
        int shaftFloorGapBlocks = shaftFloor0.min().getY() - shaftFloor1.max().getY() - 1;
        helper.assertValueEqual(shaftFloorGapBlocks, BranchGeometry.FLOOR_GAP, "consecutive floors' shaft chambers should always be exactly FLOOR_GAP blocks apart, same as their branches");

        TunnelGeometry.Bounds branchPositiveFloor0 = BranchGeometry.branchBounds(site, 0, 0, true);
        helper.assertValueEqual(branchPositiveFloor0.min(), helper.absolutePos(new BlockPos(4, 3, -5)), "floor 0 positive-side branch minimum corner did not match the expected geometry");
        helper.assertValueEqual(branchPositiveFloor0.max(), helper.absolutePos(new BlockPos(7, 5, -4)), "floor 0 positive-side branch maximum corner did not match the expected geometry");

        TunnelGeometry.Bounds branchNegativeFloor0 = BranchGeometry.branchBounds(site, 0, 0, false);
        helper.assertValueEqual(branchNegativeFloor0.min(), helper.absolutePos(new BlockPos(-3, 3, -5)), "floor 0 negative-side branch minimum corner did not match the expected geometry");
        helper.assertValueEqual(branchNegativeFloor0.max(), helper.absolutePos(new BlockPos(0, 5, -4)), "floor 0 negative-side branch maximum corner did not match the expected geometry");

        TunnelGeometry.Bounds branchPositiveFloor1 = BranchGeometry.branchBounds(site, 1, 0, true);
        helper.assertValueEqual(branchPositiveFloor1.min(), helper.absolutePos(new BlockPos(4, -2, -5)), "floor 1 positive-side branch minimum corner did not match the expected geometry");
        helper.assertValueEqual(branchPositiveFloor1.max(), helper.absolutePos(new BlockPos(7, 0, -4)), "floor 1 positive-side branch maximum corner did not match the expected geometry");
        helper.assertValueEqual(
                branchPositiveFloor1.min().getY(), branchPositiveFloor0.min().getY() - (site.height() + BranchGeometry.FLOOR_GAP),
                "floor 1 should sit exactly FLOOR_GAP blocks below the bottom of floor 0's own cross-section"
        );
        int floorGapBlocks = branchPositiveFloor0.min().getY() - branchPositiveFloor1.max().getY() - 1;
        helper.assertValueEqual(floorGapBlocks, BranchGeometry.FLOOR_GAP, "consecutive floors should always be exactly FLOOR_GAP blocks apart");

        TunnelGeometry.Bounds staircase = BranchGeometry.staircaseColumn(site);
        helper.assertValueEqual(staircase.min(), helper.absolutePos(new BlockPos(4, -2, -3)), "staircase minimum corner did not match the expected geometry");
        helper.assertValueEqual(staircase.max(), helper.absolutePos(new BlockPos(6, 5, -1)), "staircase maximum corner did not match the expected geometry");
        helper.assertValueEqual(
                staircase.min().getY(), shaftFloor1.min().getY(),
                "unlike the per-floor shaft chambers, the staircase should stay continuous and span every floor with no gaps"
        );
        helper.assertValueEqual(
                staircase.max().getY(), shaftFloor0.max().getY(),
                "unlike the per-floor shaft chambers, the staircase should stay continuous and span every floor with no gaps"
        );

        List<BranchGeometry.Piece> pieces = BranchGeometry.compute(site);
        helper.assertValueEqual(pieces.size(), 7, "compute() should return one shaft chamber per floor, 2 branches per floor across 2 floors, and the staircase");
        int shaftCount = 0;
        int branchCount = 0;
        int staircaseCount = 0;
        for (BranchGeometry.Piece piece : pieces) {
            switch (piece.type()) {
                case SHAFT -> shaftCount++;
                case BRANCH -> branchCount++;
                case STAIRCASE -> staircaseCount++;
            }
        }
        helper.assertValueEqual(shaftCount, 2, "there should be one shaft chamber piece per floor");
        helper.assertValueEqual(branchCount, 4, "there should be 2 branches per floor across 2 floors");
        helper.assertValueEqual(staircaseCount, 1, "there should be exactly one staircase piece when floor count is above 1");

        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void branchGeometryKeepsExactlyTwoBlocksBetweenMultipleBranchesOnTheSameFloor(GameTestHelper helper) {
        BlockPos markerPos = helper.absolutePos(new BlockPos(1, 2, 1));
        var placed = ModWorkSiteBlocks.WORK_SITE_MARKER.get().defaultBlockState().setValue(WorkSiteMarkerBlock.FACING, Direction.SOUTH);
        helper.getLevel().setBlockAndUpdate(markerPos, placed);
        WorkSiteMarkerBlockEntity site = (WorkSiteMarkerBlockEntity) helper.getLevel().getBlockEntity(markerPos);
        site.setCategory(WorkJob.WOOD_CUTTING);

        site.setOffsetForward(2);
        site.setOffsetSide(1);
        site.setOffsetVertical(1);
        site.setWidth(2);
        site.setHeight(3);
        site.setLength(4);
        site.setBranchesPerFloor(2);

        TunnelGeometry.Bounds branch0 = BranchGeometry.branchBounds(site, 0, 0, true);
        helper.assertValueEqual(branch0.min(), helper.absolutePos(new BlockPos(4, 3, -5)), "the first branch's bounds did not match the expected geometry");
        helper.assertValueEqual(branch0.max(), helper.absolutePos(new BlockPos(7, 5, -4)), "the first branch's bounds did not match the expected geometry");

        TunnelGeometry.Bounds branch1 = BranchGeometry.branchBounds(site, 0, 1, true);
        helper.assertValueEqual(branch1.min(), helper.absolutePos(new BlockPos(4, 3, -9)), "the second branch's bounds did not match the expected geometry");
        helper.assertValueEqual(branch1.max(), helper.absolutePos(new BlockPos(7, 5, -8)), "the second branch's bounds did not match the expected geometry");

        int gapBlocks = branch0.min().getZ() - branch1.max().getZ() - 1;
        helper.assertValueEqual(gapBlocks, BranchGeometry.BRANCH_GAP, "consecutive branches on the same floor should always be exactly BRANCH_GAP blocks apart");

        List<BranchGeometry.Piece> pieces = BranchGeometry.compute(site);
        helper.assertValueEqual(pieces.size(), 5, "compute() should return the shaft plus 2 branches per side across 2 branches-per-floor, with no staircase at floor count 1");

        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void branchGeometryShaftDepthAutomaticallyExtendsToReachTheLastBranch(GameTestHelper helper) {
        BlockPos markerPos = helper.absolutePos(new BlockPos(1, 2, 1));
        var placed = ModWorkSiteBlocks.WORK_SITE_MARKER.get().defaultBlockState().setValue(WorkSiteMarkerBlock.FACING, Direction.SOUTH);
        helper.getLevel().setBlockAndUpdate(markerPos, placed);
        WorkSiteMarkerBlockEntity site = (WorkSiteMarkerBlockEntity) helper.getLevel().getBlockEntity(markerPos);
        site.setCategory(WorkJob.WOOD_CUTTING);

        site.setOffsetForward(2);
        site.setOffsetSide(1);
        site.setOffsetVertical(1);
        site.setWidth(2);
        site.setHeight(3);
        site.setLength(4);
        site.setFloorCount(2);
        site.setBranchesPerFloor(2);

        TunnelGeometry.Bounds shaft = BranchGeometry.shaftBounds(site, 0);
        helper.assertValueEqual(shaft.min(), helper.absolutePos(new BlockPos(1, 3, -9)), "adding a second branch should automatically push the shaft's far corner out to meet it");
        helper.assertValueEqual(shaft.max(), helper.absolutePos(new BlockPos(3, 5, -1)), "the shaft's near corner (the entrance, closest to the marker) should not move when branch count changes");

        TunnelGeometry.Bounds staircase = BranchGeometry.staircaseColumn(site);
        helper.assertValueEqual(staircase.min(), helper.absolutePos(new BlockPos(4, -2, -3)), "the staircase sits next to the entrance, so it should not move when branch count changes");
        helper.assertValueEqual(staircase.max(), helper.absolutePos(new BlockPos(6, 5, -1)), "the staircase sits next to the entrance, so it should not move when branch count changes");

        TunnelGeometry.Bounds branch0 = BranchGeometry.branchBounds(site, 0, 0, true);
        helper.assertValueEqual(branch0.min(), helper.absolutePos(new BlockPos(4, 3, -5)), "the first branch's position should not depend on how many branches follow it");
        helper.assertValueEqual(branch0.max(), helper.absolutePos(new BlockPos(7, 5, -4)), "the first branch's position should not depend on how many branches follow it");

        TunnelGeometry.Bounds branch1 = BranchGeometry.branchBounds(site, 0, 1, true);
        helper.assertValueEqual(branch1.min(), helper.absolutePos(new BlockPos(4, 3, -9)), "the second branch's bounds did not match the expected geometry");
        helper.assertValueEqual(branch1.max(), helper.absolutePos(new BlockPos(7, 5, -8)), "the second branch's bounds did not match the expected geometry");
        helper.assertValueEqual(shaft.min().getZ(), branch1.min().getZ(), "the shaft's far corner should land exactly on the last branch's own far corner, with no gap and no overhang");

        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void branchGeometryContainsRecognizesShaftBranchAndConnectorButNotStaircase(GameTestHelper helper) {
        BlockPos markerPos = helper.absolutePos(new BlockPos(1, 2, 1));
        var placed = ModWorkSiteBlocks.WORK_SITE_MARKER.get().defaultBlockState().setValue(WorkSiteMarkerBlock.FACING, Direction.SOUTH);
        helper.getLevel().setBlockAndUpdate(markerPos, placed);
        WorkSiteMarkerBlockEntity site = (WorkSiteMarkerBlockEntity) helper.getLevel().getBlockEntity(markerPos);
        // This test only exercises BranchGeometry's static methods directly, never real companion
        // dispatch - switch category away from Mining so this marker (left claimable-by-default at
        // Job=Mining, Mining Task=Tunnel) can't be found and mined into by another test's companion
        // for the rest of this GameTest run.
        site.setCategory(WorkJob.WOOD_CUTTING);
        site.setOffsetForward(2);
        site.setOffsetSide(1);
        site.setOffsetVertical(1);
        site.setWidth(2);
        site.setHeight(3);
        site.setLength(4);
        site.setFloorCount(2);

        BlockPos inShaft = helper.absolutePos(new BlockPos(2, 4, -3));
        BlockPos inBranch = helper.absolutePos(new BlockPos(5, 4, -4));
        BlockPos inConnector = helper.absolutePos(new BlockPos(2, 1, -3));
        BlockPos inStaircase = helper.absolutePos(new BlockPos(5, 4, -2));

        helper.assertTrue(BranchGeometry.contains(site, inShaft), "a point inside the shaft chamber should be contained");
        helper.assertTrue(BranchGeometry.contains(site, inBranch), "a point inside a branch should be contained");
        helper.assertTrue(BranchGeometry.contains(site, inConnector), "a point inside the floor connector should be contained");
        helper.assertFalse(BranchGeometry.contains(site, inStaircase), "the staircase's own footprint should not be part of the dig scope this pass");

        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void branchGeometryScanClearsShaftBeforeBranchesWithinAFloor(GameTestHelper helper) {
        BlockPos markerPos = helper.absolutePos(new BlockPos(1, 2, 1));
        var placed = ModWorkSiteBlocks.WORK_SITE_MARKER.get().defaultBlockState().setValue(WorkSiteMarkerBlock.FACING, Direction.SOUTH);
        helper.getLevel().setBlockAndUpdate(markerPos, placed);
        WorkSiteMarkerBlockEntity site = (WorkSiteMarkerBlockEntity) helper.getLevel().getBlockEntity(markerPos);
        // Left claimable-by-default at Job=Mining, Mining Task=Tunnel otherwise - switch it away so
        // this marker can't be found and mined into by another test's companion for the rest of the
        // run, the exact cause of a real, reproducible failure caught in tunnelGeometryFindsNext-
        // UnclearedPositionAndSkipsUnbreakableBlocks the first time these tests were added.
        site.setCategory(WorkJob.WOOD_CUTTING);
        site.setLength(4);

        // Clear the whole shaft chamber and both branches first - leaving the rest to whatever real
        // terrain happens to be there risks a stray ambient block competing with the two positions
        // this test actually cares about, the same lesson Tunnel's own scan tests already apply.
        fillWithAir(helper, BranchGeometry.shaftBounds(site, 0));
        fillWithAir(helper, BranchGeometry.branchBounds(site, 0, 0, true));
        fillWithAir(helper, BranchGeometry.branchBounds(site, 0, 0, false));

        BlockPos shaftStone = BranchGeometry.floorOrigin(site, 0);
        BlockPos branchStone = BranchGeometry.branchBounds(site, 0, 0, true).min();
        helper.getLevel().setBlockAndUpdate(shaftStone, Blocks.STONE.defaultBlockState());
        helper.getLevel().setBlockAndUpdate(branchStone, Blocks.STONE.defaultBlockState());

        Predicate<BlockPos> neverFailed = pos -> false;
        TunnelGeometry.ScanResult scan = BranchGeometry.findNextUnclearedPosition(site, helper.getLevel(), markerPos, neverFailed, neverFailed);
        helper.assertValueEqual(scan.outcome(), TunnelGeometry.ScanOutcome.FOUND, "expected an uncleared shaft position to be found");
        helper.assertValueEqual(scan.pos(), shaftStone, "the shaft chamber should be cleared before any branch, even when a branch also has an uncleared block");

        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void branchGeometryScanDigsTheConnectorBeforeMovingToTheNextFloor(GameTestHelper helper) {
        BlockPos markerPos = helper.absolutePos(new BlockPos(1, 2, 1));
        var placed = ModWorkSiteBlocks.WORK_SITE_MARKER.get().defaultBlockState().setValue(WorkSiteMarkerBlock.FACING, Direction.SOUTH);
        helper.getLevel().setBlockAndUpdate(markerPos, placed);
        WorkSiteMarkerBlockEntity site = (WorkSiteMarkerBlockEntity) helper.getLevel().getBlockEntity(markerPos);
        site.setCategory(WorkJob.WOOD_CUTTING);
        site.setLength(4);
        site.setFloorCount(2);

        fillWithAir(helper, BranchGeometry.shaftBounds(site, 0));
        fillWithAir(helper, BranchGeometry.branchBounds(site, 0, 0, true));
        fillWithAir(helper, BranchGeometry.branchBounds(site, 0, 0, false));

        // Clear the whole connector volume before placing a single probe block in it - leaving the
        // rest to ambient terrain risks a different, unintended connector cell being found instead
        // (the real cause of this test's first failed run: the connector's far row, never explicitly
        // touched, happened to be real stone).
        Direction forward = TunnelGeometry.forward(site);
        Direction side = TunnelGeometry.side(site);
        BlockPos floor0Origin = BranchGeometry.floorOrigin(site, 0);
        int forwardExtent = BranchGeometry.requiredShaftDepth(site) - 1;
        BlockPos connectorCorner1 = floor0Origin.relative(side, -BranchGeometry.SHAFT_HALF_SPAN).below(1);
        BlockPos connectorCorner2 = floor0Origin.relative(forward, forwardExtent).relative(side, BranchGeometry.SHAFT_HALF_SPAN).below(BranchGeometry.FLOOR_GAP);
        fillWithAir(helper, connectorCorner1, connectorCorner2);

        BlockPos connectorStone = floor0Origin.below(1);
        helper.getLevel().setBlockAndUpdate(connectorStone, Blocks.STONE.defaultBlockState());

        Predicate<BlockPos> neverFailed = pos -> false;
        TunnelGeometry.ScanResult scan = BranchGeometry.findNextUnclearedPosition(site, helper.getLevel(), markerPos, neverFailed, neverFailed);
        helper.assertValueEqual(scan.outcome(), TunnelGeometry.ScanOutcome.FOUND, "the connector should be found once floor 0's own shaft and branches are fully clear");
        helper.assertValueEqual(scan.pos(), connectorStone, "the scan should target the connector cell, not skip ahead to floor 1");

        helper.getLevel().setBlockAndUpdate(connectorStone, Blocks.AIR.defaultBlockState());
        // Clear floor 1's own shaft chamber before placing a single probe in it, same reasoning as
        // the connector above - its other row (the ceiling, one block above the floor row this test
        // actually probes) is otherwise left to ambient terrain, which can end up closer to
        // companionPos than the intended probe and win the "nearest in slice" comparison instead.
        fillWithAir(helper, BranchGeometry.shaftBounds(site, 1));
        BlockPos floor1Stone = BranchGeometry.floorOrigin(site, 1);
        helper.getLevel().setBlockAndUpdate(floor1Stone, Blocks.STONE.defaultBlockState());
        TunnelGeometry.ScanResult nextScan = BranchGeometry.findNextUnclearedPosition(site, helper.getLevel(), markerPos, neverFailed, neverFailed);
        helper.assertValueEqual(nextScan.outcome(), TunnelGeometry.ScanOutcome.FOUND, "once the connector clears, the scan should move on to floor 1");
        helper.assertValueEqual(nextScan.pos(), floor1Stone, "the scan should now target floor 1's own shaft chamber");

        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void branchGeometryScanReportsCompleteOnceEveryFloorAndConnectorIsCleared(GameTestHelper helper) {
        BlockPos markerPos = helper.absolutePos(new BlockPos(1, 2, 1));
        var placed = ModWorkSiteBlocks.WORK_SITE_MARKER.get().defaultBlockState().setValue(WorkSiteMarkerBlock.FACING, Direction.SOUTH);
        helper.getLevel().setBlockAndUpdate(markerPos, placed);
        WorkSiteMarkerBlockEntity site = (WorkSiteMarkerBlockEntity) helper.getLevel().getBlockEntity(markerPos);
        site.setCategory(WorkJob.WOOD_CUTTING);
        site.setLength(4);
        site.setFloorCount(2);

        fillWithAir(helper, BranchGeometry.shaftBounds(site, 0));
        fillWithAir(helper, BranchGeometry.branchBounds(site, 0, 0, true));
        fillWithAir(helper, BranchGeometry.branchBounds(site, 0, 0, false));
        fillWithAir(helper, BranchGeometry.shaftBounds(site, 1));
        fillWithAir(helper, BranchGeometry.branchBounds(site, 1, 0, true));
        fillWithAir(helper, BranchGeometry.branchBounds(site, 1, 0, false));

        Direction forward = TunnelGeometry.forward(site);
        Direction side = TunnelGeometry.side(site);
        BlockPos floor0Origin = BranchGeometry.floorOrigin(site, 0);
        int forwardExtent = BranchGeometry.requiredShaftDepth(site) - 1;
        BlockPos connectorCorner1 = floor0Origin.relative(side, -BranchGeometry.SHAFT_HALF_SPAN).below(1);
        BlockPos connectorCorner2 = floor0Origin.relative(forward, forwardExtent).relative(side, BranchGeometry.SHAFT_HALF_SPAN).below(BranchGeometry.FLOOR_GAP);
        fillWithAir(helper, connectorCorner1, connectorCorner2);

        Predicate<BlockPos> neverFailed = pos -> false;
        TunnelGeometry.ScanResult scan = BranchGeometry.findNextUnclearedPosition(site, helper.getLevel(), markerPos, neverFailed, neverFailed);
        helper.assertValueEqual(
                scan.outcome(), TunnelGeometry.ScanOutcome.COMPLETE,
                "a Branch site with every floor's shaft, branches, and connector cleared should report itself complete"
        );

        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void branchGeometryScanSkipsPermanentlyAndRecentlyFailedPositionsLikeTunnelDoes(GameTestHelper helper) {
        BlockPos markerPos = helper.absolutePos(new BlockPos(1, 2, 1));
        var placed = ModWorkSiteBlocks.WORK_SITE_MARKER.get().defaultBlockState().setValue(WorkSiteMarkerBlock.FACING, Direction.SOUTH);
        helper.getLevel().setBlockAndUpdate(markerPos, placed);
        WorkSiteMarkerBlockEntity site = (WorkSiteMarkerBlockEntity) helper.getLevel().getBlockEntity(markerPos);
        site.setCategory(WorkJob.WOOD_CUTTING);
        site.setLength(4);

        // Clear the whole shaft chamber and both branches first, same reasoning as the shaft-before-
        // branches test above - the final assertion expects COMPLETE, which a single stray ambient
        // block anywhere in either volume would silently defeat.
        fillWithAir(helper, BranchGeometry.shaftBounds(site, 0));
        fillWithAir(helper, BranchGeometry.branchBounds(site, 0, 0, true));
        fillWithAir(helper, BranchGeometry.branchBounds(site, 0, 0, false));

        Direction forward = TunnelGeometry.forward(site);
        BlockPos floorOrigin = BranchGeometry.floorOrigin(site, 0);
        BlockPos stuck = floorOrigin;
        BlockPos next = floorOrigin.relative(forward, 1);
        helper.getLevel().setBlockAndUpdate(stuck, Blocks.STONE.defaultBlockState());
        helper.getLevel().setBlockAndUpdate(next, Blocks.STONE.defaultBlockState());

        Predicate<BlockPos> neverFailed = pos -> false;
        Predicate<BlockPos> onlyStuckHasFailed = pos -> pos.equals(stuck);
        TunnelGeometry.ScanResult scan = BranchGeometry.findNextUnclearedPosition(site, helper.getLevel(), markerPos, neverFailed, onlyStuckHasFailed);
        helper.assertValueEqual(scan.outcome(), TunnelGeometry.ScanOutcome.FOUND, "a recently-failed position should not stop the scan from finding the next one");
        helper.assertValueEqual(scan.pos(), next, "the scan should skip the recently-failed shaft position and return the next uncleared one");

        FailedTargetTracker tracker = new FailedTargetTracker();
        for (int attempt = 0; attempt < 3; attempt++) {
            tracker.recordFailure(stuck);
        }
        helper.getLevel().setBlockAndUpdate(next, Blocks.AIR.defaultBlockState());
        TunnelGeometry.ScanResult permanentScan = BranchGeometry.findNextUnclearedPosition(site, helper.getLevel(), markerPos, tracker::isPermanentlyFailed, tracker::isRecentlyFailed);
        helper.assertValueEqual(
                permanentScan.outcome(), TunnelGeometry.ScanOutcome.COMPLETE,
                "a permanently-failed shaft position should be skipped exactly like bedrock, letting a Branch site with nothing else left report itself complete"
        );

        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void branchGeometryApproachWaypointProjectsOntoTheRightFloorForEachRegion(GameTestHelper helper) {
        BlockPos markerPos = helper.absolutePos(new BlockPos(1, 2, 1));
        var placed = ModWorkSiteBlocks.WORK_SITE_MARKER.get().defaultBlockState().setValue(WorkSiteMarkerBlock.FACING, Direction.SOUTH);
        helper.getLevel().setBlockAndUpdate(markerPos, placed);
        WorkSiteMarkerBlockEntity site = (WorkSiteMarkerBlockEntity) helper.getLevel().getBlockEntity(markerPos);
        site.setCategory(WorkJob.WOOD_CUTTING);
        site.setLength(4);
        site.setFloorCount(2);

        BlockPos floorOrigin = BranchGeometry.floorOrigin(site, 0);
        Direction forward = TunnelGeometry.forward(site);
        Direction side = TunnelGeometry.side(site);

        BlockPos shaftTarget = floorOrigin.relative(forward, 2).relative(side, 1).above(1);
        BlockPos expectedShaftWaypoint = floorOrigin.relative(forward, 1).relative(side, 1);
        helper.assertValueEqual(
                BranchGeometry.approachWaypoint(site, shaftTarget), expectedShaftWaypoint,
                "a shaft target's waypoint should project onto the shaft's own floor and step back one toward the entrance"
        );

        BlockPos branchTarget = floorOrigin.relative(side, 4).relative(forward, 3).above(1);
        BlockPos expectedBranchWaypoint = floorOrigin.relative(side, 3).relative(forward, 3);
        helper.assertValueEqual(
                BranchGeometry.approachWaypoint(site, branchTarget), expectedBranchWaypoint,
                "a branch target's waypoint should project onto the branch's own floor and step back one toward the shaft"
        );

        BlockPos connectorTarget = floorOrigin.below(2);
        BlockPos expectedConnectorWaypoint = connectorTarget.above(1);
        helper.assertValueEqual(
                BranchGeometry.approachWaypoint(site, connectorTarget), expectedConnectorWaypoint,
                "a connector target's waypoint should be one step back up, toward the already-cleared floor above"
        );

        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void branchGeometryApproachWaypointForABranchsFirstRowLandsInsideTheClearedShaft(GameTestHelper helper) {
        BlockPos markerPos = helper.absolutePos(new BlockPos(1, 2, 1));
        var placed = ModWorkSiteBlocks.WORK_SITE_MARKER.get().defaultBlockState().setValue(WorkSiteMarkerBlock.FACING, Direction.SOUTH);
        helper.getLevel().setBlockAndUpdate(markerPos, placed);
        WorkSiteMarkerBlockEntity site = (WorkSiteMarkerBlockEntity) helper.getLevel().getBlockEntity(markerPos);
        site.setCategory(WorkJob.WOOD_CUTTING);

        BlockPos floorOrigin = BranchGeometry.floorOrigin(site, 0);
        Direction forward = TunnelGeometry.forward(site);
        Direction side = TunnelGeometry.side(site);

        // A branch's very first row (the one touching the shaft) has nowhere further to step back
        // within the branch itself - a live-testing bug found this landing the waypoint exactly on
        // the (still solid) target, since an earlier version clamped the step-back at the branch's
        // own edge instead of letting it continue one more step into the shaft chamber, which scan
        // order guarantees is already fully cleared by the time any branch target is ever offered.
        BlockPos firstRowTarget = floorOrigin.relative(side, BranchGeometry.SHAFT_HALF_SPAN + 1).relative(forward, 3);
        BlockPos expectedWaypoint = floorOrigin.relative(side, BranchGeometry.SHAFT_HALF_SPAN).relative(forward, 3);
        helper.assertValueEqual(
                BranchGeometry.approachWaypoint(site, firstRowTarget), expectedWaypoint,
                "a branch's first-row waypoint should land one step inside the already-cleared shaft chamber, not on the target itself"
        );

        helper.succeed();
    }

    private static void fillWithAir(GameTestHelper helper, TunnelGeometry.Bounds bounds) {
        fillWithAir(helper, bounds.min(), bounds.max());
    }

    private static void fillWithAir(GameTestHelper helper, BlockPos corner1, BlockPos corner2) {
        int minX = Math.min(corner1.getX(), corner2.getX());
        int minY = Math.min(corner1.getY(), corner2.getY());
        int minZ = Math.min(corner1.getZ(), corner2.getZ());
        int maxX = Math.max(corner1.getX(), corner2.getX());
        int maxY = Math.max(corner1.getY(), corner2.getY());
        int maxZ = Math.max(corner1.getZ(), corner2.getZ());
        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    helper.getLevel().setBlockAndUpdate(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState());
                }
            }
        }
    }

    @GameTest(template = "empty")
    public static void tunnelGeometryFindsNextUnclearedPositionAndSkipsUnbreakableBlocks(GameTestHelper helper) {
        BlockPos markerPos = helper.absolutePos(new BlockPos(1, 2, 1));
        var placed = ModWorkSiteBlocks.WORK_SITE_MARKER.get().defaultBlockState().setValue(WorkSiteMarkerBlock.FACING, Direction.SOUTH);
        helper.getLevel().setBlockAndUpdate(markerPos, placed);
        WorkSiteMarkerBlockEntity site = (WorkSiteMarkerBlockEntity) helper.getLevel().getBlockEntity(markerPos);
        site.setWidth(1);
        site.setHeight(1);
        site.setLength(3);
        // WorkSiteMarkerBlockEntity.MIN_HEIGHT is 2, so the height above silently clamps up to 2 -
        // the scan therefore checks both this row and the one above it. Explicitly clear the upper
        // row to air rather than leaving it to whatever real terrain happens to be there, or this
        // test's outcome depends on where GameTest happens to place its structure this run.
        BlockPos first = helper.absolutePos(new BlockPos(1, 2, 0));
        BlockPos second = helper.absolutePos(new BlockPos(1, 2, -1));
        BlockPos third = helper.absolutePos(new BlockPos(1, 2, -2));
        helper.getLevel().setBlockAndUpdate(first, Blocks.AIR.defaultBlockState());
        helper.getLevel().setBlockAndUpdate(second, Blocks.BEDROCK.defaultBlockState());
        helper.getLevel().setBlockAndUpdate(third, Blocks.STONE.defaultBlockState());
        for (BlockPos pos : new BlockPos[] {first, second, third}) {
            helper.getLevel().setBlockAndUpdate(pos.above(), Blocks.AIR.defaultBlockState());
        }

        Predicate<BlockPos> neverFailed = pos -> false;
        TunnelGeometry.ScanResult scan = TunnelGeometry.findNextUnclearedPosition(site, helper.getLevel(), markerPos, neverFailed, neverFailed);
        helper.assertValueEqual(scan.outcome(), TunnelGeometry.ScanOutcome.FOUND, "expected an uncleared, breakable position to be found");
        helper.assertValueEqual(scan.pos(), third, "an already-air position and an unbreakable bedrock position should both be skipped");

        helper.assertTrue(TunnelGeometry.contains(site, third), "third position should be inside the tunnel bounds");
        helper.assertFalse(TunnelGeometry.contains(site, third.relative(Direction.WEST)), "a position outside the tunnel's width should not be contained");

        helper.getLevel().setBlockAndUpdate(third, Blocks.AIR.defaultBlockState());
        helper.assertValueEqual(
                TunnelGeometry.findNextUnclearedPosition(site, helper.getLevel(), markerPos, neverFailed, neverFailed).outcome(), TunnelGeometry.ScanOutcome.COMPLETE,
                "a tunnel with nothing left to clear but an unbreakable block should report itself complete"
        );
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void tunnelSkipsRecentlyFailedPositionInsteadOfStallingOrCompleting(GameTestHelper helper) {
        BlockPos markerPos = helper.absolutePos(new BlockPos(1, 2, 1));
        var placed = ModWorkSiteBlocks.WORK_SITE_MARKER.get().defaultBlockState().setValue(WorkSiteMarkerBlock.FACING, Direction.SOUTH);
        helper.getLevel().setBlockAndUpdate(markerPos, placed);
        WorkSiteMarkerBlockEntity site = (WorkSiteMarkerBlockEntity) helper.getLevel().getBlockEntity(markerPos);
        site.setWidth(1);
        site.setHeight(1);
        site.setLength(2);

        // MIN_HEIGHT is 2, so height silently clamps up from 1 and the scan also checks the row
        // above each position - clear both explicitly rather than leaving them to whatever real
        // terrain is there.
        BlockPos stuck = helper.absolutePos(new BlockPos(1, 2, 0));
        BlockPos next = helper.absolutePos(new BlockPos(1, 2, -1));
        helper.getLevel().setBlockAndUpdate(stuck, Blocks.STONE.defaultBlockState());
        helper.getLevel().setBlockAndUpdate(next, Blocks.STONE.defaultBlockState());
        helper.getLevel().setBlockAndUpdate(stuck.above(), Blocks.AIR.defaultBlockState());
        helper.getLevel().setBlockAndUpdate(next.above(), Blocks.AIR.defaultBlockState());

        Predicate<BlockPos> neverFailed = pos -> false;
        Predicate<BlockPos> onlyStuckHasFailed = pos -> pos.equals(stuck);
        TunnelGeometry.ScanResult scan = TunnelGeometry.findNextUnclearedPosition(site, helper.getLevel(), markerPos, neverFailed, onlyStuckHasFailed);
        helper.assertValueEqual(scan.outcome(), TunnelGeometry.ScanOutcome.FOUND, "a recently-failed position should not stop the scan from finding the next one");
        helper.assertValueEqual(scan.pos(), next, "the scan should skip the recently-failed position and return the next uncleared one");

        helper.getLevel().setBlockAndUpdate(next, Blocks.AIR.defaultBlockState());
        TunnelGeometry.ScanResult allFailedOrClear = TunnelGeometry.findNextUnclearedPosition(site, helper.getLevel(), markerPos, neverFailed, onlyStuckHasFailed);
        helper.assertValueEqual(
                allFailedOrClear.outcome(), TunnelGeometry.ScanOutcome.BLOCKED_BY_RECENT_FAILURE,
                "a tunnel where everything else is clear but one position is only temporarily failed should report itself blocked, not complete"
        );
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void tunnelPermanentlySkipsRepeatedlyFailedPositionInsteadOfRetryingForever(GameTestHelper helper) {
        BlockPos markerPos = helper.absolutePos(new BlockPos(1, 2, 1));
        var placed = ModWorkSiteBlocks.WORK_SITE_MARKER.get().defaultBlockState().setValue(WorkSiteMarkerBlock.FACING, Direction.SOUTH);
        helper.getLevel().setBlockAndUpdate(markerPos, placed);
        WorkSiteMarkerBlockEntity site = (WorkSiteMarkerBlockEntity) helper.getLevel().getBlockEntity(markerPos);
        site.setWidth(1);
        site.setHeight(1);
        site.setLength(1);

        // MIN_HEIGHT is 2, so height silently clamps up from 1 and the scan also checks the row
        // above target - clear it explicitly rather than leaving it to whatever real terrain is there.
        BlockPos unreachable = helper.absolutePos(new BlockPos(1, 2, 0));
        helper.getLevel().setBlockAndUpdate(unreachable, Blocks.STONE.defaultBlockState());
        helper.getLevel().setBlockAndUpdate(unreachable.above(), Blocks.AIR.defaultBlockState());

        FailedTargetTracker tracker = new FailedTargetTracker();
        for (int attempt = 0; attempt < 3; attempt++) {
            tracker.recordFailure(unreachable);
        }
        helper.assertTrue(tracker.isPermanentlyFailed(unreachable), "three failures should be enough to mark a position permanently failed");

        TunnelGeometry.ScanResult scan = TunnelGeometry.findNextUnclearedPosition(site, helper.getLevel(), markerPos, tracker::isPermanentlyFailed, tracker::isRecentlyFailed);
        helper.assertValueEqual(
                scan.outcome(), TunnelGeometry.ScanOutcome.COMPLETE,
                "a permanently-failed position should be skipped exactly like bedrock, letting a tunnel with nothing else left report itself complete"
        );
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void tunnelApproachWaypointStaysOnTheFloorEvenForAnOverheadTarget(GameTestHelper helper) {
        BlockPos markerPos = helper.absolutePos(new BlockPos(1, 2, 1));
        // FACING SOUTH -> forward() is NORTH (-Z), so "one step back toward the entrance" from any
        // target is one step SOUTH (+Z) of it. origin() here is markerPos + NORTH*1 (default
        // offsetForward=1), i.e. local (1, 2, 0).
        var placed = ModWorkSiteBlocks.WORK_SITE_MARKER.get().defaultBlockState().setValue(WorkSiteMarkerBlock.FACING, Direction.SOUTH);
        helper.getLevel().setBlockAndUpdate(markerPos, placed);
        WorkSiteMarkerBlockEntity site = (WorkSiteMarkerBlockEntity) helper.getLevel().getBlockEntity(markerPos);

        // A ground-level target: the waypoint is simply one step back, same height.
        BlockPos groundTarget = helper.absolutePos(new BlockPos(1, 2, -2));
        helper.assertValueEqual(
                TunnelGeometry.approachWaypoint(site, groundTarget), groundTarget.relative(Direction.SOUTH),
                "a ground-level target's waypoint should be one step back at the same height"
        );

        // A target two blocks up (near the ceiling of a tall tunnel): the waypoint must stay on the
        // floor (the same height as origin/groundTarget above), not follow the target up into open
        // air with no floor beneath it - a real reported bug ("ignoring the block above it") traced
        // back to exactly this: a waypoint at ceiling height has nothing for ground-based navigation
        // to stand on, so the companion could never reliably path to it.
        BlockPos overheadTarget = helper.absolutePos(new BlockPos(1, 4, -2));
        BlockPos overheadWaypoint = TunnelGeometry.approachWaypoint(site, overheadTarget);
        helper.assertValueEqual(
                overheadWaypoint, groundTarget.relative(Direction.SOUTH),
                "an overhead target's waypoint should stay on the tunnel floor, one step back at the same forward/side column"
        );

        // The tunnel's very first mining position (f=0) is origin() itself, local (1, 2, 0) here.
        // Stepping back one more block from it lands on offsetForward - 1 relative to the marker,
        // which is the marker's own position (or worse) whenever offsetForward is at its
        // default/minimum value of 1 - a real bug where the per-tick navigation target (not just
        // the one-time claim-time reachability probe, fixed separately) could send the companion
        // toward the solid marker block itself. The waypoint for f=0 must not step back past origin.
        BlockPos entranceTarget = helper.absolutePos(new BlockPos(1, 2, 0));
        helper.assertValueEqual(
                TunnelGeometry.approachWaypoint(site, entranceTarget), entranceTarget,
                "the first mining position's waypoint must not step back past the tunnel's own origin"
        );
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void tunnelPicksNearestUnclearedPositionWithinTheSameDepthSliceInsteadOfFixedIterationOrder(GameTestHelper helper) {
        BlockPos markerPos = helper.absolutePos(new BlockPos(1, 2, 1));
        var placed = ModWorkSiteBlocks.WORK_SITE_MARKER.get().defaultBlockState().setValue(WorkSiteMarkerBlock.FACING, Direction.SOUTH);
        helper.getLevel().setBlockAndUpdate(markerPos, placed);
        WorkSiteMarkerBlockEntity site = (WorkSiteMarkerBlockEntity) helper.getLevel().getBlockEntity(markerPos);
        site.setWidth(3);
        site.setHeight(1);
        site.setLength(1);

        // forward() is NORTH and side() is EAST here, so this single depth slice has three lateral
        // cells: west, center (origin), and east of it. A fixed west-to-east iteration order would
        // always return west first regardless of where the companion actually stands.
        BlockPos west = helper.absolutePos(new BlockPos(0, 2, 0));
        BlockPos center = helper.absolutePos(new BlockPos(1, 2, 0));
        BlockPos east = helper.absolutePos(new BlockPos(2, 2, 0));
        for (BlockPos pos : new BlockPos[] {west, center, east}) {
            helper.getLevel().setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
            // MIN_HEIGHT clamps height 1 up to 2 - clear the extra row explicitly (see other tunnel tests).
            helper.getLevel().setBlockAndUpdate(pos.above(), Blocks.AIR.defaultBlockState());
        }

        Predicate<BlockPos> neverFailed = pos -> false;
        // Far along the same column as the east cell, so it is unambiguously the nearest of the
        // three even though iterating west-to-east would reach west first.
        BlockPos companionNearEast = helper.absolutePos(new BlockPos(2, 2, 10));
        TunnelGeometry.ScanResult scan = TunnelGeometry.findNextUnclearedPosition(site, helper.getLevel(), companionNearEast, neverFailed, neverFailed);
        helper.assertValueEqual(scan.outcome(), TunnelGeometry.ScanOutcome.FOUND, "expected an uncleared position to be found");
        helper.assertValueEqual(
                scan.pos(), east,
                "the scan should pick the position nearest the companion within the same depth slice, not always the first one in iteration order"
        );
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void homeWanderGoalStaysWithinHomeRadiusEvenWhenFarFromHome(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeMiner(helper);
        companion.setJobEnabled(WorkJob.MINING, false);
        BlockPos home = companion.getHomePos().orElseThrow();
        int radius = 10;
        companion.setHomeRadius(radius);
        BlockPos farFromHome = home.offset(50, 0, 0);
        companion.setPos(farFromHome.getX() + 0.5, farFromHome.getY(), farFromHome.getZ() + 0.5);
        // PathNavigation.canUpdatePath() requires onGround() (or in liquid, or a passenger) before it
        // will compute a path at all - true for a real, ticked entity that has settled under gravity,
        // but this companion is never spawned or ticked, so it defaults to false.
        companion.setOnGround(true);

        CompanionHomeWanderGoal goal = new CompanionHomeWanderGoal(companion, 1.0D);
        boolean started = false;
        for (int attempt = 0; attempt < 20 && !started; attempt++) {
            goal.trigger();
            if (goal.canUse()) {
                goal.start();
                started = true;
            }
        }
        helper.assertTrue(started, "expected the wander goal to find a valid position within a bounded number of attempts");

        BlockPos wanderTarget = companion.getNavigation().getTargetPos();
        double horizontalDistSqr = home.distSqr(new BlockPos(wanderTarget.getX(), home.getY(), wanderTarget.getZ()));
        helper.assertTrue(
                horizontalDistSqr <= (double) radius * radius,
                "wander target " + wanderTarget + " should stay within the configured Home Radius of " + home + ", not near wherever the companion currently stands"
        );
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void workSiteClaimIsExclusiveAndReleasable(GameTestHelper helper) {
        CompanionEntity companionA = createCompanion(helper);
        CompanionEntity companionB = createCompanion(helper);
        BlockPos pos = helper.absolutePos(new BlockPos(1, 2, 1));
        helper.getLevel().setBlockAndUpdate(pos, ModWorkSiteBlocks.WORK_SITE_MARKER.get().defaultBlockState());
        WorkSiteMarkerBlockEntity site = (WorkSiteMarkerBlockEntity) helper.getLevel().getBlockEntity(pos);
        // tryClaim/release don't check category or mining task at all - switch away from Mining
        // immediately so this marker (left at Job=Mining/Mining Task=Tunnel by default) can't be
        // found and mined into by another test's companion for the rest of the run.
        site.setCategory(WorkJob.WOOD_CUTTING);

        helper.assertTrue(site.tryClaim(companionA, 0L), "first claim should succeed");
        helper.assertFalse(site.tryClaim(companionB, 10L), "a second companion should not be able to claim an actively-held site");
        helper.assertTrue(site.tryClaim(companionA, 20L), "the claimant renewing its own claim should succeed");

        site.release(companionB);
        helper.assertTrue(site.isClaimedBy(companionA), "release by a non-claimant must not clear the claim");

        site.release(companionA);
        helper.assertFalse(site.isClaimed(), "release by the claimant should clear the claim");
        helper.assertTrue(site.tryClaim(companionB, 30L), "an unclaimed site should be claimable by anyone");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void workSiteClaimBecomesReclaimableAfterTimeout(GameTestHelper helper) {
        CompanionEntity companionA = createCompanion(helper);
        CompanionEntity companionB = createCompanion(helper);
        BlockPos pos = helper.absolutePos(new BlockPos(1, 2, 1));
        helper.getLevel().setBlockAndUpdate(pos, ModWorkSiteBlocks.WORK_SITE_MARKER.get().defaultBlockState());
        WorkSiteMarkerBlockEntity site = (WorkSiteMarkerBlockEntity) helper.getLevel().getBlockEntity(pos);
        // tryClaim/isClaimStale don't check category or mining task at all - switch away from Mining
        // immediately so this marker (left at Job=Mining/Mining Task=Tunnel by default, with a claim
        // this test deliberately makes stale) can't be found and mined into by another test's
        // companion once the timeout passes.
        site.setCategory(WorkJob.WOOD_CUTTING);

        helper.assertTrue(site.tryClaim(companionA, 0L), "first claim should succeed");
        helper.assertFalse(
                site.tryClaim(companionB, WorkSiteMarkerBlockEntity.CLAIM_TIMEOUT_TICKS - 1),
                "a claim within the timeout window should not be reclaimable by another companion"
        );
        helper.assertTrue(
                site.tryClaim(companionB, WorkSiteMarkerBlockEntity.CLAIM_TIMEOUT_TICKS + 1),
                "a claim that has gone stale past the timeout should become reclaimable"
        );
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void workSiteFinderRespectsJobTypeClaimAndRadius(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        BlockPos home = helper.absolutePos(new BlockPos(0, 2, 0));
        companion.setPos(home.getX() + 0.5, home.getY(), home.getZ() + 0.5);

        BlockPos branchPos = helper.absolutePos(new BlockPos(2, 2, 3));
        helper.getLevel().setBlockAndUpdate(branchPos, ModWorkSiteBlocks.WORK_SITE_MARKER.get().defaultBlockState());
        WorkSiteMarkerBlockEntity branchSite = (WorkSiteMarkerBlockEntity) helper.getLevel().getBlockEntity(branchPos);
        branchSite.cycleMiningTask();
        // Switch category away from Mining immediately, not after the assertions below - onLoad()
        // (and therefore WorkSiteRegistry registration) only happens on the next tick, so leaving this
        // at Job=Mining/Mining Task=Branch for even one tick already makes it visible to any other
        // test's companion ticking that same tick, a real, reproducible cause of cross-test
        // contamination caught live. The exclusion assertion below still passes either way - it only
        // checks that a Tunnel search skips this site, true whether that's because of the mismatched
        // Mining Task or (as here) the mismatched category.
        branchSite.setCategory(WorkJob.WOOD_CUTTING);

        BlockPos tunnelPos = helper.absolutePos(new BlockPos(3, 2, -2));
        helper.getLevel().setBlockAndUpdate(tunnelPos, ModWorkSiteBlocks.WORK_SITE_MARKER.get().defaultBlockState());

        // WorkSiteMarkerBlockEntity.onLoad() (and therefore WorkSiteRegistry registration) is only invoked from
        // Level.tickBlockEntities() on the next tick, not synchronously from setBlockAndUpdate.
        helper.runAfterDelay(1, () -> {
            Optional<WorkSiteMarkerBlockEntity> wrongType =
                    WorkSiteFinder.findClaimableSite(companion, helper.getLevel(), WorkSiteJobType.TUNNEL, 6);
            helper.assertTrue(
                    wrongType.isEmpty() || !wrongType.get().getBlockPos().equals(branchPos),
                    "a Branch site should never satisfy a Tunnel search"
            );

            Optional<WorkSiteMarkerBlockEntity> found =
                    WorkSiteFinder.findClaimableSite(companion, helper.getLevel(), WorkSiteJobType.TUNNEL, 6);
            helper.assertTrue(
                    found.isPresent() && found.get().getBlockPos().equals(tunnelPos),
                    "expected the matching unclaimed Tunnel site to be found"
            );

            WorkSiteMarkerBlockEntity tunnelSite = (WorkSiteMarkerBlockEntity) helper.getLevel().getBlockEntity(tunnelPos);
            tunnelSite.tryClaim(createCompanion(helper), 0L);
            Optional<WorkSiteMarkerBlockEntity> foundAfterClaim =
                    WorkSiteFinder.findClaimableSite(companion, helper.getLevel(), WorkSiteJobType.TUNNEL, 6);
            helper.assertTrue(
                    foundAfterClaim.isEmpty() || !foundAfterClaim.get().getBlockPos().equals(tunnelPos),
                    "a site claimed by another companion should not be found as claimable"
            );

            Optional<WorkSiteMarkerBlockEntity> foundOutOfRange =
                    WorkSiteFinder.findClaimableSite(companion, helper.getLevel(), WorkSiteJobType.TUNNEL, 1);
            helper.assertTrue(
                    foundOutOfRange.isEmpty() || !foundOutOfRange.get().getBlockPos().equals(tunnelPos),
                    "a site beyond the search radius should not be found"
            );
            // Unlike branchPos, tunnelSite genuinely needs to stay a real Job=Mining/Mining Task=Tunnel
            // site for this test's own assertions above - switch it away now that they're done, so it
            // doesn't linger as a leftover contamination source for the rest of the run.
            tunnelSite.setCategory(WorkJob.WOOD_CUTTING);
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    @SuppressWarnings("removal")
    public static void ownershipGatesMutation(GameTestHelper helper) {
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        Player stranger = helper.makeMockPlayer(GameType.CREATIVE);
        CompanionEntity companion = createCompanion(helper);
        companion.setOwnerUUID(owner.getUUID());

        helper.assertTrue(companion.isOwnedBy(owner), "owner was rejected");
        helper.assertFalse(companion.isOwnedBy(stranger), "non-owner was accepted");

        if (companion.isOwnedBy(owner)) {
            companion.setMode(CompanionMode.FOLLOW);
        }
        if (companion.isOwnedBy(stranger)) {
            companion.setMode(CompanionMode.STAY);
        }
        helper.assertValueEqual(companion.getMode(), CompanionMode.FOLLOW, "owner-only mutation result");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void pendingAssignmentsReplaceExpireAndCancel(GameTestHelper helper) {
        UUID player = UUID.randomUUID();
        UUID secondPlayer = UUID.randomUUID();
        UUID firstCompanion = UUID.randomUUID();
        UUID secondCompanion = UUID.randomUUID();

        helper.assertTrue(PendingAssignmentState.begin(
                player, firstCompanion, PendingAssignmentState.AssignmentType.HOME, Level.OVERWORLD, 100L
        ).isEmpty(), "first assignment unexpectedly replaced another assignment");
        helper.assertValueEqual(PendingAssignmentState.begin(
                player, secondCompanion, PendingAssignmentState.AssignmentType.CHEST, Level.OVERWORLD, 200L
        ).orElseThrow().companionId(), firstCompanion, "replacement assignment");

        PendingAssignmentState.LookupResult active = PendingAssignmentState.lookup(player, Level.OVERWORLD, 201L);
        helper.assertValueEqual(active.status(), PendingAssignmentState.LookupStatus.ACTIVE, "active assignment status");
        helper.assertValueEqual(active.assignment().orElseThrow().companionId(), secondCompanion, "active companion");

        PendingAssignmentState.LookupResult dimensionChanged = PendingAssignmentState.lookup(player, Level.NETHER, 202L);
        helper.assertValueEqual(
                dimensionChanged.status(), PendingAssignmentState.LookupStatus.DIMENSION_CHANGED, "dimension cancellation"
        );

        PendingAssignmentState.begin(
                player, secondCompanion, PendingAssignmentState.AssignmentType.HOME, Level.OVERWORLD, 300L
        );
        long expiration = PendingAssignmentState.lookup(player, Level.OVERWORLD, 300L)
                .assignment().orElseThrow().expiresAtTick();
        helper.assertValueEqual(
                PendingAssignmentState.lookup(player, Level.OVERWORLD, expiration).status(),
                PendingAssignmentState.LookupStatus.EXPIRED,
                "expiration status"
        );

        PendingAssignmentState.begin(
                player, secondCompanion, PendingAssignmentState.AssignmentType.HOME, Level.OVERWORLD, 400L
        );
        PendingAssignmentState.begin(
                secondPlayer, secondCompanion, PendingAssignmentState.AssignmentType.CHEST, Level.OVERWORLD, 400L
        );
        helper.assertTrue(
                PendingAssignmentState.cancelForCompanion(secondCompanion).containsAll(java.util.Set.of(player, secondPlayer)),
                "companion cancellation did not remove every player"
        );
        helper.assertValueEqual(
                PendingAssignmentState.lookup(player, Level.OVERWORLD, 401L).status(),
                PendingAssignmentState.LookupStatus.NONE,
                "canceled assignment remained active"
        );
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void pathDebugPayloadIsBounded(GameTestHelper helper) {
        List<Node> nodes = new ArrayList<>();
        for (int i = 0; i < 300; i++) {
            nodes.add(new Node(i, 64, 0));
        }
        Path path = new Path(nodes, new BlockPos(299, 64, 0), true);
        path.setNextNodeIndex(150);

        CompanionPathDebugPayload payload = CompanionPathDebugPayload.of(42, path, Float.POSITIVE_INFINITY);

        helper.assertValueEqual(payload.nodes().size(), CompanionPathDebugPayload.MAX_NODES, "bounded node count");
        helper.assertValueEqual(payload.nodes().getFirst().x, 149, "bounded path start");
        helper.assertValueEqual(payload.nextNodeIndex(), 1, "adjusted next-node index");
        helper.assertValueEqual(payload.maxNodeDistance(), 0.0F, "finite render distance");
        helper.assertValueEqual(payload.toPath().getNextNodeIndex(), 1, "decoded next-node index");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void homePositionRequiresSafeStandingSpace(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        BlockPos floor = helper.absolutePos(BlockPos.ZERO);
        BlockPos standing = floor.above();
        helper.getLevel().setBlockAndUpdate(floor, Blocks.STONE.defaultBlockState());

        Optional<BlockPos> safe = HomePositioning.resolveSafeStandingPos(helper.getLevel(), companion, standing);
        helper.assertTrue(safe.isPresent(), "safe home position was not found");
        helper.assertTrue(safe.get().getY() >= standing.getY(), "safe home position moved downward");
        helper.assertTrue(safe.get().getY() <= standing.getY() + 16, "safe home position exceeded search range");

        for (int i = 0; i <= 16; i++) {
            helper.getLevel().setBlockAndUpdate(standing.above(i), Blocks.STONE.defaultBlockState());
        }
        Optional<BlockPos> blocked = HomePositioning.resolveSafeStandingPos(helper.getLevel(), companion, standing);
        helper.assertTrue(blocked.isEmpty(), "blocked home unexpectedly resolved");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void menuIndicesMapToDocumentedContainers(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.CREATIVE);
        CompanionEntity companion = createCompanion(helper);
        companion.setOwnerUUID(player.getUUID());
        CompanionMenu menu = new CompanionMenu(1, new Inventory(player), companion);

        helper.assertValueEqual(menu.slots.size(), 83, "menu slot count");
        assertSlot(helper, menu, 6, 9);
        assertSlot(helper, menu, 32, 35);
        assertSlot(helper, menu, 33, 0);
        assertSlot(helper, menu, 41, 8);
        assertSlot(helper, menu, 42, 36);
        assertSlot(helper, menu, 46, 40);
        assertSlot(helper, menu, 47, 9);
        assertSlot(helper, menu, 73, 35);
        assertSlot(helper, menu, 74, 0);
        assertSlot(helper, menu, 82, 8);
        helper.succeed();
    }

    private static CompanionEntity createCompanion(GameTestHelper helper) {
        CompanionEntity companion = ModEntityTypes.COMPANION.get().create(helper.getLevel());
        helper.assertTrue(companion != null, "companion entity creation failed");
        companion.setUUID(UUID.randomUUID());
        return companion;
    }

    private static CompanionEntity loadCopy(GameTestHelper helper, CompanionEntity source) {
        CompoundTag tag = source.saveWithoutId(new CompoundTag());
        CompanionEntity copy = createCompanion(helper);
        copy.load(tag);
        return copy;
    }

    private static void assertSlot(GameTestHelper helper, CompanionMenu menu, int menuIndex, int containerIndex) {
        helper.assertValueEqual(menu.slots.get(menuIndex).getSlotIndex(), containerIndex, "menu slot " + menuIndex);
    }
}
