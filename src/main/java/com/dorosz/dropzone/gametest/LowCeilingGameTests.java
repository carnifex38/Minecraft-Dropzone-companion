package com.dorosz.dropzone.gametest;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityAttachment;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Dropzone.MODID)
@PrefixGameTestTemplate(false)
public final class LowCeilingGameTests {
    private LowCeilingGameTests() {}

    private static final int PLACE_FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    private static final int BASE_Y = 1;
    private static final int FLOOR_Y = 2;
    private static final int WALK_Y = 3;
    private static final int ROOF_Y_OVER_TWO_BLOCKS_OF_HEADROOM = WALK_Y + 2;
    private static final int WALL_TOP_Y = WALK_Y + 4;
    private static final int CORRIDOR_X = 3;
    private static final int CORRIDOR_Z = 3;
    private static final int LAST_X = 22;
    private static final int LAST_Z = 4;
    private static final int MIDDLE_Z = 2;
    private static final int START_X = 2;
    private static final int TARGET_X = 20;
    private static final int NOWHERE = -1;
    private static final int PLANNING_TICK = 5;
    private static final double CARPET_THICKNESS = 0.0625D;
    private static final float EYE_HEIGHT_BEFORE_THE_BODY_WAS_SHORTENED = 1.6575F;
    private static final float NAME_TAG_HEIGHT_BEFORE_THE_BODY_WAS_SHORTENED = 1.95F;
    private static final float TOLERANCE = 0.0001F;

    private static void place(GameTestHelper helper, int x, int y, int z, BlockState state) {
        helper.getLevel().setBlock(helper.absolutePos(new BlockPos(CORRIDOR_X + x, y, CORRIDOR_Z + z)), state, PLACE_FLAGS);
    }

    private static void buildACorridor(GameTestHelper helper, int firstCarpetX, int lastCarpetX, int firstRoofX, int lastRoofX) {
        for (int x = 0; x <= LAST_X; x++) {
            for (int z = 0; z <= LAST_Z; z++) {
                place(helper, x, BASE_Y, z, Blocks.STONE.defaultBlockState());
                place(helper, x, FLOOR_Y, z, Blocks.STONE.defaultBlockState());
                if (z == 0 || z == LAST_Z || x == 0 || x == LAST_X) {
                    for (int y = WALK_Y; y <= WALL_TOP_Y; y++) {
                        place(helper, x, y, z, Blocks.STONE_BRICKS.defaultBlockState());
                    }
                    continue;
                }
                if (x >= firstCarpetX && x <= lastCarpetX) {
                    place(helper, x, WALK_Y, z, Blocks.RED_CARPET.defaultBlockState());
                }
                if (x >= firstRoofX && x <= lastRoofX) {
                    place(helper, x, ROOF_Y_OVER_TWO_BLOCKS_OF_HEADROOM, z, Blocks.STONE_BRICKS.defaultBlockState());
                }
            }
        }
    }

