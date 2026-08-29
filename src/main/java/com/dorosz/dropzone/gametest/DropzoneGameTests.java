package com.dorosz.dropzone.gametest;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import com.dorosz.dropzone.DebugSettings;
import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.ai.work.CompanionWorkGoal;
import com.dorosz.dropzone.ai.work.WorldSafety;
import com.dorosz.dropzone.ai.work.mining.BranchTunnel;
import com.dorosz.dropzone.ai.work.mining.MiningJobBehavior;
import com.dorosz.dropzone.ai.work.mining.QuarryTunnel;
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
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.WallSignBlock;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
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
    public static void assignedStorageDepositAllHonorsReservePredicate(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        BlockPos chestPos = helper.absolutePos(new BlockPos(2, 1, 1));
        helper.getLevel().setBlockAndUpdate(chestPos, Blocks.CHEST.defaultBlockState());
        companion.setHomePos(chestPos, helper.getLevel().dimension());
        companion.setHomeChestPos(chestPos);
        Container chest = AssignedStorage.resolveChest(companion).orElseThrow();

        companion.getInventory().setItem(0, new ItemStack(Items.RAW_IRON, 12));
        companion.getInventory().setItem(1, new ItemStack(Items.TORCH, 4));
        AssignedStorage.depositAll(companion, chest, stack -> stack.is(Items.TORCH));

        helper.assertTrue(companion.getInventory().getItem(0).isEmpty(), "non-reserved cargo should still deposit");
        helper.assertTrue(companion.getInventory().getItem(1).is(Items.TORCH), "a reserved item should stay in cargo, untouched");
        helper.assertValueEqual(chest.getItem(0).getCount(), 12, "the chest should receive only the non-reserved items");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void workSiteMarkerDataCodecRoundTripsThroughNbt(GameTestHelper helper) {
        UUID companionId = UUID.randomUUID();
        WorkSiteMarkerData data = WorkSiteMarkerData.create(WorkJob.MINING, companionId)
                .withMiningRules(new WorkSiteMarkerData.MiningRules(WorkSiteMarkerData.MiningStrategy.BRANCH, 3, 4, 64, true, 4, 2, 8));

        Tag encoded = WorkSiteMarkerData.CODEC.encodeStart(NbtOps.INSTANCE, data)
                .getOrThrow(error -> new IllegalStateException("Failed to encode: " + error));
        WorkSiteMarkerData decoded = WorkSiteMarkerData.CODEC.parse(NbtOps.INSTANCE, encoded)
                .getOrThrow(error -> new IllegalStateException("Failed to decode: " + error));

        helper.assertValueEqual(decoded.job(), WorkJob.MINING, "job should round-trip");
        helper.assertValueEqual(decoded.miningRules().strategy(), WorkSiteMarkerData.MiningStrategy.BRANCH, "strategy should round-trip");
        helper.assertValueEqual(decoded.miningRules().boreWidth(), 3, "bore width should round-trip");
        helper.assertTrue(decoded.miningRules().invertDirection(), "invert direction should round-trip");
        helper.assertValueEqual(decoded.miningRules().totalBranches(), 4, "total branches should round-trip");
        helper.assertValueEqual(decoded.miningRules().branchFloors(), 2, "branch floors should round-trip");
        helper.assertTrue(decoded.bookmarks().containsKey(companionId), "bookmark map should round-trip through NBT with UUID keys");

        WorkSiteMarkerData.Bookmark branchBookmark = new WorkSiteMarkerData.Bookmark(
                5, WorkSiteMarkerData.BranchPhase.LEFT_BRANCH, 1, 3, 2
        );
        Tag encodedBookmark = WorkSiteMarkerData.Bookmark.CODEC.encodeStart(NbtOps.INSTANCE, branchBookmark)
                .getOrThrow(error -> new IllegalStateException("Failed to encode: " + error));
        WorkSiteMarkerData.Bookmark decodedBookmark = WorkSiteMarkerData.Bookmark.CODEC.parse(NbtOps.INSTANCE, encodedBookmark)
                .getOrThrow(error -> new IllegalStateException("Failed to decode: " + error));
        helper.assertValueEqual(decodedBookmark, branchBookmark, "a Branch bookmark should round-trip every field");

        Tag encodedWithoutNewFields = WorkSiteMarkerData.CODEC.encodeStart(
                        NbtOps.INSTANCE, data.withMiningRules(WorkSiteMarkerData.MiningRules.DEFAULT)
                )
                .getOrThrow(error -> new IllegalStateException("Failed to encode: " + error));
        if (encodedWithoutNewFields instanceof CompoundTag root
                && root.getCompound("mining_rules") instanceof CompoundTag miningRulesTag) {
            miningRulesTag.remove("invert_direction");
            miningRulesTag.remove("total_branches");
            miningRulesTag.remove("branch_floors");
        }
        WorkSiteMarkerData decodedLegacy = WorkSiteMarkerData.CODEC.parse(NbtOps.INSTANCE, encodedWithoutNewFields)
                .getOrThrow(error -> new IllegalStateException("Failed to decode: " + error));
        helper.assertFalse(
                decodedLegacy.miningRules().invertDirection(),
                "a marker saved before invert direction existed should default to false, not fail to load"
        );
        helper.assertValueEqual(decodedLegacy.miningRules().totalBranches(), 2, "a legacy marker should default to 2 total branches");
        helper.assertValueEqual(decodedLegacy.miningRules().branchFloors(), 1, "a legacy marker should default to 1 branch floor");

        Tag encodedLegacyBookmark = WorkSiteMarkerData.Bookmark.CODEC.encodeStart(NbtOps.INSTANCE, WorkSiteMarkerData.Bookmark.EMPTY)
                .getOrThrow(error -> new IllegalStateException("Failed to encode: " + error));
        if (encodedLegacyBookmark instanceof CompoundTag bookmarkTag) {
            bookmarkTag.remove("branch_phase");
            bookmarkTag.remove("branch_pair_index");
            bookmarkTag.remove("branch_progress");
            bookmarkTag.remove("floor");
        }
        WorkSiteMarkerData.Bookmark decodedLegacyBookmark = WorkSiteMarkerData.Bookmark.CODEC.parse(NbtOps.INSTANCE, encodedLegacyBookmark)
                .getOrThrow(error -> new IllegalStateException("Failed to decode: " + error));
        helper.assertValueEqual(
                decodedLegacyBookmark, WorkSiteMarkerData.Bookmark.EMPTY,
                "a Strip-only bookmark saved before Branch mining existed should decode to the same empty defaults"
        );
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void miningRulesClampsValuesOutsideTheirSaneRange(GameTestHelper helper) {
        // Every construction path (the network handler, the GUI's currentRules(), codec decode of a hand-edited
        // save, tests) funnels through MiningRules' own compact canonical constructor, so this is the one place
        // that needs to prove the clamp actually applies - no caller can bypass it.
        WorkSiteMarkerData.MiningRules tooLow =
                new WorkSiteMarkerData.MiningRules(WorkSiteMarkerData.MiningStrategy.BRANCH, 0, 0, 0, false, -5, 0, 0, 0);
        helper.assertValueEqual(tooLow.boreWidth(), WorkSiteMarkerData.MiningRules.MIN_BORE_WIDTH, "bore width should clamp up to its minimum");
        helper.assertValueEqual(tooLow.boreHeight(), WorkSiteMarkerData.MiningRules.MIN_BORE_HEIGHT, "bore height should clamp up to its minimum");
        helper.assertValueEqual(tooLow.maxDistance(), WorkSiteMarkerData.MiningRules.MIN_MAX_DISTANCE, "max distance should clamp up to its minimum");
        helper.assertValueEqual(
                tooLow.totalBranches(), WorkSiteMarkerData.MiningRules.MIN_TOTAL_BRANCHES, "total branches should clamp up to its minimum"
        );
        helper.assertValueEqual(
                tooLow.branchFloors(), WorkSiteMarkerData.MiningRules.MIN_BRANCH_FLOORS, "branch floors should clamp up to its minimum"
        );
        helper.assertValueEqual(
                tooLow.branchLength(), WorkSiteMarkerData.MiningRules.MIN_BRANCH_LENGTH, "branch length should clamp up to its minimum"
        );
        helper.assertValueEqual(
                tooLow.quarryDepth(), WorkSiteMarkerData.MiningRules.MIN_QUARRY_DEPTH, "quarry depth should clamp up to its minimum"
        );

        WorkSiteMarkerData.MiningRules tooHigh = new WorkSiteMarkerData.MiningRules(
                WorkSiteMarkerData.MiningStrategy.BRANCH, 999_999, 999_999, 999_999, false, 999_999, 999_999, 999_999, 999_999
        );
        helper.assertValueEqual(tooHigh.boreWidth(), WorkSiteMarkerData.MiningRules.MAX_BORE_WIDTH, "bore width should clamp down to its maximum");
        helper.assertValueEqual(
                tooHigh.boreHeight(), WorkSiteMarkerData.MiningRules.MAX_BORE_HEIGHT, "bore height should clamp down to its maximum"
        );
        helper.assertValueEqual(
                tooHigh.maxDistance(), WorkSiteMarkerData.MiningRules.MAX_MAX_DISTANCE,
                "max distance should clamp down to its maximum - an unbounded value would let Preview Pattern try to render "
                        + "one row box per row, every frame"
        );
        helper.assertValueEqual(
                tooHigh.totalBranches(), WorkSiteMarkerData.MiningRules.MAX_TOTAL_BRANCHES, "total branches should clamp down to its maximum"
        );
        helper.assertValueEqual(
                tooHigh.branchFloors(), WorkSiteMarkerData.MiningRules.MAX_BRANCH_FLOORS, "branch floors should clamp down to its maximum"
        );
        helper.assertValueEqual(
                tooHigh.branchLength(), WorkSiteMarkerData.MiningRules.MAX_BRANCH_LENGTH, "branch length should clamp down to its maximum"
        );
        helper.assertValueEqual(
                tooHigh.quarryDepth(), WorkSiteMarkerData.MiningRules.MAX_QUARRY_DEPTH, "quarry depth should clamp down to its maximum"
        );

        WorkSiteMarkerData.MiningRules inRange =
                new WorkSiteMarkerData.MiningRules(WorkSiteMarkerData.MiningStrategy.STRIP, 9, 4, 64, false, 3, 2, 16);
        helper.assertValueEqual(inRange.boreWidth(), 9, "a value already within range must be left untouched");
        helper.assertValueEqual(inRange.maxDistance(), 64, "a value already within range must be left untouched");

        // Encode a normal, in-range value, then hand-edit the raw tag to an absurd one before decoding - encoding
        // "tooHigh" itself would only round-trip the value it was already clamped to at construction, not prove
        // the clamp also fires on the decode path for a tag nothing in this codebase ever constructed.
        Tag encodedInRange = WorkSiteMarkerData.MiningRules.CODEC.encodeStart(NbtOps.INSTANCE, inRange)
                .getOrThrow(error -> new IllegalStateException("Failed to encode: " + error));
        helper.assertTrue(encodedInRange instanceof CompoundTag, "MiningRules should encode as a compound tag");
        ((CompoundTag) encodedInRange).putInt("max_distance", 999_999);
        WorkSiteMarkerData.MiningRules decodedAbsurd = WorkSiteMarkerData.MiningRules.CODEC.parse(NbtOps.INSTANCE, encodedInRange)
                .getOrThrow(error -> new IllegalStateException("Failed to decode: " + error));
        helper.assertValueEqual(
                decodedAbsurd.maxDistance(), WorkSiteMarkerData.MiningRules.MAX_MAX_DISTANCE,
                "the clamp must also apply on codec decode, so a hand-edited or corrupted save can't smuggle an absurd value in"
        );
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void withAllBookmarksClearedResetsEveryTrackedCompanionButNothingElse(GameTestHelper helper) {
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();
        WorkSiteMarkerData.MiningRules rules =
                new WorkSiteMarkerData.MiningRules(WorkSiteMarkerData.MiningStrategy.BRANCH, 2, 3, 32, true, 2, 2, 8);
        WorkSiteMarkerData data = new WorkSiteMarkerData(
                WorkJob.MINING,
                rules,
                Map.of(
                        first, new WorkSiteMarkerData.Bookmark(33, WorkSiteMarkerData.BranchPhase.LEFT_BRANCH, 1, 0, 0),
                        second, new WorkSiteMarkerData.Bookmark(10, WorkSiteMarkerData.BranchPhase.TRUNK, 0, 0, 0)
                )
        );

        WorkSiteMarkerData reset = data.withAllBookmarksCleared();

        helper.assertValueEqual(reset.job(), WorkJob.MINING, "clearing bookmarks must not touch the job");
        helper.assertValueEqual(reset.miningRules(), rules, "clearing bookmarks must not touch the mining rules");
        helper.assertValueEqual(reset.bookmarks().keySet(), data.bookmarks().keySet(), "every previously-tracked companion should still be tracked");
        helper.assertValueEqual(reset.bookmarks().get(first), WorkSiteMarkerData.Bookmark.EMPTY, "the first companion's progress should reset");
        helper.assertValueEqual(reset.bookmarks().get(second), WorkSiteMarkerData.Bookmark.EMPTY, "the second companion's progress should reset");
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
    public static void worldSafetyProtectsHomeRadius(GameTestHelper helper) {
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
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void stripTunnelCrossSectionGeometry(GameTestHelper helper) {
        BlockPos origin = new BlockPos(0, 64, 0);
        WorkSiteMarkerData.MiningRules rules = new WorkSiteMarkerData.MiningRules(WorkSiteMarkerData.MiningStrategy.STRIP, 2, 3, 32, false, 2, 1, 8);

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
    public static void stripTunnelExcavationFacingHonorsInvertDirection(GameTestHelper helper) {
        WorkSiteMarkerData.MiningRules normal = new WorkSiteMarkerData.MiningRules(WorkSiteMarkerData.MiningStrategy.STRIP, 1, 1, 32, false, 2, 1, 8);
        WorkSiteMarkerData.MiningRules inverted = new WorkSiteMarkerData.MiningRules(WorkSiteMarkerData.MiningStrategy.STRIP, 1, 1, 32, true, 2, 1, 8);

        BlockState wallSign = Blocks.OAK_WALL_SIGN.defaultBlockState().setValue(WallSignBlock.FACING, Direction.SOUTH);
        helper.assertValueEqual(
                StripTunnel.excavationFacing(wallSign, normal), Direction.SOUTH, "normal direction should match the wall sign's facing"
        );
        helper.assertValueEqual(
                StripTunnel.excavationFacing(wallSign, inverted), Direction.NORTH,
                "inverted direction should be the opposite of the wall sign's facing"
        );

        BlockState standingSign = Blocks.OAK_SIGN.defaultBlockState();
        Direction standingFacing = StripTunnel.readSignFacing(standingSign);
        helper.assertValueEqual(
                StripTunnel.excavationFacing(standingSign, normal), standingFacing,
                "normal direction should match the standing sign's rotation-derived facing"
        );
        helper.assertValueEqual(
                StripTunnel.excavationFacing(standingSign, inverted), standingFacing.getOpposite(),
                "inverted direction should be the opposite for a standing sign too"
        );
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void miningJobClearsRowCollectingWhitelistedOreAndFillerAsBuildingMaterial(GameTestHelper helper) {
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
        BlockPos naturallyTaggedFillerCell = origin.above(1);
        BlockPos bedrockCell = origin.relative(Direction.EAST, 1).above(2);
        BlockPos fillerCellHigh = origin.above(2);

        // Explicitly clear the approach lane behind this row - the test world outside the structure's own
        // template isn't guaranteed air, and a line-of-sight check needs genuine open space to stand in.
        for (int x = 0; x <= 1; x++) {
            for (int y = 0; y <= 2; y++) {
                for (int z = 0; z <= 1; z++) {
                    level.setBlockAndUpdate(origin.offset(x, y, z), Blocks.AIR.defaultBlockState());
                }
            }
        }

        level.setBlockAndUpdate(oreCell, Blocks.IRON_ORE.defaultBlockState());
        level.setBlockAndUpdate(blacklistedCell, Blocks.DIAMOND_ORE.defaultBlockState());
        level.setBlockAndUpdate(fillerCellLow, Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(naturallyTaggedFillerCell, Blocks.TERRACOTTA.defaultBlockState());
        level.setBlockAndUpdate(bedrockCell, Blocks.BEDROCK.defaultBlockState());
        level.setBlockAndUpdate(fillerCellHigh, Blocks.STONE.defaultBlockState());

        companion.getInventory().setItem(0, new ItemStack(Items.IRON_PICKAXE));

        ResourceLocation ironOreKey = BuiltInRegistries.ITEM.getKey(Items.IRON_ORE);
        ResourceLocation diamondOreKey = BuiltInRegistries.ITEM.getKey(Items.DIAMOND_ORE);
        companion.setWorkJobWhitelist(WorkJob.MINING, Set.of(ironOreKey, diamondOreKey));
        companion.setWorkJobBlacklist(WorkJob.MINING, Set.of(diamondOreKey));

        // Approach each cell from directly behind it (further from the marker, in the same column) so the
        // shot never has to cross the other column's cells, this test's own sign, or the permanently-standing
        // bedrock cell - all of which sit somewhere the same X or Y as a naive lateral approach would cross.
        List<BlockPos> scanOrder =
                List.of(oreCell, blacklistedCell, fillerCellLow, naturallyTaggedFillerCell, bedrockCell, fillerCellHigh);
        MiningJobBehavior behavior = new MiningJobBehavior();
        behavior.start(companion);
        for (int i = 0; i < 6; i++) {
            BlockPos target = origin;
            for (BlockPos cell : scanOrder) {
                if (!cell.equals(bedrockCell) && !level.getBlockState(cell).isAir()) {
                    target = cell;
                    break;
                }
            }
            BlockPos standAt = target.relative(Direction.SOUTH, 1);
            // Level the eye with the target cell's own center height, not the target's floor - otherwise the
            // elevated eye looks down at an angle that can clip the (still-solid) row directly above the target.
            double eyeY = target.getY() + 0.5 - companion.getEyeHeight();
            companion.setPos(standAt.getX() + 0.5, eyeY, standAt.getZ() + 0.5);
            behavior.tick(companion);
        }

        helper.assertTrue(level.getBlockState(oreCell).isAir(), "whitelisted ore should be broken");
        helper.assertTrue(level.getBlockState(blacklistedCell).isAir(), "blacklisted-but-present ore should be broken as filler");
        helper.assertTrue(level.getBlockState(fillerCellLow).isAir(), "filler stone should be broken");
        helper.assertTrue(level.getBlockState(fillerCellHigh).isAir(), "filler stone should be broken");
        helper.assertTrue(
                level.getBlockState(naturallyTaggedFillerCell).isAir(),
                "naturally generated terracotta outside the safe zone should be excavated like ordinary filler"
        );
        helper.assertFalse(level.getBlockState(bedrockCell).isAir(), "an unbreakable block should be left standing");

        boolean collectedOreDrop = false;
        boolean collectedCobblestone = false;
        boolean collectedTerracotta = false;
        for (int slot = 0; slot < companion.getInventory().getContainerSize(); slot++) {
            ItemStack stack = companion.getInventory().getItem(slot);
            if (stack.is(Items.RAW_IRON)) {
                collectedOreDrop = true;
            }
            if (stack.is(Items.COBBLESTONE)) {
                collectedCobblestone = true;
            }
            if (stack.is(Items.TERRACOTTA)) {
                collectedTerracotta = true;
            }
        }
        helper.assertTrue(collectedOreDrop, "the whitelisted ore's drop should have been collected into cargo");
        // MiningRules.DEFAULT is Any Solid Block mode - filler is now collected as potential construction
        // material rather than fully discarded, which is what makes "uses whatever it has on hand" true.
        helper.assertTrue(collectedCobblestone, "filler stone should be collected as building material under Any Solid Block mode");
        helper.assertTrue(collectedTerracotta, "filler terracotta should be collected as building material under Any Solid Block mode");

        WorkSiteMarkerData updated = sign.getExistingData(ModAttachmentTypes.WORK_SITE_MARKER.get()).orElseThrow();
        helper.assertValueEqual(
                updated.bookmarks().get(companion.getUUID()).advanced(), 1, "the bookmark should advance exactly one row"
        );
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void miningJobDiscardsFillerWhenTheConstructionFilterExcludesIt(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        ServerLevel level = helper.getLevel();

        BlockPos markerPos = helper.absolutePos(new BlockPos(0, 2, 0));
        level.setBlockAndUpdate(markerPos, Blocks.OAK_SIGN.defaultBlockState());
        SignBlockEntity sign = (SignBlockEntity) level.getBlockEntity(markerPos);
        WorkSiteMarkerData data = WorkSiteMarkerData.create(WorkJob.MINING, companion.getUUID())
                .withMiningRules(new WorkSiteMarkerData.MiningRules(WorkSiteMarkerData.MiningStrategy.STRIP, 1, 1, 32, false, 2, 1, 8));
        sign.setData(ModAttachmentTypes.WORK_SITE_MARKER.get(), data);
        sign.setChanged();
        companion.setWorkSiteMarker(WorkJob.MINING, markerPos, level.dimension());
        // Custom mode with an empty selection: nothing matches the filter, so filler must fall back to being
        // fully discarded - preserving the original, pre-Stage-21 behavior for an owner who deliberately
        // restricts what their companion is allowed to build with.
        companion.setMiningAnyBuildingBlock(false);

        BlockPos origin = markerPos.relative(Direction.SOUTH, 1);
        level.setBlockAndUpdate(origin, Blocks.STONE.defaultBlockState());
        companion.setPos(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);

        MiningJobBehavior behavior = new MiningJobBehavior();
        behavior.start(companion);
        behavior.tick(companion);

        helper.assertTrue(level.getBlockState(origin).isAir(), "the filler cell should still be broken");
        for (int slot = 0; slot < companion.getInventory().getContainerSize(); slot++) {
            helper.assertTrue(
                    companion.getInventory().getItem(slot).isEmpty(),
                    "with an empty Custom material filter, filler should be fully discarded, not collected"
            );
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void miningJobDigsInInvertedDirectionWhenConfigured(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        ServerLevel level = helper.getLevel();

        BlockPos markerPos = helper.absolutePos(new BlockPos(0, 2, 0));
        level.setBlockAndUpdate(markerPos, Blocks.OAK_WALL_SIGN.defaultBlockState().setValue(WallSignBlock.FACING, Direction.SOUTH));
        SignBlockEntity sign = (SignBlockEntity) level.getBlockEntity(markerPos);
        WorkSiteMarkerData inverted = WorkSiteMarkerData.create(WorkJob.MINING, companion.getUUID())
                .withMiningRules(new WorkSiteMarkerData.MiningRules(WorkSiteMarkerData.MiningStrategy.STRIP, 1, 1, 32, true, 2, 1, 8));
        sign.setData(ModAttachmentTypes.WORK_SITE_MARKER.get(), inverted);
        sign.setChanged();
        companion.setWorkSiteMarker(WorkJob.MINING, markerPos, level.dimension());

        BlockPos invertedCell = markerPos.relative(Direction.NORTH, 1);
        BlockPos normalDirectionCell = markerPos.relative(Direction.SOUTH, 1);
        level.setBlockAndUpdate(invertedCell, Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(normalDirectionCell, Blocks.STONE.defaultBlockState());
        companion.setPos(invertedCell.getX() + 0.5, invertedCell.getY(), invertedCell.getZ() + 0.5);

        MiningJobBehavior behavior = new MiningJobBehavior();
        behavior.start(companion);
        behavior.tick(companion);

        helper.assertTrue(
                level.getBlockState(invertedCell).isAir(),
                "with invertDirection set, the companion should dig away from the sign's raw facing, not toward it"
        );
        helper.assertFalse(
                level.getBlockState(normalDirectionCell).isAir(),
                "the block on the sign's raw-facing side should be untouched when direction is inverted"
        );
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void branchTunnelPureFunctions(GameTestHelper helper) {
        BlockPos origin = new BlockPos(0, 64, 0);
        Direction facing = Direction.SOUTH;

        helper.assertValueEqual(BranchTunnel.floorOrigin(origin, 0, 3), origin, "floor 0 origin should be unchanged");
        helper.assertValueEqual(
                BranchTunnel.floorOrigin(origin, 2, 3), origin.below(2 * BranchTunnel.floorSpacingRows(3)),
                "floor 2 origin should descend two shafts"
        );

        helper.assertValueEqual(BranchTunnel.floorSpacingRows(1), 3, "bore height 1 needs a 3-row shaft to leave a 2-row dividing wall");
        helper.assertValueEqual(BranchTunnel.floorSpacingRows(3), 5, "bore height 3 (the default) needs a 5-row shaft");
        BlockPos floor0Bottom = BranchTunnel.floorOrigin(origin, 0, 3);
        BlockPos floor1Top = BranchTunnel.floorOrigin(origin, 1, 3).above(3 - 1);
        helper.assertValueEqual(
                floor0Bottom.getY() - floor1Top.getY() - 1, BranchTunnel.FLOOR_DIVIDER_ROWS,
                "the solid gap between floor 0's bottom and floor 1's top trunk row must be exactly FLOOR_DIVIDER_ROWS, "
                        + "matching the branch dividing-wall thickness"
        );

        helper.assertValueEqual(BranchTunnel.branchFacing(facing, true), facing.getCounterClockWise(), "left branch faces counter-clockwise");
        helper.assertValueEqual(BranchTunnel.branchFacing(facing, false), facing.getClockWise(), "right branch faces clockwise");

        BlockPos leftOrigin = BranchTunnel.branchOrigin(origin, facing, 3, true, 1);
        helper.assertValueEqual(
                leftOrigin, origin.relative(facing, 3).relative(facing.getCounterClockWise(), 1),
                "left branch origin should be one block left of the trunk row at bore width 1"
        );
        BlockPos rightOrigin = BranchTunnel.branchOrigin(origin, facing, 3, false, 1);
        helper.assertValueEqual(
                rightOrigin, origin.relative(facing, 3).relative(facing.getClockWise(), 1),
                "right branch origin should be one block right of the trunk row at bore width 1"
        );

        helper.assertValueEqual(BranchTunnel.branchClearance(true, 1), 1, "bore width 1 keeps the legacy single-block clearance");
        helper.assertValueEqual(BranchTunnel.branchClearance(false, 1), 1, "bore width 1 is symmetric on both sides");
        helper.assertValueEqual(
                BranchTunnel.branchClearance(true, 2), 2, "bore width 2's left side must clear the trunk's wider left span"
        );
        helper.assertValueEqual(
                BranchTunnel.branchClearance(false, 2), 1, "bore width 2's right side is already flush at the legacy single-block clearance"
        );
        helper.assertValueEqual(BranchTunnel.branchClearance(true, 3), 2, "bore width 3 is symmetric and needs 2 blocks either side");
        helper.assertValueEqual(BranchTunnel.branchClearance(false, 3), 2, "bore width 3 is symmetric and needs 2 blocks either side");

        BlockPos wideLeftOrigin = BranchTunnel.branchOrigin(origin, facing, 3, true, 2);
        BlockPos wideRightOrigin = BranchTunnel.branchOrigin(origin, facing, 3, false, 2);
        BlockPos anchor = origin.relative(facing, 3);
        helper.assertValueEqual(
                wideLeftOrigin, anchor.relative(facing.getCounterClockWise(), 2),
                "at bore width 2 the left branch must clear the trunk's true edge, not just its centerline"
        );
        helper.assertValueEqual(
                wideRightOrigin, anchor.relative(facing.getClockWise(), 1),
                "at bore width 2 the right branch is already flush against the trunk one block out; using the left side's wider "
                        + "clearance here would leave a disconnecting gap instead of a mirrored pair"
        );

        BlockPos symmetricLeftOrigin = BranchTunnel.branchOrigin(origin, facing, 3, true, 3);
        BlockPos symmetricRightOrigin = BranchTunnel.branchOrigin(origin, facing, 3, false, 3);
        helper.assertValueEqual(
                symmetricLeftOrigin, anchor.relative(facing.getCounterClockWise(), 2), "bore width 3's left branch clears 2 blocks"
        );
        helper.assertValueEqual(
                symmetricRightOrigin, anchor.relative(facing.getClockWise(), 2),
                "bore width 3's right branch clears the identical 2 blocks, perfectly mirrored since the trunk is itself symmetric"
        );

        List<BlockPos> leftCrossSection =
                BranchTunnel.branchCrossSection(wideLeftOrigin, facing, BranchTunnel.branchFacing(facing, true), 2, 1, 0);
        List<BlockPos> rightCrossSection =
                BranchTunnel.branchCrossSection(wideRightOrigin, facing, BranchTunnel.branchFacing(facing, false), 2, 1, 0);
        helper.assertValueEqual(
                leftCrossSection.get(0).getZ(), rightCrossSection.get(0).getZ(),
                "left and right branches must occupy the identical along-trunk row on the trailing edge of their footprint, or they "
                        + "stagger diagonally relative to each other instead of mirroring"
        );
        helper.assertValueEqual(
                leftCrossSection.get(1).getZ(), rightCrossSection.get(1).getZ(),
                "left and right branches must occupy the identical along-trunk row on the leading edge of their footprint too"
        );
        helper.assertValueEqual(leftCrossSection.get(0).getZ(), anchor.getZ() - 1, "the footprint trails one row behind the anchor row");
        helper.assertValueEqual(leftCrossSection.get(1).getZ(), anchor.getZ(), "the footprint's other cell sits on the anchor row itself");

        helper.assertValueEqual(BranchTunnel.branchAnchorRow(1, 0), 3, "bore width 1's first branch pair anchors at its legacy spacing, row 3");
        helper.assertValueEqual(BranchTunnel.branchAnchorRow(1, 1), 6, "each further pair anchors one full spacing past the last");
        helper.assertTrue(BranchTunnel.branchPairFits(1, 4, 0), "a branch pair anchored before the trunk's own end fits");
        helper.assertFalse(BranchTunnel.branchPairFits(1, 3, 0), "a branch pair anchored at or past the trunk's own end does not fit");

        helper.assertValueEqual(BranchTunnel.branchSpacingRows(1), 3, "bore width 1 keeps the legacy 3-row spacing");
        helper.assertValueEqual(BranchTunnel.branchSpacingRows(2), 4, "bore width 2 needs a wider spacing to leave a 2-row dividing wall");
        helper.assertValueEqual(
                BranchTunnel.branchAnchorRow(2, 0), 4, "at bore width 2, the first pair anchors at the widened spacing, row 4, not row 3"
        );

        helper.assertTrue(BranchTunnel.shaftSide(0), "floor 0's descent shaft goes on the left");
        helper.assertFalse(BranchTunnel.shaftSide(1), "floor 1's shaft alternates to the right so it never stacks on floor 0's column");
        helper.assertTrue(BranchTunnel.shaftSide(2), "floor 2 alternates back to the left");

        helper.assertValueEqual(
                BranchTunnel.shaftCenter(origin, facing, 1, true),
                origin.relative(facing, 1).relative(facing.getCounterClockWise(), 2),
                "the shaft sits one row past the floor's own origin (clear of the marker) and offset to the side (clear of the trunk), "
                        + "not in line with it"
        );
        helper.assertValueEqual(
                BranchTunnel.shaftCenter(origin, facing, 3, true),
                origin.relative(facing, 1).relative(facing.getCounterClockWise(), 3),
                "a wider trunk needs proportionally more sideways clearance so the shaft's own 3x3 footprint still never overlaps it"
        );
        helper.assertValueEqual(
                BranchTunnel.shaftCenter(origin, facing, 1, false),
                origin.relative(facing, 1).relative(facing.getClockWise(), 2),
                "the shaft can sit on the right side too, offset symmetrically, for the alternating-floor case"
        );

        List<BlockPos> ring0 = BranchTunnel.descentRing(origin, 1, 0);
        helper.assertValueEqual(ring0.size(), 8, "at bore height 1, the descent ring surrounds the pillar with 8 walkway cells");
        helper.assertFalse(ring0.contains(origin), "the center pillar column is never a member of the ring, so it is never excavated");
        for (BlockPos cell : ring0) {
            helper.assertTrue(
                    Math.abs(cell.getX() - origin.getX()) <= 1 && Math.abs(cell.getZ() - origin.getZ()) <= 1 && cell.getY() == origin.getY(),
                    "every ring cell must sit within the 3x3 footprint at the correct level"
            );
        }

        List<BlockPos> tallRing0 = BranchTunnel.descentRing(origin, 3, 0);
        helper.assertValueEqual(tallRing0.size(), 24, "at bore height 3, each ring level should span all 3 rows of headroom, not a flat slice");
        for (BlockPos cell : tallRing0) {
            helper.assertTrue(
                    cell.getY() >= origin.getY() && cell.getY() <= origin.getY() + 2,
                    "every tall ring cell must fall within the level's own boreHeight-tall footprint"
            );
            helper.assertFalse(
                    cell.getX() == origin.getX() && cell.getZ() == origin.getZ(),
                    "the center pillar column must stay solid at every row of a tall ring, not just its floor"
            );
        }

        helper.assertValueEqual(
                BranchTunnel.descentStep(origin, 0), BranchTunnel.ringPositions(origin, 0).get(0),
                "the first level's step starts at the first ring position"
        );
        helper.assertValueEqual(
                BranchTunnel.descentStep(origin, 1), BranchTunnel.ringPositions(origin, 1).get(1),
                "each level's step advances one position around the ring"
        );
        helper.assertValueEqual(
                BranchTunnel.descentStep(origin, 8), BranchTunnel.ringPositions(origin, 8).get(0),
                "the step position wraps back to the start after one full 8-level rotation"
        );
        for (int levelDown = 0; levelDown < 8; levelDown++) {
            BlockPos current = BranchTunnel.descentStep(origin, levelDown);
            BlockPos next = BranchTunnel.descentStep(origin, levelDown + 1);
            int dx = Math.abs(next.getX() - current.getX());
            int dz = Math.abs(next.getZ() - current.getZ());
            helper.assertTrue(
                    dx <= 1 && dz <= 1 && dx + dz > 0,
                    "consecutive descent steps (level " + levelDown + " to " + (levelDown + 1) + ") must be adjacent ring positions "
                            + "tracing an actual rotation around the pillar, not jumping across the ring"
            );
        }

        helper.assertValueEqual(BranchTunnel.shaftLevelCount(1), 4, "bore height 1 needs 3 levels to reach the next floor plus 1 to land on it");
        helper.assertValueEqual(BranchTunnel.shaftLevelCount(3), 6, "bore height 3 (the default) needs a 6-level shaft to actually reach the next floor");

        for (int levelDown = 0; levelDown < 16; levelDown++) {
            BlockPos waypoint = BranchTunnel.openRingPosition(origin, levelDown);
            BlockPos stepPos = BranchTunnel.descentStep(origin, levelDown);
            helper.assertFalse(
                    waypoint.equals(stepPos), "the descent waypoint at level " + levelDown + " must never be the level's own solid step"
            );
            boolean dxZero = waypoint.getX() == origin.getX();
            boolean dzZero = waypoint.getZ() == origin.getZ();
            helper.assertTrue(
                    dxZero != dzZero,
                    "the descent waypoint at level " + levelDown + " must be an orthogonally-adjacent edge cell, never a diagonal corner"
            );
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void miningJobBranchDigsAfterTheEntireTrunkIsComplete(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        ServerLevel level = helper.getLevel();

        int maxDistance = 4;
        BlockPos markerPos = helper.absolutePos(new BlockPos(0, 2, 0));
        level.setBlockAndUpdate(markerPos, Blocks.OAK_WALL_SIGN.defaultBlockState().setValue(WallSignBlock.FACING, Direction.SOUTH));
        SignBlockEntity sign = (SignBlockEntity) level.getBlockEntity(markerPos);
        WorkSiteMarkerData data = WorkSiteMarkerData.create(WorkJob.MINING, companion.getUUID())
                .withMiningRules(
                        new WorkSiteMarkerData.MiningRules(WorkSiteMarkerData.MiningStrategy.BRANCH, 1, 1, maxDistance, false, 1, 1, 8)
                );
        sign.setData(ModAttachmentTypes.WORK_SITE_MARKER.get(), data);
        sign.setChanged();
        companion.setWorkSiteMarker(WorkJob.MINING, markerPos, level.dimension());

        BlockPos origin = markerPos.relative(Direction.SOUTH, 1);
        for (int x = -9; x <= 9; x++) {
            for (int z = 0; z <= 4; z++) {
                BlockPos pos = origin.offset(x, 0, z);
                if (pos.equals(markerPos)) {
                    continue;
                }
                level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
                // Explicitly clear headroom above the row - the test world outside the structure's own
                // template isn't guaranteed air, and a line-of-sight check needs genuine open space above
                // the recentered companion's elevated eye, not just an untouched-and-assumed-clear position.
                level.setBlockAndUpdate(pos.above(1), Blocks.AIR.defaultBlockState());
            }
        }
        companion.setPos(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);

        Direction leftFacing = BranchTunnel.branchFacing(Direction.SOUTH, true);
        Direction rightFacing = BranchTunnel.branchFacing(Direction.SOUTH, false);

        MiningJobBehavior behavior = new MiningJobBehavior();
        behavior.start(companion);
        boolean branchedBeforeTrunkDone = false;
        for (int i = 0; i < 80; i++) {
            WorkSiteMarkerData current = sign.getExistingData(ModAttachmentTypes.WORK_SITE_MARKER.get()).orElseThrow();
            WorkSiteMarkerData.Bookmark bookmark = current.bookmarks().getOrDefault(companion.getUUID(), WorkSiteMarkerData.Bookmark.EMPTY);
            int anchorRow = BranchTunnel.branchAnchorRow(1, bookmark.branchPairIndex());
            BlockPos focus = switch (bookmark.branchPhase()) {
                case TRUNK -> origin.relative(Direction.SOUTH, bookmark.advanced());
                case LEFT_BRANCH -> {
                    branchedBeforeTrunkDone |= bookmark.advanced() < maxDistance;
                    yield BranchTunnel.branchOrigin(origin, Direction.SOUTH, anchorRow, true, 1).relative(leftFacing, bookmark.branchProgress());
                }
                case RIGHT_BRANCH -> {
                    branchedBeforeTrunkDone |= bookmark.advanced() < maxDistance;
                    yield BranchTunnel.branchOrigin(origin, Direction.SOUTH, anchorRow, false, 1).relative(rightFacing, bookmark.branchProgress());
                }
                case DESCENDING -> origin;
            };
            companion.setPos(focus.getX() + 0.5, focus.getY(), focus.getZ() + 0.5);
            behavior.tick(companion);
        }

        BlockPos leftBranchFar =
                BranchTunnel.branchOrigin(origin, Direction.SOUTH, 3, true, 1).relative(leftFacing, 8 - 1);
        BlockPos rightBranchFar =
                BranchTunnel.branchOrigin(origin, Direction.SOUTH, 3, false, 1).relative(rightFacing, 8 - 1);
        BlockPos lastTrunkCell = origin.relative(Direction.SOUTH, 3);

        helper.assertFalse(
                branchedBeforeTrunkDone, "the trunk must be dug in full (Priority 1) before any branch pair starts (Priority 2)"
        );
        helper.assertTrue(level.getBlockState(lastTrunkCell).isAir(), "the trunk's last row should be dug");
        helper.assertTrue(level.getBlockState(leftBranchFar).isAir(), "the left branch should reach its full configured length");
        helper.assertTrue(level.getBlockState(rightBranchFar).isAir(), "the right branch should reach its full configured length");
        helper.assertFalse(
                behavior.isDomainReady(companion), "with one branch pair and one floor configured, the site should be fully exhausted"
        );
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void miningJobDigsEveryBranchPairInOrderStartingNearestTheMarker(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        ServerLevel level = helper.getLevel();

        int maxDistance = 8;
        BlockPos markerPos = helper.absolutePos(new BlockPos(0, 2, 0));
        level.setBlockAndUpdate(markerPos, Blocks.OAK_WALL_SIGN.defaultBlockState().setValue(WallSignBlock.FACING, Direction.SOUTH));
        SignBlockEntity sign = (SignBlockEntity) level.getBlockEntity(markerPos);
        WorkSiteMarkerData data = WorkSiteMarkerData.create(WorkJob.MINING, companion.getUUID())
                .withMiningRules(
                        new WorkSiteMarkerData.MiningRules(WorkSiteMarkerData.MiningStrategy.BRANCH, 1, 1, maxDistance, false, 2, 1, 2)
                );
        sign.setData(ModAttachmentTypes.WORK_SITE_MARKER.get(), data);
        sign.setChanged();
        companion.setWorkSiteMarker(WorkJob.MINING, markerPos, level.dimension());

        BlockPos origin = markerPos.relative(Direction.SOUTH, 1);
        for (int x = -6; x <= 6; x++) {
            for (int z = 0; z <= maxDistance; z++) {
                BlockPos pos = origin.offset(x, 0, z);
                if (pos.equals(markerPos)) {
                    continue;
                }
                level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
                level.setBlockAndUpdate(pos.above(1), Blocks.AIR.defaultBlockState());
            }
        }
        companion.setPos(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);

        Direction leftFacing = BranchTunnel.branchFacing(Direction.SOUTH, true);
        Direction rightFacing = BranchTunnel.branchFacing(Direction.SOUTH, false);

        MiningJobBehavior behavior = new MiningJobBehavior();
        behavior.start(companion);
        int firstTickPairIndex1Seen = -1;
        int lastTickPairIndex0Seen = -1;
        for (int i = 0; i < 60; i++) {
            WorkSiteMarkerData current = sign.getExistingData(ModAttachmentTypes.WORK_SITE_MARKER.get()).orElseThrow();
            WorkSiteMarkerData.Bookmark bookmark = current.bookmarks().getOrDefault(companion.getUUID(), WorkSiteMarkerData.Bookmark.EMPTY);
            boolean inBranch = bookmark.branchPhase() == WorkSiteMarkerData.BranchPhase.LEFT_BRANCH
                    || bookmark.branchPhase() == WorkSiteMarkerData.BranchPhase.RIGHT_BRANCH;
            if (inBranch && bookmark.branchPairIndex() == 0) {
                lastTickPairIndex0Seen = i;
            }
            if (inBranch && bookmark.branchPairIndex() == 1 && firstTickPairIndex1Seen < 0) {
                firstTickPairIndex1Seen = i;
            }
            int anchorRow = BranchTunnel.branchAnchorRow(1, bookmark.branchPairIndex());
            BlockPos focus = switch (bookmark.branchPhase()) {
                case TRUNK -> origin.relative(Direction.SOUTH, bookmark.advanced());
                case LEFT_BRANCH -> BranchTunnel.branchOrigin(origin, Direction.SOUTH, anchorRow, true, 1)
                        .relative(leftFacing, bookmark.branchProgress());
                case RIGHT_BRANCH -> BranchTunnel.branchOrigin(origin, Direction.SOUTH, anchorRow, false, 1)
                        .relative(rightFacing, bookmark.branchProgress());
                case DESCENDING -> origin;
            };
            companion.setPos(focus.getX() + 0.5, focus.getY(), focus.getZ() + 0.5);
            behavior.tick(companion);
        }

        helper.assertTrue(firstTickPairIndex1Seen >= 0, "the second branch pair should have been reached");
        helper.assertTrue(lastTickPairIndex0Seen >= 0, "the first branch pair should have been reached");
        helper.assertTrue(
                firstTickPairIndex1Seen > lastTickPairIndex0Seen,
                "pair 0, closest to the marker, must be fully dug before pair 1 starts"
        );

        BlockPos pair0LeftFar =
                BranchTunnel.branchOrigin(origin, Direction.SOUTH, BranchTunnel.branchAnchorRow(1, 0), true, 1).relative(leftFacing, 1);
        BlockPos pair1LeftFar =
                BranchTunnel.branchOrigin(origin, Direction.SOUTH, BranchTunnel.branchAnchorRow(1, 1), true, 1).relative(leftFacing, 1);
        helper.assertTrue(level.getBlockState(pair0LeftFar).isAir(), "pair 0's branch should be fully dug");
        helper.assertTrue(level.getBlockState(pair1LeftFar).isAir(), "pair 1's branch should be fully dug too");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void miningJobAlternatesTheDescentShaftSideBetweenFloors(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        ServerLevel level = helper.getLevel();
        level.addFreshEntity(companion);

        BlockPos markerPos = helper.absolutePos(new BlockPos(0, 2, 0));
        level.setBlockAndUpdate(markerPos, Blocks.OAK_WALL_SIGN.defaultBlockState().setValue(WallSignBlock.FACING, Direction.SOUTH));
        SignBlockEntity sign = (SignBlockEntity) level.getBlockEntity(markerPos);
        // Floor 1's descent shaft must land on the opposite side of the trunk from floor 0's, so two
        // vertically stacked floors never share a shaft column and turn into one continuous open pit.
        WorkSiteMarkerData.Bookmark seeded = new WorkSiteMarkerData.Bookmark(2, WorkSiteMarkerData.BranchPhase.DESCENDING, 0, 1, 1);
        WorkSiteMarkerData data = new WorkSiteMarkerData(
                WorkJob.MINING,
                new WorkSiteMarkerData.MiningRules(WorkSiteMarkerData.MiningStrategy.BRANCH, 1, 1, 2, false, 0, 3, 8),
                Map.of(companion.getUUID(), seeded)
        );
        sign.setData(ModAttachmentTypes.WORK_SITE_MARKER.get(), data);
        sign.setChanged();
        companion.setWorkSiteMarker(WorkJob.MINING, markerPos, level.dimension());

        BlockPos origin = markerPos.relative(Direction.SOUTH, 1);
        BlockPos floorOrigin = BranchTunnel.floorOrigin(origin, 1, 1);
        BlockPos expectedShaft = BranchTunnel.shaftCenter(floorOrigin, Direction.SOUTH, 1, BranchTunnel.shaftSide(1));
        BlockPos floor0Shaft = BranchTunnel.shaftCenter(floorOrigin, Direction.SOUTH, 1, BranchTunnel.shaftSide(0));
        helper.assertFalse(
                expectedShaft.getX() == floor0Shaft.getX() && expectedShaft.getZ() == floor0Shaft.getZ(),
                "floor 1's shaft column must differ from what floor 0's would have been, or they would stack into one pit"
        );
        // Index 1 - not the earlier-cleared level 0's own step - is where branchProgress=1's waypoint should
        // land; branchProgress-1 == 0 means the previous level's step sits at ring index 0 % 8 == 0.
        BlockPos expectedWaypoint = BranchTunnel.ringPositions(expectedShaft, 0).get(1);

        // Clear and floor the shaft's own ring so a real path can be found there, then connect it to a
        // distant standing point with an explicit corridor - relying on whatever ambient terrain the test
        // world happens to generate at this slot is not reliable enough for real pathfinding to succeed.
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                BlockPos cell = expectedShaft.offset(dx, 0, dz);
                level.setBlockAndUpdate(cell.below(), Blocks.STONE.defaultBlockState());
                if (dx == 0 && dz == 0) {
                    continue;
                }
                level.setBlockAndUpdate(cell, Blocks.AIR.defaultBlockState());
                level.setBlockAndUpdate(cell.above(), Blocks.AIR.defaultBlockState());
            }
        }
        Direction awayFromShaft = BranchTunnel.branchFacing(Direction.SOUTH, BranchTunnel.shaftSide(1));
        int corridorLength = 10;
        for (int i = 1; i <= corridorLength; i++) {
            BlockPos rowPos = expectedShaft.relative(awayFromShaft, i);
            level.setBlockAndUpdate(rowPos.below(), Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(rowPos, Blocks.AIR.defaultBlockState());
            level.setBlockAndUpdate(rowPos.above(), Blocks.AIR.defaultBlockState());
        }

        BlockPos standAt = expectedShaft.relative(awayFromShaft, corridorLength);
        companion.setPos(standAt.getX() + 0.5, standAt.getY(), standAt.getZ() + 0.5);
        companion.setOnGround(true);

        MiningJobBehavior behavior = new MiningJobBehavior();
        behavior.start(companion);
        behavior.tick(companion);

        Path path = companion.getNavigation().getPath();
        helper.assertTrue(path != null, "a path toward the current ring's own waypoint should have been created");
        // Compare only X/Z - pathfinding can snap the path's own endpoint node to a different standable Y
        // than the literal target block, which is not what this test is about.
        helper.assertValueEqual(
                path.getTarget().getX(), expectedWaypoint.getX(),
                "floor 1's descent waypoint must be computed from floor 1's own (opposite-side) shaft, not floor 0's"
        );
        helper.assertValueEqual(
                path.getTarget().getZ(), expectedWaypoint.getZ(),
                "floor 1's descent waypoint must be computed from floor 1's own (opposite-side) shaft, not floor 0's"
        );
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void miningJobBranchAtDefaultBoreWidthConnectsBothBranchesFlushToTheTrunk(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        ServerLevel level = helper.getLevel();

        BlockPos markerPos = helper.absolutePos(new BlockPos(0, 2, 0));
        level.setBlockAndUpdate(markerPos, Blocks.OAK_WALL_SIGN.defaultBlockState().setValue(WallSignBlock.FACING, Direction.SOUTH));
        SignBlockEntity sign = (SignBlockEntity) level.getBlockEntity(markerPos);
        WorkSiteMarkerData data = WorkSiteMarkerData.create(WorkJob.MINING, companion.getUUID())
                .withMiningRules(new WorkSiteMarkerData.MiningRules(WorkSiteMarkerData.MiningStrategy.BRANCH, 2, 1, 6, false, 1, 1, 8));
        sign.setData(ModAttachmentTypes.WORK_SITE_MARKER.get(), data);
        sign.setChanged();
        companion.setWorkSiteMarker(WorkJob.MINING, markerPos, level.dimension());

        BlockPos origin = markerPos.relative(Direction.SOUTH, 1);
        for (int x = -8; x <= 9; x++) {
            for (int z = 0; z <= 5; z++) {
                BlockPos pos = origin.offset(x, 0, z);
                if (pos.equals(markerPos)) {
                    continue;
                }
                level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
                // Explicitly clear headroom above the row - the test world outside the structure's own
                // template isn't guaranteed air, and a line-of-sight check needs genuine open space to
                // approach a cell from, not just an untouched-and-assumed-clear position.
                level.setBlockAndUpdate(pos.above(1), Blocks.AIR.defaultBlockState());
            }
        }
        companion.setPos(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);

        Direction leftFacing = BranchTunnel.branchFacing(Direction.SOUTH, true);
        Direction rightFacing = BranchTunnel.branchFacing(Direction.SOUTH, false);

        MiningJobBehavior behavior = new MiningJobBehavior();
        behavior.start(companion);
        for (int i = 0; i < 200; i++) {
            WorkSiteMarkerData current = sign.getExistingData(ModAttachmentTypes.WORK_SITE_MARKER.get()).orElseThrow();
            WorkSiteMarkerData.Bookmark bookmark = current.bookmarks().getOrDefault(companion.getUUID(), WorkSiteMarkerData.Bookmark.EMPTY);
            BlockPos focus;
            if (bookmark.branchPhase() == WorkSiteMarkerData.BranchPhase.LEFT_BRANCH
                    || bookmark.branchPhase() == WorkSiteMarkerData.BranchPhase.RIGHT_BRANCH) {
                boolean left = bookmark.branchPhase() == WorkSiteMarkerData.BranchPhase.LEFT_BRANCH;
                Direction branchFacing = left ? leftFacing : rightFacing;
                int anchorRow = BranchTunnel.branchAnchorRow(2, bookmark.branchPairIndex());
                BlockPos branchOrigin = BranchTunnel.branchOrigin(origin, Direction.SOUTH, anchorRow, left, 2);
                List<BlockPos> cells =
                        BranchTunnel.branchCrossSection(branchOrigin, Direction.SOUTH, branchFacing, 2, 1, bookmark.branchProgress());
                BlockPos target = cells.get(0);
                for (BlockPos cell : cells) {
                    if (!level.getBlockState(cell).isAir()) {
                        target = cell;
                        break;
                    }
                }
                // The row's two cells differ only along the trunk's own axis (Z); step further along that
                // same axis (never diagonally across the growth direction) so the ray to whichever cell is
                // still solid never grazes the corner of the other one.
                focus = target.relative(Direction.NORTH, 1);
            } else if (bookmark.branchPhase() == WorkSiteMarkerData.BranchPhase.TRUNK) {
                focus = bookmark.advanced() > 0 ? origin.relative(Direction.SOUTH, bookmark.advanced() - 1) : markerPos;
            } else {
                focus = origin;
            }
            companion.setPos(focus.getX() + 0.5, focus.getY(), focus.getZ() + 0.5);
            behavior.tick(companion);
        }

        BlockPos leftConnector = BranchTunnel.branchOrigin(origin, Direction.SOUTH, 4, true, 2);
        BlockPos rightConnector = BranchTunnel.branchOrigin(origin, Direction.SOUTH, 4, false, 2);
        BlockPos leftBranchFar = leftConnector.relative(leftFacing, 8 - 1);
        BlockPos rightBranchFar = rightConnector.relative(rightFacing, 8 - 1);
        BlockPos trunkPastBranch = origin.relative(Direction.SOUTH, 5);
        BlockPos leftFootprintTrailingEdge = leftConnector.relative(Direction.SOUTH, -1);
        BlockPos rightFootprintTrailingEdge = rightConnector.relative(Direction.SOUTH, -1);

        helper.assertValueEqual(
                leftFootprintTrailingEdge.getZ(), rightFootprintTrailingEdge.getZ(),
                "the left and right branches must occupy the same along-trunk row at their shared anchor, or they stagger diagonally "
                        + "relative to each other instead of mirroring"
        );
        helper.assertTrue(
                level.getBlockState(leftFootprintTrailingEdge).isAir(), "the left branch's trailing footprint row should be dug"
        );
        helper.assertTrue(
                level.getBlockState(rightFootprintTrailingEdge).isAir(), "the right branch's trailing footprint row should be dug"
        );
        helper.assertTrue(
                level.getBlockState(leftConnector).isAir(),
                "the left branch's connecting cell, flush against the trunk's true left edge, should be dug rather than skipped as "
                        + "already-clear trunk footprint"
        );
        helper.assertTrue(
                level.getBlockState(rightConnector).isAir(),
                "the right branch's connecting cell, flush against the trunk's true right edge, should be dug"
        );
        helper.assertTrue(
                level.getBlockState(leftBranchFar).isAir(), "the left branch should reach its full configured length even at a wider bore width"
        );
        helper.assertTrue(
                level.getBlockState(rightBranchFar).isAir(),
                "the right branch should reach its full configured length even at a wider bore width"
        );
        helper.assertTrue(
                level.getBlockState(trunkPastBranch).isAir(), "the trunk should keep digging past the branch pair instead of stalling"
        );
        helper.assertFalse(
                behavior.isDomainReady(companion), "with maxDistance reached and one floor configured, the site should be exhausted"
        );
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void miningJobBranchHonorsConfiguredBranchLength(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        ServerLevel level = helper.getLevel();

        BlockPos markerPos = helper.absolutePos(new BlockPos(0, 2, 0));
        level.setBlockAndUpdate(markerPos, Blocks.OAK_WALL_SIGN.defaultBlockState().setValue(WallSignBlock.FACING, Direction.SOUTH));
        SignBlockEntity sign = (SignBlockEntity) level.getBlockEntity(markerPos);
        WorkSiteMarkerData data = WorkSiteMarkerData.create(WorkJob.MINING, companion.getUUID())
                .withMiningRules(new WorkSiteMarkerData.MiningRules(WorkSiteMarkerData.MiningStrategy.BRANCH, 1, 1, 5, false, 1, 1, 4));
        sign.setData(ModAttachmentTypes.WORK_SITE_MARKER.get(), data);
        sign.setChanged();
        companion.setWorkSiteMarker(WorkJob.MINING, markerPos, level.dimension());

        BlockPos origin = markerPos.relative(Direction.SOUTH, 1);
        for (int x = -5; x <= 5; x++) {
            for (int z = 0; z <= 4; z++) {
                BlockPos pos = origin.offset(x, 0, z);
                if (pos.equals(markerPos)) {
                    continue;
                }
                level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
                level.setBlockAndUpdate(pos.above(1), Blocks.AIR.defaultBlockState());
            }
        }
        companion.setPos(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);

        Direction leftFacing = BranchTunnel.branchFacing(Direction.SOUTH, true);
        Direction rightFacing = BranchTunnel.branchFacing(Direction.SOUTH, false);

        MiningJobBehavior behavior = new MiningJobBehavior();
        behavior.start(companion);
        for (int i = 0; i < 80; i++) {
            WorkSiteMarkerData current = sign.getExistingData(ModAttachmentTypes.WORK_SITE_MARKER.get()).orElseThrow();
            WorkSiteMarkerData.Bookmark bookmark = current.bookmarks().getOrDefault(companion.getUUID(), WorkSiteMarkerData.Bookmark.EMPTY);
            int anchorRow = BranchTunnel.branchAnchorRow(1, bookmark.branchPairIndex());
            BlockPos focus = switch (bookmark.branchPhase()) {
                case TRUNK -> origin.relative(Direction.SOUTH, bookmark.advanced());
                case LEFT_BRANCH -> BranchTunnel.branchOrigin(origin, Direction.SOUTH, anchorRow, true, 1)
                        .relative(leftFacing, bookmark.branchProgress());
                case RIGHT_BRANCH -> BranchTunnel.branchOrigin(origin, Direction.SOUTH, anchorRow, false, 1)
                        .relative(rightFacing, bookmark.branchProgress());
                case DESCENDING -> origin;
            };
            companion.setPos(focus.getX() + 0.5, focus.getY(), focus.getZ() + 0.5);
            behavior.tick(companion);
        }

        BlockPos leftBranchOrigin = BranchTunnel.branchOrigin(origin, Direction.SOUTH, 3, true, 1);
        BlockPos configuredFarEnd = leftBranchOrigin.relative(leftFacing, 4 - 1);
        BlockPos beyondConfiguredLength = leftBranchOrigin.relative(leftFacing, 4);

        helper.assertTrue(
                level.getBlockState(configuredFarEnd).isAir(), "the branch should reach exactly the configured branch length of 4"
        );
        helper.assertFalse(
                level.getBlockState(beyondConfiguredLength).isAir(),
                "the branch must stop at the configured length instead of the old fixed 8-block constant"
        );
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void miningJobBranchSpiralsDownAtTheMarkerAndPlacesStepsThenExhausts(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        ServerLevel level = helper.getLevel();

        BlockPos markerPos = helper.absolutePos(new BlockPos(0, 2, 0));
        level.setBlockAndUpdate(markerPos, Blocks.OAK_WALL_SIGN.defaultBlockState().setValue(WallSignBlock.FACING, Direction.SOUTH));
        SignBlockEntity sign = (SignBlockEntity) level.getBlockEntity(markerPos);
        WorkSiteMarkerData data = WorkSiteMarkerData.create(WorkJob.MINING, companion.getUUID())
                .withMiningRules(new WorkSiteMarkerData.MiningRules(WorkSiteMarkerData.MiningStrategy.BRANCH, 1, 1, 2, false, 0, 2, 8));
        sign.setData(ModAttachmentTypes.WORK_SITE_MARKER.get(), data);
        sign.setChanged();
        companion.setWorkSiteMarker(WorkJob.MINING, markerPos, level.dimension());

        BlockPos origin = markerPos.relative(Direction.SOUTH, 1);
        BlockPos shaftCenter = BranchTunnel.shaftCenter(origin, Direction.SOUTH, 1, BranchTunnel.shaftSide(0));
        // levelsToDig is how many rings the shaft actually excavates (one more than the distance between
        // floors, so the last one lands flush on the next floor - see BranchTunnel.shaftLevelCount); the
        // distance between floors itself, used below for where floor 1's own trunk starts, is unchanged.
        int levelsToDig = BranchTunnel.shaftLevelCount(1);
        for (int x = 0; x <= 3; x++) {
            for (int y = -levelsToDig; y <= 0; y++) {
                for (int z = 0; z <= 2; z++) {
                    BlockPos pos = origin.offset(x, y, z);
                    if (pos.equals(markerPos)) {
                        continue;
                    }
                    level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
                }
            }
        }
        companion.setPos(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
        companion.getInventory().setItem(0, new ItemStack(Items.COBBLESTONE, 32));

        MiningJobBehavior behavior = new MiningJobBehavior();
        behavior.start(companion);
        for (int i = 0; i < 120; i++) {
            WorkSiteMarkerData current = sign.getExistingData(ModAttachmentTypes.WORK_SITE_MARKER.get()).orElseThrow();
            WorkSiteMarkerData.Bookmark bookmark = current.bookmarks().getOrDefault(companion.getUUID(), WorkSiteMarkerData.Bookmark.EMPTY);
            BlockPos focus;
            if (bookmark.branchPhase() == WorkSiteMarkerData.BranchPhase.DESCENDING) {
                List<BlockPos> ring = BranchTunnel.descentRing(shaftCenter, 1, bookmark.branchProgress());
                focus = ring.get(0);
                for (BlockPos cell : ring) {
                    if (!level.getBlockState(cell).isAir()) {
                        focus = cell;
                        break;
                    }
                }
            } else {
                BlockPos floorOrigin = BranchTunnel.floorOrigin(origin, bookmark.floor(), 1);
                focus = floorOrigin.relative(Direction.SOUTH, bookmark.advanced());
            }
            // Level the eye with the ring's own height instead of standing on its floor - otherwise the
            // elevated eye looks down at an angle that can clip whatever's directly above the standing cell
            // (the previous, already-solid depth) on the way to an adjacent cell at the same depth.
            double eyeY = focus.getY() + 0.5 - companion.getEyeHeight();
            companion.setPos(focus.getX() + 0.5, eyeY, focus.getZ() + 0.5);
            behavior.tick(companion);
        }

        helper.assertTrue(
                level.getBlockState(markerPos).is(Blocks.OAK_WALL_SIGN),
                "the marker sign itself must never be excavated as part of the shaft's ring"
        );
        for (int depth = 1; depth < levelsToDig; depth++) {
            helper.assertFalse(
                    level.getBlockState(shaftCenter.below(depth)).isAir(),
                    "the center pillar column must remain solid at depth " + depth + " instead of being excavated"
            );
        }
        for (int depth = 0; depth < levelsToDig; depth++) {
            BlockPos step = BranchTunnel.descentStep(shaftCenter, depth);
            helper.assertTrue(
                    level.getBlockState(step).is(Blocks.COBBLESTONE), "the rotating step at depth " + depth + " should be a placed block"
            );
        }

        BlockPos floor1TrunkOrigin = origin.below(BranchTunnel.floorSpacingRows(1));
        helper.assertValueEqual(
                BranchTunnel.descentStep(shaftCenter, levelsToDig - 1).getY(), floor1TrunkOrigin.getY(),
                "the shaft's final step must land flush with the next floor's trunk floor, not one block above it"
        );
        helper.assertTrue(level.getBlockState(floor1TrunkOrigin).isAir(), "floor 1's trunk should have been dug");
        helper.assertTrue(
                level.getBlockState(floor1TrunkOrigin.relative(Direction.SOUTH, 1)).isAir(), "floor 1's second trunk row should have been dug"
        );
        helper.assertFalse(
                behavior.isDomainReady(companion), "with 2 floors configured and both completed, the site should be exhausted"
        );
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void miningJobQuarryDigsEveryLayerAndSpiralsDownBeforeExhausting(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        ServerLevel level = helper.getLevel();

        BlockPos markerPos = helper.absolutePos(new BlockPos(0, 2, 0));
        level.setBlockAndUpdate(markerPos, Blocks.OAK_WALL_SIGN.defaultBlockState().setValue(WallSignBlock.FACING, Direction.SOUTH));
        SignBlockEntity sign = (SignBlockEntity) level.getBlockEntity(markerPos);
        // boreWidth=2 (an even width, the asymmetric leftSpan/rightSpan split) actually exercises the pit being
        // more than a single-file corridor, unlike every other geometry test in this file which uses width 1.
        int boreWidth = 2;
        int length = 2;
        int quarryDepth = 2;
        WorkSiteMarkerData.MiningRules rules =
                new WorkSiteMarkerData.MiningRules(WorkSiteMarkerData.MiningStrategy.QUARRY, boreWidth, 1, length, false, 0, 1, 8, quarryDepth);
        WorkSiteMarkerData data = WorkSiteMarkerData.create(WorkJob.MINING, companion.getUUID()).withMiningRules(rules);
        sign.setData(ModAttachmentTypes.WORK_SITE_MARKER.get(), data);
        sign.setChanged();
        companion.setWorkSiteMarker(WorkJob.MINING, markerPos, level.dimension());

        BlockPos origin = markerPos.relative(Direction.SOUTH, 1);
        BlockPos shaftCenter = QuarryTunnel.shaftCenter(origin, Direction.SOUTH, rules);
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                for (int dy = -(quarryDepth + 1); dy <= 1; dy++) {
                    BlockPos pos = origin.offset(dx, dy, dz);
                    if (pos.equals(markerPos)) {
                        continue;
                    }
                    level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
                }
            }
        }
        companion.setPos(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
        companion.getInventory().setItem(0, new ItemStack(Items.COBBLESTONE, 32));

        MiningJobBehavior behavior = new MiningJobBehavior();
        behavior.start(companion);
        for (int i = 0; i < 150; i++) {
            WorkSiteMarkerData current = sign.getExistingData(ModAttachmentTypes.WORK_SITE_MARKER.get()).orElseThrow();
            WorkSiteMarkerData.Bookmark bookmark = current.bookmarks().getOrDefault(companion.getUUID(), WorkSiteMarkerData.Bookmark.EMPTY);
            BlockPos focus;
            if (bookmark.branchPhase() == WorkSiteMarkerData.BranchPhase.DESCENDING) {
                List<BlockPos> ring = BranchTunnel.ringPositions(shaftCenter, bookmark.floor());
                focus = ring.get(0);
                for (BlockPos cell : ring) {
                    if (!level.getBlockState(cell).isAir()) {
                        focus = cell;
                        break;
                    }
                }
            } else {
                List<BlockPos> row = QuarryTunnel.layerRow(origin, Direction.SOUTH, rules, bookmark.floor(), bookmark.advanced());
                focus = row.get(0);
                for (BlockPos cell : row) {
                    if (!level.getBlockState(cell).isAir()) {
                        focus = cell;
                        break;
                    }
                }
            }
            companion.setPos(focus.getX() + 0.5, focus.getY(), focus.getZ() + 0.5);
            behavior.tick(companion);
        }

        helper.assertTrue(level.getBlockState(markerPos).is(Blocks.OAK_WALL_SIGN), "the marker sign itself must never be excavated");
        for (int depthLevel = 0; depthLevel < quarryDepth; depthLevel++) {
            for (int advanced = 0; advanced < length; advanced++) {
                for (BlockPos cell : QuarryTunnel.layerRow(origin, Direction.SOUTH, rules, depthLevel, advanced)) {
                    helper.assertTrue(
                            level.getBlockState(cell).isAir(),
                            "every cell of layer " + depthLevel + " row " + advanced + " should have been fully excavated"
                    );
                }
            }
        }
        for (int depth = 0; depth < quarryDepth - 1; depth++) {
            helper.assertFalse(
                    level.getBlockState(shaftCenter.below(depth)).isAir(), "the shaft's center pillar must remain solid at depth " + depth
            );
            BlockPos step = BranchTunnel.descentStep(shaftCenter, depth);
            helper.assertTrue(level.getBlockState(step).is(Blocks.COBBLESTONE), "the rotating step at shaft depth " + depth + " should be placed");
        }
        helper.assertFalse(
                behavior.isDomainReady(companion), "with quarryDepth=" + quarryDepth + " fully dug, the site should be exhausted"
        );
        helper.succeed();
    }

    // Regression test for a real bug: a wide bore width puts a row's far cells many blocks off its own center
    // line - well outside INTERACT_RANGE_SQR of any single fixed waypoint (marker, previous row's midpoint).
    // Without quarryTravelWaypoint's backward search for an adjacent already-cleared cell, the companion would
    // reach a waypoint it could never get any closer to, trip the stuck fallback after ~3 seconds, and start
    // breaking whatever was nearest to its own feet instead - which is usually straight down, self-tunneling it
    // deep below the pit rather than sweeping the row. Checks the computed path's own target (same technique
    // the descent entrance-ring waypoint regression test uses) rather than simulating multi-tick real movement,
    // which a synchronous test loop with no intervening server ticks cannot actually exercise.
    @GameTest(template = "empty")
    public static void miningJobQuarryWaypointForAWideRowTargetsTheAdjacentClearedCellNotTheCenterLine(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        ServerLevel level = helper.getLevel();
        level.addFreshEntity(companion);

        BlockPos markerPos = helper.absolutePos(new BlockPos(0, 2, 0));
        level.setBlockAndUpdate(markerPos, Blocks.OAK_WALL_SIGN.defaultBlockState().setValue(WallSignBlock.FACING, Direction.SOUTH));
        SignBlockEntity sign = (SignBlockEntity) level.getBlockEntity(markerPos);
        int boreWidth = 10;
        WorkSiteMarkerData.MiningRules rules =
                new WorkSiteMarkerData.MiningRules(WorkSiteMarkerData.MiningStrategy.QUARRY, boreWidth, 1, 1, false, 0, 1, 8, 1);
        WorkSiteMarkerData data = WorkSiteMarkerData.create(WorkJob.MINING, companion.getUUID()).withMiningRules(rules);
        sign.setData(ModAttachmentTypes.WORK_SITE_MARKER.get(), data);
        sign.setChanged();
        companion.setWorkSiteMarker(WorkJob.MINING, markerPos, level.dimension());

        BlockPos origin = markerPos.relative(Direction.SOUTH, 1);
        List<BlockPos> row = QuarryTunnel.layerRow(origin, Direction.SOUTH, rules, 0, 0);
        for (int dx = -8; dx <= 8; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                BlockPos pos = origin.offset(dx, 0, dz);
                if (pos.equals(markerPos)) {
                    continue;
                }
                level.setBlockAndUpdate(pos.below(), Blocks.STONE.defaultBlockState());
                level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
                level.setBlockAndUpdate(pos.above(), Blocks.AIR.defaultBlockState());
            }
        }
        // Every cell but the far one is already cleared, simulating a row swept most of the way across -
        // exactly the situation where a fixed, non-target-aware waypoint stops helping.
        BlockPos farCell = row.get(boreWidth - 1);
        for (BlockPos cell : row) {
            if (!cell.equals(farCell)) {
                level.setBlockAndUpdate(cell, Blocks.AIR.defaultBlockState());
            }
        }
        BlockPos nearCell = row.get(0);
        companion.setPos(nearCell.getX() + 0.5, nearCell.getY(), nearCell.getZ() + 0.5);
        companion.setOnGround(true);

        MiningJobBehavior behavior = new MiningJobBehavior();
        behavior.start(companion);
        behavior.tick(companion);

        Path path = companion.getNavigation().getPath();
        helper.assertTrue(path != null, "a path toward the row's one remaining cell should have been created");
        BlockPos expectedWaypoint = row.get(boreWidth - 2);
        helper.assertValueEqual(
                path.getTarget().getX(), expectedWaypoint.getX(),
                "the waypoint should be the already-cleared cell right next to the target, not the row's center line"
        );
        helper.assertValueEqual(
                path.getTarget().getZ(), expectedWaypoint.getZ(),
                "the waypoint should be the already-cleared cell right next to the target, not the row's center line"
        );
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void miningJobRepairsABrokenQuarryAscentStep(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        ServerLevel level = helper.getLevel();
        level.addFreshEntity(companion);

        BlockPos markerPos = helper.absolutePos(new BlockPos(0, 30, 0));
        level.setBlockAndUpdate(markerPos, Blocks.OAK_WALL_SIGN.defaultBlockState().setValue(WallSignBlock.FACING, Direction.SOUTH));
        SignBlockEntity sign = (SignBlockEntity) level.getBlockEntity(markerPos);
        // floor=2: the companion is currently working the third layer down and must climb both shaft levels
        // dug so far (0 and 1) to get home - level 0 (the shallower one, nearer the surface) is deliberately
        // left broken; level 1 (the deepest, where the companion actually starts) stays intact.
        WorkSiteMarkerData.Bookmark seeded = new WorkSiteMarkerData.Bookmark(0, WorkSiteMarkerData.BranchPhase.TRUNK, 0, 0, 2);
        WorkSiteMarkerData.MiningRules rules =
                new WorkSiteMarkerData.MiningRules(WorkSiteMarkerData.MiningStrategy.QUARRY, 1, 1, 2, false, 0, 1, 8, 4);
        WorkSiteMarkerData data = new WorkSiteMarkerData(WorkJob.MINING, rules, Map.of(companion.getUUID(), seeded));
        sign.setData(ModAttachmentTypes.WORK_SITE_MARKER.get(), data);
        sign.setChanged();
        companion.setWorkSiteMarker(WorkJob.MINING, markerPos, level.dimension());

        BlockPos origin = markerPos.relative(Direction.SOUTH, 1);
        BlockPos shaftCenter = QuarryTunnel.shaftCenter(origin, Direction.SOUTH, rules);
        int brokenDepth = 0;

        // Layer 0 (the surface layer, already fully swept) needs to be real walkable ground so the deposit trip
        // has somewhere to arrive once the shaft is climbed, connected to a short corridor leading home.
        level.setBlockAndUpdate(origin.below(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(origin, Blocks.AIR.defaultBlockState());
        level.setBlockAndUpdate(origin.above(), Blocks.AIR.defaultBlockState());
        for (int x = -5; x <= 5; x++) {
            for (int z = 0; z <= 3; z++) {
                BlockPos bridgePos = origin.offset(x, 0, z);
                level.setBlockAndUpdate(bridgePos.below(), Blocks.STONE.defaultBlockState());
                level.setBlockAndUpdate(bridgePos, Blocks.AIR.defaultBlockState());
                level.setBlockAndUpdate(bridgePos.above(), Blocks.AIR.defaultBlockState());
            }
        }
        BlockPos homePos = origin.relative(Direction.SOUTH, 8);
        for (int z = 0; z <= 8; z++) {
            BlockPos rowPos = origin.relative(Direction.SOUTH, z);
            level.setBlockAndUpdate(rowPos.below(), Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(rowPos, Blocks.AIR.defaultBlockState());
            level.setBlockAndUpdate(rowPos.above(), Blocks.AIR.defaultBlockState());
        }
        companion.setHomePos(homePos, level.dimension());

        buildAscentShaft(level, shaftCenter, 2, Set.of(brokenDepth));

        BlockPos startStep = BranchTunnel.descentStep(shaftCenter, 1);
        companion.setPos(startStep.getX() + 0.5, startStep.getY() + 1, startStep.getZ() + 0.5);
        companion.setOnGround(true);

        for (int slot = 0; slot < 35; slot++) {
            companion.getInventory().setItem(slot, new ItemStack(Items.RAW_IRON, 1));
        }
        companion.getInventory().setItem(35, new ItemStack(Items.COBBLESTONE, 4));

        MiningJobBehavior behavior = new MiningJobBehavior();
        behavior.start(companion);
        for (int i = 0; i < 400; i++) {
            behavior.tick(companion);
        }

        BlockPos brokenStep = BranchTunnel.descentStep(shaftCenter, brokenDepth);
        helper.assertTrue(
                level.getBlockState(brokenStep).is(Blocks.COBBLESTONE),
                "the missing quarry shaft step should have been repaired with a building block from cargo"
        );
        helper.assertTrue(
                companion.distanceToSqr(Vec3.atCenterOf(homePos)) <= 25.0,
                "once the shaft was repaired, the companion should have continued on and reached home"
        );
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void miningJobDescentNeverDestroysAPreviouslyPlacedStepAtTallerBoreHeights(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        ServerLevel level = helper.getLevel();

        BlockPos markerPos = helper.absolutePos(new BlockPos(0, 2, 0));
        level.setBlockAndUpdate(markerPos, Blocks.OAK_WALL_SIGN.defaultBlockState().setValue(WallSignBlock.FACING, Direction.SOUTH));
        SignBlockEntity sign = (SignBlockEntity) level.getBlockEntity(markerPos);
        // boreHeight=1 (the sibling test above) can never exercise the overlap bug, since a "boreHeight-tall"
        // ring and a "1-tall" ring are identical when boreHeight is already 1 - this is why that regression
        // slipped through every prior stage's coverage. boreHeight=2 is the smallest value that actually
        // distinguishes them.
        int boreHeight = 2;
        WorkSiteMarkerData data = WorkSiteMarkerData.create(WorkJob.MINING, companion.getUUID())
                .withMiningRules(new WorkSiteMarkerData.MiningRules(WorkSiteMarkerData.MiningStrategy.BRANCH, 1, boreHeight, 2, false, 0, 2, 8));
        sign.setData(ModAttachmentTypes.WORK_SITE_MARKER.get(), data);
        sign.setChanged();
        companion.setWorkSiteMarker(WorkJob.MINING, markerPos, level.dimension());

        BlockPos origin = markerPos.relative(Direction.SOUTH, 1);
        BlockPos shaftCenter = BranchTunnel.shaftCenter(origin, Direction.SOUTH, 1, BranchTunnel.shaftSide(0));
        int levelsToDig = BranchTunnel.shaftLevelCount(boreHeight);
        for (int x = 0; x <= 3; x++) {
            for (int y = -levelsToDig; y <= boreHeight; y++) {
                for (int z = 0; z <= 2; z++) {
                    BlockPos pos = origin.offset(x, y, z);
                    if (pos.equals(markerPos)) {
                        continue;
                    }
                    level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
                }
            }
        }
        companion.setPos(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
        companion.getInventory().setItem(0, new ItemStack(Items.COBBLESTONE, 32));

        MiningJobBehavior behavior = new MiningJobBehavior();
        behavior.start(companion);
        for (int i = 0; i < 200; i++) {
            WorkSiteMarkerData current = sign.getExistingData(ModAttachmentTypes.WORK_SITE_MARKER.get()).orElseThrow();
            WorkSiteMarkerData.Bookmark bookmark = current.bookmarks().getOrDefault(companion.getUUID(), WorkSiteMarkerData.Bookmark.EMPTY);
            BlockPos focus;
            if (bookmark.branchPhase() == WorkSiteMarkerData.BranchPhase.DESCENDING) {
                int depth = bookmark.branchProgress();
                int ringHeight = depth == 0 ? boreHeight : 1;
                List<BlockPos> ring = BranchTunnel.descentRing(shaftCenter, ringHeight, depth);
                focus = ring.get(0);
                for (BlockPos cell : ring) {
                    if (!level.getBlockState(cell).isAir()) {
                        focus = cell;
                        break;
                    }
                }
            } else {
                BlockPos floorOrigin = BranchTunnel.floorOrigin(origin, bookmark.floor(), boreHeight);
                focus = floorOrigin.relative(Direction.SOUTH, bookmark.advanced());
            }
            companion.setPos(focus.getX() + 0.5, focus.getY(), focus.getZ() + 0.5);
            behavior.tick(companion);
        }

        for (int depth = 0; depth < levelsToDig; depth++) {
            BlockPos step = BranchTunnel.descentStep(shaftCenter, depth);
            helper.assertTrue(
                    level.getBlockState(step).is(Blocks.COBBLESTONE),
                    "the step at depth " + depth + " must survive every later level's own excavation, not just its own placement tick"
            );
        }
        helper.succeed();
    }

    // Carves the full walkable volume of a boreWidth=1/boreHeight=1 descent shaft between floor 0 and floor 1:
    // every ring cell floored and cleared, every level's own step placed as cobblestone except levelsToSkip.
    // Ring-clearing for every level must finish before any step is placed - level d's ring-clear touches
    // ringPos.above(), which is exactly level (d-1)'s own Y, so clearing and placing in the same per-level pass
    // would immediately destroy the step the previous iteration just placed one level up.
    private static void buildAscentShaft(ServerLevel level, BlockPos shaftCenter, int levelsToDig, Set<Integer> levelsToSkip) {
        for (int depth = 0; depth < levelsToDig; depth++) {
            for (BlockPos ringPos : BranchTunnel.ringPositions(shaftCenter, depth)) {
                level.setBlockAndUpdate(ringPos.below(), Blocks.STONE.defaultBlockState());
                level.setBlockAndUpdate(ringPos, Blocks.AIR.defaultBlockState());
                level.setBlockAndUpdate(ringPos.above(), Blocks.AIR.defaultBlockState());
            }
        }
        for (int depth = 0; depth < levelsToDig; depth++) {
            if (!levelsToSkip.contains(depth)) {
                level.setBlockAndUpdate(BranchTunnel.descentStep(shaftCenter, depth), Blocks.COBBLESTONE.defaultBlockState());
            }
        }
    }

    @GameTest(template = "empty")
    public static void miningJobRepairsABrokenAscentStepBeforeContinuingToDeposit(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        ServerLevel level = helper.getLevel();
        level.addFreshEntity(companion);

        BlockPos markerPos = helper.absolutePos(new BlockPos(0, 30, 0));
        level.setBlockAndUpdate(markerPos, Blocks.OAK_WALL_SIGN.defaultBlockState().setValue(WallSignBlock.FACING, Direction.SOUTH));
        SignBlockEntity sign = (SignBlockEntity) level.getBlockEntity(markerPos);
        // floor=1: the companion is currently working one floor down and must ascend floor 0's shaft to get home.
        WorkSiteMarkerData.Bookmark seeded = new WorkSiteMarkerData.Bookmark(0, WorkSiteMarkerData.BranchPhase.TRUNK, 0, 0, 1);
        WorkSiteMarkerData data = new WorkSiteMarkerData(
                WorkJob.MINING,
                new WorkSiteMarkerData.MiningRules(WorkSiteMarkerData.MiningStrategy.BRANCH, 1, 1, 2, false, 0, 2, 8),
                Map.of(companion.getUUID(), seeded)
        );
        sign.setData(ModAttachmentTypes.WORK_SITE_MARKER.get(), data);
        sign.setChanged();
        companion.setWorkSiteMarker(WorkJob.MINING, markerPos, level.dimension());

        BlockPos origin = markerPos.relative(Direction.SOUTH, 1);
        BlockPos shaftCenter = BranchTunnel.shaftCenter(origin, Direction.SOUTH, 1, BranchTunnel.shaftSide(0));
        int levelsToDig = BranchTunnel.shaftLevelCount(1);
        int brokenDepth = 1;

        // Floor 0's own origin (the shaft's top landing) needs to be real, walkable ground so the deposit trip
        // has somewhere to arrive once the shaft is climbed, connected on to a short corridor leading home.
        level.setBlockAndUpdate(origin.below(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(origin, Blocks.AIR.defaultBlockState());
        level.setBlockAndUpdate(origin.above(), Blocks.AIR.defaultBlockState());
        // The shaft sits offset to the side and one row further along the trunk facing than origin itself
        // (see BranchTunnel.shaftCenter) - bridge that gap so the two carved regions form one walkable area.
        // This must happen before buildAscentShaft below: depth 0's ring sits at this exact Y (same as
        // origin), so clearing this bridge afterward would wipe out whatever step buildAscentShaft just placed.
        for (int x = -5; x <= 5; x++) {
            for (int z = 0; z <= 3; z++) {
                BlockPos bridgePos = origin.offset(x, 0, z);
                level.setBlockAndUpdate(bridgePos.below(), Blocks.STONE.defaultBlockState());
                level.setBlockAndUpdate(bridgePos, Blocks.AIR.defaultBlockState());
                level.setBlockAndUpdate(bridgePos.above(), Blocks.AIR.defaultBlockState());
            }
        }
        // South, not north: north from origin runs straight back through markerPos (one block north of
        // origin) - clearing that cell to air would destroy the marker sign itself.
        BlockPos homePos = origin.relative(Direction.SOUTH, 8);
        for (int z = 0; z <= 8; z++) {
            BlockPos rowPos = origin.relative(Direction.SOUTH, z);
            level.setBlockAndUpdate(rowPos.below(), Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(rowPos, Blocks.AIR.defaultBlockState());
            level.setBlockAndUpdate(rowPos.above(), Blocks.AIR.defaultBlockState());
        }
        companion.setHomePos(homePos, level.dimension());

        buildAscentShaft(level, shaftCenter, levelsToDig, Set.of(brokenDepth));

        BlockPos startStep = BranchTunnel.descentStep(shaftCenter, levelsToDig - 1);
        companion.setPos(startStep.getX() + 0.5, startStep.getY() + 1, startStep.getZ() + 0.5);
        companion.setOnGround(true);

        for (int slot = 0; slot < 35; slot++) {
            companion.getInventory().setItem(slot, new ItemStack(Items.RAW_IRON, 1));
        }
        companion.getInventory().setItem(35, new ItemStack(Items.COBBLESTONE, 4));

        MiningJobBehavior behavior = new MiningJobBehavior();
        behavior.start(companion);
        for (int i = 0; i < 400; i++) {
            behavior.tick(companion);
        }

        BlockPos brokenStep = BranchTunnel.descentStep(shaftCenter, brokenDepth);
        helper.assertTrue(
                level.getBlockState(brokenStep).is(Blocks.COBBLESTONE),
                "the missing step should have been repaired with a building block from cargo before the companion continued home"
        );
        helper.assertTrue(
                companion.distanceToSqr(Vec3.atCenterOf(homePos)) <= 25.0,
                "once the shaft was repaired, the companion should have continued on and reached home"
        );
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void miningJobTeleportsHomeWhenAscentRepairHasNoMaterial(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        ServerLevel level = helper.getLevel();
        level.addFreshEntity(companion);

        BlockPos markerPos = helper.absolutePos(new BlockPos(0, 30, 0));
        level.setBlockAndUpdate(markerPos, Blocks.OAK_WALL_SIGN.defaultBlockState().setValue(WallSignBlock.FACING, Direction.SOUTH));
        SignBlockEntity sign = (SignBlockEntity) level.getBlockEntity(markerPos);
        WorkSiteMarkerData.Bookmark seeded = new WorkSiteMarkerData.Bookmark(0, WorkSiteMarkerData.BranchPhase.TRUNK, 0, 0, 1);
        WorkSiteMarkerData data = new WorkSiteMarkerData(
                WorkJob.MINING,
                new WorkSiteMarkerData.MiningRules(WorkSiteMarkerData.MiningStrategy.BRANCH, 1, 1, 2, false, 0, 2, 8),
                Map.of(companion.getUUID(), seeded)
        );
        sign.setData(ModAttachmentTypes.WORK_SITE_MARKER.get(), data);
        sign.setChanged();
        companion.setWorkSiteMarker(WorkJob.MINING, markerPos, level.dimension());

        BlockPos origin = markerPos.relative(Direction.SOUTH, 1);
        BlockPos shaftCenter = BranchTunnel.shaftCenter(origin, Direction.SOUTH, 1, BranchTunnel.shaftSide(0));
        int levelsToDig = BranchTunnel.shaftLevelCount(1);
        int brokenDepth = 1;
        buildAscentShaft(level, shaftCenter, levelsToDig, Set.of(brokenDepth));

        BlockPos homePos = helper.absolutePos(new BlockPos(20, 30, 20));
        level.setBlockAndUpdate(homePos.below(), Blocks.STONE.defaultBlockState());
        companion.setHomePos(homePos, level.dimension());

        // Start already adjacent to the break, with nothing placeable in cargo, so the test budget only needs
        // to cover the "waiting on material" grace period itself, not the trip to reach the break first.
        BlockPos brokenStep = BranchTunnel.descentStep(shaftCenter, brokenDepth);
        companion.setPos(brokenStep.getX() + 0.5, brokenStep.getY(), brokenStep.getZ() + 0.5);
        companion.setOnGround(true);
        // Cargo must actually be full for tick() to route into tickReturningToDeposit at all - a single item
        // is not enough to trigger it, and none of the other trigger conditions (night, Job Timer, exhaustion)
        // apply to this fresh, just-started session.
        for (int slot = 0; slot < 36; slot++) {
            companion.getInventory().setItem(slot, new ItemStack(Items.RAW_IRON, 1));
        }

        MiningJobBehavior behavior = new MiningJobBehavior();
        behavior.start(companion);
        for (int i = 0; i < 90; i++) {
            behavior.tick(companion);
        }
        helper.assertFalse(
                companion.blockPosition().equals(homePos),
                "with no building material, the companion should still be waiting out the grace period, not already teleported home"
        );

        for (int i = 0; i < 30; i++) {
            behavior.tick(companion);
        }
        helper.assertValueEqual(
                companion.blockPosition(), homePos,
                "once genuinely out of building material for long enough, the companion should teleport home rather than stall forever"
        );
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void miningJobAscentRepairIsANoOpWhenEveryStepIsIntact(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        ServerLevel level = helper.getLevel();
        level.addFreshEntity(companion);

        BlockPos markerPos = helper.absolutePos(new BlockPos(0, 30, 0));
        level.setBlockAndUpdate(markerPos, Blocks.OAK_WALL_SIGN.defaultBlockState().setValue(WallSignBlock.FACING, Direction.SOUTH));
        SignBlockEntity sign = (SignBlockEntity) level.getBlockEntity(markerPos);
        WorkSiteMarkerData.Bookmark seeded = new WorkSiteMarkerData.Bookmark(0, WorkSiteMarkerData.BranchPhase.TRUNK, 0, 0, 1);
        WorkSiteMarkerData data = new WorkSiteMarkerData(
                WorkJob.MINING,
                new WorkSiteMarkerData.MiningRules(WorkSiteMarkerData.MiningStrategy.BRANCH, 1, 1, 2, false, 0, 2, 8),
                Map.of(companion.getUUID(), seeded)
        );
        sign.setData(ModAttachmentTypes.WORK_SITE_MARKER.get(), data);
        sign.setChanged();
        companion.setWorkSiteMarker(WorkJob.MINING, markerPos, level.dimension());

        BlockPos origin = markerPos.relative(Direction.SOUTH, 1);
        BlockPos shaftCenter = BranchTunnel.shaftCenter(origin, Direction.SOUTH, 1, BranchTunnel.shaftSide(0));
        int levelsToDig = BranchTunnel.shaftLevelCount(1);

        level.setBlockAndUpdate(origin.below(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(origin, Blocks.AIR.defaultBlockState());
        // The shaft sits offset to the side and one row further along the trunk facing than origin itself
        // (see BranchTunnel.shaftCenter) - bridge that gap so the two carved regions form one walkable area.
        // This must happen before buildAscentShaft below: depth 0's ring sits at this exact Y (same as
        // origin), so clearing this bridge afterward would wipe out whatever step buildAscentShaft just placed.
        for (int x = -5; x <= 5; x++) {
            for (int z = 0; z <= 3; z++) {
                BlockPos bridgePos = origin.offset(x, 0, z);
                level.setBlockAndUpdate(bridgePos.below(), Blocks.STONE.defaultBlockState());
                level.setBlockAndUpdate(bridgePos, Blocks.AIR.defaultBlockState());
                level.setBlockAndUpdate(bridgePos.above(), Blocks.AIR.defaultBlockState());
            }
        }
        // South, not north: north from origin runs straight back through markerPos (one block north of
        // origin) - clearing that cell to air would destroy the marker sign itself.
        BlockPos homePos = origin.relative(Direction.SOUTH, 8);
        for (int z = 0; z <= 8; z++) {
            BlockPos rowPos = origin.relative(Direction.SOUTH, z);
            level.setBlockAndUpdate(rowPos.below(), Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(rowPos, Blocks.AIR.defaultBlockState());
            level.setBlockAndUpdate(rowPos.above(), Blocks.AIR.defaultBlockState());
        }
        companion.setHomePos(homePos, level.dimension());

        buildAscentShaft(level, shaftCenter, levelsToDig, Set.of());

        BlockPos startStep = BranchTunnel.descentStep(shaftCenter, levelsToDig - 1);
        companion.setPos(startStep.getX() + 0.5, startStep.getY() + 1, startStep.getZ() + 0.5);
        companion.setOnGround(true);
        for (int slot = 0; slot < 36; slot++) {
            companion.getInventory().setItem(slot, new ItemStack(Items.RAW_IRON, 1));
        }

        MiningJobBehavior behavior = new MiningJobBehavior();
        behavior.start(companion);
        behavior.tick(companion);

        for (int depth = 0; depth < levelsToDig; depth++) {
            helper.assertTrue(
                    level.getBlockState(BranchTunnel.descentStep(shaftCenter, depth)).is(Blocks.COBBLESTONE),
                    "an already-intact step must never be touched by the ascent-repair check"
            );
        }
        Path path = companion.getNavigation().getPath();
        helper.assertTrue(path != null, "with the shaft fully intact, deposit travel should proceed normally");
        helper.assertValueEqual(path.getTarget().getX(), homePos.getX(), "the path should head toward home, not any shaft position");
        helper.assertValueEqual(path.getTarget().getZ(), homePos.getZ(), "the path should head toward home, not any shaft position");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void miningJobPlugsHazardsOnlyWithTheConfiguredConstructionMaterial(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        ServerLevel level = helper.getLevel();

        BlockPos markerPos = helper.absolutePos(new BlockPos(0, 2, 0));
        level.setBlockAndUpdate(markerPos, Blocks.OAK_SIGN.defaultBlockState());
        SignBlockEntity sign = (SignBlockEntity) level.getBlockEntity(markerPos);
        WorkSiteMarkerData data = WorkSiteMarkerData.create(WorkJob.MINING, companion.getUUID())
                .withMiningRules(new WorkSiteMarkerData.MiningRules(WorkSiteMarkerData.MiningStrategy.STRIP, 1, 1, 32, false, 2, 1, 8));
        sign.setData(ModAttachmentTypes.WORK_SITE_MARKER.get(), data);
        sign.setChanged();
        companion.setWorkSiteMarker(WorkJob.MINING, markerPos, level.dimension());
        companion.setMiningAnyBuildingBlock(false);
        companion.setMiningBuildingMaterials(Set.of(WorkSiteMarkerData.BuildingMaterial.DIRT));

        BlockPos origin = markerPos.relative(Direction.SOUTH, 1);
        level.setBlockAndUpdate(origin, Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(origin.below(), Blocks.LAVA.defaultBlockState());
        companion.setPos(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);

        // Cobblestone comes first in cargo - if the filter weren't actually honored, it would win by scan order.
        companion.getInventory().setItem(0, new ItemStack(Items.COBBLESTONE, 4));
        companion.getInventory().setItem(1, new ItemStack(Items.DIRT, 4));

        MiningJobBehavior behavior = new MiningJobBehavior();
        behavior.start(companion);
        behavior.tick(companion);

        helper.assertTrue(
                level.getBlockState(origin.below()).is(Blocks.DIRT),
                "the hazard should be plugged with the configured whitelist material (dirt), not cobblestone"
        );
        helper.assertTrue(
                companion.getInventory().getItem(0).is(Items.COBBLESTONE),
                "cobblestone should be left untouched since it isn't in the configured Custom whitelist"
        );
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void miningJobVacuumsNearbyDroppedItemsIntoCargo(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        ServerLevel level = helper.getLevel();
        level.addFreshEntity(companion);

        BlockPos companionPos = helper.absolutePos(new BlockPos(0, 2, 0));
        companion.setPos(companionPos.getX() + 0.5, companionPos.getY(), companionPos.getZ() + 0.5);

        BlockPos dropPos = companionPos.relative(Direction.EAST, 3);
        ItemEntity dropped = new ItemEntity(level, dropPos.getX() + 0.5, dropPos.getY(), dropPos.getZ() + 0.5, new ItemStack(Items.RAW_IRON, 5));
        level.addFreshEntity(dropped);

        MiningJobBehavior behavior = new MiningJobBehavior();
        behavior.start(companion);
        behavior.tick(companion);

        boolean collected = false;
        for (int slot = 0; slot < companion.getInventory().getContainerSize(); slot++) {
            if (companion.getInventory().getItem(slot).is(Items.RAW_IRON)) {
                collected = true;
            }
        }
        helper.assertTrue(collected, "a dropped item within the vacuum radius should be collected into cargo");
        helper.assertFalse(dropped.isAlive(), "the fully-collected item entity should be removed from the world");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void miningJobDoesNotVacuumItemsOutsideTheRadius(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        ServerLevel level = helper.getLevel();
        level.addFreshEntity(companion);

        BlockPos companionPos = helper.absolutePos(new BlockPos(0, 2, 0));
        companion.setPos(companionPos.getX() + 0.5, companionPos.getY(), companionPos.getZ() + 0.5);

        BlockPos dropPos = companionPos.relative(Direction.EAST, 10);
        ItemEntity dropped = new ItemEntity(level, dropPos.getX() + 0.5, dropPos.getY(), dropPos.getZ() + 0.5, new ItemStack(Items.RAW_IRON, 5));
        level.addFreshEntity(dropped);

        MiningJobBehavior behavior = new MiningJobBehavior();
        behavior.start(companion);
        behavior.tick(companion);

        helper.assertTrue(dropped.isAlive(), "an item well outside the vacuum radius should be left alone");
        helper.assertTrue(dropped.getItem().is(Items.RAW_IRON), "the untouched item's stack should be unchanged");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void branchTunnelShaftNeverOverlapsTheTrunkCrossSection(GameTestHelper helper) {
        BlockPos origin = new BlockPos(0, 64, 0);
        Direction facing = Direction.SOUTH;
        for (int boreWidth = 1; boreWidth <= 4; boreWidth++) {
            WorkSiteMarkerData.MiningRules rules = new WorkSiteMarkerData.MiningRules(
                    WorkSiteMarkerData.MiningStrategy.BRANCH, boreWidth, 2, 10, false, 1, 1, 8
            );
            Set<BlockPos> trunkColumns = new HashSet<>();
            for (int row = 0; row < 10; row++) {
                for (BlockPos cell : StripTunnel.crossSection(origin, facing, rules, row)) {
                    trunkColumns.add(new BlockPos(cell.getX(), 0, cell.getZ()));
                }
            }
            for (boolean left : new boolean[] {true, false}) {
                BlockPos shaftCenter = BranchTunnel.shaftCenter(origin, facing, boreWidth, left);
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        BlockPos ringColumn = new BlockPos(shaftCenter.getX() + dx, 0, shaftCenter.getZ() + dz);
                        helper.assertFalse(
                                trunkColumns.contains(ringColumn),
                                "bore width " + boreWidth + " left=" + left + ": shaft footprint column " + ringColumn
                                        + " must never coincide with a trunk cross-section column"
                        );
                    }
                }
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void miningJobRoutesBackToTheEntranceWhenDescendingJustBegan(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        ServerLevel level = helper.getLevel();
        level.addFreshEntity(companion);

        BlockPos markerPos = helper.absolutePos(new BlockPos(0, 2, 0));
        BlockPos markerSupport = markerPos.relative(Direction.NORTH, 1);
        level.setBlockAndUpdate(markerSupport, Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(markerPos, Blocks.OAK_WALL_SIGN.defaultBlockState().setValue(WallSignBlock.FACING, Direction.SOUTH));
        SignBlockEntity sign = (SignBlockEntity) level.getBlockEntity(markerPos);
        int maxDistance = 15;
        WorkSiteMarkerData.Bookmark seeded =
                new WorkSiteMarkerData.Bookmark(maxDistance, WorkSiteMarkerData.BranchPhase.DESCENDING, 0, 0, 0);
        WorkSiteMarkerData data = new WorkSiteMarkerData(
                WorkJob.MINING,
                new WorkSiteMarkerData.MiningRules(WorkSiteMarkerData.MiningStrategy.BRANCH, 1, 1, maxDistance, false, 0, 2, 8),
                Map.of(companion.getUUID(), seeded)
        );
        sign.setData(ModAttachmentTypes.WORK_SITE_MARKER.get(), data);
        sign.setChanged();
        companion.setWorkSiteMarker(WorkJob.MINING, markerPos, level.dimension());

        BlockPos origin = markerPos.relative(Direction.SOUTH, 1);
        for (int i = 0; i < maxDistance; i++) {
            BlockPos rowPos = origin.relative(Direction.SOUTH, i);
            if (!rowPos.equals(markerPos)) {
                level.setBlockAndUpdate(rowPos.below(), Blocks.STONE.defaultBlockState());
            }
            level.setBlockAndUpdate(rowPos, Blocks.AIR.defaultBlockState());
            level.setBlockAndUpdate(rowPos.above(), Blocks.AIR.defaultBlockState());
        }
        BlockPos shaftCenter = BranchTunnel.shaftCenter(origin, Direction.SOUTH, 1, BranchTunnel.shaftSide(0));
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (dx == 0 && dz == 0) {
                    continue;
                }
                level.setBlockAndUpdate(shaftCenter.offset(dx, 0, dz), Blocks.STONE.defaultBlockState());
            }
        }

        BlockPos farRow = origin.relative(Direction.SOUTH, maxDistance - 1);
        companion.setPos(farRow.getX() + 0.5, farRow.getY(), farRow.getZ() + 0.5);
        companion.setOnGround(true);

        MiningJobBehavior behavior = new MiningJobBehavior();
        behavior.start(companion);
        behavior.tick(companion);

        Path path = companion.getNavigation().getPath();
        helper.assertTrue(path != null, "a path should have been created back toward the entrance");
        helper.assertValueEqual(
                path.getTarget(), origin,
                "at the start of a floor's descent, travel must be routed back toward the entrance, not toward the trunk's far row "
                        + "where the companion is already standing"
        );
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void miningJobBranchRestartsANewFloorsTrunkAtItsOwnOriginNotTheSurfaceMarker(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        ServerLevel level = helper.getLevel();
        level.addFreshEntity(companion);

        BlockPos markerPos = helper.absolutePos(new BlockPos(0, 40, 0));
        BlockPos markerSupport = markerPos.relative(Direction.NORTH, 1);
        level.setBlockAndUpdate(markerSupport, Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(markerPos, Blocks.OAK_WALL_SIGN.defaultBlockState().setValue(WallSignBlock.FACING, Direction.SOUTH));
        SignBlockEntity sign = (SignBlockEntity) level.getBlockEntity(markerPos);
        // floor=1, TRUNK, advanced=0: exactly the bookmark advanceBranchDescent leaves behind right after
        // finishing floor 0's shaft - restarting a fresh trunk on a floor that isn't the very first one.
        WorkSiteMarkerData.Bookmark seeded = new WorkSiteMarkerData.Bookmark(0, WorkSiteMarkerData.BranchPhase.TRUNK, 0, 0, 1);
        WorkSiteMarkerData data = new WorkSiteMarkerData(
                WorkJob.MINING,
                new WorkSiteMarkerData.MiningRules(WorkSiteMarkerData.MiningStrategy.BRANCH, 1, 1, 4, false, 0, 2, 8),
                Map.of(companion.getUUID(), seeded)
        );
        sign.setData(ModAttachmentTypes.WORK_SITE_MARKER.get(), data);
        sign.setChanged();
        companion.setWorkSiteMarker(WorkJob.MINING, markerPos, level.dimension());

        BlockPos origin = markerPos.relative(Direction.SOUTH, 1);
        BlockPos floorOrigin = BranchTunnel.floorOrigin(origin, 1, 1);

        // Explicit corridor rather than relying on ambient terrain at whatever world slot this test lands on.
        // floorOrigin itself stays solid (untouched, at bore width/height 1 it is the row's only cell) so
        // classify() reports NEEDS_TRAVEL for it; everything between it and the companion's standing point is
        // cleared and floored so a real path can actually be found.
        for (int x = -2; x <= 2; x++) {
            for (int y = 0; y <= 2; y++) {
                for (int z = -2; z <= 8; z++) {
                    level.setBlockAndUpdate(floorOrigin.offset(x, y, z), Blocks.AIR.defaultBlockState());
                }
            }
        }
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 8; z++) {
                level.setBlockAndUpdate(floorOrigin.below().offset(x, 0, z), Blocks.STONE.defaultBlockState());
            }
        }
        level.setBlockAndUpdate(floorOrigin, Blocks.STONE.defaultBlockState());

        BlockPos standAt = floorOrigin.relative(Direction.SOUTH, 8);
        companion.setPos(standAt.getX() + 0.5, standAt.getY(), standAt.getZ() + 0.5);
        companion.setOnGround(true);

        MiningJobBehavior behavior = new MiningJobBehavior();
        behavior.start(companion);
        behavior.tick(companion);

        Path path = companion.getNavigation().getPath();
        helper.assertTrue(path != null, "a path toward the new floor's own trunk origin should have been created");
        helper.assertValueEqual(
                path.getTarget().getX(), floorOrigin.getX(),
                "restarting a floor above the very first must route through this floor's own origin, not the surface marker"
        );
        helper.assertValueEqual(
                path.getTarget().getZ(), floorOrigin.getZ(),
                "restarting a floor above the very first must route through this floor's own origin, not the surface marker"
        );
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void miningJobDescentWaypointNeverTargetsTheJustPlacedStep(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        ServerLevel level = helper.getLevel();
        level.addFreshEntity(companion);

        BlockPos markerPos = helper.absolutePos(new BlockPos(0, 2, 0));
        level.setBlockAndUpdate(markerPos, Blocks.OAK_WALL_SIGN.defaultBlockState().setValue(WallSignBlock.FACING, Direction.SOUTH));
        SignBlockEntity sign = (SignBlockEntity) level.getBlockEntity(markerPos);
        // branchProgress=1 means level 0 just finished and had its own step placed at descentStep(shaftCenter, 0),
        // which sits at ring index 0 - exactly the index the waypoint used to default to for the previous level.
        WorkSiteMarkerData.Bookmark seeded = new WorkSiteMarkerData.Bookmark(2, WorkSiteMarkerData.BranchPhase.DESCENDING, 0, 1, 0);
        WorkSiteMarkerData data = new WorkSiteMarkerData(
                WorkJob.MINING,
                new WorkSiteMarkerData.MiningRules(WorkSiteMarkerData.MiningStrategy.BRANCH, 1, 1, 2, false, 0, 2, 8),
                Map.of(companion.getUUID(), seeded)
        );
        sign.setData(ModAttachmentTypes.WORK_SITE_MARKER.get(), data);
        sign.setChanged();
        companion.setWorkSiteMarker(WorkJob.MINING, markerPos, level.dimension());

        BlockPos origin = markerPos.relative(Direction.SOUTH, 1);
        BlockPos shaftCenter = BranchTunnel.shaftCenter(origin, Direction.SOUTH, 1, BranchTunnel.shaftSide(0));
        BlockPos level0Step = BranchTunnel.descentStep(shaftCenter, 0);
        helper.assertValueEqual(
                BranchTunnel.ringPositions(shaftCenter, 0).get(0), level0Step,
                "level 0's step must sit at ring index 0 for this test to actually exercise the collision"
        );
        BlockPos expectedWaypoint = BranchTunnel.openRingPosition(shaftCenter, 0);

        // Clear and floor the shaft's own ring so a real path can be found there, then connect it to a
        // distant standing point with an explicit corridor - relying on whatever ambient terrain the test
        // world happens to generate at this slot is not reliable enough for real pathfinding to succeed.
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                BlockPos cell = shaftCenter.offset(dx, 0, dz);
                level.setBlockAndUpdate(cell.below(), Blocks.STONE.defaultBlockState());
                if (dx == 0 && dz == 0) {
                    continue;
                }
                level.setBlockAndUpdate(cell, Blocks.AIR.defaultBlockState());
                level.setBlockAndUpdate(cell.above(), Blocks.AIR.defaultBlockState());
            }
        }
        level.setBlockAndUpdate(level0Step, Blocks.COBBLESTONE.defaultBlockState());
        Direction awayFromShaft = BranchTunnel.branchFacing(Direction.SOUTH, BranchTunnel.shaftSide(0));
        int corridorLength = 10;
        for (int i = 1; i <= corridorLength; i++) {
            BlockPos rowPos = shaftCenter.relative(awayFromShaft, i);
            level.setBlockAndUpdate(rowPos.below(), Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(rowPos, Blocks.AIR.defaultBlockState());
            level.setBlockAndUpdate(rowPos.above(), Blocks.AIR.defaultBlockState());
        }

        BlockPos standAt = shaftCenter.relative(awayFromShaft, corridorLength);
        companion.setPos(standAt.getX() + 0.5, standAt.getY(), standAt.getZ() + 0.5);
        companion.setOnGround(true);

        MiningJobBehavior behavior = new MiningJobBehavior();
        behavior.start(companion);
        behavior.tick(companion);

        Path path = companion.getNavigation().getPath();
        helper.assertTrue(path != null, "a path toward the descent waypoint should have been created");
        // Compare only X/Z - pathfinding can snap the path's own endpoint node to a different standable Y
        // than the literal target block in untouched ambient terrain, which is not what this test is about.
        helper.assertValueEqual(
                path.getTarget().getX(), expectedWaypoint.getX(),
                "the descent waypoint must fall back to a genuinely open ring cell instead of the just-placed step"
        );
        helper.assertValueEqual(
                path.getTarget().getZ(), expectedWaypoint.getZ(),
                "the descent waypoint must fall back to a genuinely open ring cell instead of the just-placed step"
        );
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void miningJobDescentWaypointNeverTargetsADiagonalRingCorner(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        ServerLevel level = helper.getLevel();
        level.addFreshEntity(companion);

        BlockPos markerPos = helper.absolutePos(new BlockPos(0, 2, 0));
        level.setBlockAndUpdate(markerPos, Blocks.OAK_WALL_SIGN.defaultBlockState().setValue(WallSignBlock.FACING, Direction.SOUTH));
        SignBlockEntity sign = (SignBlockEntity) level.getBlockEntity(markerPos);
        // branchProgress=2 means previousDepth=1, whose step sits at ring index 1 % 8 == 1 - not index 0 -
        // so the old code's unconditional "default to index 0" picked a diagonal corner instead of an edge.
        // This is the exact scenario Peter reported the companion permanently stalling in.
        WorkSiteMarkerData.Bookmark seeded = new WorkSiteMarkerData.Bookmark(2, WorkSiteMarkerData.BranchPhase.DESCENDING, 0, 2, 0);
        WorkSiteMarkerData data = new WorkSiteMarkerData(
                WorkJob.MINING,
                new WorkSiteMarkerData.MiningRules(WorkSiteMarkerData.MiningStrategy.BRANCH, 2, 1, 2, false, 0, 2, 8),
                Map.of(companion.getUUID(), seeded)
        );
        sign.setData(ModAttachmentTypes.WORK_SITE_MARKER.get(), data);
        sign.setChanged();
        companion.setWorkSiteMarker(WorkJob.MINING, markerPos, level.dimension());

        BlockPos origin = markerPos.relative(Direction.SOUTH, 1);
        BlockPos shaftCenter = BranchTunnel.shaftCenter(origin, Direction.SOUTH, 2, BranchTunnel.shaftSide(0));
        BlockPos oldBuggyCorner = BranchTunnel.ringPositions(shaftCenter, 1).get(0);
        BlockPos expectedWaypoint = BranchTunnel.openRingPosition(shaftCenter, 1);
        helper.assertFalse(
                expectedWaypoint.getX() == oldBuggyCorner.getX() && expectedWaypoint.getZ() == oldBuggyCorner.getZ(),
                "this test must actually exercise a case where the old default (ring index 0) was a corner"
        );

        // Clear and floor the shaft's own ring at the previous level so a real path can be found there, then
        // connect it to a distant standing point with an explicit corridor.
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                BlockPos cell = shaftCenter.below(1).offset(dx, 0, dz);
                level.setBlockAndUpdate(cell.below(), Blocks.STONE.defaultBlockState());
                if (dx == 0 && dz == 0) {
                    continue;
                }
                level.setBlockAndUpdate(cell, Blocks.AIR.defaultBlockState());
                level.setBlockAndUpdate(cell.above(), Blocks.AIR.defaultBlockState());
            }
        }
        Direction awayFromShaft = BranchTunnel.branchFacing(Direction.SOUTH, BranchTunnel.shaftSide(0));
        int corridorLength = 10;
        for (int i = 1; i <= corridorLength; i++) {
            BlockPos rowPos = shaftCenter.below(1).relative(awayFromShaft, i);
            level.setBlockAndUpdate(rowPos.below(), Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(rowPos, Blocks.AIR.defaultBlockState());
            level.setBlockAndUpdate(rowPos.above(), Blocks.AIR.defaultBlockState());
        }

        BlockPos standAt = shaftCenter.below(1).relative(awayFromShaft, corridorLength);
        companion.setPos(standAt.getX() + 0.5, standAt.getY(), standAt.getZ() + 0.5);
        companion.setOnGround(true);

        MiningJobBehavior behavior = new MiningJobBehavior();
        behavior.start(companion);
        behavior.tick(companion);

        Path path = companion.getNavigation().getPath();
        helper.assertTrue(path != null, "a path toward the descent waypoint should have been created");
        // Compare only X/Z - pathfinding can snap the path's own endpoint node to a different standable Y
        // than the literal target block, which is not what this test is about.
        helper.assertValueEqual(
                path.getTarget().getX(), expectedWaypoint.getX(),
                "the descent waypoint at branchProgress=2 must be an edge cell, not the diagonal corner the old code defaulted to"
        );
        helper.assertValueEqual(
                path.getTarget().getZ(), expectedWaypoint.getZ(),
                "the descent waypoint at branchProgress=2 must be an edge cell, not the diagonal corner the old code defaulted to"
        );
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void miningJobDescentEntranceRingWaypointReachesCellsAboveFloorLevel(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        ServerLevel level = helper.getLevel();
        level.addFreshEntity(companion);

        BlockPos markerPos = helper.absolutePos(new BlockPos(0, 30, 0));
        level.setBlockAndUpdate(markerPos, Blocks.OAK_WALL_SIGN.defaultBlockState().setValue(WallSignBlock.FACING, Direction.SOUTH));
        SignBlockEntity sign = (SignBlockEntity) level.getBlockEntity(markerPos);
        // Wide and tall enough that the entrance ring's farthest cell (up top, across the pillar) is genuinely
        // out of interact range from the floor - the exact shape that let the old single-fixed-waypoint code
        // leave the companion stuck standing at a spot it had already reached, unable to make further progress.
        int boreWidth = 3;
        int boreHeight = 4;
        WorkSiteMarkerData.Bookmark seeded = new WorkSiteMarkerData.Bookmark(2, WorkSiteMarkerData.BranchPhase.DESCENDING, 0, 0, 0);
        WorkSiteMarkerData data = new WorkSiteMarkerData(
                WorkJob.MINING,
                new WorkSiteMarkerData.MiningRules(
                        WorkSiteMarkerData.MiningStrategy.BRANCH, boreWidth, boreHeight, 2, false, 0, 2, 8
                ),
                Map.of(companion.getUUID(), seeded)
        );
        sign.setData(ModAttachmentTypes.WORK_SITE_MARKER.get(), data);
        sign.setChanged();
        companion.setWorkSiteMarker(WorkJob.MINING, markerPos, level.dimension());

        BlockPos floorOrigin = markerPos.relative(Direction.SOUTH, 1);
        BlockPos shaftCenter = BranchTunnel.shaftCenter(floorOrigin, Direction.SOUTH, boreWidth, BranchTunnel.shaftSide(0));
        List<BlockPos> ring = BranchTunnel.descentRing(shaftCenter, boreHeight, 0);

        BlockPos farthest = ring.get(0);
        double farthestDistSqr = 0;
        for (BlockPos cell : ring) {
            double distSqr = floorOrigin.distSqr(cell);
            if (distSqr > farthestDistSqr) {
                farthestDistSqr = distSqr;
                farthest = cell;
            }
        }
        helper.assertTrue(
                farthestDistSqr > 25.0,
                "this test needs a ring cell genuinely out of interact range from the floor for the fixed-waypoint bug to actually "
                        + "be exercised"
        );
        helper.assertTrue(farthest.getY() > floorOrigin.getY(), "the farthest cell should sit above floor level for this test to be meaningful");

        // Every other ring cell is already clear, so scanRow's first-pending-cell search lands exactly on the
        // one deliberately left far away.
        for (BlockPos cell : ring) {
            level.setBlockAndUpdate(cell, cell.equals(farthest) ? Blocks.STONE.defaultBlockState() : Blocks.AIR.defaultBlockState());
        }
        level.setBlockAndUpdate(floorOrigin.below(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(floorOrigin, Blocks.AIR.defaultBlockState());

        companion.setPos(floorOrigin.getX() + 0.5, floorOrigin.getY(), floorOrigin.getZ() + 0.5);
        companion.setOnGround(true);

        MiningJobBehavior behavior = new MiningJobBehavior();
        behavior.start(companion);
        behavior.tick(companion);

        Path path = companion.getNavigation().getPath();
        helper.assertTrue(
                path != null,
                "a path toward the cell above floor level should have been created, not left standing at the floor origin"
        );
        BlockPos expectedWaypoint = new BlockPos(farthest.getX(), floorOrigin.getY(), farthest.getZ());
        helper.assertValueEqual(
                path.getTarget().getX(), expectedWaypoint.getX(),
                "the waypoint must project the stuck cell down onto the already-clear floor below it, not aim at a single fixed "
                        + "point the companion may have already reached"
        );
        helper.assertValueEqual(
                path.getTarget().getZ(), expectedWaypoint.getZ(), "the waypoint's column must match the stuck cell's own (X, Z)"
        );
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void miningJobNeverBreaksTheDescentPillarWhenStuck(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        ServerLevel level = helper.getLevel();
        level.addFreshEntity(companion);

        BlockPos markerPos = helper.absolutePos(new BlockPos(0, 2, 0));
        BlockPos markerSupport = markerPos.relative(Direction.NORTH, 1);
        level.setBlockAndUpdate(markerSupport, Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(markerPos, Blocks.OAK_WALL_SIGN.defaultBlockState().setValue(WallSignBlock.FACING, Direction.SOUTH));
        SignBlockEntity sign = (SignBlockEntity) level.getBlockEntity(markerPos);
        WorkSiteMarkerData.Bookmark seeded = new WorkSiteMarkerData.Bookmark(2, WorkSiteMarkerData.BranchPhase.DESCENDING, 0, 1, 0);
        WorkSiteMarkerData data = new WorkSiteMarkerData(
                WorkJob.MINING,
                new WorkSiteMarkerData.MiningRules(WorkSiteMarkerData.MiningStrategy.BRANCH, 1, 1, 2, false, 0, 2, 8),
                Map.of(companion.getUUID(), seeded)
        );
        sign.setData(ModAttachmentTypes.WORK_SITE_MARKER.get(), data);
        sign.setChanged();
        companion.setWorkSiteMarker(WorkJob.MINING, markerPos, level.dimension());

        BlockPos origin = markerPos.relative(Direction.SOUTH, 1);
        BlockPos shaftCenter = BranchTunnel.shaftCenter(origin, Direction.SOUTH, 1, BranchTunnel.shaftSide(0));
        level.setBlockAndUpdate(BranchTunnel.ringPositions(shaftCenter, 1).get(0), Blocks.STONE.defaultBlockState());

        // Seal the companion far from the real shaft in a pocket where one wall shares the pillar's (X, Z)
        // column at an unrelated Y - the guard protects the whole column, so this exercises the same check
        // a spatially-close stuck moment would.
        BlockPos sealed = new BlockPos(shaftCenter.getX() + 1, origin.getY() + 40, shaftCenter.getZ());
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = 0; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx == 0 && dz == 0) {
                        continue;
                    }
                    level.setBlockAndUpdate(sealed.offset(dx, dy, dz), Blocks.STONE.defaultBlockState());
                }
            }
        }
        companion.setPos(sealed.getX() + 0.5, sealed.getY(), sealed.getZ() + 0.5);
        companion.setOnGround(true);

        MiningJobBehavior behavior = new MiningJobBehavior();
        behavior.start(companion);
        for (int i = 0; i < 70; i++) {
            behavior.tick(companion);
        }

        BlockPos guardedWall = sealed.relative(Direction.WEST, 1);
        helper.assertFalse(
                level.getBlockState(guardedWall).isAir(),
                "the descent shaft's pillar column must never be broken by the stuck fallback, even far from the shaft itself"
        );
        boolean somethingElseBroken = false;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = 0; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx == 0 && dz == 0) {
                        continue;
                    }
                    if (level.getBlockState(sealed.offset(dx, dy, dz)).isAir()) {
                        somethingElseBroken = true;
                    }
                }
            }
        }
        helper.assertTrue(somethingElseBroken, "the fallback should still make progress by breaking a different, unguarded obstacle");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void miningJobTeleportsHomeWhenReturningToDepositMakesNoProgress(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        ServerLevel level = helper.getLevel();
        level.addFreshEntity(companion);

        BlockPos chestPos = helper.absolutePos(new BlockPos(2, 2, 0));
        level.setBlockAndUpdate(chestPos, Blocks.CHEST.defaultBlockState());
        companion.setHomePos(chestPos, level.dimension());
        companion.setHomeChestPos(chestPos);

        BlockPos markerPos = helper.absolutePos(new BlockPos(0, 2, 4));
        level.setBlockAndUpdate(markerPos, Blocks.OAK_SIGN.defaultBlockState());
        SignBlockEntity sign = (SignBlockEntity) level.getBlockEntity(markerPos);
        WorkSiteMarkers.assign(level, sign, markerPos, WorkJob.MINING, companion);

        for (int slot = 0; slot < 34; slot++) {
            companion.getInventory().setItem(slot, new ItemStack(Items.RAW_IRON, 1));
        }
        companion.getInventory().setItem(34, new ItemStack(Items.TORCH, 4));
        companion.getInventory().setItem(35, new ItemStack(Items.COBBLESTONE, 3));

        BlockPos sealed = helper.absolutePos(new BlockPos(10, 2, 10));
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = 0; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx == 0 && dz == 0) {
                        continue;
                    }
                    level.setBlockAndUpdate(sealed.offset(dx, dy, dz), Blocks.STONE.defaultBlockState());
                }
            }
        }
        companion.setPos(sealed.getX() + 0.5, sealed.getY(), sealed.getZ() + 0.5);
        companion.setOnGround(true);

        MiningJobBehavior behavior = new MiningJobBehavior();
        behavior.start(companion);
        for (int i = 0; i < 70; i++) {
            behavior.tick(companion);
        }

        for (int slot = 0; slot < 34; slot++) {
            helper.assertTrue(
                    companion.getInventory().getItem(slot).isEmpty(),
                    "after teleporting home once stuck, the ore should have been deposited"
            );
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void miningJobBranchDoesNotAdvanceBookmarkWhenBranchCellIsBlocked(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        ServerLevel level = helper.getLevel();

        BlockPos markerPos = helper.absolutePos(new BlockPos(0, 2, 0));
        level.setBlockAndUpdate(markerPos, Blocks.OAK_WALL_SIGN.defaultBlockState().setValue(WallSignBlock.FACING, Direction.SOUTH));
        SignBlockEntity sign = (SignBlockEntity) level.getBlockEntity(markerPos);
        WorkSiteMarkerData.Bookmark seeded = new WorkSiteMarkerData.Bookmark(3, WorkSiteMarkerData.BranchPhase.LEFT_BRANCH, 0, 0, 0);
        WorkSiteMarkerData data = new WorkSiteMarkerData(
                WorkJob.MINING,
                new WorkSiteMarkerData.MiningRules(WorkSiteMarkerData.MiningStrategy.BRANCH, 1, 1, 8, false, 1, 1, 8),
                Map.of(companion.getUUID(), seeded)
        );
        sign.setData(ModAttachmentTypes.WORK_SITE_MARKER.get(), data);
        sign.setChanged();
        companion.setWorkSiteMarker(WorkJob.MINING, markerPos, level.dimension());

        BlockPos origin = markerPos.relative(Direction.SOUTH, 1);
        BlockPos leftBranchStart = BranchTunnel.branchOrigin(origin, Direction.SOUTH, 3, true, 1);
        level.setBlockAndUpdate(leftBranchStart, Blocks.STONE.defaultBlockState());
        companion.setPos(leftBranchStart.getX() + 0.5, leftBranchStart.getY(), leftBranchStart.getZ() + 0.5);
        companion.setHomePos(leftBranchStart, level.dimension());

        MiningJobBehavior behavior = new MiningJobBehavior();
        behavior.start(companion);
        for (int i = 0; i < 5; i++) {
            behavior.tick(companion);
        }

        WorkSiteMarkerData updated = sign.getExistingData(ModAttachmentTypes.WORK_SITE_MARKER.get()).orElseThrow();
        WorkSiteMarkerData.Bookmark bookmark = updated.bookmarks().get(companion.getUUID());
        helper.assertValueEqual(
                bookmark.branchProgress(), 0, "a fully home-safe-zone-blocked branch cell must not silently advance branch progress"
        );
        helper.assertValueEqual(
                bookmark.branchPhase(), WorkSiteMarkerData.BranchPhase.LEFT_BRANCH, "the phase should not transition while blocked"
        );
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void miningJobTravelsToLastKnownClearWaypointNotTheSolidTarget(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        ServerLevel level = helper.getLevel();
        level.addFreshEntity(companion);

        BlockPos markerPos = helper.absolutePos(new BlockPos(0, 2, 0));
        BlockPos markerSupport = markerPos.relative(Direction.NORTH, 1);
        level.setBlockAndUpdate(markerSupport, Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(markerPos, Blocks.OAK_WALL_SIGN.defaultBlockState().setValue(WallSignBlock.FACING, Direction.SOUTH));
        SignBlockEntity sign = (SignBlockEntity) level.getBlockEntity(markerPos);
        WorkSiteMarkerData data = WorkSiteMarkerData.create(WorkJob.MINING, companion.getUUID())
                .withMiningRules(new WorkSiteMarkerData.MiningRules(WorkSiteMarkerData.MiningStrategy.STRIP, 1, 2, 10, false, 2, 1, 8));
        WorkSiteMarkerData.Bookmark seeded = new WorkSiteMarkerData.Bookmark(3, WorkSiteMarkerData.BranchPhase.TRUNK, 0, 0, 0);
        sign.setData(ModAttachmentTypes.WORK_SITE_MARKER.get(), data.withBookmark(companion.getUUID(), seeded));
        sign.setChanged();
        companion.setWorkSiteMarker(WorkJob.MINING, markerPos, level.dimension());

        BlockPos origin = markerPos.relative(Direction.SOUTH, 1);
        for (int i = -6; i <= 3; i++) {
            BlockPos rowPos = origin.relative(Direction.SOUTH, i);
            if (rowPos.equals(markerPos) || rowPos.equals(markerSupport)) {
                continue;
            }
            level.setBlockAndUpdate(rowPos.below(), Blocks.STONE.defaultBlockState());
            BlockState fill = i == 3 ? Blocks.STONE.defaultBlockState() : Blocks.AIR.defaultBlockState();
            level.setBlockAndUpdate(rowPos, fill);
            level.setBlockAndUpdate(rowPos.above(), fill);
        }
        BlockPos farAway = origin.relative(Direction.SOUTH, -6);
        companion.setPos(farAway.getX() + 0.5, farAway.getY(), farAway.getZ() + 0.5);
        companion.setOnGround(true);

        MiningJobBehavior behavior = new MiningJobBehavior();
        behavior.start(companion);
        behavior.tick(companion);

        Path path = companion.getNavigation().getPath();
        helper.assertTrue(path != null, "a path should have been created toward the last known-clear waypoint");
        BlockPos expectedWaypoint = origin.relative(Direction.SOUTH, 2);
        helper.assertValueEqual(
                path.getTarget(), expectedWaypoint,
                "travel should be routed through the last completed row, not straight at the still-solid target block"
        );
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void miningJobBreaksACellBehindAnUnrelatedWallWithinInteractRange(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        ServerLevel level = helper.getLevel();
        level.addFreshEntity(companion);

        BlockPos markerPos = helper.absolutePos(new BlockPos(0, 2, 0));
        level.setBlockAndUpdate(markerPos, Blocks.OAK_SIGN.defaultBlockState());
        SignBlockEntity sign = (SignBlockEntity) level.getBlockEntity(markerPos);
        WorkSiteMarkerData data = WorkSiteMarkerData.create(WorkJob.MINING, companion.getUUID())
                .withMiningRules(new WorkSiteMarkerData.MiningRules(WorkSiteMarkerData.MiningStrategy.STRIP, 1, 1, 32, false, 2, 1, 8));
        sign.setData(ModAttachmentTypes.WORK_SITE_MARKER.get(), data);
        sign.setChanged();
        companion.setWorkSiteMarker(WorkJob.MINING, markerPos, level.dimension());

        // Reach is distance-only: a cell within interact range gets broken even behind an intervening wall,
        // since a raycast requirement on top of distance kept stalling mining in tight, angular spaces like
        // the descent shaft's own ring - the stuck/off-pattern fallback (below) is the intended recovery for
        // a companion that genuinely can't get close enough to a target at all.
        BlockPos origin = markerPos.relative(Direction.SOUTH, 1);
        BlockPos wall = origin.relative(Direction.EAST, 1);
        BlockPos standingSpot = origin.relative(Direction.EAST, 2);
        level.setBlockAndUpdate(origin, Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(wall, Blocks.BEDROCK.defaultBlockState());
        level.setBlockAndUpdate(wall.above(1), Blocks.BEDROCK.defaultBlockState());
        level.setBlockAndUpdate(standingSpot.above(1), Blocks.AIR.defaultBlockState());

        companion.setPos(standingSpot.getX() + 0.5, standingSpot.getY(), standingSpot.getZ() + 0.5);
        helper.assertTrue(
                companion.distanceToSqr(Vec3.atCenterOf(origin)) <= 25.0,
                "the target must be within ordinary interact range for this test to be meaningful"
        );

        MiningJobBehavior behavior = new MiningJobBehavior();
        behavior.start(companion);
        behavior.tick(companion);

        helper.assertTrue(
                level.getBlockState(origin).isAir(), "a cell within interact range should be broken regardless of an intervening wall"
        );
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void miningJobBreaksAnImmediatelyReachableCellBeforeWaitingOnAFartherOneInTheSameRow(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        ServerLevel level = helper.getLevel();
        level.addFreshEntity(companion);

        BlockPos markerPos = helper.absolutePos(new BlockPos(0, 2, 0));
        level.setBlockAndUpdate(markerPos, Blocks.OAK_SIGN.defaultBlockState());
        SignBlockEntity sign = (SignBlockEntity) level.getBlockEntity(markerPos);
        WorkSiteMarkerData data = WorkSiteMarkerData.create(WorkJob.MINING, companion.getUUID())
                .withMiningRules(new WorkSiteMarkerData.MiningRules(WorkSiteMarkerData.MiningStrategy.STRIP, 9, 1, 32, false, 2, 1, 8));
        sign.setData(ModAttachmentTypes.WORK_SITE_MARKER.get(), data);
        sign.setChanged();
        companion.setWorkSiteMarker(WorkJob.MINING, markerPos, level.dimension());

        BlockPos origin = markerPos.relative(Direction.SOUTH, 1);
        // boreWidth=9 spans the row from 4 blocks east of origin to 4 blocks west of it. scanRow lists the east
        // edge first and the west edge last, so the old first-pending-cell rule locked onto the far, unreachable
        // east cell even though the near west cell, right next to the companion, was ready to break immediately.
        BlockPos farCell = origin.relative(Direction.EAST, 4);
        BlockPos nearCell = origin.relative(Direction.WEST, 4);
        for (int x = -5; x <= 5; x++) {
            for (int y = 0; y <= 2; y++) {
                for (int z = 0; z <= 1; z++) {
                    level.setBlockAndUpdate(origin.offset(x, y, z), Blocks.AIR.defaultBlockState());
                }
            }
        }
        level.setBlockAndUpdate(farCell, Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(nearCell, Blocks.STONE.defaultBlockState());

        BlockPos standAt = nearCell.relative(Direction.SOUTH, 1);
        double eyeY = nearCell.getY() + 0.5 - companion.getEyeHeight();
        companion.setPos(standAt.getX() + 0.5, eyeY, standAt.getZ() + 0.5);
        helper.assertTrue(
                companion.distanceToSqr(Vec3.atCenterOf(farCell)) > 25.0,
                "the far cell must be genuinely out of interact range for this test to be meaningful"
        );

        MiningJobBehavior behavior = new MiningJobBehavior();
        behavior.start(companion);
        behavior.tick(companion);

        helper.assertTrue(
                level.getBlockState(nearCell).isAir(),
                "an immediately reachable cell in the same row should be broken right away instead of waiting on a farther, "
                        + "unreachable cell scanned earlier in the row"
        );
        helper.assertFalse(
                level.getBlockState(farCell).isAir(),
                "the out-of-reach cell should still be untouched after the single tick that broke the reachable one"
        );
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void miningJobBreaksNearestObstacleWhenTravelMakesNoProgress(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        ServerLevel level = helper.getLevel();
        level.addFreshEntity(companion);

        BlockPos markerPos = helper.absolutePos(new BlockPos(0, 2, 0));
        BlockPos markerSupport = markerPos.relative(Direction.NORTH, 1);
        level.setBlockAndUpdate(markerSupport, Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(markerPos, Blocks.OAK_WALL_SIGN.defaultBlockState().setValue(WallSignBlock.FACING, Direction.SOUTH));
        SignBlockEntity sign = (SignBlockEntity) level.getBlockEntity(markerPos);
        WorkSiteMarkerData data = WorkSiteMarkerData.create(WorkJob.MINING, companion.getUUID())
                .withMiningRules(new WorkSiteMarkerData.MiningRules(WorkSiteMarkerData.MiningStrategy.STRIP, 1, 1, 32, false, 2, 1, 8));
        sign.setData(ModAttachmentTypes.WORK_SITE_MARKER.get(), data);
        sign.setChanged();
        companion.setWorkSiteMarker(WorkJob.MINING, markerPos, level.dimension());
        level.setBlockAndUpdate(markerPos.relative(Direction.SOUTH, 1), Blocks.STONE.defaultBlockState());

        BlockPos sealed = helper.absolutePos(new BlockPos(10, 2, 10));
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = 0; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx == 0 && dz == 0) {
                        continue;
                    }
                    level.setBlockAndUpdate(sealed.offset(dx, dy, dz), Blocks.STONE.defaultBlockState());
                }
            }
        }
        companion.setPos(sealed.getX() + 0.5, sealed.getY(), sealed.getZ() + 0.5);
        companion.setOnGround(true);

        MiningJobBehavior behavior = new MiningJobBehavior();
        behavior.start(companion);
        for (int i = 0; i < 70; i++) {
            behavior.tick(companion);
        }

        int airCount = 0;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = 0; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx == 0 && dz == 0) {
                        continue;
                    }
                    if (level.getBlockState(sealed.offset(dx, dy, dz)).isAir()) {
                        airCount++;
                    }
                }
            }
        }
        helper.assertTrue(
                airCount >= 1,
                "after making no travel progress for longer than the stuck threshold, the companion should break a nearby obstacle "
                        + "instead of standing still forever"
        );

        boolean sawOffPatternEvent = false;
        for (String line : behavior.diagnose(companion)) {
            if (line.contains("OFF_PATTERN_BREAK")) {
                sawOffPatternEvent = true;
            }
        }
        helper.assertTrue(sawOffPatternEvent, "diagnose() should report the stuck fallback's break as an OFF_PATTERN_BREAK event");
        helper.succeed();
    }

    @GameTest(template = "empty")
    @SuppressWarnings("removal")
    public static void debugMiningToggleRoundTripsPerPlayerAndDoesNotDisruptTheStuckFallback(GameTestHelper helper) {
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        helper.assertFalse(DebugSettings.isMiningDebugEnabled(owner.getUUID()), "mining debug tracking should start disabled");
        helper.assertTrue(DebugSettings.toggleMiningDebug(owner.getUUID()), "toggling once should enable it");
        helper.assertTrue(DebugSettings.isMiningDebugEnabled(owner.getUUID()), "the toggle should be reflected immediately");
        helper.assertFalse(DebugSettings.toggleMiningDebug(owner.getUUID()), "toggling again should disable it");
        helper.assertFalse(DebugSettings.isMiningDebugEnabled(owner.getUUID()), "the second toggle should be reflected immediately");
        DebugSettings.toggleMiningDebug(owner.getUUID());

        CompanionEntity companion = createCompanion(helper);
        ServerLevel level = helper.getLevel();
        level.addFreshEntity(companion);
        companion.setOwnerUUID(owner.getUUID());

        BlockPos markerPos = helper.absolutePos(new BlockPos(0, 2, 0));
        BlockPos markerSupport = markerPos.relative(Direction.NORTH, 1);
        level.setBlockAndUpdate(markerSupport, Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(markerPos, Blocks.OAK_WALL_SIGN.defaultBlockState().setValue(WallSignBlock.FACING, Direction.SOUTH));
        SignBlockEntity sign = (SignBlockEntity) level.getBlockEntity(markerPos);
        WorkSiteMarkerData data = WorkSiteMarkerData.create(WorkJob.MINING, companion.getUUID())
                .withMiningRules(new WorkSiteMarkerData.MiningRules(WorkSiteMarkerData.MiningStrategy.STRIP, 1, 1, 32, false, 2, 1, 8));
        sign.setData(ModAttachmentTypes.WORK_SITE_MARKER.get(), data);
        sign.setChanged();
        companion.setWorkSiteMarker(WorkJob.MINING, markerPos, level.dimension());
        level.setBlockAndUpdate(markerPos.relative(Direction.SOUTH, 1), Blocks.STONE.defaultBlockState());

        BlockPos sealed = helper.absolutePos(new BlockPos(10, 2, 10));
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = 0; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx == 0 && dz == 0) {
                        continue;
                    }
                    level.setBlockAndUpdate(sealed.offset(dx, dy, dz), Blocks.STONE.defaultBlockState());
                }
            }
        }
        companion.setPos(sealed.getX() + 0.5, sealed.getY(), sealed.getZ() + 0.5);
        companion.setOnGround(true);

        MiningJobBehavior behavior = new MiningJobBehavior();
        behavior.start(companion);
        for (int i = 0; i < 70; i++) {
            behavior.tick(companion);
        }

        int airCount = 0;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = 0; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx == 0 && dz == 0) {
                        continue;
                    }
                    if (level.getBlockState(sealed.offset(dx, dy, dz)).isAir()) {
                        airCount++;
                    }
                }
            }
        }
        helper.assertTrue(
                airCount >= 1,
                "having an owner with mining debug tracking enabled must not change the stuck fallback's own behavior"
        );
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void miningJobNeverBreaksAnObstacleInsideTheHomeSafeZoneWhenStuck(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        ServerLevel level = helper.getLevel();
        level.addFreshEntity(companion);

        BlockPos markerPos = helper.absolutePos(new BlockPos(0, 2, 0));
        BlockPos markerSupport = markerPos.relative(Direction.NORTH, 1);
        level.setBlockAndUpdate(markerSupport, Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(markerPos, Blocks.OAK_WALL_SIGN.defaultBlockState().setValue(WallSignBlock.FACING, Direction.SOUTH));
        SignBlockEntity sign = (SignBlockEntity) level.getBlockEntity(markerPos);
        WorkSiteMarkerData data = WorkSiteMarkerData.create(WorkJob.MINING, companion.getUUID())
                .withMiningRules(new WorkSiteMarkerData.MiningRules(WorkSiteMarkerData.MiningStrategy.STRIP, 1, 1, 32, false, 2, 1, 8));
        sign.setData(ModAttachmentTypes.WORK_SITE_MARKER.get(), data);
        sign.setChanged();
        companion.setWorkSiteMarker(WorkJob.MINING, markerPos, level.dimension());
        level.setBlockAndUpdate(markerPos.relative(Direction.SOUTH, 1), Blocks.STONE.defaultBlockState());

        BlockPos sealed = helper.absolutePos(new BlockPos(10, 2, 10));
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = 0; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx == 0 && dz == 0) {
                        continue;
                    }
                    level.setBlockAndUpdate(sealed.offset(dx, dy, dz), Blocks.STONE.defaultBlockState());
                }
            }
        }
        companion.setPos(sealed.getX() + 0.5, sealed.getY(), sealed.getZ() + 0.5);
        companion.setOnGround(true);
        // Shrink the home radius to its minimum (8) so the marker's row target (~14 blocks from sealed) is
        // genuinely outside the safe zone and triggers real NEEDS_TRAVEL/stuck logic - at the default radius
        // (16) the row target was still inside the sphere around home, so the row read as fully blocked from
        // the very first tick and breakNearestObstacle was never actually reached.
        companion.setHomeRadius(CompanionEntity.MIN_HOME_RADIUS);
        companion.setHomePos(sealed, level.dimension());

        MiningJobBehavior behavior = new MiningJobBehavior();
        behavior.start(companion);
        for (int i = 0; i < 70; i++) {
            behavior.tick(companion);
        }

        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = 0; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx == 0 && dz == 0) {
                        continue;
                    }
                    helper.assertFalse(
                            level.getBlockState(sealed.offset(dx, dy, dz)).isAir(),
                            "the stuck fallback must never break a block inside the companion's own Home safe zone"
                    );
                }
            }
        }

        boolean sawStallEvent = false;
        for (String line : behavior.diagnose(companion)) {
            if (line.contains("STALL_NO_ACTION")) {
                sawStallEvent = true;
            }
        }
        helper.assertTrue(
                sawStallEvent, "diagnose() should report a STALL_NO_ACTION event when the fallback finds nothing safe to break"
        );

        behavior.debugReset(companion);
        boolean stillMentionsAnEvent = false;
        for (String line : behavior.diagnose(companion)) {
            if (line.contains("STALL_NO_ACTION") || line.contains("OFF_PATTERN_BREAK") || line.contains("VEIN_BREAK")) {
                stillMentionsAnEvent = true;
            }
        }
        helper.assertFalse(stillMentionsAnEvent, "debugReset should clear a companion's recorded mining events");
        helper.succeed();
    }

    // Regression test for a real bug reported live: after a Reset Mining Progress (or a rule change that resets
    // the bookmark the same way), a companion sitting somewhere already fully excavated - with no walkable
    // route to the new target and nothing left nearby worth breaking - used to have no recourse at all.
    // breakNearestObstacle found nothing (STALL_NO_ACTION, exactly what the sibling test above already proves),
    // and unlike the deposit/ascent-repair paths, ordinary dig travel had no teleport fallback of its own -
    // so it just sat there forever, never trying to resume digging. travelToward now teleports directly onto
    // the waypoint once breakNearestObstacle comes back empty, the same "waypoints are always already-known-safe"
    // guarantee the ascent-repair and deposit-trip teleports already rely on.
    @GameTest(template = "empty")
    public static void miningJobTeleportsOntoTheWaypointWhenStuckWithNothingToBreak(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        ServerLevel level = helper.getLevel();
        level.addFreshEntity(companion);

        BlockPos markerPos = helper.absolutePos(new BlockPos(0, 2, 0));
        BlockPos markerSupport = markerPos.relative(Direction.NORTH, 1);
        level.setBlockAndUpdate(markerSupport, Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(markerPos.below(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(markerPos, Blocks.OAK_WALL_SIGN.defaultBlockState().setValue(WallSignBlock.FACING, Direction.SOUTH));
        SignBlockEntity sign = (SignBlockEntity) level.getBlockEntity(markerPos);
        WorkSiteMarkerData data = WorkSiteMarkerData.create(WorkJob.MINING, companion.getUUID())
                .withMiningRules(new WorkSiteMarkerData.MiningRules(WorkSiteMarkerData.MiningStrategy.STRIP, 1, 1, 32, false, 2, 1, 8));
        sign.setData(ModAttachmentTypes.WORK_SITE_MARKER.get(), data);
        sign.setChanged();
        companion.setWorkSiteMarker(WorkJob.MINING, markerPos, level.dimension());
        level.setBlockAndUpdate(markerPos.relative(Direction.SOUTH, 1), Blocks.STONE.defaultBlockState());

        // Sealed entirely inside the companion's own Home safe zone - genuinely unreachable from the marker
        // (~14 blocks away) and, being a safe zone, nothing around it ever reads as breakable either.
        BlockPos sealed = helper.absolutePos(new BlockPos(10, 2, 10));
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = 0; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx == 0 && dz == 0) {
                        continue;
                    }
                    level.setBlockAndUpdate(sealed.offset(dx, dy, dz), Blocks.STONE.defaultBlockState());
                }
            }
        }
        companion.setPos(sealed.getX() + 0.5, sealed.getY(), sealed.getZ() + 0.5);
        companion.setOnGround(true);
        companion.setHomeRadius(CompanionEntity.MIN_HOME_RADIUS);
        companion.setHomePos(sealed, level.dimension());

        MiningJobBehavior behavior = new MiningJobBehavior();
        behavior.start(companion);
        for (int i = 0; i < 70; i++) {
            behavior.tick(companion);
        }

        // advanced=0, so the waypoint is the marker itself (StripTunnel's own "nothing dug yet" fallback).
        helper.assertTrue(
                companion.blockPosition().equals(markerPos),
                "with nothing reachable and nothing to break, the companion should have teleported onto the waypoint "
                        + "instead of staying stuck forever - actual position was " + companion.blockPosition()
        );
        helper.succeed();
    }

    // Regression test for a real bug reported live: the teleport fallback above landed the companion at the
    // waypoint's own raw Y with no regard for what - if anything - was still solid underneath. A Quarry column
    // a previous, deeper dig had already hollowed out all the way down had nothing but open air below the
    // waypoint, so the companion fell dozens of blocks and died the instant it landed.
    @GameTest(template = "empty")
    public static void miningJobStuckTeleportLandsOnRealFloorNotOverAHollowedOutColumn(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        ServerLevel level = helper.getLevel();
        level.addFreshEntity(companion);

        BlockPos markerPos = helper.absolutePos(new BlockPos(0, 40, 0));
        BlockPos markerSupport = markerPos.relative(Direction.NORTH, 1);
        level.setBlockAndUpdate(markerSupport, Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(markerPos, Blocks.OAK_WALL_SIGN.defaultBlockState().setValue(WallSignBlock.FACING, Direction.SOUTH));
        SignBlockEntity sign = (SignBlockEntity) level.getBlockEntity(markerPos);
        WorkSiteMarkerData data = WorkSiteMarkerData.create(WorkJob.MINING, companion.getUUID())
                .withMiningRules(new WorkSiteMarkerData.MiningRules(WorkSiteMarkerData.MiningStrategy.STRIP, 1, 1, 32, false, 2, 1, 8));
        sign.setData(ModAttachmentTypes.WORK_SITE_MARKER.get(), data);
        sign.setChanged();
        companion.setWorkSiteMarker(WorkJob.MINING, markerPos, level.dimension());
        level.setBlockAndUpdate(markerPos.relative(Direction.SOUTH, 1), Blocks.STONE.defaultBlockState());

        // Hollow out an old, much deeper dig directly beneath the marker's own waypoint - the exact shape a
        // Quarry leaves behind once a previous session dug well past where this fresh one now starts.
        int pitDepth = 20;
        for (int i = 1; i <= pitDepth; i++) {
            level.setBlockAndUpdate(markerPos.below(i), Blocks.AIR.defaultBlockState());
        }
        BlockPos realFloor = markerPos.below(pitDepth + 1);
        level.setBlockAndUpdate(realFloor, Blocks.STONE.defaultBlockState());

        BlockPos sealed = helper.absolutePos(new BlockPos(10, 40, 10));
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = 0; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx == 0 && dz == 0) {
                        continue;
                    }
                    level.setBlockAndUpdate(sealed.offset(dx, dy, dz), Blocks.STONE.defaultBlockState());
                }
            }
        }
        companion.setPos(sealed.getX() + 0.5, sealed.getY(), sealed.getZ() + 0.5);
        companion.setOnGround(true);
        companion.setHomeRadius(CompanionEntity.MIN_HOME_RADIUS);
        companion.setHomePos(sealed, level.dimension());

        MiningJobBehavior behavior = new MiningJobBehavior();
        behavior.start(companion);
        for (int i = 0; i < 70; i++) {
            behavior.tick(companion);
        }

        helper.assertValueEqual(
                companion.blockPosition().getY(), realFloor.getY() + 1,
                "the teleport should have landed the companion on the real floor far below the hollowed-out "
                        + "waypoint, not at the waypoint's own Y with nothing solid underneath"
        );
        helper.assertTrue(companion.isAlive(), "landing on the real floor should never itself cause fall damage");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void miningJobNeverBreaksTheMarkerSignOrItsSupportWhenStuck(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        ServerLevel level = helper.getLevel();
        level.addFreshEntity(companion);

        BlockPos markerPos = helper.absolutePos(new BlockPos(0, 2, 0));
        BlockPos markerSupport = markerPos.relative(Direction.NORTH, 1);
        level.setBlockAndUpdate(markerSupport, Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(markerPos, Blocks.OAK_WALL_SIGN.defaultBlockState().setValue(WallSignBlock.FACING, Direction.SOUTH));
        SignBlockEntity sign = (SignBlockEntity) level.getBlockEntity(markerPos);
        WorkSiteMarkerData data = WorkSiteMarkerData.create(WorkJob.MINING, companion.getUUID())
                .withMiningRules(new WorkSiteMarkerData.MiningRules(WorkSiteMarkerData.MiningStrategy.STRIP, 1, 1, 32, false, 2, 1, 8));
        WorkSiteMarkerData.Bookmark seeded = new WorkSiteMarkerData.Bookmark(20, WorkSiteMarkerData.BranchPhase.TRUNK, 0, 0, 0);
        sign.setData(ModAttachmentTypes.WORK_SITE_MARKER.get(), data.withBookmark(companion.getUUID(), seeded));
        sign.setChanged();
        companion.setWorkSiteMarker(WorkJob.MINING, markerPos, level.dimension());

        // The current row sits 21 rows south of the marker - far out of reach - so travel toward it keeps
        // stalling while the companion stands right next to its own marker, putting the sign and its support
        // block inside the stuck fallback's own 3x3x2 obstacle scan, alongside nothing else breakable.
        BlockPos farRowCell = markerPos.relative(Direction.SOUTH, 21);
        level.setBlockAndUpdate(farRowCell, Blocks.STONE.defaultBlockState());

        BlockPos standAt = markerPos.relative(Direction.WEST, 1);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = 0; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    BlockPos cell = standAt.offset(dx, dy, dz);
                    if (cell.equals(markerPos) || cell.equals(markerSupport)) {
                        continue;
                    }
                    level.setBlockAndUpdate(cell, Blocks.AIR.defaultBlockState());
                }
            }
        }
        companion.setPos(standAt.getX() + 0.5, standAt.getY(), standAt.getZ() + 0.5);
        companion.setOnGround(true);

        MiningJobBehavior behavior = new MiningJobBehavior();
        behavior.start(companion);
        for (int i = 0; i < 70; i++) {
            behavior.tick(companion);
        }

        helper.assertFalse(
                level.getBlockState(markerPos).isAir(),
                "the stuck fallback must never break the marker sign itself - that destroys the job's own attachment"
        );
        helper.assertFalse(
                level.getBlockState(markerSupport).isAir(),
                "the stuck fallback must never break the marker sign's support block either - breaking it pops the sign anyway"
        );
        helper.assertTrue(
                sign.getExistingData(ModAttachmentTypes.WORK_SITE_MARKER.get()).isPresent(),
                "the marker's attachment data must survive an extended stuck episode right next to it"
        );
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void miningJobDepositsCargoOnCargoFullButKeepsReservedSupplies(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        ServerLevel level = helper.getLevel();

        BlockPos chestPos = helper.absolutePos(new BlockPos(2, 2, 0));
        level.setBlockAndUpdate(chestPos, Blocks.CHEST.defaultBlockState());
        companion.setHomePos(chestPos, level.dimension());
        companion.setHomeChestPos(chestPos);

        BlockPos markerPos = helper.absolutePos(new BlockPos(0, 2, 4));
        level.setBlockAndUpdate(markerPos, Blocks.OAK_SIGN.defaultBlockState());
        SignBlockEntity sign = (SignBlockEntity) level.getBlockEntity(markerPos);
        WorkSiteMarkers.assign(level, sign, markerPos, WorkJob.MINING, companion);

        for (int slot = 0; slot < 34; slot++) {
            companion.getInventory().setItem(slot, new ItemStack(Items.RAW_IRON, 1));
        }
        companion.getInventory().setItem(34, new ItemStack(Items.TORCH, 4));
        companion.getInventory().setItem(35, new ItemStack(Items.COBBLESTONE, 3));
        companion.setPos(chestPos.getX() + 0.5, chestPos.getY(), chestPos.getZ() + 0.5);

        MiningJobBehavior behavior = new MiningJobBehavior();
        behavior.start(companion);
        behavior.tick(companion);

        for (int slot = 0; slot < 34; slot++) {
            helper.assertTrue(companion.getInventory().getItem(slot).isEmpty(), "mined ore in slot " + slot + " should have been deposited");
        }
        helper.assertTrue(companion.getInventory().getItem(34).is(Items.TORCH), "reserved torches should not be deposited");
        helper.assertTrue(companion.getInventory().getItem(35).is(Items.COBBLESTONE), "reserved cobblestone should not be deposited");
        Container chest = AssignedStorage.resolveChest(companion).orElseThrow();
        helper.assertValueEqual(chest.getItem(0).getItem(), Items.RAW_IRON, "the chest should have received the deposited ore");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void miningJobFallsBackToHomePositionWhenNoChestIsAssigned(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        ServerLevel level = helper.getLevel();
        level.addFreshEntity(companion);

        BlockPos homePos = helper.absolutePos(new BlockPos(0, 2, 0));
        companion.setHomePos(homePos, level.dimension());
        // Deliberately no setHomeChestPos()/chest block placed - "return to base" has to work even before
        // the owner has gotten around to assigning a deposit chest, not silently stand still forever.

        BlockPos markerPos = helper.absolutePos(new BlockPos(0, 2, 12));
        level.setBlockAndUpdate(markerPos, Blocks.OAK_SIGN.defaultBlockState());
        SignBlockEntity sign = (SignBlockEntity) level.getBlockEntity(markerPos);
        WorkSiteMarkers.assign(level, sign, markerPos, WorkJob.MINING, companion);

        for (int slot = 0; slot < companion.getInventory().getContainerSize(); slot++) {
            companion.getInventory().setItem(slot, new ItemStack(Items.RAW_IRON, 1));
        }

        // Explicit corridor rather than relying on ambient terrain at whatever world slot this test lands on.
        for (int z = 0; z <= 8; z++) {
            BlockPos rowPos = homePos.relative(Direction.SOUTH, z);
            level.setBlockAndUpdate(rowPos.below(), Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(rowPos, Blocks.AIR.defaultBlockState());
            level.setBlockAndUpdate(rowPos.above(), Blocks.AIR.defaultBlockState());
        }
        BlockPos farAway = homePos.relative(Direction.SOUTH, 8);
        companion.setPos(farAway.getX() + 0.5, farAway.getY(), farAway.getZ() + 0.5);
        companion.setOnGround(true);

        MiningJobBehavior behavior = new MiningJobBehavior();
        behavior.start(companion);
        behavior.tick(companion);

        Path path = companion.getNavigation().getPath();
        helper.assertTrue(path != null, "cargo-full should have triggered a walk toward home even without a chest assigned");
        // Compare only X/Z - pathfinding can snap the endpoint to a different standable Y than the literal target.
        helper.assertValueEqual(
                path.getTarget().getX(), homePos.getX(), "with no chest assigned, the fallback target must be the plain home position"
        );
        helper.assertValueEqual(
                path.getTarget().getZ(), homePos.getZ(), "with no chest assigned, the fallback target must be the plain home position"
        );
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void miningJobStaysDomainReadyToDepositAfterExhaustionUntilCargoIsClear(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        ServerLevel level = helper.getLevel();

        BlockPos chestPos = helper.absolutePos(new BlockPos(2, 2, 0));
        level.setBlockAndUpdate(chestPos, Blocks.CHEST.defaultBlockState());
        companion.setHomePos(chestPos, level.dimension());
        companion.setHomeChestPos(chestPos);

        BlockPos markerPos = helper.absolutePos(new BlockPos(0, 2, 4));
        level.setBlockAndUpdate(markerPos, Blocks.OAK_SIGN.defaultBlockState());
        SignBlockEntity sign = (SignBlockEntity) level.getBlockEntity(markerPos);
        WorkSiteMarkerData.Bookmark exhausted = new WorkSiteMarkerData.Bookmark(2, WorkSiteMarkerData.BranchPhase.TRUNK, 0, 0, 0);
        WorkSiteMarkerData data = new WorkSiteMarkerData(
                WorkJob.MINING,
                new WorkSiteMarkerData.MiningRules(WorkSiteMarkerData.MiningStrategy.STRIP, 1, 1, 2, false, 2, 1, 8),
                Map.of(companion.getUUID(), exhausted)
        );
        sign.setData(ModAttachmentTypes.WORK_SITE_MARKER.get(), data);
        sign.setChanged();
        companion.setWorkSiteMarker(WorkJob.MINING, markerPos, level.dimension());

        companion.getInventory().setItem(0, new ItemStack(Items.RAW_IRON, 1));
        companion.setPos(chestPos.getX() + 0.5, chestPos.getY(), chestPos.getZ() + 0.5);

        MiningJobBehavior behavior = new MiningJobBehavior();
        behavior.start(companion);

        helper.assertTrue(
                behavior.isDomainReady(companion),
                "an exhausted site with real cargo still worth depositing must stay domain-ready so tick() can drive the deposit run"
        );

        behavior.tick(companion);

        helper.assertTrue(companion.getInventory().getItem(0).isEmpty(), "the exhaustion-triggered deposit should have banked the ore");
        Container chest = AssignedStorage.resolveChest(companion).orElseThrow();
        helper.assertValueEqual(chest.getItem(0).getItem(), Items.RAW_IRON, "the chest should have received the deposited ore");

        helper.assertFalse(
                behavior.isDomainReady(companion),
                "once cargo holds nothing but reserved supplies, an exhausted site must stop being domain-ready"
        );
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void miningJobPathsHomeAtNightInsteadOfContinuingToMine(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        ServerLevel level = helper.getLevel();
        level.addFreshEntity(companion);

        BlockPos homePos = helper.absolutePos(new BlockPos(0, 2, 0));
        companion.setHomePos(homePos, level.dimension());

        // Must clear companion.getHomeRadius() (16 by default) or isWithinHomeSafeZone would already
        // consider this position "home," making the night check a no-op instead of exercising it.
        int corridorLength = companion.getHomeRadius() + 4;
        // Explicit corridor rather than relying on ambient terrain at whatever world slot this test lands on.
        for (int z = 0; z <= corridorLength; z++) {
            BlockPos rowPos = homePos.relative(Direction.SOUTH, z);
            level.setBlockAndUpdate(rowPos.below(), Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(rowPos, Blocks.AIR.defaultBlockState());
            level.setBlockAndUpdate(rowPos.above(), Blocks.AIR.defaultBlockState());
        }
        BlockPos farAway = homePos.relative(Direction.SOUTH, corridorLength);
        companion.setPos(farAway.getX() + 0.5, farAway.getY(), farAway.getZ() + 0.5);
        companion.setOnGround(true);

        level.setDayTime(14000L);

        MiningJobBehavior behavior = new MiningJobBehavior();
        helper.assertTrue(
                behavior.isDomainReady(companion), "mining must stay domain-ready at night until the companion is actually back home"
        );

        behavior.tick(companion);

        Path path = companion.getNavigation().getPath();
        helper.assertTrue(path != null, "a path home should have been created once night fell");
        helper.assertValueEqual(path.getTarget().getX(), homePos.getX(), "night travel must head toward home, not continue mining in place");
        helper.assertValueEqual(path.getTarget().getZ(), homePos.getZ(), "night travel must head toward home, not continue mining in place");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void miningJobIsNotDomainReadyAtNightOnceAlreadyHome(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        ServerLevel level = helper.getLevel();

        BlockPos homePos = helper.absolutePos(new BlockPos(0, 2, 0));
        companion.setHomePos(homePos, level.dimension());
        companion.setPos(homePos.getX() + 0.5, homePos.getY(), homePos.getZ() + 0.5);

        level.setDayTime(14000L);

        MiningJobBehavior behavior = new MiningJobBehavior();
        helper.assertFalse(
                behavior.isDomainReady(companion),
                "once already back within the Home safe zone at night, mining should free the goal slot instead of holding onto it pointlessly"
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
                .withMiningRules(new WorkSiteMarkerData.MiningRules(WorkSiteMarkerData.MiningStrategy.STRIP, 1, 1, 32, false, 2, 1, 8));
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
                .withMiningRules(new WorkSiteMarkerData.MiningRules(WorkSiteMarkerData.MiningStrategy.STRIP, 1, 1, 32, false, 2, 1, 8));
        sign.setData(ModAttachmentTypes.WORK_SITE_MARKER.get(), single);
        sign.setChanged();
        companion.setWorkSiteMarker(WorkJob.MINING, markerPos, level.dimension());

        BlockPos origin = markerPos.relative(Direction.SOUTH, 1);
        BlockPos veinBlock1 = origin.above(1);
        BlockPos veinBlock2 = origin.above(2);
        level.setBlockAndUpdate(origin, Blocks.IRON_ORE.defaultBlockState());
        level.setBlockAndUpdate(veinBlock1, Blocks.IRON_ORE.defaultBlockState());
        level.setBlockAndUpdate(veinBlock2, Blocks.IRON_ORE.defaultBlockState());

        BlockPos standingSpot = markerPos.relative(Direction.NORTH, 1);
        companion.setPos(standingSpot.getX() + 0.5, standingSpot.getY(), standingSpot.getZ() + 0.5);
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

        boolean sawVeinEvent = false;
        for (String line : behavior.diagnose(companion)) {
            if (line.contains("VEIN_BREAK")) {
                sawVeinEvent = true;
            }
        }
        helper.assertTrue(sawVeinEvent, "diagnose() should report a vein-follow break outside the tunnel footprint as a VEIN_BREAK event");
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
                .withMiningRules(new WorkSiteMarkerData.MiningRules(WorkSiteMarkerData.MiningStrategy.STRIP, 1, 1, 32, false, 2, 1, 8));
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
    public static void miningJobDoesNotAdvanceBookmarkWhenRowIsEntirelyWithinHomeSafeZone(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        ServerLevel level = helper.getLevel();

        BlockPos markerPos = helper.absolutePos(new BlockPos(0, 2, 0));
        level.setBlockAndUpdate(markerPos, Blocks.OAK_SIGN.defaultBlockState());
        SignBlockEntity sign = (SignBlockEntity) level.getBlockEntity(markerPos);
        WorkSiteMarkerData single = WorkSiteMarkerData.create(WorkJob.MINING, companion.getUUID())
                .withMiningRules(new WorkSiteMarkerData.MiningRules(WorkSiteMarkerData.MiningStrategy.STRIP, 1, 1, 32, false, 2, 1, 8));
        sign.setData(ModAttachmentTypes.WORK_SITE_MARKER.get(), single);
        sign.setChanged();
        companion.setWorkSiteMarker(WorkJob.MINING, markerPos, level.dimension());

        BlockPos origin = markerPos.relative(Direction.SOUTH, 1);
        level.setBlockAndUpdate(origin, Blocks.STONE.defaultBlockState());
        companion.setPos(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
        companion.setHomePos(origin, level.dimension());

        MiningJobBehavior behavior = new MiningJobBehavior();
        behavior.start(companion);
        for (int i = 0; i < 5; i++) {
            behavior.tick(companion);
        }

        helper.assertFalse(level.getBlockState(origin).isAir(), "a cell inside the Home safe zone must never be broken");
        WorkSiteMarkerData updated = sign.getExistingData(ModAttachmentTypes.WORK_SITE_MARKER.get()).orElseThrow();
        helper.assertValueEqual(
                updated.bookmarks().get(companion.getUUID()).advanced(), 0,
                "a row that is entirely inside the Home safe zone must not silently advance the bookmark"
        );
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void miningJobExcavatesNaturallyGeneratedTerracottaOutsideTheSafeZone(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        ServerLevel level = helper.getLevel();

        BlockPos markerPos = helper.absolutePos(new BlockPos(0, 2, 0));
        level.setBlockAndUpdate(markerPos, Blocks.OAK_SIGN.defaultBlockState());
        SignBlockEntity sign = (SignBlockEntity) level.getBlockEntity(markerPos);
        WorkSiteMarkerData single = WorkSiteMarkerData.create(WorkJob.MINING, companion.getUUID())
                .withMiningRules(new WorkSiteMarkerData.MiningRules(WorkSiteMarkerData.MiningStrategy.STRIP, 1, 1, 32, false, 2, 1, 8));
        sign.setData(ModAttachmentTypes.WORK_SITE_MARKER.get(), single);
        sign.setChanged();
        companion.setWorkSiteMarker(WorkJob.MINING, markerPos, level.dimension());

        BlockPos origin = markerPos.relative(Direction.SOUTH, 1);
        level.setBlockAndUpdate(origin, Blocks.TERRACOTTA.defaultBlockState());
        companion.setPos(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);

        MiningJobBehavior behavior = new MiningJobBehavior();
        behavior.start(companion);
        behavior.tick(companion);

        helper.assertTrue(
                level.getBlockState(origin).isAir(),
                "naturally generated terracotta outside the safe zone should be excavated like ordinary filler"
        );
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void miningJobDebugResetClearsJobTimerState(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        ServerLevel level = helper.getLevel();

        BlockPos markerPos = helper.absolutePos(new BlockPos(0, 2, 0));
        level.setBlockAndUpdate(markerPos, Blocks.OAK_SIGN.defaultBlockState());
        SignBlockEntity sign = (SignBlockEntity) level.getBlockEntity(markerPos);
        WorkSiteMarkers.assign(level, sign, markerPos, WorkJob.MINING, companion);

        MiningJobBehavior behavior = new MiningJobBehavior();
        long startTick = level.getGameTime();
        behavior.start(companion);

        List<String> beforeReset = behavior.diagnose(companion);
        helper.assertTrue(
                beforeReset.stream().anyMatch(line -> line.contains("sessionStartTick=" + startTick)),
                "start() should record the current tick as the session start"
        );

        behavior.debugReset(companion);
        List<String> afterReset = behavior.diagnose(companion);
        helper.assertTrue(
                afterReset.stream().anyMatch(line -> line.contains("sessionStartTick=-1") && line.contains("yieldedUntilTick=-1")),
                "debugReset should clear both the session start and the yield window back to their defaults"
        );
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
        // The GameTest server's world clock is shared across every test in the run (and persists across
        // separate runGameTestServer invocations), not reset per test - so a test that simulates night
        // (or the clock simply having drifted there from real time across many prior runs) leaks a "night"
        // reading into every test that runs afterward and calls CompanionTimeOfDay.isNight(level), which
        // MiningJobBehavior.tick() now checks as its very first branch. Force a known daytime value before
        // every test so mining tests stay hermetic; a test that specifically wants night behavior sets its
        // own value afterward.
        helper.getLevel().setDayTime(1000L);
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
