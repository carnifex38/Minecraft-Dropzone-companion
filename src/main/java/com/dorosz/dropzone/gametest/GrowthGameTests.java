package com.dorosz.dropzone.gametest;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.ModEntityTypes;
import com.dorosz.dropzone.growth.GrowthService;
import com.dorosz.dropzone.growth.data.GrowthDefinitions;
import com.dorosz.dropzone.growth.data.GrowthLoader;
import com.dorosz.dropzone.growth.data.GrowthRegistry;
import com.dorosz.dropzone.growth.network.GrowthDefinitionsPayload;
import com.dorosz.dropzone.growth.state.CompanionGrowth;
import com.dorosz.dropzone.growth.state.CompanionGrowthTag;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;

import io.netty.buffer.Unpooled;
import io.netty.handler.codec.DecoderException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Dropzone.MODID)
@PrefixGameTestTemplate(false)
public final class GrowthGameTests {
    private static final int SHIPPED_PERK_COUNT = 32;
    private static final String GHOST_PERK = "addon:ghost_perk";

    private GrowthGameTests() {}

    private static void floor(GameTestHelper helper, int size) {
        BlockPos origin = helper.absolutePos(new BlockPos(0, 1, 0));
        for (BlockPos pos : BlockPos.betweenClosed(origin, origin.offset(size, 0, size))) {
            helper.getLevel().setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
        }
    }

    private static CompanionEntity companion(GameTestHelper helper) {
        CompanionEntity companion = ModEntityTypes.COMPANION.get().create(helper.getLevel());
        helper.assertTrue(companion != null, "companion creation failed");
        companion.setUUID(UUID.randomUUID());
        return companion;
    }

