package com.dorosz.dropzone.gametest;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.ai.work.CompanionJobGoal;
import com.dorosz.dropzone.ai.work.ControlLossReason;
import com.dorosz.dropzone.ai.work.WorkJobBehavior;
import com.dorosz.dropzone.ai.work.WorkJobBehaviorRegistry;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionMode;
import com.dorosz.dropzone.entity.ModEntityTypes;
import com.dorosz.dropzone.entity.WorkJob;
import com.dorosz.dropzone.entity.WorkJobSettings;
import com.dorosz.dropzone.homebase.HomePositioning;
import com.dorosz.dropzone.homebase.PendingAssignmentState;
import com.dorosz.dropzone.inventory.CompanionMenu;
import com.dorosz.dropzone.network.CompanionPathDebugPayload;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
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
                WorkJobBehaviorRegistry.register(WorkJob.MINING, null);
                helper.succeed();
            });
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
