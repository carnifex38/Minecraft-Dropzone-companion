package com.dorosz.dropzone.gametest;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionMode;
import com.dorosz.dropzone.entity.ModEntityTypes;
import com.dorosz.dropzone.social.PassiveBond;
import com.dorosz.dropzone.social.RelationshipTier;
import com.dorosz.dropzone.social.RelationshipTierChangeEvent;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Dropzone.MODID)
@PrefixGameTestTemplate(false)
public final class PassiveBondGameTests {
    private static final String TAG = "PassiveBond";
    private static final int PASS_INTERVAL = 40;
    private static final long BASE_TICK = 5 * PassiveBond.WINDOW_TICKS + 100;
    private static final int PASSES_FOR_A_POINT = PassiveBond.TICKS_PER_POINT / PASS_INTERVAL + 1;

    private PassiveBondGameTests() {}

    private static final class Metronome {
        private long now = BASE_TICK;

        int drive(CompanionEntity companion, int passes) {
            int earned = 0;
            for (int pass = 0; pass < passes; pass++) {
                earned += companion.applyPassiveBond(this.now);
                this.now += PASS_INTERVAL;
            }
            return earned;
        }
    }

    private static ServerPlayer ownerAt(GameTestHelper helper, int x) {
        @SuppressWarnings("removal")
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        BlockPos spot = helper.absolutePos(new BlockPos(x, 2, 2));
        owner.setPos(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
        return owner;
    }

    private static CompanionEntity followerOf(GameTestHelper helper, ServerPlayer owner) {
        CompanionEntity companion = ModEntityTypes.COMPANION.get().create(helper.getLevel());
        helper.assertTrue(companion != null, "companion creation failed");
        companion.setUUID(UUID.randomUUID());
        companion.setTame(true, false);
        companion.setOwnerUUID(owner.getUUID());
        companion.setMode(CompanionMode.FOLLOW);
        BlockPos spot = helper.absolutePos(new BlockPos(2, 2, 2));
        companion.setPos(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
        return companion;
    }

    private static int points(CompanionEntity companion, ServerPlayer owner) {
        return companion.getRelationship(owner.getUUID()).points();
    }

    private static void assertConditionBlocksTheBond(GameTestHelper helper, BiConsumer<CompanionEntity, ServerPlayer> breakCondition) {
        Metronome clock = new Metronome();
        ServerPlayer owner = ownerAt(helper, 5);
        CompanionEntity companion = followerOf(helper, owner);
        helper.assertValueEqual(clock.drive(companion, PASSES_FOR_A_POINT), 1, "control: the same fixture should earn a point before the condition is broken");
        helper.assertValueEqual(points(companion, owner), 1, "control: relationship points");
        breakCondition.accept(companion, owner);
        helper.assertValueEqual(clock.drive(companion, 3 * PASSES_FOR_A_POINT), 0, "points earned while the condition is broken");
        helper.assertValueEqual(points(companion, owner), 1, "relationship points after the broken condition");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aFollowingCompanionNearItsOwnerEarnsAPointAMinute(GameTestHelper helper) {
        Metronome clock = new Metronome();
        ServerPlayer owner = ownerAt(helper, 5);
        CompanionEntity companion = followerOf(helper, owner);
        helper.assertValueEqual(clock.drive(companion, PASSES_FOR_A_POINT - 1), 0, "points before a full minute together");
        helper.assertValueEqual(clock.drive(companion, 1), 1, "points once a full minute has passed");
        helper.assertValueEqual(points(companion, owner), 1, "relationship points");
        helper.assertValueEqual(clock.drive(companion, PASSES_FOR_A_POINT - 1), 1, "the next point after another minute");
        helper.assertValueEqual(points(companion, owner), 2, "relationship points after two minutes");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aCompanionThatStaysEarnsNothing(GameTestHelper helper) {
        assertConditionBlocksTheBond(helper, (companion, owner) -> companion.setMode(CompanionMode.STAY));
    }

    @GameTest(template = "empty")
    public static void aWanderingCompanionEarnsNothing(GameTestHelper helper) {
        assertConditionBlocksTheBond(helper, (companion, owner) -> companion.setMode(CompanionMode.WANDER));
    }

    @GameTest(template = "empty")
    public static void aCompanionAtHomeEarnsNothing(GameTestHelper helper) {
        assertConditionBlocksTheBond(helper, (companion, owner) -> companion.setMode(CompanionMode.HOME));
    }

    @GameTest(template = "empty")
    public static void aSleepingCompanionEarnsNothing(GameTestHelper helper) {
        assertConditionBlocksTheBond(helper, (companion, owner) -> companion.startSleeping(companion.blockPosition()));
    }

    @GameTest(template = "empty")
    public static void aCompanionMoreThanTwentyFourBlocksFromItsOwnerEarnsNothing(GameTestHelper helper) {
        assertConditionBlocksTheBond(helper, (companion, owner) -> {
            BlockPos far = helper.absolutePos(new BlockPos(2 + 30, 2, 2));
            owner.setPos(far.getX() + 0.5, far.getY(), far.getZ() + 0.5);
        });
    }

    @GameTest(template = "empty")
    public static void aCompanionJustInsideTwentyFourBlocksStillEarns(GameTestHelper helper) {
        Metronome clock = new Metronome();
        ServerPlayer owner = ownerAt(helper, 2 + 23);
        CompanionEntity companion = followerOf(helper, owner);
        helper.assertValueEqual(clock.drive(companion, PASSES_FOR_A_POINT), 1, "points at 23 blocks");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aCompanionWhoseOwnerIsNotInTheLevelEarnsNothing(GameTestHelper helper) {
        assertConditionBlocksTheBond(helper, (companion, owner) -> companion.setOwnerUUID(UUID.randomUUID()));
    }

    @GameTest(template = "empty")
    public static void aDeadOwnerEarnsNothing(GameTestHelper helper) {
        assertConditionBlocksTheBond(helper, (companion, owner) -> owner.setHealth(0.0F));
    }

    @GameTest(template = "empty")
    public static void crossingATierPassivelyRaisesTheTierChangeEventExactlyOnce(GameTestHelper helper) {
        Metronome clock = new Metronome();
        ServerPlayer owner = ownerAt(helper, 5);
        CompanionEntity companion = followerOf(helper, owner);
        companion.adjustRelationshipPoints(owner.getUUID(), 149);
        List<RelationshipTier> arrivedAt = new ArrayList<>();
        Consumer<RelationshipTierChangeEvent> listener = event -> {
            if (event.companion() == companion) {
                arrivedAt.add(event.newTier());
            }
        };
        NeoForge.EVENT_BUS.addListener(RelationshipTierChangeEvent.class, listener);
        try {
            helper.assertValueEqual(clock.drive(companion, PASSES_FOR_A_POINT), 1, "the point that crosses the boundary");
            helper.assertValueEqual(arrivedAt, List.of(RelationshipTier.FRIEND), "tier changes raised by the crossing");
            clock.drive(companion, PASSES_FOR_A_POINT);
            helper.assertValueEqual(arrivedAt, List.of(RelationshipTier.FRIEND), "tier changes after another point inside the tier");
        } finally {
            NeoForge.EVENT_BUS.unregister(listener);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aCompanionWithoutProgressSavesNoPassiveBondTag(GameTestHelper helper) {
        CompanionEntity companion = followerOf(helper, ownerAt(helper, 5));
        helper.assertFalse(companion.saveWithoutId(new CompoundTag()).contains(TAG), "an untouched companion must not write the tag");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void progressTowardsAPointSurvivesASaveAndLoad(GameTestHelper helper) {
        Metronome clock = new Metronome();
        ServerPlayer owner = ownerAt(helper, 5);
        CompanionEntity companion = followerOf(helper, owner);
        helper.assertValueEqual(clock.drive(companion, 20), 0, "points after 20 passes");
        CompoundTag saved = companion.saveWithoutId(new CompoundTag());
        helper.assertTrue(saved.contains(TAG), "partial progress should be written");

        CompanionEntity loaded = ModEntityTypes.COMPANION.get().create(helper.getLevel());
        helper.assertTrue(loaded != null, "companion creation failed");
        loaded.load(saved);
        helper.assertValueEqual(clock.drive(loaded, 11), 0, "points before the remaining time has passed (the first pass after a load only restarts the clock)");
        helper.assertValueEqual(clock.drive(loaded, 1), 1, "the point the saved progress was heading for");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void anOldSaveWithoutTheTagLoadsWithNoProgress(GameTestHelper helper) {
        Metronome clock = new Metronome();
        ServerPlayer owner = ownerAt(helper, 5);
        CompanionEntity companion = followerOf(helper, owner);
        clock.drive(companion, 20);
        CompoundTag saved = companion.saveWithoutId(new CompoundTag());
        saved.remove(TAG);

        CompanionEntity loaded = ModEntityTypes.COMPANION.get().create(helper.getLevel());
        helper.assertTrue(loaded != null, "companion creation failed");
        loaded.load(saved);
        helper.assertValueEqual(clock.drive(loaded, 20), 0, "a load without the tag must start from zero, so 20 passes are not yet a minute");
        helper.assertTrue(loaded.saveWithoutId(new CompoundTag()).contains(TAG), "progress is tracked again after the load");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void releasingTheCompanionClearsItsProgress(GameTestHelper helper) {
        Metronome clock = new Metronome();
        ServerPlayer owner = ownerAt(helper, 5);
        CompanionEntity companion = followerOf(helper, owner);
        clock.drive(companion, 20);
        helper.assertTrue(companion.saveWithoutId(new CompoundTag()).contains(TAG), "test setup: progress should exist before the release");

        companion.release();
        helper.assertFalse(companion.saveWithoutId(new CompoundTag()).contains(TAG), "a released companion must forget the progress");

        companion.setTame(true, false);
        companion.setOwnerUUID(owner.getUUID());
        companion.setMode(CompanionMode.FOLLOW);
        helper.assertValueEqual(clock.drive(companion, 20), 0, "a new owner starts from zero, so 20 passes are not yet a minute");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 1700)
    public static void theGoalAwardsAPointWhileTheCompanionReallyFollows(GameTestHelper helper) {
        BlockPos floorOrigin = helper.absolutePos(new BlockPos(0, 1, 0));
        for (BlockPos pos : BlockPos.betweenClosed(floorOrigin, floorOrigin.offset(8, 0, 8))) {
            helper.getLevel().setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
        }
        ServerPlayer owner = ownerAt(helper, 5);
        CompanionEntity companion = followerOf(helper, owner);
        helper.getLevel().addFreshEntity(companion);
        helper.succeedWhen(() -> helper.assertTrue(
                points(companion, owner) >= 1,
                "waiting for the goal to award the first point (needs about 1250 ticks of following)"
        ));
    }
}