    private static CompanionEntity placedCompanion(GameTestHelper helper, BlockPos relative) {
        CompanionEntity companion = companion(helper);
        companion.setTame(true, false);
        BlockPos spot = helper.absolutePos(relative);
        companion.setPos(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
        helper.getLevel().addFreshEntity(companion);
        return companion;
    }

    private static void giveGrowth(CompanionEntity companion) {
        companion.growth().setCombatXp(910);
        companion.growth().setTreeOverride("addon:elves");
        companion.growth().recordPick("combat", 0, "dropzone:tough");
        companion.growth().recordPick("combat", 1, "dropzone:opening_strike");
        companion.growth().recordPick("heart", 0, "dropzone:eager");
        companion.growth().recordPick("combat", 2, GHOST_PERK);
    }

    private static void assertGrowthIntact(GameTestHelper helper, CompanionGrowth growth, String when) {
        helper.assertValueEqual(growth.combatXp(), 910, "Combat XP " + when);
        helper.assertValueEqual(growth.treeOverride(), "addon:elves", "tree override " + when);
        helper.assertValueEqual(growth.pickCount(), 4, "pick count " + when);
        helper.assertValueEqual(growth.pickAt("combat", 0), Optional.of("dropzone:tough"), "combat tier 0 " + when);
        helper.assertValueEqual(growth.pickAt("combat", 1), Optional.of("dropzone:opening_strike"), "combat tier 1 " + when);
        helper.assertValueEqual(growth.pickAt("heart", 0), Optional.of("dropzone:eager"), "heart tier 0 " + when);
        helper.assertValueEqual(growth.pickAt("combat", 2), Optional.of(GHOST_PERK), "the unknown perk id " + when);
    }

    private static CompanionEntity loadCopy(GameTestHelper helper, CompanionEntity source) {
        CompoundTag tag = source.saveWithoutId(new CompoundTag());
        CompanionEntity copy = companion(helper);
        copy.load(tag);
        return copy;
    }

    @GameTest(template = "empty")
    public static void theRegistryLoadsTheShippedGrowthDataFromTheDataPack(GameTestHelper helper) {
        GrowthDefinitions definitions = GrowthRegistry.definitions();
        helper.assertTrue(definitions.rules().enabled(), "the shipped rules should enable growth");
        helper.assertValueEqual(definitions.rules().maxLevel(), 50, "shipped maximum level");
        helper.assertValueEqual(definitions.perks().size(), SHIPPED_PERK_COUNT, "perk files read from the data pack");
        helper.assertTrue(definitions.defaultTree().isPresent(), "the default tree should load from the data pack");
        helper.assertTrue(definitions.revision() >= 1L, "a reload should have published a revision");
        helper.assertValueEqual(GrowthRegistry.revision(), definitions.revision(), "revision accessor");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aCompanionWithoutGrowthSavesNoGrowthTag(GameTestHelper helper) {
        CompoundTag tag = companion(helper).saveWithoutId(new CompoundTag());
        helper.assertFalse(tag.contains(CompanionGrowthTag.KEY), "an untouched companion must not grow the save file");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void growthStateRoundTripsThroughTheEntitySave(GameTestHelper helper) {
        CompanionEntity original = companion(helper);
        giveGrowth(original);
        CompoundTag tag = original.saveWithoutId(new CompoundTag());
        helper.assertTrue(tag.contains(CompanionGrowthTag.KEY, 10), "growth should be written as one compound tag");

        CompanionEntity copy = companion(helper);
        copy.load(tag);
        assertGrowthIntact(helper, copy.growth(), "after a save and load");

        CompoundTag second = copy.saveWithoutId(new CompoundTag());
        helper.assertValueEqual(second.getCompound(CompanionGrowthTag.KEY), tag.getCompound(CompanionGrowthTag.KEY),
                "a second save should write the same tag");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void loadingAnOlderSaveWithoutGrowthStartsAtLevelZero(GameTestHelper helper) {
        CompoundTag tag = companion(helper).saveWithoutId(new CompoundTag());
        tag.remove(CompanionGrowthTag.KEY);
        CompanionEntity loaded = companion(helper);
        loaded.growth().setCombatXp(500);
        loaded.load(tag);
        helper.assertTrue(loaded.growth().isEmpty(), "a save with no growth tag must load as an empty state");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aDamagedGrowthTagKeepsWhatItCanRead(GameTestHelper helper) {
        CompoundTag picks = new CompoundTag();
        CompoundTag combat = new CompoundTag();
        combat.putString("0", "dropzone:tough");
        combat.putInt("1", 7);
        combat.putString("two", "dropzone:fierce");
        combat.put("3", StringTag.valueOf("dropzone:momentum"));
        picks.put("combat", combat);
        picks.putString("heart", "not a compound");
        CompoundTag growthTag = new CompoundTag();
        growthTag.putString("CombatXp", "not a number");
        growthTag.put("Picks", picks);

        CompanionGrowth loaded = CompanionGrowthTag.load(growthTag);
        helper.assertValueEqual(loaded.combatXp(), 0, "an unreadable Combat XP falls back to zero");
        helper.assertValueEqual(loaded.pickAt("combat", 0), Optional.of("dropzone:tough"), "the readable pick");
        helper.assertValueEqual(loaded.pickAt("combat", 3), Optional.of("dropzone:momentum"), "a pick stored as a plain string tag");
        helper.assertValueEqual(loaded.pickCount(), 2, "picks with a number value or a non-numeric tier are dropped");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void anUnknownPerkIdIsPreservedAndResolvesOnceThePerkAppears(GameTestHelper helper) {
        CompanionEntity original = companion(helper);
        original.growth().recordPick("combat", 0, GHOST_PERK);

        Map<String, JsonElement> rules = Map.of("dropzone:default", JsonParser.parseString("{\"format\": 1}"));
        Map<String, JsonElement> tree = Map.of("dropzone:default", JsonParser.parseString("""
                {"format": 1, "tracks": [{"id": "combat", "meter": "combat_level", "tiers": [
                  {"unlock": 5, "slots": [{"lane": "all", "options": [{"perk": "addon:ghost_perk"}, {"perk": "addon:other"}]}]}
                ]}]}
                """));
        Map<String, JsonElement> otherOnly = Map.of("addon:other", JsonParser.parseString("{\"format\": 1, \"effects\": []}"));
        Map<String, JsonElement> both = Map.of(
                "addon:other", JsonParser.parseString("{\"format\": 1, \"effects\": []}"),
                GHOST_PERK, JsonParser.parseString("{\"format\": 1, \"effects\": []}")
        );

        GrowthDefinitions without = GrowthLoader.load(rules, otherOnly, tree, mod -> true).definitions();
        helper.assertFalse(without.isPerkUsable(GHOST_PERK), "the perk file is absent, so the pick must be inert");
        helper.assertTrue(without.defaultTree().isPresent(), "a tree naming an absent perk is kept");

        CompanionEntity reloaded = loadCopy(helper, original);
        helper.assertValueEqual(reloaded.growth().pickAt("combat", 0), Optional.of(GHOST_PERK),
                "an inert pick must survive a save and load untouched");

        GrowthDefinitions with = GrowthLoader.load(rules, both, tree, mod -> true).definitions();
        helper.assertTrue(with.isPerkUsable(GHOST_PERK), "the same stored id resolves once the perk file appears");
        helper.assertValueEqual(reloaded.growth().pickAt("combat", 0), Optional.of(GHOST_PERK), "the stored pick is unchanged");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void growthStateSurvivesReleasingTheCompanion(GameTestHelper helper) {
        CompanionEntity companion = companion(helper);
        giveGrowth(companion);
        companion.release();
        assertGrowthIntact(helper, companion.growth(), "after release");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void growthStateSurvivesTheDimensionTravelRestore(GameTestHelper helper) {
        CompanionEntity companion = companion(helper);
        giveGrowth(companion);
        CompanionEntity arrived = companion(helper);
        arrived.restoreFrom(companion);
        assertGrowthIntact(helper, arrived.growth(), "after the entity restore a dimension change performs");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void growthStateSurvivesDeathRecovery(GameTestHelper helper) {
        floor(helper, 10);
        CompanionEntity companion = placedCompanion(helper, new BlockPos(2, 2, 2));
        giveGrowth(companion);
        BlockPos home = helper.absolutePos(new BlockPos(8, 2, 8));
        companion.setHomePos(home, helper.getLevel().dimension());

        Mob zombie = EntityType.ZOMBIE.create(helper.getLevel());
        helper.assertTrue(zombie != null, "zombie creation failed");
        zombie.setPos(companion.getX() + 1.0, companion.getY(), companion.getZ());
        helper.getLevel().addFreshEntity(zombie);

        companion.hurt(companion.damageSources().mobAttack(zombie), companion.getMaxHealth() + 100.0F);

        helper.assertTrue(companion.isAlive(), "death recovery should have kept the companion alive");
        assertGrowthIntact(helper, companion.growth(), "after death recovery");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void theDefinitionsPayloadRoundTripsThroughItsStreamCodec(GameTestHelper helper) {
        GrowthDefinitionsPayload sent = GrowthDefinitionsPayload.of(GrowthRegistry.definitions());
        helper.assertValueEqual(sent.perks().size(), SHIPPED_PERK_COUNT, "perks in the payload");
        helper.assertValueEqual(sent.trees().size(), 1, "trees in the payload");

        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        GrowthDefinitionsPayload.STREAM_CODEC.encode(buffer, sent);
        GrowthDefinitionsPayload received = GrowthDefinitionsPayload.STREAM_CODEC.decode(buffer);
        helper.assertValueEqual(received, sent, "the decoded payload");
        helper.assertValueEqual(buffer.readableBytes(), 0, "bytes left over after decoding");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void theDefinitionsPayloadRefusesAnAbsurdListLength(GameTestHelper helper) {
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        buffer.writeVarLong(1L);
        buffer.writeBoolean(true);
        buffer.writeVarInt(50);
        buffer.writeVarInt(GrowthDefinitionsPayload.MAX_ENTRIES + 1);
        boolean refused = false;
        try {
            GrowthDefinitionsPayload.STREAM_CODEC.decode(buffer);
        } catch (DecoderException expected) {
            refused = true;
        }
        helper.assertTrue(refused, "a list longer than the limit must be rejected instead of allocated");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void theDebugCommandsExistOnlyInADevelopmentBuildAndTheProfilerAlways(GameTestHelper helper) {
        var dropzone = helper.getLevel().getServer().getCommands().getDispatcher().getRoot().getChild("dropzone");
        helper.assertTrue(dropzone != null && dropzone.getChild("debugprofile") != null, "debugprofile must be in every build");
        helper.assertTrue(com.dorosz.dropzone.BuildKind.hasDebugTools(), "the tests must run against a development build");
        for (String name : java.util.List.of("debugpath", "debugcombat", "debugstraight", "debugmining", "debugbark", "debugkiting",
                "debugbarkforce", "debugpersonality", "debugnotice", "debugsparbout", "debugrelationship", "growth")) {
            helper.assertTrue(dropzone.getChild(name) != null, name + " must be in a development build");
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    @SuppressWarnings("removal")
    public static void theGrowthCommandGrantsExperiencePicksAndClears(GameTestHelper helper) {
        floor(helper, 10);
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        BlockPos spot = helper.absolutePos(new BlockPos(5, 2, 5));
        owner.setPos(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
        CompanionEntity companion = placedCompanion(helper, new BlockPos(4, 2, 5));
        companion.setOwnerUUID(owner.getUUID());
        CommandSourceStack source = owner.createCommandSourceStack().withPermission(2);
        var commands = helper.getLevel().getServer().getCommands();

        commands.performPrefixedCommand(source, "dropzone growth xp 55");
        helper.assertValueEqual(companion.growth().combatXp(), 55, "Combat XP after the xp command");

        commands.performPrefixedCommand(source, "dropzone growth pick combat 1 0 0");
        helper.assertValueEqual(companion.growth().pickCount(), 0, "a pick on a locked tier must be refused");

        commands.performPrefixedCommand(source, "dropzone growth pick combat 0 0 1");
        helper.assertValueEqual(companion.growth().pickAt("combat", 0), Optional.of("dropzone:fierce"), "the accepted pick");

        commands.performPrefixedCommand(source, "dropzone growth pick heart 0 0 0");
        helper.assertValueEqual(companion.growth().pickAt("heart", 0), Optional.empty(), "a Heart tier needs the Friend bond tier");
        companion.adjustRelationshipPoints(owner.getUUID(), 150);
        commands.performPrefixedCommand(source, "dropzone growth pick heart 0 0 0");
        helper.assertValueEqual(companion.growth().pickAt("heart", 0), Optional.of("dropzone:eager"), "the Heart pick once Friend");

        commands.performPrefixedCommand(source, "dropzone growth dump");

        commands.performPrefixedCommand(source, "dropzone growth clear");
        helper.assertValueEqual(companion.growth().pickCount(), 0, "picks after clear");
        helper.assertValueEqual(companion.growth().combatXp(), 55, "clear keeps Combat XP");
        helper.succeed();
    }

    @GameTest(template = "empty")
    @SuppressWarnings("removal")
    public static void theGrowthCommandNeedsOperatorPermission(GameTestHelper helper) {
        floor(helper, 10);
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        BlockPos spot = helper.absolutePos(new BlockPos(5, 2, 5));
        owner.setPos(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
        CompanionEntity companion = placedCompanion(helper, new BlockPos(4, 2, 5));
        companion.setOwnerUUID(owner.getUUID());
        CommandSourceStack source = owner.createCommandSourceStack().withPermission(0);

        helper.getLevel().getServer().getCommands().performPrefixedCommand(source, "dropzone growth xp 55");
        helper.assertValueEqual(companion.growth().combatXp(), 0, "a player without permission must not grant XP");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void experienceIsCappedAtTheConfiguredMaximumLevel(GameTestHelper helper) {
        CompanionEntity companion = companion(helper);
        int total = GrowthService.addCombatXp(companion, 2_000_000).xpAfter();
        helper.assertValueEqual(total, 5345, "XP stops at the cost of level 50");
        helper.assertValueEqual(GrowthService.combatLevel(companion.growth(), GrowthRegistry.definitions()), 50, "level at the cap");
        helper.succeed();
    }
}
