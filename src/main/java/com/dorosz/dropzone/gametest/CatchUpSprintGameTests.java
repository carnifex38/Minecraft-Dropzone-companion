package com.dorosz.dropzone.gametest;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.ai.CatchUpSprint;
import com.dorosz.dropzone.entity.CombatStance;
import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Dropzone.MODID)
@PrefixGameTestTemplate(false)
public final class CatchUpSprintGameTests {
    private CatchUpSprintGameTests() {}

    private static final int LANE = 16;
    private static final int COMPANION_STARTS_AT = 6;
    private static final int TEN_BLOCKS_AHEAD = COMPANION_STARTS_AT + 10;
    private static final int SIX_BLOCKS_AHEAD = COMPANION_STARTS_AT + 6;
    private static final int TICKS_TO_WALK_UP_TO_THE_OWNER = 140;
    private static final double LONGEST_STEP_THAT_IS_NO_TELEPORT = 1.0D;
    private static final double WELL_INSIDE_THE_START_DISTANCE = CatchUpSprint.BLOCKS_BEHIND_THE_OWNER_TO_START - 2.0D;

    private static final class Watch {
        private Vec3 lastPosition;
        private double longestStep;
        private boolean sprinted;
        private boolean sprintedFarBehind;
        private boolean sprintedWellInsideTheStartDistance;

        private void look(CompanionEntity companion, ServerPlayer owner) {
            Vec3 position = companion.position();
            if (this.lastPosition != null) {
                this.longestStep = Math.max(this.longestStep, position.distanceTo(this.lastPosition));
            }
            this.lastPosition = position;
            if (!companion.isSprinting()) {
                return;
            }
            this.sprinted = true;
            double blocksBehind = companion.distanceTo(owner);
            if (blocksBehind >= CatchUpSprint.BLOCKS_BEHIND_THE_OWNER_TO_START - 1.0D) {
                this.sprintedFarBehind = true;
            }
            if (blocksBehind < WELL_INSIDE_THE_START_DISTANCE && blocksBehind > CatchUpSprint.BLOCKS_FROM_ITS_PLACE_TO_STOP + 1.0D) {
                this.sprintedWellInsideTheStartDistance = true;
            }
        }
    }

    @GameTest(template = "empty", batch = "catchUpSprintFarBehind", timeoutTicks = 200)
    public static void aCompanionFarBehindAWalkingOwnerSprintsUntilItHasCaughtUp(GameTestHelper helper) {
        OpenFloorScene scene = new OpenFloorScene(helper);
        ServerPlayer owner = scene.owner(LANE, TEN_BLOCKS_AHEAD);
        CompanionEntity companion = scene.swordCompanion(owner, LANE, COMPANION_STARTS_AT, CombatStance.PASSIVE);
        Watch watch = new Watch();
        helper.assertFalse(owner.isSprinting(), "test setup: the owner is not sprinting");
        helper.assertFalse(companion.shouldTryTeleportToOwner(), "test setup: ten blocks is inside the default tether");
        helper.onEachTick(() -> watch.look(companion, owner));

        helper.runAfterDelay(TICKS_TO_WALK_UP_TO_THE_OWNER, () -> scene.finish(() -> {
            helper.assertTrue(watch.sprintedFarBehind, "a companion ten blocks behind an owner who is not sprinting starts to sprint");
            helper.assertTrue(watch.sprintedWellInsideTheStartDistance,
                    "the companion keeps sprinting inside the distance where the sprint began, until it is near its place");
            helper.assertTrue(watch.longestStep < LONGEST_STEP_THAT_IS_NO_TELEPORT,
                    "the companion runs the whole way and is not teleported, but its longest step was " + watch.longestStep);
            double blocksBehind = companion.distanceTo(owner);
            helper.assertTrue(blocksBehind <= CatchUpSprint.BLOCKS_FROM_ITS_PLACE_TO_STOP,
                    "the companion has caught up with its owner, but is " + blocksBehind + " blocks away");
            helper.assertFalse(companion.isSprinting(), "the companion stops sprinting once it has caught up");
        }));
    }

    @GameTest(template = "empty", batch = "catchUpSprintCloseBehind", timeoutTicks = 200)
    public static void aCompanionCloseBehindAWalkingOwnerWalks(GameTestHelper helper) {
        OpenFloorScene scene = new OpenFloorScene(helper);
        ServerPlayer owner = scene.owner(LANE, SIX_BLOCKS_AHEAD);
        CompanionEntity companion = scene.swordCompanion(owner, LANE, COMPANION_STARTS_AT, CombatStance.PASSIVE);
        Watch watch = new Watch();
        helper.onEachTick(() -> watch.look(companion, owner));

        helper.runAfterDelay(TICKS_TO_WALK_UP_TO_THE_OWNER, () -> scene.finish(() -> {
            helper.assertFalse(watch.sprinted, "a companion six blocks behind an owner who is not sprinting never sprints");
            double blocksBehind = companion.distanceTo(owner);
            helper.assertTrue(blocksBehind <= CatchUpSprint.BLOCKS_FROM_ITS_PLACE_TO_STOP,
                    "the companion has walked up to its owner, but is " + blocksBehind + " blocks away");
        }));
    }
}
