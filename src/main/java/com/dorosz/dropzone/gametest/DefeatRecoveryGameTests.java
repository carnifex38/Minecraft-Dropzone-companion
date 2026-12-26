package com.dorosz.dropzone.gametest;

import java.util.List;
import java.util.UUID;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.chat.DialogueCategory;
import com.dorosz.dropzone.chat.NearbyCompanionResolver;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionMode;
import com.dorosz.dropzone.entity.DefeatRecovery;
import com.dorosz.dropzone.entity.ModEntityTypes;
import com.dorosz.dropzone.homebase.CompanionDeathRecoveryListener;
import com.dorosz.dropzone.homebase.CompanionListing;
import com.dorosz.dropzone.homebase.CompanionRegistry;
import com.dorosz.dropzone.homebase.DefeatMessages;
import com.dorosz.dropzone.homebase.DefeatRecoveryNotices;
import com.dorosz.dropzone.homebase.PendingCompanionCommandQueue;
import com.dorosz.dropzone.homebase.SummonReadiness;
import com.dorosz.dropzone.network.CompanionListPayload;

import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Dropzone.MODID)
@PrefixGameTestTemplate(false)
public final class DefeatRecoveryGameTests {
    private DefeatRecoveryGameTests() {}

    private static final float MORE_THAN_ANY_HEALTH = 1000.0F;
    private static final int QUEUE_SETTLE_TICKS = 10;
    private static final int BLOCKS_BELOW_THE_WORLD_WHERE_THE_VOID_HURTS = 70;

    private static void defeat(CompanionEntity companion) {
        companion.hurt(companion.damageSources().generic(), MORE_THAN_ANY_HEALTH);
    }