    private static void assertTheCorridorIsWalkedOnOneRoute(GameTestHelper helper, String corridor) {
        CompanionEntity companion = PathfindingTestCompanions.withNoGoalsButFloating(
                helper, new BlockPos(CORRIDOR_X + START_X, WALK_Y, CORRIDOR_Z + MIDDLE_Z));
        BlockPos target = helper.absolutePos(new BlockPos(CORRIDOR_X + TARGET_X, WALK_Y, CORRIDOR_Z + MIDDLE_Z));
        int[] routes = {0};
        helper.onEachTick(() -> {
            if (helper.getTick() < PLANNING_TICK || !companion.getNavigation().isDone() || companion.blockPosition().equals(target)) {
                return;
            }
            Path route = companion.getNavigation().createPath(target, 0);
            if (route != null) {
                routes[0]++;
                companion.getNavigation().moveTo(route, 1.0D);
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(companion.onGround() && companion.blockPosition().equals(target), "the companion never got through " + corridor);
            helper.assertTrue(routes[0] == 1, "the companion needed " + routes[0] + " routes to get through " + corridor);
        });
    }

    @GameTest(template = "empty", batch = "lowCeilingNoCarpet", timeoutTicks = 300)
    public static void aCompanionWalksATunnelTwoBlocksHigh(GameTestHelper helper) {
        buildACorridor(helper, NOWHERE, NOWHERE, 8, 14);
        assertTheCorridorIsWalkedOnOneRoute(helper, "a bare tunnel two blocks high");
    }

    @GameTest(template = "empty", batch = "lowCeilingCarpetInside", timeoutTicks = 300)
    public static void aCompanionWalksOverCarpetInsideATunnelTwoBlocksHigh(GameTestHelper helper) {
        buildACorridor(helper, 10, 12, 8, 14);
        assertTheCorridorIsWalkedOnOneRoute(helper, "a tunnel two blocks high with carpet inside it");
    }

    @GameTest(template = "empty", batch = "lowCeilingCarpetThenLintel", timeoutTicks = 300)
    public static void aCompanionWalksOffCarpetAndUnderALintel(GameTestHelper helper) {
        buildACorridor(helper, 4, 7, 8, 9);
        assertTheCorridorIsWalkedOnOneRoute(helper, "a lintel two blocks high at the end of a carpet");
    }

    @GameTest(template = "empty", batch = "lowCeilingLintelOverCarpet", timeoutTicks = 300)
    public static void aCompanionWalksOntoCarpetUnderALintel(GameTestHelper helper) {
        buildACorridor(helper, 8, 14, 8, 8);
        assertTheCorridorIsWalkedOnOneRoute(helper, "a lintel two blocks high over the first square of a carpet");
    }

    @GameTest(template = "empty", batch = "lowCeilingCarpetThroughout", timeoutTicks = 300)
    public static void aCompanionWalksATunnelTwoBlocksHighThatIsCarpetedThroughout(GameTestHelper helper) {
        buildACorridor(helper, 1, LAST_X - 1, 8, 14);
        assertTheCorridorIsWalkedOnOneRoute(helper, "a tunnel two blocks high on a corridor carpeted throughout");
    }

    @GameTest(template = "empty", batch = "lowCeilingFit")
    public static void aCompanionStandingOnCarpetFitsUnderABlockTwoAboveTheFloor(GameTestHelper helper) {
        buildACorridor(helper, 10, 12, 8, 14);
        CompanionEntity companion = PathfindingTestCompanions.withNoGoalsButFloating(
                helper, new BlockPos(CORRIDOR_X + START_X, WALK_Y, CORRIDOR_Z + MIDDLE_Z));
        BlockPos carpet = helper.absolutePos(new BlockPos(CORRIDOR_X + 11, WALK_Y, CORRIDOR_Z + MIDDLE_Z));
        Vec3 onTheCarpet = new Vec3(carpet.getX() + 0.5D, carpet.getY() + CARPET_THICKNESS, carpet.getZ() + 0.5D);
        helper.assertTrue(helper.getLevel().noCollision(companion, companion.getDimensions(Pose.STANDING).makeBoundingBox(onTheCarpet)),
                "the companion's body does not fit on a carpet under a block two above the floor, where a player's does");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "lowCeilingBody")
    public static void theCompanionIsAsTallAsAPlayerAndKeepsItsEyeAndNameTagHeights(GameTestHelper helper) {
        buildACorridor(helper, NOWHERE, NOWHERE, NOWHERE, NOWHERE);
        CompanionEntity companion = PathfindingTestCompanions.withNoGoalsButFloating(
                helper, new BlockPos(CORRIDOR_X + START_X, WALK_Y, CORRIDOR_Z + MIDDLE_Z));
        float playerHeight = EntityType.PLAYER.getDimensions().height();
        float playerWidth = EntityType.PLAYER.getDimensions().width();
        helper.assertTrue(Math.abs(companion.getBbHeight() - playerHeight) < TOLERANCE,
                "the companion is " + companion.getBbHeight() + " blocks tall and a player " + playerHeight);
        helper.assertTrue(Math.abs(companion.getBbWidth() - playerWidth) < TOLERANCE,
                "the companion is " + companion.getBbWidth() + " blocks wide and a player " + playerWidth);
        helper.assertTrue(Math.abs(companion.getEyeHeight() - EYE_HEIGHT_BEFORE_THE_BODY_WAS_SHORTENED) < TOLERANCE,
                "the companion's eyes moved to " + companion.getEyeHeight() + ", which changes what it can reach and see");
        double nameTagHeight = companion.getAttachments().get(EntityAttachment.NAME_TAG, 0, 0.0F).y;
        helper.assertTrue(Math.abs(nameTagHeight - NAME_TAG_HEIGHT_BEFORE_THE_BODY_WAS_SHORTENED) < TOLERANCE,
                "the companion's name tag moved to " + nameTagHeight + " above its feet");
        helper.succeed();
    }
}
