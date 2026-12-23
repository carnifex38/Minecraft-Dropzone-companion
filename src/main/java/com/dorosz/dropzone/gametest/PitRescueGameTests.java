package com.dorosz.dropzone.gametest;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.ai.rescue.CompanionPitRescueGoal;
import com.dorosz.dropzone.ai.rescue.PocketExplorer;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionMode;
import com.dorosz.dropzone.entity.ModEntityTypes;
import com.mojang.authlib.GameProfile;

import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Dropzone.MODID)
@PrefixGameTestTemplate(false)
public final class PitRescueGameTests {
    private PitRescueGameTests() {}

    private static final BlockState STONE = Blocks.STONE.defaultBlockState();
    private static final BlockState AIR = Blocks.AIR.defaultBlockState();
    private static final int PLATFORM_SIZE = 30;
    private static final int PIT_MIN = 14;
    private static final int PIT_MAX = 16;
    private static final int PIT_FLOOR_FEET_Y = 1;
    private static final int HOME_X = 5;
    private static final int HOME_Z = 5;
    private static final BlockState DEEPSLATE = Blocks.DEEPSLATE.defaultBlockState();
    private static final String BROUGHT_TO_THE_OWNER = "dropzone.message.pit_rescue_to_owner";
    private static final String SENT_HOME = "dropzone.message.pit_rescue_home";
    private static final Vec3 A_CORNER_OF_THE_PIT_FLOOR = new Vec3(PIT_MIN + 0.5D, PIT_FLOOR_FEET_Y, PIT_MIN + 0.5D);
    private static final int OWNER_ON_THE_SURFACE_X = 21;
    private static final int OWNER_ON_THE_SURFACE_Z = 15;
    private static final int STAIR_X = 16;
    private static final int STAIR_Z = 15;
    private static final double LOW_HALF_OF_THE_STAIR_X = STAIR_X + 0.25D;
    private static final double STAIR_LOW_HALF_HEIGHT = 0.5D;
    private static final int TRAPDOOR_BLOCKS_ABOVE_THE_PIT_FLOOR = 2;
    private static final double CLOSED_TRAPDOOR_HEIGHT = 3.0D / 16.0D;
    private static final double HEIGHT_OF_A_JUMP = 1.2D;
    private static final int WALLED_OFF_SHAFT_X = PIT_MAX + 3;
    private static final int WALLED_OFF_SHAFT_Z = PIT_MIN;
    private static final int SIDE_PASSAGE_Z = PIT_MAX;
    private static final int CELLS_OF_THE_PIT_AND_ITS_SIDE_PASSAGE = 12;
    private static final int TICKS_AFTER_WHICH_AN_UNAIDED_RESCUE_HAS_HAPPENED = 760;
    private static final int TICKS_BEFORE_ANY_RESCUE_IS_DUE = 500;
    private static final int TICK_THE_OWNER_LEAVES_THE_PIT = 300;
    private static final int TICKS_FOR_THE_RESCUE_TO_NOTICE_THE_OWNER = 60;
    private static final int TICKS_WATCHED_AFTER_THE_OWNER_ARRIVED = 200;
    private static final int LATEST_TICK_FOR_THE_FIRST_DUG_BLOCK = 500;

    private static final class RecordingOwner extends ServerPlayer {
        private final List<String> receivedMessageKeys = new ArrayList<>();

        private RecordingOwner(ServerLevel level, CommonListenerCookie cookie) {
            super(level.getServer(), level, cookie.gameProfile(), cookie.clientInformation());
        }

        @Override
        public boolean isSpectator() {
            return false;
        }

        @Override
        public boolean isCreative() {
            return true;
        }

        @Override
        public void sendSystemMessage(Component message, boolean bypassHiddenChat) {
            if (message.getContents() instanceof TranslatableContents translatable) {
                this.receivedMessageKeys.add(translatable.getKey());
            }
            super.sendSystemMessage(message, bypassHiddenChat);
        }

        private boolean received(String messageKey) {
            return this.receivedMessageKeys.contains(messageKey);
        }

        private boolean wasToldOfARescue() {
            return this.received(BROUGHT_TO_THE_OWNER) || this.received(SENT_HOME);
        }

        private void standAt(GameTestHelper helper, Vec3 relativeSpot) {
            Vec3 spot = helper.absoluteVec(relativeSpot);
            this.setPos(spot.x, spot.y, spot.z);
            this.setOnGround(true);
        }
    }

    private static BlockPos abs(GameTestHelper helper, int x, int y, int z) {
        return helper.absolutePos(new BlockPos(x, y, z));
    }

    private static void fill(GameTestHelper helper, int x0, int y0, int z0, int x1, int y1, int z1, BlockState state) {
        ServerLevel level = helper.getLevel();
        for (int x = x0; x <= x1; x++) {
            for (int y = y0; y <= y1; y++) {
                for (int z = z0; z <= z1; z++) {
                    level.setBlock(abs(helper, x, y, z), state, Block.UPDATE_CLIENTS);
                }
            }
        }
    }

