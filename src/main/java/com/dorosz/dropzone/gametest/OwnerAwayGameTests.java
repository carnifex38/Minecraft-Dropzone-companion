package com.dorosz.dropzone.gametest;

import java.util.Optional;
import java.util.UUID;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.ai.CompanionSitWhenOrderedToGoal;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionMode;
import com.dorosz.dropzone.entity.ModEntityTypes;
import com.dorosz.dropzone.entity.OwnerAbsence;
import com.dorosz.dropzone.homebase.CompanionParty;
import com.mojang.authlib.GameProfile;

import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Dropzone.MODID)
@PrefixGameTestTemplate(false)
public final class OwnerAwayGameTests {
    private OwnerAwayGameTests() {}

    private static final int PLACE_FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    private static final int FLOOR_Y = 1;
    private static final int STAND_Y = 2;
    private static final int FLOOR_SIZE = 11;
    private static final BlockPos STAND = new BlockPos(5, STAND_Y, 5);
    private static final BlockPos SECOND_STAND = new BlockPos(3, STAND_Y, 3);
    private static final BlockPos THIRD_STAND = new BlockPos(3, STAND_Y, 7);
    private static final BlockPos FOURTH_STAND = new BlockPos(7, STAND_Y, 7);
    private static final BlockPos OWNER_STAND = new BlockPos(7, STAND_Y, 5);
    private static final BlockPos MONSTER_STAND = new BlockPos(8, STAND_Y, 3);
    private static final int HOME_BLOCKS_AWAY = 2;
    private static final int BLOCKS_BETWEEN_THE_DEFAULT_HOME_AND_WORK_RADIUS = 20;
    private static final int SMALLEST_WORK_RADIUS = CompanionEntity.MIN_WORK_RADIUS;
    private static final int BLOCKS_IN_THE_AIR = 3;
    private static final int ONE_CHECK = OwnerAbsence.CHECK_INTERVAL_TICKS + 5;
    private static final int TWO_CHECKS = 2 * OwnerAbsence.CHECK_INTERVAL_TICKS + 5;
    private static final int TICKS_TO_SIT_DOWN = 10;
    private static final int TICKS_TO_STAND_UP = 6;
    private static final int TICKS_WATCHED_SITTING = 30;

    private static void layFloor(GameTestHelper helper) {
        for (int x = 0; x < FLOOR_SIZE; x++) {
            for (int z = 0; z < FLOOR_SIZE; z++) {
                helper.getLevel().setBlock(helper.absolutePos(new BlockPos(x, FLOOR_Y, z)), Blocks.STONE.defaultBlockState(), PLACE_FLAGS);
            }
        }
    }

    private static CompanionEntity companionOwnedBy(GameTestHelper helper, UUID ownerId, CompanionMode mode, BlockPos stand) {
        CompanionEntity companion = ModEntityTypes.COMPANION.get().create(helper.getLevel());
        helper.assertTrue(companion != null, "companion entity creation failed");
        BlockPos at = helper.absolutePos(stand);
        companion.setPos(at.getX() + 0.5D, at.getY(), at.getZ() + 0.5D);
        companion.setOwnerUUID(ownerId);
        companion.setTame(true, false);
        helper.getLevel().addFreshEntity(companion);
        companion.setMode(mode);
        return companion;
    }

    private static CompanionEntity followerOfAnAbsentOwner(GameTestHelper helper) {
        return companionOwnedBy(helper, UUID.randomUUID(), CompanionMode.FOLLOW, STAND);
    }

    private static CompanionEntity wandererOfAnAbsentOwner(GameTestHelper helper) {
        return companionOwnedBy(helper, UUID.randomUUID(), CompanionMode.WANDER, STAND);
    }

    private static void giveAHome(GameTestHelper helper, CompanionEntity companion, BlockPos absoluteHome) {
        companion.setHomePos(absoluteHome, helper.getLevel().dimension());
    }

