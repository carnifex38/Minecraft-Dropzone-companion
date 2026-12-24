package com.dorosz.dropzone.gametest;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.config.DropzoneServerConfig;
import com.dorosz.dropzone.config.HouseFrequency;
import com.dorosz.dropzone.entity.CombatStance;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionMode;
import com.dorosz.dropzone.entity.ModEntityTypes;
import com.dorosz.dropzone.entity.WorkJob;
import com.dorosz.dropzone.homebase.CompanionParty;
import com.dorosz.dropzone.worldgen.ConfiguredSpreadPlacement;

import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacement;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Dropzone.MODID)
@PrefixGameTestTemplate(false)
public final class ServerConfigGameTests {
    private ServerConfigGameTests() {}

    @GameTest(template = "empty")
    public static void theFollowerLimitOfTheServerStopsAThirdFollower(GameTestHelper helper) {
        OpenFloorScene scene = new OpenFloorScene(helper);
        ServerPlayer owner = scene.owner(8, 8);
        CompanionEntity first = scene.swordCompanion(owner, 4, 4, CombatStance.PASSIVE);
        CompanionEntity second = scene.swordCompanion(owner, 6, 4, CombatStance.PASSIVE);
        CompanionEntity third = scene.swordCompanion(owner, 8, 4, CombatStance.PASSIVE);
        for (CompanionEntity companion : java.util.List.of(first, second, third)) {
            companion.setMode(CompanionMode.STAY);
        }
        int before = DropzoneServerConfig.FOLLOWERS_PER_PLAYER.get();
        scene.finish(() -> {
            try {
                DropzoneServerConfig.FOLLOWERS_PER_PLAYER.set(2);
                helper.assertValueEqual(CompanionParty.followerLimit(), 2, "the follower limit the server set");
                helper.assertTrue(CompanionParty.tryJoin(first, owner) && CompanionParty.tryJoin(second, owner), "two followers join");
                helper.assertTrue(!CompanionParty.tryJoin(third, owner), "a third follower is refused at a limit of two");
                DropzoneServerConfig.FOLLOWERS_PER_PLAYER.set(1);
                helper.assertValueEqual(first.getMode(), CompanionMode.FOLLOW, "a lowered limit leaves current followers alone");
                helper.assertValueEqual(second.getMode(), CompanionMode.FOLLOW, "a lowered limit leaves current followers alone");
            } finally {
                DropzoneServerConfig.FOLLOWERS_PER_PLAYER.set(before);
            }
        });
    }

    @GameTest(template = "empty")
    public static void theCompanionLimitOfTheServerStopsTheNextClaimOnly(GameTestHelper helper) {
        OpenFloorScene scene = new OpenFloorScene(helper);
        ServerPlayer owner = scene.owner(8, 8);
        CompanionEntity owned = scene.swordCompanion(owner, 4, 4, CombatStance.PASSIVE);
        CompanionEntity stranger = ModEntityTypes.COMPANION.get().create(helper.getLevel());
        helper.assertTrue(stranger != null, "test setup: a companion is created");
        scene.stand(stranger, 9, 8);
        scene.add(stranger);
        int before = DropzoneServerConfig.COMPANIONS_PER_PLAYER.get();
        scene.finish(() -> {
            try {
                DropzoneServerConfig.COMPANIONS_PER_PLAYER.set(1);
                helper.assertTrue(!CompanionParty.mayClaimAnother(helper.getLevel().getServer(), owner.getUUID()), "a player at the limit may not claim another");
                stranger.mobInteract(owner, InteractionHand.MAIN_HAND);
                helper.assertTrue(!stranger.isTame(), "the companion beyond the limit stays unclaimed");
                helper.assertTrue(owned.isOwnedBy(owner), "the companion the player already had is left alone");
                DropzoneServerConfig.COMPANIONS_PER_PLAYER.set(0);
                stranger.mobInteract(owner, InteractionHand.MAIN_HAND);
                helper.assertTrue(stranger.isTame() && stranger.isOwnedBy(owner), "with no limit the companion is claimed");
            } finally {
                DropzoneServerConfig.COMPANIONS_PER_PLAYER.set(before);
            }
        });
    }

    @GameTest(template = "empty")
    public static void aJobTheServerTurnedOffDoesNotRunWhateverItsSwitchSays(GameTestHelper helper) {
        OpenFloorScene scene = new OpenFloorScene(helper);
        ServerPlayer owner = scene.owner(8, 8);
        CompanionEntity companion = scene.swordCompanion(owner, 4, 4, CombatStance.PASSIVE);
        companion.setJobEnabled(WorkJob.MINING, true);
        companion.setJobEnabled(WorkJob.FARMING, true);
        scene.finish(() -> {
            for (WorkJob job : WorkJob.values()) {
                helper.assertTrue(DropzoneServerConfig.allowsJob(job), job + " is allowed by default");
            }
            helper.assertTrue(companion.mayWork(WorkJob.MINING), "a job the server allows may run");
            try {
                DropzoneServerConfig.jobSwitch(WorkJob.MINING).set(false);
                helper.assertTrue(!companion.mayWork(WorkJob.MINING), "a job the server turned off may not run");
                helper.assertTrue(companion.isJobEnabled(WorkJob.MINING), "the companion's own switch is left as the player set it");
                helper.assertTrue(companion.mayWork(WorkJob.FARMING), "the other jobs still run");
            } finally {
                DropzoneServerConfig.jobSwitch(WorkJob.MINING).set(true);
            }
        });
    }

    @GameTest(template = "empty")
    public static void housesFollowTheFrequencyTheServerSet(GameTestHelper helper) {
        StructureSet houses = helper.getLevel().registryAccess().registryOrThrow(Registries.STRUCTURE_SET)
                .getOrThrow(ResourceKey.create(Registries.STRUCTURE_SET, ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "companion_spawns")));
        StructurePlacement loaded = houses.placement();
        helper.assertTrue(loaded instanceof ConfiguredSpreadPlacement, "the houses use the placement that reads the server's setting");
        ConfiguredSpreadPlacement placement = (ConfiguredSpreadPlacement) loaded;
        ChunkGeneratorStructureState state = helper.getLevel().getChunkSource().getGeneratorState();
        long seed = state.getLevelSeed();
        HouseFrequency before = DropzoneServerConfig.HOUSE_FREQUENCY.get();
        try {
            for (HouseFrequency frequency : new HouseFrequency[] {HouseFrequency.RARE, HouseFrequency.UNCOMMON, HouseFrequency.COMMON}) {
                DropzoneServerConfig.HOUSE_FREQUENCY.set(frequency);
                helper.assertValueEqual(placement.spacing(), frequency.spacingInChunks(), "the spacing at " + frequency);
                ChunkPos candidate = placement.getPotentialStructureChunk(seed, 0, 0);
                helper.assertTrue(candidate.x >= 0 && candidate.x < frequency.spacingInChunks() && candidate.z >= 0 && candidate.z < frequency.spacingInChunks(),
                        "the house of the first cell lies inside it at " + frequency + ": " + candidate);
                helper.assertTrue(placement.isStructureChunk(state, candidate.x, candidate.z), "that chunk is a house chunk at " + frequency);
            }
            ChunkPos rare = placement.getPotentialStructureChunk(seed, 0, 0);
            DropzoneServerConfig.HOUSE_FREQUENCY.set(HouseFrequency.OFF);
            helper.assertTrue(!placement.isStructureChunk(state, rare.x, rare.z), "with houses off no chunk is a house chunk");
        } finally {
            DropzoneServerConfig.HOUSE_FREQUENCY.set(before);
        }
        helper.succeed();
    }
}
