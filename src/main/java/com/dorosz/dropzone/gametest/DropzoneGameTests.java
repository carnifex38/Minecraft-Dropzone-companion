package com.dorosz.dropzone.gametest;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.ai.work.CompanionWorkGoal;
import com.dorosz.dropzone.ai.work.WorldSafety;
import com.dorosz.dropzone.ai.work.mining.MiningJobBehavior;
import com.dorosz.dropzone.ai.work.mining.StripTunnel;
import com.dorosz.dropzone.attachment.ModAttachmentTypes;
import com.dorosz.dropzone.attachment.WorkSiteMarkerData;
import com.dorosz.dropzone.attachment.WorkSiteMarkers;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionMode;
import com.dorosz.dropzone.entity.ModEntityTypes;
import com.dorosz.dropzone.entity.WorkJob;
import com.dorosz.dropzone.entity.WorkJobSettings;
import com.dorosz.dropzone.homebase.AssignedStorage;
import com.dorosz.dropzone.homebase.HomePositioning;
import com.dorosz.dropzone.homebase.PendingAssignmentState;
import com.dorosz.dropzone.inventory.CompanionMenu;
import com.dorosz.dropzone.network.CompanionPathDebugPayload;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.phys.Vec3;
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
    public static void assignedStorageInsertMergesThenOverflowsWhenFull(GameTestHelper helper) {
        BlockPos chestPos = helper.absolutePos(new BlockPos(1, 1, 1));
        helper.getLevel().setBlockAndUpdate(chestPos, Blocks.CHEST.defaultBlockState());
        Container chest = (Container) helper.getLevel().getBlockEntity(chestPos);
        helper.assertTrue(chest != null, "chest block entity should exist");

        ItemStack remainder1 = AssignedStorage.insert(chest, new ItemStack(Items.IRON_INGOT, 40));
        helper.assertTrue(remainder1.isEmpty(), "first insert should fully fit into an empty slot");

        ItemStack remainder2 = AssignedStorage.insert(chest, new ItemStack(Items.IRON_INGOT, 40));
        helper.assertValueEqual(chest.getItem(0).getCount(), 64, "existing stack should top up to max stack size first");
        helper.assertTrue(remainder2.isEmpty(), "the rest should spill into the next empty slot");
        helper.assertValueEqual(chest.getItem(1).getCount(), 16, "overflow from the merge should land in the next slot");

        for (int slot = 0; slot < chest.getContainerSize(); slot++) {
            AssignedStorage.insert(chest, new ItemStack(Items.DIAMOND, 64));
        }
        ItemStack overflow = AssignedStorage.insert(chest, new ItemStack(Items.EMERALD, 1));
        helper.assertFalse(overflow.isEmpty(), "a full chest should return the whole stack as remainder, not silently vanish it");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void assignedStorageDepositAllMovesCompanionCargoIntoAssignedChest(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        BlockPos chestPos = helper.absolutePos(new BlockPos(2, 1, 1));
        helper.getLevel().setBlockAndUpdate(chestPos, Blocks.CHEST.defaultBlockState());
        companion.setHomePos(chestPos, helper.getLevel().dimension());
        companion.setHomeChestPos(chestPos);

        helper.assertTrue(
                AssignedStorage.resolveChest(companion).isPresent(), "assigned chest should resolve when loaded and in the home dimension"
        );

        companion.getInventory().setItem(0, new ItemStack(Items.RAW_IRON, 12));
        Container chest = AssignedStorage.resolveChest(companion).orElseThrow();
        AssignedStorage.depositAll(companion, chest);

        helper.assertTrue(companion.getInventory().getItem(0).isEmpty(), "companion cargo slot should be emptied after depositing");
        helper.assertValueEqual(chest.getItem(0).getCount(), 12, "chest should receive the deposited items");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void workSiteMarkerDataCodecRoundTripsThroughNbt(GameTestHelper helper) {
        UUID companionId = UUID.randomUUID();
        WorkSiteMarkerData data = WorkSiteMarkerData.create(WorkJob.MINING, companionId)
                .withMiningRules(new WorkSiteMarkerData.MiningRules(WorkSiteMarkerData.MiningStrategy.BRANCH, 3, 4, 64));

        Tag encoded = WorkSiteMarkerData.CODEC.encodeStart(NbtOps.INSTANCE, data)
                .getOrThrow(error -> new IllegalStateException("Failed to encode: " + error));
        WorkSiteMarkerData decoded = WorkSiteMarkerData.CODEC.parse(NbtOps.INSTANCE, encoded)
                .getOrThrow(error -> new IllegalStateException("Failed to decode: " + error));

        helper.assertValueEqual(decoded.job(), WorkJob.MINING, "job should round-trip");
        helper.assertValueEqual(decoded.miningRules().strategy(), WorkSiteMarkerData.MiningStrategy.BRANCH, "strategy should round-trip");
        helper.assertValueEqual(decoded.miningRules().boreWidth(), 3, "bore width should round-trip");
        helper.assertTrue(decoded.bookmarks().containsKey(companionId), "bookmark map should round-trip through NBT with UUID keys");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void workSiteMarkerAssignReplacesPreviousMarkerForSameCompanion(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        ServerLevel level = helper.getLevel();

        BlockPos firstPos = helper.absolutePos(new BlockPos(1, 1, 1));
        BlockPos secondPos = helper.absolutePos(new BlockPos(3, 1, 1));
        level.setBlockAndUpdate(firstPos, Blocks.OAK_SIGN.defaultBlockState());
        level.setBlockAndUpdate(secondPos, Blocks.OAK_SIGN.defaultBlockState());
        SignBlockEntity firstSign = (SignBlockEntity) level.getBlockEntity(firstPos);
        SignBlockEntity secondSign = (SignBlockEntity) level.getBlockEntity(secondPos);

        WorkSiteMarkers.assign(level, firstSign, firstPos, WorkJob.MINING, companion);
        helper.assertValueEqual(
                companion.getWorkSiteMarkerPos(WorkJob.MINING).orElseThrow(), firstPos, "companion should point at the first marker"
        );

        WorkSiteMarkers.assign(level, secondSign, secondPos, WorkJob.MINING, companion);
        helper.assertValueEqual(
                companion.getWorkSiteMarkerPos(WorkJob.MINING).orElseThrow(), secondPos, "companion should point at the second marker"
        );

        WorkSiteMarkerData firstData = firstSign.getExistingData(ModAttachmentTypes.WORK_SITE_MARKER.get()).orElseThrow();
        helper.assertTrue(!firstData.bookmarks().containsKey(companion.getUUID()), "old marker should no longer list this companion");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void workSiteMarkerAssignLinksASecondCompanionToTheSameMarker(GameTestHelper helper) {
        CompanionEntity first = createCompanion(helper);
        CompanionEntity second = createCompanion(helper);
        ServerLevel level = helper.getLevel();

        BlockPos markerPos = helper.absolutePos(new BlockPos(1, 1, 1));
        level.setBlockAndUpdate(markerPos, Blocks.OAK_SIGN.defaultBlockState());
        SignBlockEntity sign = (SignBlockEntity) level.getBlockEntity(markerPos);

        WorkSiteMarkers.assign(level, sign, markerPos, WorkJob.MINING, first);
        WorkSiteMarkers.assign(level, sign, markerPos, WorkJob.MINING, second);

        WorkSiteMarkerData data = sign.getExistingData(ModAttachmentTypes.WORK_SITE_MARKER.get()).orElseThrow();
        helper.assertTrue(data.bookmarks().containsKey(first.getUUID()), "first companion should remain linked");
        helper.assertTrue(data.bookmarks().containsKey(second.getUUID()), "second companion should be linked too");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void miningJobIsDomainReadyOnlyOnceAMarkerIsAssigned(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        MiningJobBehavior behavior = new MiningJobBehavior();

        helper.assertFalse(behavior.isDomainReady(companion), "mining should not be ready before a marker exists");

        ServerLevel level = helper.getLevel();
        BlockPos markerPos = helper.absolutePos(new BlockPos(1, 1, 1));
        level.setBlockAndUpdate(markerPos, Blocks.OAK_SIGN.defaultBlockState());
        SignBlockEntity sign = (SignBlockEntity) level.getBlockEntity(markerPos);
        WorkSiteMarkers.assign(level, sign, markerPos, WorkJob.MINING, companion);

        helper.assertTrue(behavior.isDomainReady(companion), "mining should be ready once a marker is assigned");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void companionWorkGoalOnlyRunsInHomeMode(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        ServerLevel level = helper.getLevel();

        BlockPos markerPos = helper.absolutePos(new BlockPos(1, 1, 1));
        level.setBlockAndUpdate(markerPos, Blocks.OAK_SIGN.defaultBlockState());
        SignBlockEntity sign = (SignBlockEntity) level.getBlockEntity(markerPos);
        WorkSiteMarkers.assign(level, sign, markerPos, WorkJob.MINING, companion);
        companion.setJobEnabled(WorkJob.MINING, true);
        companion.setWorkJobOrder(List.of(WorkJob.MINING));

        CompanionWorkGoal workGoal = companion.getWorkGoal();

        for (CompanionMode mode : new CompanionMode[] {CompanionMode.FOLLOW, CompanionMode.STAY, CompanionMode.WANDER}) {
            companion.setMode(mode);
            workGoal.debugForceEvaluationNow();
            helper.assertFalse(workGoal.canUse(), "Work should not run while the companion is in " + mode + " mode, even with an eligible job");
        }

        companion.setMode(CompanionMode.HOME);
        workGoal.debugForceEvaluationNow();
        helper.assertTrue(workGoal.canUse(), "Work should run once the companion is switched to Home mode with an eligible job");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void worldSafetyProtectsHomeRadiusAndFiltersRefinedBlocks(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        BlockPos home = helper.absolutePos(new BlockPos(0, 2, 0));
        companion.setHomePos(home, helper.getLevel().dimension());

        helper.assertTrue(WorldSafety.isWithinHomeSafeZone(companion, home), "home position itself should be inside the safe zone");
        helper.assertTrue(
                WorldSafety.isWithinHomeSafeZone(companion, home.offset(companion.getHomeRadius() - 1, 0, 0)),
                "a position just inside the radius should be protected"
        );
        helper.assertFalse(
                WorldSafety.isWithinHomeSafeZone(companion, home.offset(companion.getHomeRadius() + 10, 0, 0)),
                "a position well outside the radius should not be protected"
        );

        helper.assertTrue(WorldSafety.isRefinedBlock(Blocks.OAK_PLANKS.defaultBlockState()), "planks should be treated as refined");
        helper.assertTrue(WorldSafety.isRefinedBlock(Blocks.WHITE_WOOL.defaultBlockState()), "wool should be treated as refined");
        helper.assertFalse(WorldSafety.isRefinedBlock(Blocks.STONE.defaultBlockState()), "raw stone should not be treated as refined");
        helper.assertFalse(WorldSafety.isRefinedBlock(Blocks.IRON_ORE.defaultBlockState()), "ore should not be treated as refined");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void stripTunnelCrossSectionGeometry(GameTestHelper helper) {
        BlockPos origin = new BlockPos(0, 64, 0);
        WorkSiteMarkerData.MiningRules rules = new WorkSiteMarkerData.MiningRules(WorkSiteMarkerData.MiningStrategy.STRIP, 2, 3, 32);

        List<BlockPos> firstRow = StripTunnel.crossSection(origin, Direction.SOUTH, rules, 0);
        helper.assertValueEqual(firstRow.size(), 6, "a 2-wide, 3-tall cross-section should have 6 cells");
        helper.assertTrue(firstRow.contains(origin), "the first row should include the origin itself");
        helper.assertTrue(firstRow.contains(origin.above(2)), "the first row should reach the full bore height");

        List<BlockPos> tenthRow = StripTunnel.crossSection(origin, Direction.SOUTH, rules, 10);
        helper.assertTrue(tenthRow.contains(origin.relative(Direction.SOUTH, 10)), "row 10 should be 10 blocks south of the origin");

        helper.assertFalse(StripTunnel.isExhausted(rules, 31), "advanced just under max distance should not be exhausted");
        helper.assertTrue(StripTunnel.isExhausted(rules, 32), "advanced at max distance should be exhausted");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void miningJobClearsRowCollectingWhitelistedOreAndDiscardingFiller(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        ServerLevel level = helper.getLevel();

        BlockPos markerPos = helper.absolutePos(new BlockPos(0, 2, 0));
        level.setBlockAndUpdate(markerPos, Blocks.OAK_SIGN.defaultBlockState());
        SignBlockEntity sign = (SignBlockEntity) level.getBlockEntity(markerPos);
        WorkSiteMarkers.assign(level, sign, markerPos, WorkJob.MINING, companion);

        BlockPos origin = markerPos.relative(Direction.SOUTH, 1);
        BlockPos oreCell = origin.relative(Direction.EAST, 1);
        BlockPos blacklistedCell = origin;
        BlockPos fillerCellLow = origin.relative(Direction.EAST, 1).above(1);
        BlockPos refinedCell = origin.above(1);
        BlockPos bedrockCell = origin.relative(Direction.EAST, 1).above(2);
        BlockPos fillerCellHigh = origin.above(2);

        level.setBlockAndUpdate(oreCell, Blocks.IRON_ORE.defaultBlockState());
        level.setBlockAndUpdate(blacklistedCell, Blocks.DIAMOND_ORE.defaultBlockState());
        level.setBlockAndUpdate(fillerCellLow, Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(refinedCell, Blocks.OAK_PLANKS.defaultBlockState());
        level.setBlockAndUpdate(bedrockCell, Blocks.BEDROCK.defaultBlockState());
        level.setBlockAndUpdate(fillerCellHigh, Blocks.STONE.defaultBlockState());

        companion.setPos(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
        companion.getInventory().setItem(0, new ItemStack(Items.IRON_PICKAXE));

        ResourceLocation ironOreKey = BuiltInRegistries.ITEM.getKey(Items.IRON_ORE);
        ResourceLocation diamondOreKey = BuiltInRegistries.ITEM.getKey(Items.DIAMOND_ORE);
        companion.setWorkJobWhitelist(WorkJob.MINING, Set.of(ironOreKey, diamondOreKey));
        companion.setWorkJobBlacklist(WorkJob.MINING, Set.of(diamondOreKey));

        MiningJobBehavior behavior = new MiningJobBehavior();
        behavior.start(companion);
        for (int i = 0; i < 5; i++) {
            behavior.tick(companion);
        }

        helper.assertTrue(level.getBlockState(oreCell).isAir(), "whitelisted ore should be broken");
        helper.assertTrue(level.getBlockState(blacklistedCell).isAir(), "blacklisted-but-present ore should be broken as filler");
        helper.assertTrue(level.getBlockState(fillerCellLow).isAir(), "filler stone should be broken");
        helper.assertTrue(level.getBlockState(fillerCellHigh).isAir(), "filler stone should be broken");
        helper.assertFalse(level.getBlockState(refinedCell).isAir(), "a refined block should be left standing");
        helper.assertFalse(level.getBlockState(bedrockCell).isAir(), "an unbreakable block should be left standing");

        boolean collectedOreDrop = false;
        for (int slot = 0; slot < companion.getInventory().getContainerSize(); slot++) {
            if (companion.getInventory().getItem(slot).is(Items.RAW_IRON)) {
                collectedOreDrop = true;
            }
        }
        helper.assertTrue(collectedOreDrop, "the whitelisted ore's drop should have been collected into cargo");

        WorkSiteMarkerData updated = sign.getExistingData(ModAttachmentTypes.WORK_SITE_MARKER.get()).orElseThrow();
        helper.assertValueEqual(
                updated.bookmarks().get(companion.getUUID()).advanced(), 1, "the bookmark should advance exactly one row"
        );
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void miningJobEquipsPickaxeFromCargoBeforeBreakingOre(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        ServerLevel level = helper.getLevel();

        BlockPos markerPos = helper.absolutePos(new BlockPos(0, 2, 0));
        level.setBlockAndUpdate(markerPos, Blocks.OAK_SIGN.defaultBlockState());
        SignBlockEntity sign = (SignBlockEntity) level.getBlockEntity(markerPos);
        WorkSiteMarkerData single = WorkSiteMarkerData.create(WorkJob.MINING, companion.getUUID())
                .withMiningRules(new WorkSiteMarkerData.MiningRules(WorkSiteMarkerData.MiningStrategy.STRIP, 1, 1, 32));
        sign.setData(ModAttachmentTypes.WORK_SITE_MARKER.get(), single);
        sign.setChanged();
        companion.setWorkSiteMarker(WorkJob.MINING, markerPos, level.dimension());

        BlockPos origin = markerPos.relative(Direction.SOUTH, 1);
        level.setBlockAndUpdate(origin, Blocks.IRON_ORE.defaultBlockState());
        companion.setPos(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);

        companion.getInventory().setItem(20, new ItemStack(Items.IRON_PICKAXE));
        companion.setWorkJobWhitelist(WorkJob.MINING, Set.of(BuiltInRegistries.ITEM.getKey(Items.IRON_ORE)));

        helper.assertTrue(
                companion.getItemBySlot(EquipmentSlot.MAINHAND).isEmpty(), "mainhand should start empty for this test to be meaningful"
        );

        MiningJobBehavior behavior = new MiningJobBehavior();
        behavior.start(companion);
        behavior.tick(companion);

        helper.assertTrue(
                companion.getItemBySlot(EquipmentSlot.MAINHAND).is(Items.IRON_PICKAXE),
                "the pickaxe should have been equipped from cargo before breaking"
        );
        helper.assertTrue(level.getBlockState(origin).isAir(), "the ore should have been broken once the pickaxe was equipped");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void miningJobFollowsVeinBeyondTheTunnelFootprint(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        ServerLevel level = helper.getLevel();

        BlockPos markerPos = helper.absolutePos(new BlockPos(0, 2, 0));
        level.setBlockAndUpdate(markerPos, Blocks.OAK_SIGN.defaultBlockState());
        SignBlockEntity sign = (SignBlockEntity) level.getBlockEntity(markerPos);
        WorkSiteMarkerData single = WorkSiteMarkerData.create(WorkJob.MINING, companion.getUUID())
                .withMiningRules(new WorkSiteMarkerData.MiningRules(WorkSiteMarkerData.MiningStrategy.STRIP, 1, 1, 32));
        sign.setData(ModAttachmentTypes.WORK_SITE_MARKER.get(), single);
        sign.setChanged();
        companion.setWorkSiteMarker(WorkJob.MINING, markerPos, level.dimension());

        BlockPos origin = markerPos.relative(Direction.SOUTH, 1);
        BlockPos veinBlock1 = origin.above(1);
        BlockPos veinBlock2 = origin.above(2);
        level.setBlockAndUpdate(origin, Blocks.IRON_ORE.defaultBlockState());
        level.setBlockAndUpdate(veinBlock1, Blocks.IRON_ORE.defaultBlockState());
        level.setBlockAndUpdate(veinBlock2, Blocks.IRON_ORE.defaultBlockState());

        companion.setPos(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
        companion.getInventory().setItem(0, new ItemStack(Items.IRON_PICKAXE));
        companion.setWorkJobWhitelist(WorkJob.MINING, Set.of(BuiltInRegistries.ITEM.getKey(Items.IRON_ORE)));

        MiningJobBehavior behavior = new MiningJobBehavior();
        behavior.start(companion);
        for (int i = 0; i < 4; i++) {
            behavior.tick(companion);
        }

        helper.assertTrue(level.getBlockState(origin).isAir(), "the tunnel's own ore cell should be broken");
        helper.assertTrue(level.getBlockState(veinBlock1).isAir(), "a connected vein block outside the tunnel footprint should be broken too");
        helper.assertTrue(level.getBlockState(veinBlock2).isAir(), "the vein should be followed more than one hop");

        WorkSiteMarkerData updated = sign.getExistingData(ModAttachmentTypes.WORK_SITE_MARKER.get()).orElseThrow();
        helper.assertValueEqual(
                updated.bookmarks().get(companion.getUUID()).advanced(), 1,
                "the tunnel should still advance exactly one row once the vein detour finishes"
        );
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void miningJobVeinFollowingStopsAtTheSizeCap(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        ServerLevel level = helper.getLevel();

        BlockPos markerPos = helper.absolutePos(new BlockPos(0, 2, 0));
        level.setBlockAndUpdate(markerPos, Blocks.OAK_SIGN.defaultBlockState());
        SignBlockEntity sign = (SignBlockEntity) level.getBlockEntity(markerPos);
        WorkSiteMarkerData single = WorkSiteMarkerData.create(WorkJob.MINING, companion.getUUID())
                .withMiningRules(new WorkSiteMarkerData.MiningRules(WorkSiteMarkerData.MiningStrategy.STRIP, 1, 1, 32));
        sign.setData(ModAttachmentTypes.WORK_SITE_MARKER.get(), single);
        sign.setChanged();
        companion.setWorkSiteMarker(WorkJob.MINING, markerPos, level.dimension());

        BlockPos origin = markerPos.relative(Direction.SOUTH, 1);
        BlockPos markerSupportPos = markerPos.below();
        Vec3 companionCenter = new Vec3(origin.getX() + 0.5D, origin.getY(), origin.getZ() + 0.5D);
        companion.setPos(companionCenter.x, companionCenter.y, companionCenter.z);

        // Fill every position genuinely within the companion's interact range (not just a fixed-shape
        // guess) so this test can't be flaky about reachability: tickVein has no real navigation tick
        // driving it here (this loop calls behavior.tick() directly, not the real server tick loop), so
        // anything outside interact range would just stall forever waiting on movement that never happens.
        // The marker sign itself, and the block that holds it up, must stay untouched: breaking the
        // standing sign's support block knocks it down mid-vein and the marker becomes unresolvable.
        List<BlockPos> reachable = new ArrayList<>();
        for (int dx = -3; dx <= 3; dx++) {
            for (int dy = -3; dy <= 3; dy++) {
                for (int dz = -3; dz <= 3; dz++) {
                    if (dx == 0 && dy == 0 && dz == 0) {
                        continue;
                    }
                    BlockPos candidate = origin.offset(dx, dy, dz);
                    if (candidate.equals(markerPos) || candidate.equals(markerSupportPos)) {
                        continue;
                    }
                    if (companionCenter.distanceToSqr(Vec3.atCenterOf(candidate)) <= 9.0D) {
                        reachable.add(candidate);
                    }
                }
            }
        }
        helper.assertTrue(reachable.size() > 32, "test setup needs more than 32 reachable neighbors to exercise the cap");

        level.setBlockAndUpdate(origin, Blocks.IRON_ORE.defaultBlockState());
        for (BlockPos pos : reachable) {
            level.setBlockAndUpdate(pos, Blocks.IRON_ORE.defaultBlockState());
        }

        companion.getInventory().setItem(0, new ItemStack(Items.IRON_PICKAXE));
        companion.setWorkJobWhitelist(WorkJob.MINING, Set.of(BuiltInRegistries.ITEM.getKey(Items.IRON_ORE)));

        MiningJobBehavior behavior = new MiningJobBehavior();
        behavior.start(companion);
        for (int i = 0; i < reachable.size() + 5; i++) {
            behavior.tick(companion);
        }

        int brokenCount = 0;
        for (BlockPos pos : reachable) {
            if (level.getBlockState(pos).isAir()) {
                brokenCount++;
            }
        }
        helper.assertValueEqual(brokenCount, 32, "vein following should stop at the 32-block cap, not consume every connected neighbor");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void miningJobIsDomainReadyRespectsMobGriefingGameRule(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        ServerLevel level = helper.getLevel();

        BlockPos markerPos = helper.absolutePos(new BlockPos(0, 2, 0));
        level.setBlockAndUpdate(markerPos, Blocks.OAK_SIGN.defaultBlockState());
        SignBlockEntity sign = (SignBlockEntity) level.getBlockEntity(markerPos);
        WorkSiteMarkers.assign(level, sign, markerPos, WorkJob.MINING, companion);

        MiningJobBehavior behavior = new MiningJobBehavior();
        helper.assertTrue(behavior.isDomainReady(companion), "mining should be ready with a marker and mobGriefing on");

        level.getGameRules().getRule(GameRules.RULE_MOBGRIEFING).set(false, level.getServer());
        helper.assertFalse(behavior.isDomainReady(companion), "mining should not be ready while mobGriefing is off");

        level.getGameRules().getRule(GameRules.RULE_MOBGRIEFING).set(true, level.getServer());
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