    private static int surfaceFeetY(int rise) {
        return PIT_FLOOR_FEET_Y + rise;
    }

    private static void buildPlatformWithAPit(GameTestHelper helper, int rise) {
        buildPlatformWithAPit(helper, rise, STONE);
    }

    private static void buildPlatformWithAPit(GameTestHelper helper, int rise, BlockState ground) {
        int topBlockY = surfaceFeetY(rise) - 1;
        fill(helper, 0, 0, 0, PLATFORM_SIZE, topBlockY, PLATFORM_SIZE, ground);
        fill(helper, PIT_MIN, PIT_FLOOR_FEET_Y, PIT_MIN, PIT_MAX, topBlockY, PIT_MAX, AIR);
    }

    private static void buildFlatPlatform(GameTestHelper helper) {
        fill(helper, 0, 0, 0, PLATFORM_SIZE, 0, PLATFORM_SIZE, STONE);
    }

    private static int solidBlocksOnPlatform(GameTestHelper helper, int topBlockY) {
        int solid = 0;
        for (int x = 0; x <= PLATFORM_SIZE; x++) {
            for (int y = 0; y <= topBlockY; y++) {
                for (int z = 0; z <= PLATFORM_SIZE; z++) {
                    if (!helper.getLevel().getBlockState(abs(helper, x, y, z)).isAir()) {
                        solid++;
                    }
                }
            }
        }
        return solid;
    }

    private static CompanionEntity companionAt(GameTestHelper helper, int x, int y, int z, BlockPos home, CompanionMode mode, boolean withPickaxe) {
        ItemStack carried = withPickaxe ? new ItemStack(Items.DIAMOND_PICKAXE) : ItemStack.EMPTY;
        return companionOwnedBy(helper, UUID.randomUUID(), x, y, z, home, mode, carried);
    }

    private static CompanionEntity companionOwnedBy(GameTestHelper helper, UUID ownerId, int x, int y, int z, BlockPos home, CompanionMode mode, ItemStack carried) {
        ServerLevel level = helper.getLevel();
        CompanionEntity companion = ModEntityTypes.COMPANION.get().create(level);
        companion.setUUID(UUID.randomUUID());
        companion.setTame(true, false);
        companion.setOwnerUUID(ownerId);
        companion.setHomePos(home, level.dimension());
        companion.setHomeRadius(16);
        companion.setMode(mode);
        if (!carried.isEmpty()) {
            companion.getInventory().setItem(0, carried);
        }
        BlockPos spot = abs(helper, x, y, z);
        companion.setPos(spot.getX() + 0.5D, spot.getY(), spot.getZ() + 0.5D);
        level.addFreshEntity(companion);
        companion.setOnGround(true);
        return companion;
    }

    private static CompanionEntity companionInThePit(GameTestHelper helper, BlockPos home, CompanionMode mode, boolean withPickaxe) {
        return companionAt(helper, 15, PIT_FLOOR_FEET_Y, 15, home, mode, withPickaxe);
    }

    private static boolean isNear(CompanionEntity companion, BlockPos spot, double blocks) {
        return companion.position().distanceTo(spot.getCenter()) <= blocks;
    }