    private static ServerPlayer joinTheServer(GameTestHelper helper, UUID playerId) {
        ServerLevel level = helper.getLevel();
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(playerId, "test-mock-player"), false);
        ServerPlayer player = new ServerPlayer(level.getServer(), level, cookie.gameProfile(), cookie.clientInformation()) {
            @Override
            public boolean isSpectator() {
                return false;
            }

            @Override
            public boolean isCreative() {
                return true;
            }
        };
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        BlockPos at = helper.absolutePos(OWNER_STAND);
        player.setPos(at.getX() + 0.5D, at.getY(), at.getZ() + 0.5D);
        player.setOnGround(true);
        return player;
    }

    private static void leaveTheServer(GameTestHelper helper, ServerPlayer player) {
        helper.getLevel().getServer().getPlayerList().remove(player);
    }

    private static void assertWaitsIn(GameTestHelper helper, CompanionEntity companion, CompanionMode mode, String when) {
        helper.assertTrue(companion.getMode() == mode, when + ": expected mode " + mode + ", got " + companion.getMode());
        helper.assertTrue(companion.followsAgainWhenTheOwnerReturns(), when + ": expected the companion to follow again on the owner's return");
    }

    private static void assertKeeps(GameTestHelper helper, CompanionEntity companion, CompanionMode mode, String when) {
        helper.assertTrue(companion.getMode() == mode, when + ": expected mode " + mode + ", got " + companion.getMode());
        helper.assertTrue(!companion.followsAgainWhenTheOwnerReturns(), when + ": expected no pending return to Follow");
    }

    private static WrappedGoal sitGoalOf(GameTestHelper helper, CompanionEntity companion) {
        Optional<WrappedGoal> sit = companion.goalSelector.getAvailableGoals().stream()
                .filter(wrapped -> wrapped.getGoal() instanceof CompanionSitWhenOrderedToGoal)
                .findFirst();
        helper.assertTrue(sit.isPresent(), "the companion has no sit goal");
        return sit.get();
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aFollowerHoldsItsPositionWhileItsOwnerIsNotOnTheServer(GameTestHelper helper) {
        layFloor(helper);
        CompanionEntity companion = followerOfAnAbsentOwner(helper);
        helper.runAfterDelay(ONE_CHECK, () -> {
            assertWaitsIn(helper, companion, CompanionMode.STAY, "owner away");
            helper.assertTrue(companion.getStayPost().equals(Optional.of(helper.absolutePos(STAND))),
                    "expected the Stay post where the companion stood, got " + companion.getStayPost());
            helper.assertTrue(companion.isOrderedToSit(), "expected the Stay order's sit");
        });
        helper.runAfterDelay(ONE_CHECK + TICKS_TO_SIT_DOWN, () -> {
            helper.assertTrue(companion.isInSittingPose(), "expected the companion to sit at its post");
            companion.discard();
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aFollowerNearItsHomeGoesHomeWhileItsOwnerIsNotOnTheServer(GameTestHelper helper) {
        layFloor(helper);
        CompanionEntity companion = followerOfAnAbsentOwner(helper);
        giveAHome(helper, companion, helper.absolutePos(STAND).east(HOME_BLOCKS_AWAY));
        helper.runAfterDelay(ONE_CHECK, () -> {
            assertWaitsIn(helper, companion, CompanionMode.HOME, "owner away near home");
            helper.assertTrue(!companion.isOrderedToSit(), "a Home companion is not ordered to sit");
            helper.assertTrue(companion.getStayPost().isEmpty(), "a Home companion has no Stay post");
        });
        helper.runAfterDelay(ONE_CHECK + TICKS_TO_STAND_UP, () -> {
            helper.assertTrue(!companion.isInSittingPose(), "expected the companion sent home to be on its feet");
            companion.discard();
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aFollowerBeyondItsHomeRadiusButInsideItsWorkRadiusGoesHome(GameTestHelper helper) {
        layFloor(helper);
        CompanionEntity companion = followerOfAnAbsentOwner(helper);
        helper.assertTrue(companion.getHomeRadius() < BLOCKS_BETWEEN_THE_DEFAULT_HOME_AND_WORK_RADIUS
                        && BLOCKS_BETWEEN_THE_DEFAULT_HOME_AND_WORK_RADIUS < companion.getWorkRadius(),
                "this test needs a distance between the home radius " + companion.getHomeRadius()
                        + " and the work radius " + companion.getWorkRadius());
        giveAHome(helper, companion, helper.absolutePos(STAND).east(BLOCKS_BETWEEN_THE_DEFAULT_HOME_AND_WORK_RADIUS));
        helper.runAfterDelay(ONE_CHECK, () -> {
            assertWaitsIn(helper, companion, CompanionMode.HOME, "owner away between the home and the work radius");
            companion.discard();
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aFollowerExactlyItsWorkRadiusFromHomeGoesHome(GameTestHelper helper) {
        layFloor(helper);
        CompanionEntity companion = followerOfAnAbsentOwner(helper);
        companion.setWorkRadius(SMALLEST_WORK_RADIUS);
        giveAHome(helper, companion, helper.absolutePos(STAND).east(SMALLEST_WORK_RADIUS));
        helper.runAfterDelay(ONE_CHECK, () -> {
            assertWaitsIn(helper, companion, CompanionMode.HOME, "owner away at the edge of the work radius");
            companion.discard();
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aFollowerOneBlockBeyondItsWorkRadiusFromHomeHoldsItsPosition(GameTestHelper helper) {
        layFloor(helper);
        CompanionEntity companion = followerOfAnAbsentOwner(helper);
        companion.setWorkRadius(SMALLEST_WORK_RADIUS);
        giveAHome(helper, companion, helper.absolutePos(STAND).east(SMALLEST_WORK_RADIUS + 1));
        helper.runAfterDelay(ONE_CHECK, () -> {
            assertWaitsIn(helper, companion, CompanionMode.STAY, "owner away beyond the work radius");
            companion.discard();
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void heightCountsTowardsTheDistanceFromHome(GameTestHelper helper) {
        layFloor(helper);
        CompanionEntity companion = followerOfAnAbsentOwner(helper);
        companion.setWorkRadius(SMALLEST_WORK_RADIUS);
        giveAHome(helper, companion, helper.absolutePos(STAND).above(SMALLEST_WORK_RADIUS).east());
        helper.runAfterDelay(ONE_CHECK, () -> {
            assertWaitsIn(helper, companion, CompanionMode.STAY, "owner away, home a work radius up and one block over");
            companion.discard();
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aFollowerWhoseHomeIsInAnotherDimensionHoldsItsPosition(GameTestHelper helper) {
        layFloor(helper);
        CompanionEntity companion = followerOfAnAbsentOwner(helper);
        companion.setHomePos(helper.absolutePos(STAND).east(HOME_BLOCKS_AWAY), Level.NETHER);
        helper.runAfterDelay(ONE_CHECK, () -> {
            assertWaitsIn(helper, companion, CompanionMode.STAY, "owner away, home in the Nether");
            companion.discard();
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aCompanionKeepsFollowingAnOwnerWhoIsOnTheServer(GameTestHelper helper) {
        layFloor(helper);
        ServerPlayer owner = joinTheServer(helper, UUID.randomUUID());
        CompanionEntity companion = companionOwnedBy(helper, owner.getUUID(), CompanionMode.FOLLOW, STAND);
        helper.runAfterDelay(TWO_CHECKS, () -> {
            assertKeeps(helper, companion, CompanionMode.FOLLOW, "owner on the server");
            companion.discard();
            leaveTheServer(helper, owner);
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aCompanionKeepsFollowingAnOwnerWhoIsOnTheServerButNotInItsWorld(GameTestHelper helper) {
        layFloor(helper);
        ServerPlayer owner = joinTheServer(helper, UUID.randomUUID());
        CompanionEntity companion = companionOwnedBy(helper, owner.getUUID(), CompanionMode.FOLLOW, STAND);
        helper.getLevel().removePlayerImmediately(owner, Entity.RemovalReason.CHANGED_DIMENSION);
        helper.runAfterDelay(TWO_CHECKS, () -> {
            helper.assertTrue(companion.getOwner() == null, "expected the owner to be out of the companion's world");
            assertKeeps(helper, companion, CompanionMode.FOLLOW, "owner on the server in another world");
            companion.discard();
            leaveTheServer(helper, owner);
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aCompanionThatHeldItsPositionFollowsAgainWhenTheOwnerJoins(GameTestHelper helper) {
        layFloor(helper);
        CompanionEntity companion = followerOfAnAbsentOwner(helper);
        ServerPlayer[] owner = new ServerPlayer[1];
        helper.runAfterDelay(ONE_CHECK, () -> {
            assertWaitsIn(helper, companion, CompanionMode.STAY, "owner away");
            owner[0] = joinTheServer(helper, companion.getOwnerUUID());
        });
        helper.runAfterDelay(2 * ONE_CHECK, () -> {
            assertKeeps(helper, companion, CompanionMode.FOLLOW, "owner back");
            helper.assertTrue(!companion.isOrderedToSit(), "a follower is not ordered to sit");
            helper.assertTrue(companion.getStayPost().isEmpty(), "a follower has no Stay post");
            companion.discard();
            leaveTheServer(helper, owner[0]);
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aCompanionThatWentHomeFollowsAgainWhenTheOwnerJoins(GameTestHelper helper) {
        layFloor(helper);
        CompanionEntity companion = followerOfAnAbsentOwner(helper);
        giveAHome(helper, companion, helper.absolutePos(STAND).east(HOME_BLOCKS_AWAY));
        ServerPlayer[] owner = new ServerPlayer[1];
        helper.runAfterDelay(ONE_CHECK, () -> {
            assertWaitsIn(helper, companion, CompanionMode.HOME, "owner away near home");
            owner[0] = joinTheServer(helper, companion.getOwnerUUID());
        });
        helper.runAfterDelay(2 * ONE_CHECK, () -> {
            assertKeeps(helper, companion, CompanionMode.FOLLOW, "owner back");
            companion.discard();
            leaveTheServer(helper, owner[0]);
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aCompanionHoldsItsPositionWhenItsOwnerLogsOutAndFollowsAgainWhenTheyLogBackIn(GameTestHelper helper) {
        layFloor(helper);
        ServerPlayer owner = joinTheServer(helper, UUID.randomUUID());
        UUID ownerId = owner.getUUID();
        CompanionEntity companion = companionOwnedBy(helper, ownerId, CompanionMode.FOLLOW, STAND);
        ServerPlayer[] ownerBack = new ServerPlayer[1];
        helper.runAfterDelay(ONE_CHECK, () -> {
            assertKeeps(helper, companion, CompanionMode.FOLLOW, "owner on the server");
            leaveTheServer(helper, owner);
        });
        helper.runAfterDelay(2 * ONE_CHECK, () -> {
            assertWaitsIn(helper, companion, CompanionMode.STAY, "owner logged out");
            ownerBack[0] = joinTheServer(helper, ownerId);
        });
        helper.runAfterDelay(3 * ONE_CHECK, () -> {
            assertKeeps(helper, companion, CompanionMode.FOLLOW, "owner logged back in");
            companion.discard();
            leaveTheServer(helper, ownerBack[0]);
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aCompanionPutOnStayWanderOrHomeIsLeftAloneWhileItsOwnerIsAwayAndBack(GameTestHelper helper) {
        layFloor(helper);
        UUID ownerId = UUID.randomUUID();
        CompanionEntity staying = companionOwnedBy(helper, ownerId, CompanionMode.STAY, SECOND_STAND);
        CompanionEntity wandering = companionOwnedBy(helper, ownerId, CompanionMode.WANDER, THIRD_STAND);
        CompanionEntity atHome = companionOwnedBy(helper, ownerId, CompanionMode.HOME, FOURTH_STAND);
        giveAHome(helper, atHome, helper.absolutePos(FOURTH_STAND));
        ServerPlayer[] owner = new ServerPlayer[1];
        helper.runAfterDelay(TWO_CHECKS, () -> {
            assertKeeps(helper, staying, CompanionMode.STAY, "owner away");
            assertKeeps(helper, wandering, CompanionMode.WANDER, "owner away");
            assertKeeps(helper, atHome, CompanionMode.HOME, "owner away");
            owner[0] = joinTheServer(helper, ownerId);
        });
        helper.runAfterDelay(TWO_CHECKS + ONE_CHECK, () -> {
            assertKeeps(helper, staying, CompanionMode.STAY, "owner back");
            assertKeeps(helper, wandering, CompanionMode.WANDER, "owner back");
            assertKeeps(helper, atHome, CompanionMode.HOME, "owner back");
            staying.discard();
            wandering.discard();
            atHome.discard();
            leaveTheServer(helper, owner[0]);
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void anOrderGivenWhileWaitingIsNotUndoneWhenTheOwnerReturns(GameTestHelper helper) {
        layFloor(helper);
        CompanionEntity companion = followerOfAnAbsentOwner(helper);
        ServerPlayer[] owner = new ServerPlayer[1];
        helper.runAfterDelay(ONE_CHECK, () -> {
            assertWaitsIn(helper, companion, CompanionMode.STAY, "owner away");
            companion.setMode(CompanionMode.WANDER);
            assertKeeps(helper, companion, CompanionMode.WANDER, "ordered to wander while waiting");
            owner[0] = joinTheServer(helper, companion.getOwnerUUID());
        });
        helper.runAfterDelay(2 * ONE_CHECK, () -> {
            assertKeeps(helper, companion, CompanionMode.WANDER, "owner back after the order");
            companion.discard();
            leaveTheServer(helper, owner[0]);
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void threeWaitingCompanionsAllFollowAgainWhenTheOwnerReturns(GameTestHelper helper) {
        layFloor(helper);
        UUID ownerId = UUID.randomUUID();
        CompanionEntity first = companionOwnedBy(helper, ownerId, CompanionMode.FOLLOW, SECOND_STAND);
        CompanionEntity second = companionOwnedBy(helper, ownerId, CompanionMode.FOLLOW, THIRD_STAND);
        CompanionEntity third = companionOwnedBy(helper, ownerId, CompanionMode.FOLLOW, FOURTH_STAND);
        ServerPlayer[] owner = new ServerPlayer[1];
        helper.runAfterDelay(ONE_CHECK, () -> {
            assertWaitsIn(helper, first, CompanionMode.STAY, "owner away");
            assertWaitsIn(helper, second, CompanionMode.STAY, "owner away");
            assertWaitsIn(helper, third, CompanionMode.STAY, "owner away");
            owner[0] = joinTheServer(helper, ownerId);
        });
        helper.runAfterDelay(2 * ONE_CHECK, () -> {
            helper.assertTrue(CompanionParty.MAX_FOLLOWERS == 3, "this test fills the party with three followers");
            assertKeeps(helper, first, CompanionMode.FOLLOW, "owner back");
            assertKeeps(helper, second, CompanionMode.FOLLOW, "owner back");
            assertKeeps(helper, third, CompanionMode.FOLLOW, "owner back");
            first.discard();
            second.discard();
            third.discard();
            leaveTheServer(helper, owner[0]);
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aWaitingCompanionKeepsItsModeWhenTheReturningOwnersPartyIsAlreadyFull(GameTestHelper helper) {
        layFloor(helper);
        CompanionEntity waiting = followerOfAnAbsentOwner(helper);
        UUID ownerId = waiting.getOwnerUUID();
        ServerPlayer[] owner = new ServerPlayer[1];
        CompanionEntity[] party = new CompanionEntity[CompanionParty.MAX_FOLLOWERS];
        helper.runAfterDelay(ONE_CHECK, () -> {
            assertWaitsIn(helper, waiting, CompanionMode.STAY, "owner away");
            owner[0] = joinTheServer(helper, ownerId);
            party[0] = companionOwnedBy(helper, ownerId, CompanionMode.FOLLOW, SECOND_STAND);
            party[1] = companionOwnedBy(helper, ownerId, CompanionMode.FOLLOW, THIRD_STAND);
            party[2] = companionOwnedBy(helper, ownerId, CompanionMode.FOLLOW, FOURTH_STAND);
        });
        helper.runAfterDelay(ONE_CHECK + TWO_CHECKS, () -> {
            assertKeeps(helper, waiting, CompanionMode.STAY, "owner back with a full party");
            for (CompanionEntity follower : party) {
                assertKeeps(helper, follower, CompanionMode.FOLLOW, "party member");
                follower.discard();
            }
            waiting.discard();
            leaveTheServer(helper, owner[0]);
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void waitingForTheOwnerSurvivesASaveAndLoad(GameTestHelper helper) {
        layFloor(helper);
        CompanionEntity waiting = followerOfAnAbsentOwner(helper);
        CompanionEntity ordered = companionOwnedBy(helper, UUID.randomUUID(), CompanionMode.STAY, SECOND_STAND);
        helper.runAfterDelay(ONE_CHECK, () -> {
            assertWaitsIn(helper, waiting, CompanionMode.STAY, "owner away");
            CompanionEntity waitingCopy = ModEntityTypes.COMPANION.get().create(helper.getLevel());
            waitingCopy.load(waiting.saveWithoutId(new CompoundTag()));
            assertWaitsIn(helper, waitingCopy, CompanionMode.STAY, "loaded copy of a waiting companion");
            helper.assertTrue(waitingCopy.getStayPost().equals(waiting.getStayPost()),
                    "expected the loaded copy to keep the post " + waiting.getStayPost() + ", got " + waitingCopy.getStayPost());
            CompanionEntity orderedCopy = ModEntityTypes.COMPANION.get().create(helper.getLevel());
            orderedCopy.load(ordered.saveWithoutId(new CompoundTag()));
            assertKeeps(helper, orderedCopy, CompanionMode.STAY, "loaded copy of a companion ordered to stay");
            waiting.discard();
            ordered.discard();
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aFollowerInTheAirKeepsFollowingUntilItLandsAndThenHoldsWhereItLanded(GameTestHelper helper) {
        layFloor(helper);
        CompanionEntity companion = companionOwnedBy(helper, UUID.randomUUID(), CompanionMode.FOLLOW, STAND.above(BLOCKS_IN_THE_AIR));
        companion.setNoGravity(true);
        helper.runAfterDelay(TWO_CHECKS, () -> {
            helper.assertTrue(!companion.onGround(), "expected the companion to hang in the air");
            assertKeeps(helper, companion, CompanionMode.FOLLOW, "owner away, companion in the air");
            companion.setNoGravity(false);
        });
        helper.runAfterDelay(TWO_CHECKS + TWO_CHECKS, () -> {
            assertWaitsIn(helper, companion, CompanionMode.STAY, "owner away, companion landed");
            helper.assertTrue(companion.getStayPost().equals(Optional.of(helper.absolutePos(STAND))),
                    "expected the Stay post where the companion landed, got " + companion.getStayPost());
            companion.discard();
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aCompanionWaitingWithoutAnOrderSitsWithoutRestarting(GameTestHelper helper) {
        layFloor(helper);
        CompanionEntity companion = wandererOfAnAbsentOwner(helper);
        for (int tick = TICKS_TO_SIT_DOWN; tick < TICKS_TO_SIT_DOWN + TICKS_WATCHED_SITTING; tick++) {
            int watchedTick = tick;
            helper.runAfterDelay(watchedTick, () -> {
                WrappedGoal sit = sitGoalOf(helper, companion);
                helper.assertTrue(companion.isInSittingPose(), "tick " + watchedTick + ": expected the companion to sit and wait");
                helper.assertTrue(sit.isRunning(), "tick " + watchedTick + ": expected the sit to be running");
                helper.assertTrue(sit.getGoal().canContinueToUse(), "tick " + watchedTick + ": the sit is about to be stopped and restarted");
            });
        }
        helper.runAfterDelay(TICKS_TO_SIT_DOWN + TICKS_WATCHED_SITTING, () -> {
            assertKeeps(helper, companion, CompanionMode.WANDER, "owner away");
            companion.discard();
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aCompanionSittingToWaitStandsUpWhenItsOwnerIsBackInItsWorld(GameTestHelper helper) {
        layFloor(helper);
        CompanionEntity companion = wandererOfAnAbsentOwner(helper);
        ServerPlayer[] owner = new ServerPlayer[1];
        helper.runAfterDelay(TICKS_TO_SIT_DOWN, () -> {
            helper.assertTrue(companion.isInSittingPose(), "expected the companion to sit and wait first");
            owner[0] = joinTheServer(helper, companion.getOwnerUUID());
        });
        helper.runAfterDelay(TICKS_TO_SIT_DOWN + TICKS_TO_STAND_UP, () -> {
            helper.assertTrue(!companion.isInSittingPose(), "expected the companion to stand up for its owner");
            companion.discard();
            leaveTheServer(helper, owner[0]);
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aCompanionSittingToWaitStandsUpToFight(GameTestHelper helper) {
        layFloor(helper);
        CompanionEntity companion = wandererOfAnAbsentOwner(helper);
        Zombie[] monster = new Zombie[1];
        helper.runAfterDelay(TICKS_TO_SIT_DOWN, () -> {
            helper.assertTrue(companion.isInSittingPose(), "expected the companion to sit and wait first");
            monster[0] = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, MONSTER_STAND);
            monster[0].setPersistenceRequired();
            companion.setTarget(monster[0]);
        });
        helper.runAfterDelay(TICKS_TO_SIT_DOWN + TICKS_TO_STAND_UP, () -> {
            helper.assertTrue(!companion.isInSittingPose(), "expected the companion to stand up to fight");
            monster[0].discard();
            companion.discard();
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aCompanionSittingToWaitStandsUpWhenSentHome(GameTestHelper helper) {
        layFloor(helper);
        CompanionEntity companion = wandererOfAnAbsentOwner(helper);
        helper.runAfterDelay(TICKS_TO_SIT_DOWN, () -> {
            helper.assertTrue(companion.isInSittingPose(), "expected the companion to sit and wait first");
            giveAHome(helper, companion, helper.absolutePos(STAND).east(HOME_BLOCKS_AWAY));
            companion.setMode(CompanionMode.HOME);
        });
        helper.runAfterDelay(TICKS_TO_SIT_DOWN + TICKS_TO_STAND_UP, () -> {
            helper.assertTrue(!companion.isInSittingPose(), "expected a Home companion to be on its feet");
            companion.discard();
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aCompanionSittingToWaitStandsUpWhenItIsNoLongerTamed(GameTestHelper helper) {
        layFloor(helper);
        CompanionEntity companion = wandererOfAnAbsentOwner(helper);
        helper.runAfterDelay(TICKS_TO_SIT_DOWN, () -> {
            helper.assertTrue(companion.isInSittingPose(), "expected the companion to sit and wait first");
            companion.setTame(false, false);
        });
        helper.runAfterDelay(TICKS_TO_SIT_DOWN + TICKS_TO_STAND_UP, () -> {
            helper.assertTrue(!companion.isInSittingPose(), "expected an untamed companion to be on its feet");
            companion.discard();
            helper.succeed();
        });
    }
}
