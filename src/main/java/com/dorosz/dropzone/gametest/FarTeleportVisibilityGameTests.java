package com.dorosz.dropzone.gametest;

import java.util.UUID;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.homebase.CompanionDimensionTravel;
import com.dorosz.dropzone.homebase.CompanionRegistry;
import com.dorosz.dropzone.homebase.PendingCompanionCommandQueue;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Dropzone.MODID)
@PrefixGameTestTemplate(false)
public final class FarTeleportVisibilityGameTests {
    private FarTeleportVisibilityGameTests() {}

    private static final int WATCH_TICKS_AFTER_ARRIVAL = 60;
    private static final double DRAWN_WITHIN_BLOCKS = 2.0D;
    private static final double SPAWNED_WITHIN_BLOCKS_OF_THE_OWNER = 12.0D;

    private enum FarMove { SUMMON, SUMMON_FROM_AN_UNLOADED_CHUNK, MOVED_BY_SOMETHING_ELSE }

    @GameTest(template = "empty", timeoutTicks = 400, batch = "farRecall")
    public static void aCompanionBesideItsOwnerIsDrawnWhereItStands(GameTestHelper helper) {
        SummonTestSupport.layFloor(helper);
        ServerPlayer owner = SummonTestSupport.ownerAt(helper, 4, 4);
        EmulatedClient client = EmulatedClient.watching(owner);
        CompanionEntity companion = SummonTestSupport.ownedCompanion(helper, owner, SummonTestSupport.standingAt(helper, 9, 9));
        UUID companionId = companion.getUUID();
        helper.onEachTick(() -> {
            client.tick();
            if (helper.getTick() == 100L) {
                try {
                    assertDrawnWhereItStands(helper, client, companion);
                    helper.assertValueEqual(client.spawnCount(companionId), 1, "spawn messages for a companion that never teleported");
                } finally {
                    CompanionRegistry.forget(helper.getLevel().getServer(), companionId);
                }
                helper.succeed();
            }
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400, batch = "farRecall")
    public static void aShortTeleportKeepsTheEntityTheClientAlreadyHas(GameTestHelper helper) {
        SummonTestSupport.layFloor(helper);
        ServerPlayer owner = SummonTestSupport.ownerAt(helper, 4, 4);
        EmulatedClient client = EmulatedClient.watching(owner);
        CompanionEntity companion = SummonTestSupport.ownedCompanion(helper, owner, SummonTestSupport.standingAt(helper, 12, 12));
        UUID companionId = companion.getUUID();
        helper.onEachTick(() -> {
            client.tick();
            long tick = helper.getTick();
            try {
                if (tick == 60L) {
                    helper.assertValueEqual(client.spawnCount(companionId), 1, "test setup: spawn messages before the hop");
                    helper.assertTrue(CompanionDimensionTravel.travelTo(companion, helper.getLevel(), owner.blockPosition()) != null,
                            "test setup: no standing spot beside the owner");
                }
                if (tick == 120L) {
                    helper.assertValueEqual(client.spawnCount(companionId), 1, "spawn messages after a hop of a few blocks");
                    assertDrawnWhereItStands(helper, client, companion);
                    CompanionRegistry.forget(helper.getLevel().getServer(), companionId);
                    helper.succeed();
                }
            } catch (RuntimeException failure) {
                CompanionRegistry.forget(helper.getLevel().getServer(), companionId);
                throw failure;
            }
        });
    }

    @GameTest(template = "empty", timeoutTicks = 600, batch = "farRecall")
    public static void aFarCompanionSummonedFromALoadedChunkIsDrawnBesideItsOwner(GameTestHelper helper) {
        farMove(helper, new ChunkPos(500, 500), FarMove.SUMMON);
    }

    @GameTest(template = "empty", timeoutTicks = 900, batch = "farRecall")
    public static void aFarCompanionSummonedFromAnUnloadedChunkIsDrawnBesideItsOwner(GameTestHelper helper) {
        farMove(helper, new ChunkPos(520, 520), FarMove.SUMMON_FROM_AN_UNLOADED_CHUNK);
    }

    @GameTest(template = "empty", timeoutTicks = 600, batch = "farRecall")
    public static void aFarCompanionMovedBySomethingElseIsDrawnWhereItLands(GameTestHelper helper) {
        farMove(helper, new ChunkPos(540, 540), FarMove.MOVED_BY_SOMETHING_ELSE);
    }

    private static void farMove(GameTestHelper helper, ChunkPos farChunk, FarMove move) {
        SummonTestSupport.layFloor(helper);
        ServerPlayer owner = SummonTestSupport.ownerAt(helper, 4, 4);
        EmulatedClient client = EmulatedClient.watching(owner);
        ServerLevel level = helper.getLevel();
        MinecraftServer server = level.getServer();
        Vec3 farSpot = SummonTestSupport.platformInFarChunk(level, farChunk);
        UUID companionId = SummonTestSupport.ownedCompanion(helper, owner, farSpot).getUUID();
        int[] phase = {0};
        long[] phaseStartedAt = {0L};
        Runnable cleanUp = () -> {
            CompanionRegistry.forget(server, companionId);
            level.setChunkForced(farChunk.x, farChunk.z, false);
        };
        helper.onEachTick(() -> {
            client.tick();
            long tick = helper.getTick();
            try {
                if (phase[0] == 0) {
                    if (tick >= 40L && level.getEntity(companionId) != null) {
                        helper.assertFalse(client.shows(companionId), "test setup: the client must not know a companion this far away");
                        if (move == FarMove.SUMMON_FROM_AN_UNLOADED_CHUNK) {
                            level.setChunkForced(farChunk.x, farChunk.z, false);
                            phase[0] = 1;
                        } else {
                            phase[0] = 2;
                        }
                        phaseStartedAt[0] = tick;
                    }
                    return;
                }
                if (phase[0] == 1) {
                    if (level.getEntity(companionId) == null && !level.hasChunk(farChunk.x, farChunk.z)) {
                        phase[0] = 2;
                        phaseStartedAt[0] = tick;
                    } else {
                        helper.assertTrue(tick - phaseStartedAt[0] < 300L, "test setup: the far chunk never unloaded");
                    }
                    return;
                }
                if (phase[0] == 2) {
                    if (move == FarMove.MOVED_BY_SOMETHING_ELSE) {
                        Vec3 besideTheOwner = SummonTestSupport.standingAt(helper, 6, 6);
                        CompanionEntity moved = (CompanionEntity) level.getEntity(companionId);
                        moved.setNoAi(true);
                        moved.moveTo(besideTheOwner.x, besideTheOwner.y, besideTheOwner.z);
                    } else {
                        PendingCompanionCommandQueue.enqueue(server, companionId, owner.getUUID(), PendingCompanionCommandQueue.Action.SUMMON);
                    }
                    phase[0] = 3;
                    phaseStartedAt[0] = tick;
                    return;
                }
                if (phase[0] == 3) {
                    if (level.getEntity(companionId) instanceof CompanionEntity arrived && arrived.distanceToSqr(owner) < 100.0D) {
                        phase[0] = 4;
                        phaseStartedAt[0] = tick;
                    } else {
                        helper.assertTrue(tick - phaseStartedAt[0] < 250L, "the companion never reached its owner");
                    }
                    return;
                }
                if (tick - phaseStartedAt[0] >= WATCH_TICKS_AFTER_ARRIVAL) {
                    CompanionEntity arrived = (CompanionEntity) level.getEntity(companionId);
                    helper.assertTrue(arrived != null, "the companion left the level after it arrived");
                    double spawnedFromTheOwner = client.lastSpawnPosition(companionId).map(owner.position()::distanceTo).orElse(Double.MAX_VALUE);
                    helper.assertTrue(spawnedFromTheOwner < SPAWNED_WITHIN_BLOCKS_OF_THE_OWNER,
                            "the last spawn message must place the companion near its owner, but it was " + spawnedFromTheOwner
                                    + " blocks away; " + client.describe(companionId));
                    assertDrawnWhereItStands(helper, client, arrived);
                    cleanUp.run();
                    helper.succeed();
                }
            } catch (RuntimeException failure) {
                cleanUp.run();
                throw failure;
            }
        });
    }

    static void assertDrawnWhereItStands(GameTestHelper helper, EmulatedClient client, CompanionEntity companion) {
        UUID companionId = companion.getUUID();
        helper.assertTrue(client.shows(companionId), "the client has no entity for the companion; " + client.describe(companionId));
        double drawnFromTheServerPosition = client.drawnPosition(companionId).map(companion.position()::distanceTo).orElse(Double.MAX_VALUE);
        helper.assertTrue(drawnFromTheServerPosition < DRAWN_WITHIN_BLOCKS,
                "the client draws the companion " + drawnFromTheServerPosition + " blocks from where the server has it ("
                        + companion.position() + "); " + client.describe(companionId));
        helper.assertTrue(client.ticksEntity(companionId), "the client must tick the companion where it draws it; " + client.describe(companionId));
    }
}