    private static RecordingOwner ownerJoiningAt(GameTestHelper helper, Vec3 relativeSpot) {
        ServerLevel level = helper.getLevel();
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "pit-rescue-owner"), false);
        RecordingOwner owner = new RecordingOwner(level, cookie);
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, owner, cookie);
        owner.standAt(helper, relativeSpot);
        return owner;
    }

    private static Vec3 onTheSurfaceOutOfReach(int rise) {
        return new Vec3(OWNER_ON_THE_SURFACE_X + 0.5D, surfaceFeetY(rise), OWNER_ON_THE_SURFACE_Z + 0.5D);
    }

    private static CompanionEntity companionInThePitOwnedBy(GameTestHelper helper, RecordingOwner owner, int rise, CompanionMode mode, ItemStack carried) {
        BlockPos home = abs(helper, HOME_X, surfaceFeetY(rise), HOME_Z);
        CompanionEntity companion = companionOwnedBy(helper, owner.getUUID(), 15, PIT_FLOOR_FEET_Y, 15, home, mode, carried);
        helper.testInfo.addListener(new GameTestListener() {
            @Override
            public void testStructureLoaded(GameTestInfo testInfo) {}

            @Override
            public void testPassed(GameTestInfo test, GameTestRunner runner) {
                this.leave();
            }

            @Override
            public void testFailed(GameTestInfo test, GameTestRunner runner) {
                this.leave();
            }

            @Override
            public void testAddedForRerun(GameTestInfo oldTest, GameTestInfo newTest, GameTestRunner runner) {}

            private void leave() {
                companion.discard();
                helper.getLevel().getServer().getPlayerList().remove(owner);
            }
        });
        return companion;
    }

    private static void assertFollowsItsOwner(GameTestHelper helper, CompanionEntity companion, RecordingOwner owner, String when) {
        helper.assertTrue(companion.tickCount > 0, when + ": the companion is not being ticked, so the test cannot show anything");
        helper.assertTrue(companion.getMode() == CompanionMode.FOLLOW, when + ": expected the companion to be following, its mode is " + companion.getMode());
        helper.assertTrue(companion.getOwner() == owner, when + ": the companion does not see the test owner as its owner");
    }

    private static void assertNoRescue(GameTestHelper helper, RecordingOwner owner, String when) {
        helper.assertTrue(!owner.wasToldOfARescue(), when + ": the owner was told of a rescue, messages received: " + owner.receivedMessageKeys);
    }

    private static boolean isRescuing(GameTestHelper helper, CompanionEntity companion) {
        List<WrappedGoal> rescue = companion.goalSelector.getAvailableGoals().stream()
                .filter(wrapped -> wrapped.getGoal() instanceof CompanionPitRescueGoal)
                .toList();
        helper.assertTrue(rescue.size() == 1, "expected one pit rescue goal, found " + rescue.size());
        return rescue.get(0).isRunning();
    }

    @GameTest(template = "empty", batch = "pitRescueDig", timeoutTicks = 1200)
    public static void aCompanionTrappedInAThreeBlockPitDigsHerselfOutAndStandsOnTheSurface(GameTestHelper helper) {
        int rise = 3;
        buildPlatformWithAPit(helper, rise);
        int solidBefore = solidBlocksOnPlatform(helper, surfaceFeetY(rise));
        BlockPos homeInThePit = abs(helper, 15, PIT_FLOOR_FEET_Y, 15);
        CompanionEntity companion = companionInThePit(helper, homeInThePit, CompanionMode.HOME, true);
        int surfaceY = abs(helper, 0, surfaceFeetY(rise), 0).getY();
        helper.runAtTickTime(10, () -> helper.assertTrue(companion.tickCount > 0, "the companion is not being ticked, so the test cannot show anything"));
        helper.succeedWhen(() -> {
            helper.assertTrue(companion.getY() >= surfaceY - 0.01D, "she is still in the pit at y=" + companion.getY() + ", the surface is at y=" + surfaceY);
            int removed = solidBefore - solidBlocksOnPlatform(helper, surfaceFeetY(rise));
            helper.assertTrue(removed >= 2, "she left the pit without digging, " + removed + " blocks were removed");
            helper.assertTrue(removed <= 10, "she dug " + removed + " blocks, more than one route needs");
        });
    }

    @GameTest(template = "empty", batch = "pitRescueTooDeep", timeoutTicks = 1200)
    public static void aCompanionInAPitTooDeepToDigOutIsSentHomeAfterThirtySeconds(GameTestHelper helper) {
        int rise = 14;
        buildPlatformWithAPit(helper, rise);
        int solidBefore = solidBlocksOnPlatform(helper, surfaceFeetY(rise));
        BlockPos home = abs(helper, HOME_X, surfaceFeetY(rise), HOME_Z);
        CompanionEntity companion = companionInThePit(helper, home, CompanionMode.HOME, true);
        helper.runAtTickTime(10, () -> helper.assertTrue(companion.tickCount > 0, "the companion is not being ticked, so the test cannot show anything"));
        helper.runAtTickTime(500, () -> helper.assertTrue(!isNear(companion, home, 6.0D), "she was sent home before the thirty seconds were up"));
        helper.succeedWhen(() -> {
            helper.assertTrue(isNear(companion, home, 4.0D), "she is at " + companion.position() + ", not at home yet");
            helper.assertTrue(solidBefore == solidBlocksOnPlatform(helper, surfaceFeetY(rise)), "she dug although no route out was within reach");
        });
    }

    @GameTest(template = "empty", batch = "pitRescueNoPickaxe", timeoutTicks = 1200)
    public static void aTrappedCompanionWithoutAPickaxeIsSentHomeAfterThirtySeconds(GameTestHelper helper) {
        int rise = 3;
        buildPlatformWithAPit(helper, rise);
        BlockPos home = abs(helper, HOME_X, surfaceFeetY(rise), HOME_Z);
        CompanionEntity companion = companionInThePit(helper, home, CompanionMode.HOME, false);
        helper.runAtTickTime(10, () -> helper.assertTrue(companion.tickCount > 0, "the companion is not being ticked, so the test cannot show anything"));
        helper.runAtTickTime(500, () -> helper.assertTrue(!isNear(companion, home, 6.0D), "she was sent home before the thirty seconds were up"));
        helper.succeedWhen(() -> helper.assertTrue(isNear(companion, home, 4.0D), "she is at " + companion.position() + ", not at home yet"));
    }

    @GameTest(template = "empty", batch = "pitRescueOpenGround", timeoutTicks = 900)
    public static void aCompanionOnOpenGroundNeverDigsAndStaysWhereHerHomeIs(GameTestHelper helper) {
        buildFlatPlatform(helper);
        int solidBefore = solidBlocksOnPlatform(helper, 0);
        BlockPos home = abs(helper, 15, 1, 15);
        CompanionEntity companion = companionAt(helper, 15, 1, 15, home, CompanionMode.HOME, true);
        helper.runAtTickTime(10, () -> helper.assertTrue(companion.tickCount > 0, "the companion is not being ticked, so the test cannot show anything"));
        helper.runAfterDelay(800, () -> {
            helper.assertTrue(isNear(companion, home, 17.0D), "she was moved to " + companion.position());
            helper.assertTrue(solidBefore == solidBlocksOnPlatform(helper, 0), "she dug on open ground");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", batch = "pitRescueClassification", timeoutTicks = 100)
    public static void aPitIsConfinementOnlyWhenItIsTooDeepToStepOutOf(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        buildPlatformWithAPit(helper, 2);
        PocketExplorer.Result twoBlockPit = PocketExplorer.explore(level, abs(helper, 15, PIT_FLOOR_FEET_Y, 15), Set.of(), cell -> false);
        helper.assertTrue(!twoBlockPit.escaped(), "a pit two blocks deep cannot be stepped out of, yet she was judged free");
        helper.assertTrue(twoBlockPit.cells().size() == 9, "the pit's floor is nine cells, the explorer found " + twoBlockPit.cells().size());
        fill(helper, 0, 0, 0, PLATFORM_SIZE, 4, PLATFORM_SIZE, AIR);
        buildPlatformWithAPit(helper, 1);
        helper.assertTrue(PocketExplorer.explore(level, abs(helper, 15, PIT_FLOOR_FEET_Y, 15), Set.of(), cell -> false).escaped(),
                "a pit one block deep can be stepped out of, yet she was judged confined");
        fill(helper, 0, 0, 0, PLATFORM_SIZE, 4, PLATFORM_SIZE, AIR);
        buildFlatPlatform(helper);
        helper.assertTrue(PocketExplorer.explore(level, abs(helper, 15, 1, 15), Set.of(), cell -> false).escaped(), "open ground was judged a pocket");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "pitRescueStay", timeoutTicks = 900)
    public static void aCompanionOrderedToStayInAPitIsLeftAlone(GameTestHelper helper) {
        int rise = 3;
        buildPlatformWithAPit(helper, rise);
        int solidBefore = solidBlocksOnPlatform(helper, surfaceFeetY(rise));
        BlockPos home = abs(helper, HOME_X, surfaceFeetY(rise), HOME_Z);
        CompanionEntity companion = companionInThePit(helper, home, CompanionMode.STAY, true);
        helper.runAtTickTime(10, () -> helper.assertTrue(companion.tickCount > 0, "the companion is not being ticked, so the test cannot show anything"));
        helper.runAfterDelay(800, () -> {
            helper.assertTrue(companion.getY() < abs(helper, 0, 2, 0).getY(), "she left the pit: " + companion.position());
            helper.assertTrue(solidBefore == solidBlocksOnPlatform(helper, surfaceFeetY(rise)), "she dug while ordered to stay");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", batch = "pitRescueLadder", timeoutTicks = 900)
    public static void aPitWithALadderUpItsWallIsNotATrap(GameTestHelper helper) {
        int rise = 3;
        buildPlatformWithAPit(helper, rise);
        for (int y = PIT_FLOOR_FEET_Y; y < surfaceFeetY(rise); y++) {
            helper.getLevel().setBlock(abs(helper, PIT_MIN, y, 15), Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.EAST), Block.UPDATE_CLIENTS);
        }
        int solidBefore = solidBlocksOnPlatform(helper, surfaceFeetY(rise));
        BlockPos home = abs(helper, HOME_X, surfaceFeetY(rise), HOME_Z);
        CompanionEntity companion = companionInThePit(helper, home, CompanionMode.HOME, true);
        helper.runAtTickTime(10, () -> helper.assertTrue(companion.tickCount > 0, "the companion is not being ticked, so the test cannot show anything"));
        helper.runAfterDelay(800, () -> {
            int removed = solidBefore - solidBlocksOnPlatform(helper, surfaceFeetY(rise));
            helper.assertTrue(removed <= 0, "she dug " + removed + " blocks although the ladder is a way out");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", batch = "pitRescueSecondTrap", timeoutTicks = 2400)
    public static void aCompanionTrappedAgainAfterBeingSentHomeStillDigsHerselfOut(GameTestHelper helper) {
        int rise = 3;
        buildPlatformWithAPit(helper, rise);
        int solidBefore = solidBlocksOnPlatform(helper, surfaceFeetY(rise));
        BlockPos home = abs(helper, HOME_X, surfaceFeetY(rise), HOME_Z);
        BlockPos pitFloor = abs(helper, 15, PIT_FLOOR_FEET_Y, 15);
        int surfaceY = abs(helper, 0, surfaceFeetY(rise), 0).getY();
        CompanionEntity companion = companionInThePit(helper, home, CompanionMode.HOME, false);
        helper.runAtTickTime(10, () -> helper.assertTrue(companion.tickCount > 0, "the companion is not being ticked, so the test cannot show anything"));
        helper.runAtTickTime(900, () -> {
            helper.assertTrue(isNear(companion, home, 4.0D), "the first trapping did not send her home, she is at " + companion.position());
            companion.getInventory().setItem(0, new ItemStack(Items.DIAMOND_PICKAXE));
            companion.teleportTo(pitFloor.getX() + 0.5D, pitFloor.getY(), pitFloor.getZ() + 0.5D);
        });
        helper.succeedWhen(() -> {
            int removed = solidBefore - solidBlocksOnPlatform(helper, surfaceFeetY(rise));
            helper.assertTrue(removed >= 2, "she has not dug since she was put back in the pit, " + removed + " blocks were removed, she is at " + companion.position());
            helper.assertTrue(companion.getY() >= surfaceY - 0.01D, "she is still in the pit at y=" + companion.getY() + ", the surface is at y=" + surfaceY);
        });
    }

    @GameTest(template = "empty", batch = "pitRescueOwnerBeside", timeoutTicks = 900)
    public static void aFollowerInAPitBesideItsOwnerIsNotTreatedAsTrapped(GameTestHelper helper) {
        int rise = 3;
        buildPlatformWithAPit(helper, rise);
        int surfaceY = abs(helper, 0, surfaceFeetY(rise), 0).getY();
        RecordingOwner owner = ownerJoiningAt(helper, A_CORNER_OF_THE_PIT_FLOOR);
        CompanionEntity companion = companionInThePitOwnedBy(helper, owner, rise, CompanionMode.FOLLOW, ItemStack.EMPTY);
        helper.runAtTickTime(10, () -> assertFollowsItsOwner(helper, companion, owner, "at the start"));
        helper.runAtTickTime(TICKS_AFTER_WHICH_AN_UNAIDED_RESCUE_HAS_HAPPENED, () -> {
            assertFollowsItsOwner(helper, companion, owner, "at the end");
            assertNoRescue(helper, owner, "beside the owner in the pit");
            helper.assertTrue(companion.getY() < surfaceY, "the follower left the pit and is at " + companion.position());
            helper.succeed();
        });
    }

    @GameTest(template = "empty", batch = "pitRescueOwnerBesideNoDigging", timeoutTicks = 900)
    public static void aFollowerWithAPickaxeInAPitBesideItsOwnerDoesNotDig(GameTestHelper helper) {
        int rise = 3;
        buildPlatformWithAPit(helper, rise);
        int solidBefore = solidBlocksOnPlatform(helper, surfaceFeetY(rise));
        RecordingOwner owner = ownerJoiningAt(helper, A_CORNER_OF_THE_PIT_FLOOR);
        CompanionEntity companion = companionInThePitOwnedBy(helper, owner, rise, CompanionMode.FOLLOW, new ItemStack(Items.DIAMOND_PICKAXE));
        helper.runAtTickTime(10, () -> assertFollowsItsOwner(helper, companion, owner, "at the start"));
        helper.runAtTickTime(CompanionPitRescueGoal.CONFINED_BEFORE_GIVING_UP_ON_DIGGING_TICKS, () -> {
            assertFollowsItsOwner(helper, companion, owner, "at the end");
            int removed = solidBefore - solidBlocksOnPlatform(helper, surfaceFeetY(rise));
            helper.assertTrue(removed == 0, "the follower dug " + removed + " blocks although its owner stands beside it");
            assertNoRescue(helper, owner, "beside the owner in the pit");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", batch = "pitRescueOwnerOutOfReach", timeoutTicks = 1200)
    public static void aFollowerInAPitIsBroughtToAnOwnerStandingOutOfReachOnTheSurface(GameTestHelper helper) {
        int rise = 3;
        buildPlatformWithAPit(helper, rise);
        int surfaceY = abs(helper, 0, surfaceFeetY(rise), 0).getY();
        RecordingOwner owner = ownerJoiningAt(helper, onTheSurfaceOutOfReach(rise));
        CompanionEntity companion = companionInThePitOwnedBy(helper, owner, rise, CompanionMode.FOLLOW, ItemStack.EMPTY);
        helper.runAtTickTime(10, () -> assertFollowsItsOwner(helper, companion, owner, "at the start"));
        helper.runAtTickTime(TICKS_BEFORE_ANY_RESCUE_IS_DUE, () -> {
            assertNoRescue(helper, owner, "before the thirty seconds were up");
            helper.assertTrue(companion.getY() < surfaceY, "the follower left the pit before the thirty seconds were up and is at " + companion.position());
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(owner.received(BROUGHT_TO_THE_OWNER), "the owner has not been told the follower was brought to them, messages received: " + owner.receivedMessageKeys);
            helper.assertTrue(!owner.received(SENT_HOME), "the follower was sent home although its owner is in the same world");
            helper.assertTrue(companion.getY() >= surfaceY - 0.01D, "the follower is still below the surface at y=" + companion.getY());
            helper.assertTrue(companion.distanceTo(owner) <= 4.0D, "the follower is " + companion.distanceTo(owner) + " blocks from its owner");
        });
    }

    @GameTest(template = "empty", batch = "pitRescueOwnerLeavesThePit", timeoutTicks = 1200)
    public static void theWaitForARescueStartsWhenTheOwnerLeavesThePit(GameTestHelper helper) {
        int rise = 3;
        buildPlatformWithAPit(helper, rise);
        RecordingOwner owner = ownerJoiningAt(helper, A_CORNER_OF_THE_PIT_FLOOR);
        CompanionEntity companion = companionInThePitOwnedBy(helper, owner, rise, CompanionMode.FOLLOW, ItemStack.EMPTY);
        helper.runAtTickTime(10, () -> assertFollowsItsOwner(helper, companion, owner, "at the start"));
        helper.runAtTickTime(TICK_THE_OWNER_LEAVES_THE_PIT, () -> {
            assertFollowsItsOwner(helper, companion, owner, "when the owner leaves the pit");
            owner.standAt(helper, onTheSurfaceOutOfReach(rise));
        });
        helper.runAtTickTime(TICKS_AFTER_WHICH_AN_UNAIDED_RESCUE_HAS_HAPPENED,
                () -> assertNoRescue(helper, owner, "less than thirty seconds after the owner left the pit"));
        helper.succeedWhen(() -> {
            helper.assertTrue(helper.getTick() > TICKS_AFTER_WHICH_AN_UNAIDED_RESCUE_HAS_HAPPENED, "still inside the thirty seconds after the owner left the pit");
            helper.assertTrue(owner.received(BROUGHT_TO_THE_OWNER), "the owner has not been told the follower was brought to them, messages received: " + owner.receivedMessageKeys);
        });
    }

    @GameTest(template = "empty", batch = "pitRescueNotFollowing", timeoutTicks = 1200)
    public static void aCompanionThatIsNotFollowingIsStillSentHomeWhileItsOwnerStandsInThePit(GameTestHelper helper) {
        int rise = 3;
        buildPlatformWithAPit(helper, rise);
        BlockPos home = abs(helper, HOME_X, surfaceFeetY(rise), HOME_Z);
        RecordingOwner owner = ownerJoiningAt(helper, A_CORNER_OF_THE_PIT_FLOOR);
        CompanionEntity companion = companionInThePitOwnedBy(helper, owner, rise, CompanionMode.HOME, ItemStack.EMPTY);
        helper.runAtTickTime(10, () -> {
            helper.assertTrue(companion.tickCount > 0, "the companion is not being ticked, so the test cannot show anything");
            helper.assertTrue(companion.getOwner() == owner, "the companion does not see the test owner as its owner");
        });
        helper.runAtTickTime(TICKS_BEFORE_ANY_RESCUE_IS_DUE, () -> {
            assertNoRescue(helper, owner, "before the thirty seconds were up");
            helper.assertTrue(!isNear(companion, home, 6.0D), "the companion was sent home before the thirty seconds were up");
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(companion.getMode() == CompanionMode.HOME, "expected the companion to stay in Home mode, its mode is " + companion.getMode());
            helper.assertTrue(owner.received(SENT_HOME), "the owner has not been told the companion was sent home, messages received: " + owner.receivedMessageKeys);
            helper.assertTrue(!owner.received(BROUGHT_TO_THE_OWNER), "a companion that is not following was brought to its owner");
            helper.assertTrue(isNear(companion, home, 4.0D), "the companion is at " + companion.position() + ", not at home yet");
        });
    }

    @GameTest(template = "empty", batch = "pitRescueOwnerOnAStair", timeoutTicks = 900)
    public static void anOwnerOnTheLowHalfOfAStairOnThePitFloorCountsAsBesideTheFollower(GameTestHelper helper) {
        int rise = 3;
        buildPlatformWithAPit(helper, rise);
        BlockPos stairCell = abs(helper, STAIR_X, PIT_FLOOR_FEET_Y, STAIR_Z);
        helper.getLevel().setBlock(stairCell, Blocks.STONE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.EAST), Block.UPDATE_CLIENTS);
        RecordingOwner owner = ownerJoiningAt(helper, new Vec3(LOW_HALF_OF_THE_STAIR_X, PIT_FLOOR_FEET_Y + STAIR_LOW_HALF_HEIGHT, STAIR_Z + 0.5D));
        CompanionEntity companion = companionInThePitOwnedBy(helper, owner, rise, CompanionMode.FOLLOW, ItemStack.EMPTY);
        helper.runAtTickTime(10, () -> {
            assertFollowsItsOwner(helper, companion, owner, "at the start");
            helper.assertTrue(owner.blockPosition().equals(stairCell), "the owner's block is " + owner.blockPosition() + ", expected the stair at " + stairCell);
            helper.assertTrue(!new PocketExplorer(helper.getLevel(), Set.of()).isStanding(stairCell), "the stair's own cell counts as a place to stand, so the test shows nothing about the height slack");
        });
        helper.runAtTickTime(TICKS_AFTER_WHICH_AN_UNAIDED_RESCUE_HAS_HAPPENED, () -> {
            assertFollowsItsOwner(helper, companion, owner, "at the end");
            assertNoRescue(helper, owner, "beside an owner on a stair in the pit");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", batch = "pitRescueOwnerInMidJump", timeoutTicks = 900)
    public static void anOwnerInMidJumpOnThePitFloorCountsAsBesideTheFollower(GameTestHelper helper) {
        int rise = 3;
        buildPlatformWithAPit(helper, rise);
        BlockPos cornerCell = abs(helper, PIT_MIN, PIT_FLOOR_FEET_Y, PIT_MIN);
        RecordingOwner owner = ownerJoiningAt(helper, A_CORNER_OF_THE_PIT_FLOOR.add(0.0D, HEIGHT_OF_A_JUMP, 0.0D));
        CompanionEntity companion = companionInThePitOwnedBy(helper, owner, rise, CompanionMode.FOLLOW, ItemStack.EMPTY);
        helper.runAtTickTime(10, () -> {
            assertFollowsItsOwner(helper, companion, owner, "at the start");
            helper.assertTrue(owner.blockPosition().equals(cornerCell.above()), "the owner's block is " + owner.blockPosition() + ", expected one above the pit floor at " + cornerCell.above());
        });
        helper.runAtTickTime(TICKS_AFTER_WHICH_AN_UNAIDED_RESCUE_HAS_HAPPENED, () -> {
            assertFollowsItsOwner(helper, companion, owner, "at the end");
            assertNoRescue(helper, owner, "beside an owner in mid jump in the pit");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", batch = "pitRescueOwnerOverhead", timeoutTicks = 1200)
    public static void anOwnerTwoBlocksOverheadInThePitDoesNotCountAsBesideTheFollower(GameTestHelper helper) {
        int rise = 3;
        buildPlatformWithAPit(helper, rise);
        BlockPos followerCell = abs(helper, 15, PIT_FLOOR_FEET_Y, 15);
        BlockPos trapdoorCell = followerCell.above(TRAPDOOR_BLOCKS_ABOVE_THE_PIT_FLOOR);
        helper.getLevel().setBlock(trapdoorCell, Blocks.OAK_TRAPDOOR.defaultBlockState(), Block.UPDATE_CLIENTS);
        RecordingOwner owner = ownerJoiningAt(helper, new Vec3(15.5D, PIT_FLOOR_FEET_Y + TRAPDOOR_BLOCKS_ABOVE_THE_PIT_FLOOR + CLOSED_TRAPDOOR_HEIGHT, 15.5D));
        CompanionEntity companion = companionInThePitOwnedBy(helper, owner, rise, CompanionMode.FOLLOW, ItemStack.EMPTY);
        helper.runAtTickTime(10, () -> {
            assertFollowsItsOwner(helper, companion, owner, "at the start");
            helper.assertTrue(owner.blockPosition().equals(trapdoorCell), "the owner's block is " + owner.blockPosition() + ", expected the trapdoor at " + trapdoorCell);
        });
        helper.runAtTickTime(TICKS_BEFORE_ANY_RESCUE_IS_DUE, () -> assertNoRescue(helper, owner, "before the thirty seconds were up"));
        helper.succeedWhen(() -> helper.assertTrue(owner.received(BROUGHT_TO_THE_OWNER),
                "the owner has not been told the follower was brought to them, messages received: " + owner.receivedMessageKeys));
    }

    @GameTest(template = "empty", batch = "pitRescueOwnerBehindAWall", timeoutTicks = 1200)
    public static void anOwnerBehindAWallAtTheSameDepthDoesNotCountAsBesideTheFollower(GameTestHelper helper) {
        int rise = 3;
        buildPlatformWithAPit(helper, rise);
        int topBlockY = surfaceFeetY(rise) - 1;
        fill(helper, PIT_MAX + 1, PIT_FLOOR_FEET_Y, SIDE_PASSAGE_Z, WALLED_OFF_SHAFT_X, topBlockY, SIDE_PASSAGE_Z, AIR);
        fill(helper, WALLED_OFF_SHAFT_X, PIT_FLOOR_FEET_Y, WALLED_OFF_SHAFT_Z, WALLED_OFF_SHAFT_X, topBlockY, WALLED_OFF_SHAFT_Z, AIR);
        BlockPos followerCell = abs(helper, 15, PIT_FLOOR_FEET_Y, 15);
        BlockPos ownerCell = abs(helper, WALLED_OFF_SHAFT_X, PIT_FLOOR_FEET_Y, WALLED_OFF_SHAFT_Z);
        RecordingOwner owner = ownerJoiningAt(helper, new Vec3(WALLED_OFF_SHAFT_X + 0.5D, PIT_FLOOR_FEET_Y, WALLED_OFF_SHAFT_Z + 0.5D));
        CompanionEntity companion = companionInThePitOwnedBy(helper, owner, rise, CompanionMode.FOLLOW, ItemStack.EMPTY);
        helper.runAtTickTime(10, () -> {
            assertFollowsItsOwner(helper, companion, owner, "at the start");
            helper.assertTrue(owner.blockPosition().equals(ownerCell), "the owner's block is " + owner.blockPosition() + ", expected the walled-off shaft at " + ownerCell);
            Set<BlockPos> pocket = PocketExplorer.explore(helper.getLevel(), followerCell, Set.of(), cell -> false).cells();
            helper.assertTrue(pocket.size() == CELLS_OF_THE_PIT_AND_ITS_SIDE_PASSAGE, "the follower's pocket has " + pocket.size() + " cells, expected " + CELLS_OF_THE_PIT_AND_ITS_SIDE_PASSAGE);
            helper.assertTrue(!pocket.contains(ownerCell), "the owner's shaft is part of the follower's pocket, so the test shows nothing");
            helper.assertTrue(pocket.stream().anyMatch(cell -> cell.getX() == ownerCell.getX() && cell.getY() == ownerCell.getY()), "no cell of the follower's pocket is in line with the owner along z");
            helper.assertTrue(pocket.stream().anyMatch(cell -> cell.getZ() == ownerCell.getZ() && cell.getY() == ownerCell.getY()), "no cell of the follower's pocket is in line with the owner along x");
        });
        helper.runAtTickTime(TICKS_BEFORE_ANY_RESCUE_IS_DUE, () -> assertNoRescue(helper, owner, "before the thirty seconds were up"));
        helper.succeedWhen(() -> helper.assertTrue(owner.received(BROUGHT_TO_THE_OWNER),
                "the owner has not been told the follower was brought to them, messages received: " + owner.receivedMessageKeys));
    }

    @GameTest(template = "empty", batch = "pitRescueOwnerJoinsMidDig", timeoutTicks = 900)
    public static void aFollowerDiggingOutStopsWhenItsOwnerJoinsItInThePit(GameTestHelper helper) {
        int rise = 3;
        buildPlatformWithAPit(helper, rise, DEEPSLATE);
        int solidBefore = solidBlocksOnPlatform(helper, surfaceFeetY(rise));
        RecordingOwner owner = ownerJoiningAt(helper, onTheSurfaceOutOfReach(rise));
        CompanionEntity companion = companionInThePitOwnedBy(helper, owner, rise, CompanionMode.FOLLOW, new ItemStack(Items.WOODEN_PICKAXE));
        long[] ownerArrivedAtTick = {-1L};
        int[] removedWhenTheOwnerArrived = {0};
        helper.runAtTickTime(10, () -> assertFollowsItsOwner(helper, companion, owner, "at the start"));
        helper.runAtTickTime(LATEST_TICK_FOR_THE_FIRST_DUG_BLOCK,
                () -> helper.assertTrue(ownerArrivedAtTick[0] >= 0L, "the follower has dug nothing although its owner was out of reach, so the test cannot show anything"));
        helper.onEachTick(() -> {
            int removed = solidBefore - solidBlocksOnPlatform(helper, surfaceFeetY(rise));
            if (ownerArrivedAtTick[0] < 0L) {
                if (removed >= 1) {
                    helper.assertTrue(isRescuing(helper, companion), "a block was removed while the rescue was not running");
                    owner.standAt(helper, A_CORNER_OF_THE_PIT_FLOOR);
                    ownerArrivedAtTick[0] = helper.getTick();
                    removedWhenTheOwnerArrived[0] = removed;
                }
                return;
            }
            long sinceTheOwnerArrived = helper.getTick() - ownerArrivedAtTick[0];
            if (sinceTheOwnerArrived == TICKS_FOR_THE_RESCUE_TO_NOTICE_THE_OWNER) {
                helper.assertTrue(!isRescuing(helper, companion), "the rescue is still running " + sinceTheOwnerArrived + " ticks after the owner joined the follower in the pit");
            }
            if (sinceTheOwnerArrived == TICKS_WATCHED_AFTER_THE_OWNER_ARRIVED) {
                assertFollowsItsOwner(helper, companion, owner, "at the end");
                helper.assertTrue(removed == removedWhenTheOwnerArrived[0],
                        "the follower went on digging after its owner joined it: " + removedWhenTheOwnerArrived[0] + " blocks removed then, " + removed + " now");
                assertNoRescue(helper, owner, "after the owner joined the follower in the pit");
                helper.succeed();
            }
        });
    }
}
