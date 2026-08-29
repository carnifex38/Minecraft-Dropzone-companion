package com.dorosz.dropzone.gametest;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.ai.pathfinding.SpiderCompanionNavigation;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionMode;
import com.dorosz.dropzone.entity.ModEntityTypes;
import com.dorosz.dropzone.entity.SpiderCompanionEntity;
import com.dorosz.dropzone.homebase.HomePositioning;
import com.dorosz.dropzone.homebase.PendingAssignmentState;
import com.dorosz.dropzone.inventory.CompanionMenu;
import com.dorosz.dropzone.network.CompanionPathDebugPayload;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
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

    @GameTest(template = "empty")
    public static void spiderCompanionSharesStateAndUsesClimbingNavigation(GameTestHelper helper) {
        SpiderCompanionEntity spider = createSpiderCompanion(helper);
        UUID ownerId = UUID.randomUUID();
        spider.setOwnerUUID(ownerId);
        spider.setMode(CompanionMode.FOLLOW);
        spider.setCustomName(Component.literal("Webster"));
        spider.setTint(0x3366CC);

        helper.assertTrue(spider.getNavigation() instanceof SpiderCompanionNavigation, "spider navigation was not installed");
        helper.assertFalse(spider.usesHumanoidAppearance(), "spider exposed humanoid appearance controls");
        helper.assertFalse(spider.onClimbable(), "fresh spider started in climbing state");
        spider.setClimbing(true);
        helper.assertTrue(spider.onClimbable(), "climbing flag did not drive climbable state");

        CompoundTag tag = spider.saveWithoutId(new CompoundTag());
        SpiderCompanionEntity loaded = createSpiderCompanion(helper);
        loaded.load(tag);
        helper.assertValueEqual(loaded.getOwnerUUID(), ownerId, "spider owner");
        helper.assertValueEqual(loaded.getMode(), CompanionMode.FOLLOW, "spider mode");
        helper.assertValueEqual(loaded.getCustomName().getString(), "Webster", "spider name");
        helper.assertValueEqual(loaded.getTint(), 0x3366CC, "spider tint");
        helper.assertFalse(loaded.isClimbing(), "transient climbing state persisted");

        tag.remove("SpiderTint");
        SpiderCompanionEntity loadedOlderSave = createSpiderCompanion(helper);
        loadedOlderSave.load(tag);
        helper.assertValueEqual(loadedOlderSave.getTint(), SpiderCompanionEntity.DEFAULT_TINT, "missing spider tint default");
        loadedOlderSave.setTint(-1);
        helper.assertValueEqual(loadedOlderSave.getTint(), 0, "negative spider tint clamp");
        loadedOlderSave.setTint(0x1000000);
        helper.assertValueEqual(loadedOlderSave.getTint(), 0xFFFFFF, "oversized spider tint clamp");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    @SuppressWarnings("removal")
    public static void spiderCompanionClimbsTowardElevatedTarget(GameTestHelper helper) {
        for (int x = 0; x <= 4; x++) {
            for (int z = 0; z <= 4; z++) {
                helper.setBlock(x, 0, z, Blocks.STONE);
            }
        }
        for (int y = 1; y <= 4; y++) {
            for (int x = 0; x <= 4; x++) {
                helper.setBlock(x, y, 0, Blocks.STONE);
                helper.setBlock(x, y, 4, Blocks.STONE);
            }
            for (int z = 0; z <= 4; z++) {
                helper.setBlock(0, y, z, Blocks.STONE);
                helper.setBlock(4, y, z, Blocks.STONE);
            }
        }
        helper.setBlock(5, 4, 2, Blocks.STONE);

        SpiderCompanionEntity spider = helper.spawn(
                ModEntityTypes.SPIDER_COMPANION.get(), new Vec3(2.5D, 1.0D, 2.5D)
        );
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        Vec3 ownerPosition = helper.absoluteVec(new Vec3(5.5D, 5.0D, 2.5D));
        owner.moveTo(ownerPosition.x, ownerPosition.y, ownerPosition.z);
        spider.setOwnerUUID(owner.getUUID());
        spider.setMode(CompanionMode.FOLLOW);
        double startingY = spider.getY();
        boolean[] observedWallContact = {false};

        helper.succeedWhen(() -> {
            observedWallContact[0] |= spider.isClimbing();
            helper.assertTrue(observedWallContact[0], "spider never entered climbing state");
            helper.assertTrue(
                    spider.getY() >= startingY + 2.0D,
                    "spider did not ascend the wall: position=" + spider.position()
                            + ", climbing=" + spider.isClimbing()
                            + ", horizontalCollision=" + spider.horizontalCollision
                            + ", movement=" + spider.getDeltaMovement()
            );
        });
    }

    @GameTest(template = "empty", timeoutTicks = 120)
    public static void spiderCompanionDescendsWallWithoutFallDamage(GameTestHelper helper) {
        for (int x = 0; x <= 4; x++) {
            for (int z = 0; z <= 4; z++) {
                helper.setBlock(x, 0, z, Blocks.STONE);
            }
        }
        for (int y = 1; y <= 6; y++) {
            helper.setBlock(2, y, 2, Blocks.STONE);
        }

        SpiderCompanionEntity spider = helper.spawn(
                ModEntityTypes.SPIDER_COMPANION.get(), new Vec3(3.71D, 6.0D, 2.5D)
        );
        spider.setMode(CompanionMode.FOLLOW);
        spider.getNavigation().createPath(helper.absolutePos(new BlockPos(3, 1, 2)), 1);
        spider.setDeltaMovement(0.0D, -0.5D, 0.0D);
        float startingHealth = spider.getHealth();
        boolean[] observedWallGrip = {false};

        helper.succeedWhen(() -> {
            observedWallGrip[0] |= spider.isClimbing();
            helper.assertTrue(
                    observedWallGrip[0],
                    "spider never gripped the wall during descent: position=" + spider.position()
                            + ", onGround=" + spider.onGround()
                            + ", descending="
                            + ((SpiderCompanionNavigation) spider.getNavigation()).isDescendingTowardTarget()
                            + ", movement=" + spider.getDeltaMovement()
            );
            helper.assertTrue(spider.onGround(), "spider did not finish its wall descent: position=" + spider.position());
            helper.assertValueEqual(spider.getHealth(), startingHealth, "wall descent health");
        });
    }

    private static CompanionEntity createCompanion(GameTestHelper helper) {
        CompanionEntity companion = ModEntityTypes.COMPANION.get().create(helper.getLevel());
        helper.assertTrue(companion != null, "companion entity creation failed");
        companion.setUUID(UUID.randomUUID());
        return companion;
    }

    private static SpiderCompanionEntity createSpiderCompanion(GameTestHelper helper) {
        SpiderCompanionEntity companion = ModEntityTypes.SPIDER_COMPANION.get().create(helper.getLevel());
        helper.assertTrue(companion != null, "spider companion entity creation failed");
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