    private static CompanionListPayload.Entry listed(MinecraftServer server, ServerPlayer owner, UUID companionId) {
        return CompanionListing.build(server, owner).entries().stream()
                .filter(entry -> entry.companionId().equals(companionId))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("the companion is missing from its owner's list"));
    }

    @GameTest(template = "empty", timeoutTicks = 400, batch = "farRecall")
    public static void aDefeatedCompanionWithAHomeRecoversThereAndWaitsAMinuteForSummon(GameTestHelper helper) {
        SummonTestSupport.layFloor(helper);
        ServerLevel level = helper.getLevel();
        MinecraftServer server = level.getServer();
        ServerPlayer owner = SummonTestSupport.ownerAt(helper, 2, 2);
        EmulatedClient client = EmulatedClient.watching(owner);
        CompanionEntity companion = SummonTestSupport.ownedCompanion(helper, owner, SummonTestSupport.standingAt(helper, 5, 5));
        UUID companionId = companion.getUUID();
        BlockPos home = helper.absolutePos(new BlockPos(13, 2, 13));
        companion.setHomePos(home, level.dimension());
        long[] summonedAt = {-1L};
        helper.onEachTick(() -> {
            client.tick();
            long tick = helper.getTick();
            try {
                if (tick == 20L) {
                    defeat(companion);
                    helper.assertTrue(companion.isAlive(), "a defeat must not kill a companion");
                    helper.assertValueEqual(companion.blockPosition(), home, "where a defeated companion with a Home recovers");
                    helper.assertValueEqual(companion.getMode(), CompanionMode.HOME, "mode after going home to recover");
                    helper.assertFalse(companion.isAwayRecovering(), "a companion with a Home stays in the world");
                    helper.assertValueEqual(companion.summonReadyAt(), level.getGameTime() + DefeatRecovery.SUMMON_WAIT_WITH_HOME_TICKS,
                            "when Summon opens again after a defeat with a Home");
                    helper.assertValueEqual(listed(server, owner, companionId).summonReadyAt(), companion.summonReadyAt(),
                            "the Companions window entry carries the same time");
                    helper.assertTrue(SummonReadiness.refuseWhileRecovering(server, owner, companionId), "Summon must be refused during the wait");
                    ServerPlayer stranger = SummonTestSupport.ownerAt(helper, 14, 2);
                    helper.assertFalse(SummonReadiness.refuseWhileRecovering(server, stranger, companionId),
                            "a player who does not own the companion is told nothing about its recovery");
                    PendingCompanionCommandQueue.enqueue(server, companionId, owner.getUUID(), PendingCompanionCommandQueue.Action.SUMMON);
                }
                if (tick == 20L + QUEUE_SETTLE_TICKS) {
                    helper.assertTrue(companion.distanceToSqr(Vec3.atBottomCenterOf(home)) < 9.0D,
                            "a Summon that reaches the queue during the wait must leave the companion at home");
                    helper.assertValueEqual(companion.getMode(), CompanionMode.HOME, "mode after a refused Summon");
                    helper.assertValueEqual(client.chatCount(DefeatMessages.DEFEATED_AT_HOME), 1L, "defeat messages for a companion with a Home");
                    helper.assertValueEqual(client.chatCount(DefeatMessages.HOME_TIP) + client.chatCount(DefeatMessages.HOME_TIP_SNEAKING), 0L, "Home tips for a companion that has a Home");
                    helper.assertValueEqual(client.chatCount(DefeatMessages.STILL_RECOVERING), 2L, "refusals, one direct and one from the queue");
                    FarTeleportVisibilityGameTests.assertDrawnWhereItStands(helper, client, companion);
                    companion.delaySummonUntil(level.getGameTime());
                    helper.assertFalse(SummonReadiness.refuseWhileRecovering(server, owner, companionId), "Summon opens when the wait is over");
                    PendingCompanionCommandQueue.enqueue(server, companionId, owner.getUUID(), PendingCompanionCommandQueue.Action.SUMMON);
                    summonedAt[0] = tick;
                }
                if (summonedAt[0] >= 0L && tick == summonedAt[0] + QUEUE_SETTLE_TICKS) {
                    helper.assertTrue(companion.distanceToSqr(owner) < 36.0D, "a Summon after the wait brings the companion to its owner");
                    helper.assertValueEqual(companion.getMode(), CompanionMode.FOLLOW, "mode after a Summon");
                    CompanionRegistry.forget(server, companionId);
                    helper.succeed();
                }
            } catch (RuntimeException failure) {
                CompanionRegistry.forget(server, companionId);
                throw failure;
            }
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400, batch = "farRecall")
    public static void aDefeatedCompanionWithoutAHomeGoesAwayUntilSummoned(GameTestHelper helper) {
        SummonTestSupport.layFloor(helper);
        ServerLevel level = helper.getLevel();
        MinecraftServer server = level.getServer();
        ServerPlayer owner = SummonTestSupport.ownerAt(helper, 2, 2);
        EmulatedClient client = EmulatedClient.watching(owner);
        CompanionEntity companion = SummonTestSupport.ownedCompanion(helper, owner, SummonTestSupport.standingAt(helper, 12, 12));
        UUID companionId = companion.getUUID();
        Zombie zombie = EntityType.ZOMBIE.create(level);
        helper.assertTrue(zombie != null, "test setup: zombie creation failed");
        Vec3 zombieSpot = SummonTestSupport.standingAt(helper, 14, 14);
        zombie.setPos(zombieSpot.x, zombieSpot.y, zombieSpot.z);
        zombie.setPersistenceRequired();
        zombie.setNoAi(true);
        level.addFreshEntity(zombie);
        Vec3[] awaySpot = {Vec3.ZERO};
        long[] summonedAt = {-1L};
        Runnable cleanUp = () -> {
            CompanionRegistry.forget(server, companionId);
            zombie.discard();
        };
        helper.onEachTick(() -> {
            client.tick();
            long tick = helper.getTick();
            try {
                if (tick == 20L) {
                    helper.assertTrue(client.shows(companionId), "test setup: the client must know the companion before the defeat");
                    helper.assertTrue(zombie.canAttack(companion), "test setup: a zombie may attack a companion that is not away");
                    helper.assertTrue(companion.speakLine(owner, DialogueCategory.EVENT_BARK, "event.respawn").isPresent(),
                            "test setup: a companion that is not away speaks");
                    defeat(companion);
                    helper.assertTrue(companion.isAlive(), "a defeat must not kill a companion");
                    helper.assertTrue(companion.isAwayRecovering(), "a defeated companion without a Home goes away");
                    helper.assertValueEqual(companion.getHealth(), companion.getMaxHealth(), "health while away");
                    helper.assertValueEqual(companion.getMode(), CompanionMode.STAY, "mode while away, so the party slot is free");
                    helper.assertValueEqual(companion.summonReadyAt(), level.getGameTime() + DefeatRecovery.SUMMON_WAIT_WITHOUT_HOME_TICKS,
                            "when Summon opens after a defeat without a Home");
                    CompanionListPayload.Entry entry = listed(server, owner, companionId);
                    helper.assertTrue(entry.awayRecovering(), "the Companions window entry says the companion is away");
                    helper.assertValueEqual(entry.summonReadyAt(), companion.summonReadyAt(), "the Companions window entry carries the same time");
                    awaySpot[0] = companion.position();
                }
                if (tick == 30L) {
                    helper.assertFalse(client.shows(companionId), "an away companion must be gone from the client; " + client.describe(companionId));
                    helper.assertValueEqual(client.chatCount(DefeatMessages.DEFEATED_WITHOUT_HOME), 1L, "defeat messages without a Home");
                    helper.assertValueEqual(client.chatCount(DefeatMessages.HOME_TIP_SNEAKING), 1L, "Home tips after a defeat without a Home");
                    helper.assertFalse(zombie.canAttack(companion), "a monster must not be able to pick an away companion as its target");
                    helper.assertFalse(companion.hurt(companion.damageSources().mobAttack(zombie), 5.0F), "an away companion takes no damage");
                    helper.assertFalse(companion.isPickable(), "an away companion cannot be hit or clicked");
                    helper.assertFalse(companion.isPushable(), "an away companion cannot be pushed");
                    helper.assertFalse(NearbyCompanionResolver.ownedNearby(owner).contains(companion), "chat orders must not reach an away companion");
                    helper.assertTrue(companion.speakLine(owner, DialogueCategory.EVENT_BARK, "event.respawn").isEmpty(), "an away companion says nothing");
                    companion.setMode(CompanionMode.FOLLOW);
                    helper.assertValueEqual(companion.getMode(), CompanionMode.STAY, "a mode order must not reach an away companion");
                    companion.setDeltaMovement(0.0D, 1.0D, 0.0D);
                    helper.assertTrue(SummonReadiness.refuseWhileRecovering(server, owner, companionId), "Summon must be refused during the wait");
                    PendingCompanionCommandQueue.enqueue(server, companionId, owner.getUUID(), PendingCompanionCommandQueue.Action.SUMMON);
                }
                if (tick == 30L + QUEUE_SETTLE_TICKS) {
                    helper.assertTrue(companion.isAwayRecovering(), "a Summon that reaches the queue during the wait must leave the companion away");
                    helper.assertValueEqual(companion.position(), awaySpot[0], "an away companion does not move");
                    PendingCompanionCommandQueue.enqueue(server, companionId, owner.getUUID(), PendingCompanionCommandQueue.Action.HOME);
                }
                if (tick == 30L + 2 * QUEUE_SETTLE_TICKS) {
                    helper.assertTrue(companion.isAwayRecovering(), "Send home must leave the companion away");
                    helper.assertValueEqual(client.chatCount(DefeatMessages.AWAY_SUMMON_FIRST), 1L, "Send home refusals for an away companion");
                    helper.assertValueEqual(client.chatCount(DefeatMessages.READY_TO_SUMMON), 0L, "ready messages before the wait is over");
                    companion.delaySummonUntil(level.getGameTime());
                    DefeatRecoveryNotices.tellOwnersWhoseCompanionsAreReady(server);
                    DefeatRecoveryNotices.tellOwnersWhoseCompanionsAreReady(server);
                }
                if (tick == 30L + 3 * QUEUE_SETTLE_TICKS) {
                    helper.assertValueEqual(client.chatCount(DefeatMessages.READY_TO_SUMMON), 1L, "ready messages once the wait is over");
                    helper.assertTrue(companion.isAwayRecovering(), "a ready companion stays away until it is summoned");
                    helper.assertFalse(client.shows(companionId), "a ready companion stays hidden until it is summoned");
                    PendingCompanionCommandQueue.enqueue(server, companionId, owner.getUUID(), PendingCompanionCommandQueue.Action.SUMMON);
                    summonedAt[0] = tick;
                }
                if (summonedAt[0] >= 0L && tick == summonedAt[0] + 2 * QUEUE_SETTLE_TICKS) {
                    helper.assertFalse(companion.isAwayRecovering(), "Summon brings an away companion back");
                    helper.assertTrue(companion.distanceToSqr(owner) < 36.0D, "a summoned companion stands by its owner");
                    helper.assertValueEqual(companion.getMode(), CompanionMode.FOLLOW, "mode after a Summon");
                    helper.assertTrue(zombie.canAttack(companion), "a returned companion can be attacked again");
                    helper.assertFalse(listed(server, owner, companionId).awayRecovering(), "the Companions window entry after the return");
                    FarTeleportVisibilityGameTests.assertDrawnWhereItStands(helper, client, companion);
                    cleanUp.run();
                    helper.succeed();
                }
            } catch (RuntimeException failure) {
                cleanUp.run();
                throw failure;
            }
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aFallIntoTheVoidSendsACompanionHome(GameTestHelper helper) {
        SummonTestSupport.layFloor(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = SummonTestSupport.ownerAt(helper, 2, 2);
        CompanionEntity companion = SummonTestSupport.ownedCompanion(helper, owner, SummonTestSupport.standingAt(helper, 5, 5));
        UUID companionId = companion.getUUID();
        BlockPos home = helper.absolutePos(new BlockPos(13, 2, 13));
        companion.setHomePos(home, level.dimension());
        companion.setNoAi(true);
        companion.moveTo(companion.getX(), level.getMinBuildHeight() - BLOCKS_BELOW_THE_WORLD_WHERE_THE_VOID_HURTS, companion.getZ());
        helper.succeedWhen(() -> {
            try {
                helper.assertTrue(companion.isAlive(), "the void must not kill a companion");
                helper.assertValueEqual(companion.blockPosition(), home, "where a companion that fell into the void ends up");
                helper.assertValueEqual(companion.getMode(), CompanionMode.HOME, "mode after the void sent the companion home");
                helper.assertTrue(companion.summonReadyAt() > level.getGameTime(), "the void counts as a defeat, so Summon waits");
            } finally {
                if (companion.blockPosition().equals(home) || !companion.isAlive()) {
                    CompanionRegistry.forget(level.getServer(), companionId);
                }
            }
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aFallIntoTheVoidWithoutAHomeSendsACompanionAway(GameTestHelper helper) {
        SummonTestSupport.layFloor(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = SummonTestSupport.ownerAt(helper, 2, 2);
        CompanionEntity companion = SummonTestSupport.ownedCompanion(helper, owner, SummonTestSupport.standingAt(helper, 5, 5));
        UUID companionId = companion.getUUID();
        companion.setNoAi(true);
        companion.moveTo(companion.getX(), level.getMinBuildHeight() - BLOCKS_BELOW_THE_WORLD_WHERE_THE_VOID_HURTS, companion.getZ());
        long[] wentAwayAt = {-1L};
        Vec3[] awaySpot = {Vec3.ZERO};
        helper.onEachTick(() -> {
            long tick = helper.getTick();
            try {
                helper.assertTrue(companion.isAlive(), "the void must not kill a companion");
                if (wentAwayAt[0] < 0L) {
                    if (companion.isAwayRecovering()) {
                        wentAwayAt[0] = tick;
                        awaySpot[0] = companion.position();
                        helper.assertTrue(companion.getY() >= level.getMinBuildHeight(), "an away companion is lifted out of the void, but stands at y " + companion.getY());
                    } else {
                        helper.assertTrue(tick < 100L, "the void never defeated the companion");
                    }
                    return;
                }
                if (tick == wentAwayAt[0] + 60L) {
                    helper.assertTrue(companion.isAwayRecovering(), "the companion stays away");
                    helper.assertValueEqual(companion.position(), awaySpot[0], "an away companion does not keep falling");
                    helper.assertValueEqual(companion.getHealth(), companion.getMaxHealth(), "health after a minute of ticks away");
                    CompanionRegistry.forget(level.getServer(), companionId);
                    companion.discard();
                    helper.succeed();
                }
            } catch (RuntimeException failure) {
                CompanionRegistry.forget(level.getServer(), companionId);
                companion.discard();
                throw failure;
            }
        });
    }

    @GameTest(template = "empty")
    public static void onlyTheKillCommandEndsACompanionForGood(GameTestHelper helper) {
        SummonTestSupport.layFloor(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = SummonTestSupport.ownerAt(helper, 2, 2);
        CompanionEntity present = SummonTestSupport.ownedCompanion(helper, owner, SummonTestSupport.standingAt(helper, 5, 5));
        CompanionEntity away = SummonTestSupport.ownedCompanion(helper, owner, SummonTestSupport.standingAt(helper, 9, 9));
        try {
            helper.assertTrue(CompanionDeathRecoveryListener.diesForGood(present.damageSources().genericKill()), "the kill command is final");
            helper.assertFalse(CompanionDeathRecoveryListener.diesForGood(present.damageSources().fellOutOfWorld()), "the void is a defeat, not a death");
            helper.assertFalse(CompanionDeathRecoveryListener.diesForGood(present.damageSources().generic()), "ordinary damage is a defeat, not a death");
            defeat(away);
            helper.assertTrue(away.isAwayRecovering(), "test setup: the second companion is away");
            present.kill();
            away.kill();
            helper.assertTrue(present.isDeadOrDying(), "the kill command kills a companion");
            helper.assertTrue(away.isDeadOrDying(), "the kill command kills an away companion too");
        } finally {
            for (CompanionEntity companion : new CompanionEntity[] {present, away}) {
                CompanionRegistry.forget(level.getServer(), companion.getUUID());
                companion.discard();
            }
            level.getEntitiesOfClass(ItemEntity.class, present.getBoundingBox().inflate(16.0D)).forEach(Entity::discard);
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aCompanionGoneForGoodLeavesItsOwnersSavedList(GameTestHelper helper) {
        SummonTestSupport.layFloor(helper);
        ServerLevel level = helper.getLevel();
        MinecraftServer server = level.getServer();
        ServerPlayer owner = SummonTestSupport.ownerAt(helper, 2, 2);
        CompanionEntity killed = SummonTestSupport.ownedCompanion(helper, owner, SummonTestSupport.standingAt(helper, 5, 5));
        CompanionEntity deleted = SummonTestSupport.ownedCompanion(helper, owner, SummonTestSupport.standingAt(helper, 9, 9));
        CompanionEntity defeated = SummonTestSupport.ownedCompanion(helper, owner, SummonTestSupport.standingAt(helper, 5, 9));
        Runnable cleanUp = () -> {
            for (CompanionEntity companion : new CompanionEntity[] {killed, deleted, defeated}) {
                CompanionRegistry.forget(server, companion.getUUID());
                companion.discard();
            }
            level.getEntitiesOfClass(ItemEntity.class, killed.getBoundingBox().inflate(16.0D)).forEach(Entity::discard);
        };
        try {
            for (CompanionEntity companion : new CompanionEntity[] {killed, deleted, defeated}) {
                helper.assertTrue(CompanionRegistry.entryOf(server, companion.getUUID()) != null, "test setup: every companion starts on the saved list");
            }
            deleted.discard();
            helper.assertTrue(CompanionRegistry.entryOf(server, deleted.getUUID()) == null, "a companion deleted outright leaves the saved list at once");
            defeat(defeated);
            killed.kill();
        } catch (RuntimeException failure) {
            cleanUp.run();
            throw failure;
        }
        helper.onEachTick(() -> {
            if (!killed.isRemoved()) {
                return;
            }
            try {
                helper.assertTrue(
                        CompanionRegistry.entryOf(server, killed.getUUID()) == null,
                        "a companion killed for good leaves the saved list once its body is gone"
                );
                helper.assertTrue(
                        CompanionRegistry.entryOf(server, defeated.getUUID()) != null,
                        "a defeated companion is still alive, so it stays on the saved list"
                );
            } finally {
                cleanUp.run();
            }
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void theRecoveryClockSurvivesSavingAndLoading(GameTestHelper helper) {
        SummonTestSupport.layFloor(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = SummonTestSupport.ownerAt(helper, 2, 2);
        CompanionEntity companion = SummonTestSupport.ownedCompanion(helper, owner, SummonTestSupport.standingAt(helper, 5, 5));
        try {
            defeat(companion);
            CompoundTag saved = companion.saveWithoutId(new CompoundTag());
            CompanionEntity loaded = ModEntityTypes.COMPANION.get().create(level);
            helper.assertTrue(loaded != null, "test setup: companion creation failed");
            loaded.load(saved);
            helper.assertTrue(loaded.isAwayRecovering(), "a loaded companion is still away");
            helper.assertValueEqual(loaded.summonReadyAt(), companion.summonReadyAt(), "the loaded Summon time");
            helper.assertValueEqual(loaded.getMode(), CompanionMode.STAY, "the loaded mode of an away companion");
        } finally {
            CompanionRegistry.forget(level.getServer(), companion.getUUID());
            companion.discard();
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void theCompanionListCarriesTheRecoveryClockThroughItsStreamCodec(GameTestHelper helper) {
        CompanionListPayload sent = new CompanionListPayload(List.of(new CompanionListPayload.Entry(
                UUID.randomUUID(), "Micchan", "skin", "", "minecraft:overworld", new BlockPos(1, 2, 3), false, false, 0, 0,
                CompanionMode.STAY, 20.0F, 20.0F, 123_456_789_012L, true, 3)));
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        CompanionListPayload.STREAM_CODEC.encode(buffer, sent);
        CompanionListPayload received = CompanionListPayload.STREAM_CODEC.decode(buffer);
        helper.assertValueEqual(received, sent, "the decoded companion list");
        helper.assertValueEqual(buffer.readableBytes(), 0, "bytes left over after decoding");
        helper.assertValueEqual(received.entries().get(0).ticksUntilSummon(123_456_788_012L), 1000L, "ticks until Summon from the decoded entry");
        helper.assertValueEqual(received.entries().get(0).picksWaiting(), 3, "picks waiting from the decoded entry");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 1500, batch = "farRecall")
    public static void aFarAwayCompanionKeepsItsRecoveryClockWhileItsChunkIsUnloaded(GameTestHelper helper) {
        SummonTestSupport.layFloor(helper);
        ServerLevel level = helper.getLevel();
        MinecraftServer server = level.getServer();
        ServerPlayer owner = SummonTestSupport.ownerAt(helper, 4, 4);
        EmulatedClient client = EmulatedClient.watching(owner);
        ChunkPos farChunk = new ChunkPos(560, 560);
        Vec3 farSpot = SummonTestSupport.platformInFarChunk(level, farChunk);
        UUID companionId = SummonTestSupport.ownedCompanion(helper, owner, farSpot).getUUID();
        int[] phase = {0};
        long[] phaseStartedAt = {0L};
        long[] summonReadyAt = {0L};
        Runnable cleanUp = () -> {
            CompanionRegistry.forget(server, companionId);
            level.setChunkForced(farChunk.x, farChunk.z, false);
        };
        helper.onEachTick(() -> {
            client.tick();
            long tick = helper.getTick();
            try {
                if (phase[0] == 0) {
                    if (tick >= 40L && level.getEntity(companionId) instanceof CompanionEntity companion) {
                        defeat(companion);
                        helper.assertTrue(companion.isAwayRecovering(), "test setup: the far companion is away");
                        summonReadyAt[0] = companion.summonReadyAt();
                        level.setChunkForced(farChunk.x, farChunk.z, false);
                        phase[0] = 1;
                        phaseStartedAt[0] = tick;
                    }
                    return;
                }
                if (phase[0] == 1) {
                    if (level.getEntity(companionId) != null || level.hasChunk(farChunk.x, farChunk.z)) {
                        helper.assertTrue(tick - phaseStartedAt[0] < 300L, "test setup: the far chunk never unloaded");
                        return;
                    }
                    CompanionRegistry.Entry stored = CompanionRegistry.entryOf(server, companionId);
                    helper.assertTrue(stored != null && stored.awayRecovering(), "the registry remembers that an unloaded companion is away");
                    helper.assertValueEqual(stored.summonReadyAt(), summonReadyAt[0], "the registry's Summon time for an unloaded companion");
                    CompanionListPayload.Entry entry = listed(server, owner, companionId);
                    helper.assertTrue(entry.awayRecovering(), "the Companions window entry for an unloaded away companion");
                    helper.assertValueEqual(entry.summonReadyAt(), summonReadyAt[0], "the Companions window time for an unloaded companion");
                    helper.assertTrue(SummonReadiness.refuseWhileRecovering(server, owner, companionId), "Summon is refused for an unloaded recovering companion");
                    helper.assertTrue(level.getEntity(companionId) == null, "a refused Summon must not load the companion");
                    level.setChunkForced(farChunk.x, farChunk.z, true);
                    phase[0] = 2;
                    phaseStartedAt[0] = tick;
                    return;
                }
                if (phase[0] == 2) {
                    if (level.getEntity(companionId) instanceof CompanionEntity reloaded) {
                        helper.assertTrue(reloaded.isAwayRecovering(), "a companion loaded from disk is still away");
                        helper.assertValueEqual(reloaded.summonReadyAt(), summonReadyAt[0], "the Summon time loaded from disk");
                        reloaded.delaySummonUntil(level.getGameTime());
                        PendingCompanionCommandQueue.enqueue(server, companionId, owner.getUUID(), PendingCompanionCommandQueue.Action.SUMMON);
                        phase[0] = 3;
                        phaseStartedAt[0] = tick;
                    } else {
                        helper.assertTrue(tick - phaseStartedAt[0] < 200L, "test setup: the far chunk never loaded again");
                    }
                    return;
                }
                if (phase[0] == 3) {
                    if (level.getEntity(companionId) instanceof CompanionEntity arrived && arrived.distanceToSqr(owner) < 100.0D) {
                        phase[0] = 4;
                        phaseStartedAt[0] = tick;
                    } else {
                        helper.assertTrue(tick - phaseStartedAt[0] < 250L, "the summoned companion never reached its owner");
                    }
                    return;
                }
                if (tick - phaseStartedAt[0] >= 60L) {
                    CompanionEntity arrived = (CompanionEntity) level.getEntity(companionId);
                    helper.assertTrue(arrived != null && !arrived.isAwayRecovering(), "the summoned companion is back");
                    helper.assertValueEqual(arrived.getMode(), CompanionMode.FOLLOW, "mode after the Summon");
                    FarTeleportVisibilityGameTests.assertDrawnWhereItStands(helper, client, arrived);
                    cleanUp.run();
                    helper.succeed();
                }
            } catch (RuntimeException failure) {
                cleanUp.run();
                throw failure;
            }
        });
    }
}
