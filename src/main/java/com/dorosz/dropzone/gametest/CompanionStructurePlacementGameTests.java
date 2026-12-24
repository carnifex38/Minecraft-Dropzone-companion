package com.dorosz.dropzone.gametest;

import java.util.List;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.worldgen.CompanionCampPiece;
import com.dorosz.dropzone.worldgen.CompanionHousePiece;
import com.dorosz.dropzone.worldgen.DesertHutPiece;
import com.dorosz.dropzone.worldgen.SnowyCabinPiece;

import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.TemplateStructurePiece;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Dropzone.MODID)
@PrefixGameTestTemplate(false)
public final class CompanionStructurePlacementGameTests {
    private CompanionStructurePlacementGameTests() {}

    private static final long SEED = 11L;
    private static final int ORIGIN_X = 16;
    private static final int ORIGIN_Y = 1;
    private static final int ORIGIN_Z = 16;
    private static final int MARGIN = 2;

    private interface PieceFactory {
        TemplateStructurePiece create(StructureTemplateManager templates, BlockPos origin, Rotation rotation);
    }

    private static final PieceFactory HOUSE = (templates, origin, rotation) -> new CompanionHousePiece(templates, origin, rotation);
    private static final PieceFactory CAMP = (templates, origin, rotation) -> new CompanionCampPiece(templates, origin, rotation);
    private static final PieceFactory DESERT_HUT = (templates, origin, rotation) -> new DesertHutPiece(templates, origin, rotation);
    private static final PieceFactory SNOWY_CABIN = (templates, origin, rotation) -> new SnowyCabinPiece(templates, origin, rotation);

    private static boolean passable(ServerLevel level, BlockPos pos) {
        return level.getBlockState(pos).getCollisionShape(level, pos).isEmpty();
    }

    private static void postProcessEveryChunkOf(ServerLevel level, TemplateStructurePiece piece) {
        BoundingBox pieceBox = piece.getBoundingBox();
        ChunkPos first = new ChunkPos(SectionPos.blockToSectionCoord(pieceBox.minX()), SectionPos.blockToSectionCoord(pieceBox.minZ()));
        ChunkPos last = new ChunkPos(SectionPos.blockToSectionCoord(pieceBox.maxX()), SectionPos.blockToSectionCoord(pieceBox.maxZ()));
        RandomSource random = RandomSource.create(SEED);
        ChunkPos.rangeClosed(first, last).forEach(chunk -> piece.postProcess(
                level,
                level.structureManager(),
                level.getChunkSource().getGenerator(),
                random,
                new BoundingBox(chunk.getMinBlockX(), level.getMinBuildHeight(), chunk.getMinBlockZ(), chunk.getMaxBlockX(), level.getMaxBuildHeight(), chunk.getMaxBlockZ()),
                chunk,
                piece.getLocatorPosition()
        ));
    }

    private static List<CompanionEntity> companionsAround(ServerLevel level, BoundingBox box) {
        return level.getEntitiesOfClass(CompanionEntity.class, AABB.of(box).inflate(MARGIN));
    }

    private static void clear(ServerLevel level, BoundingBox box) {
        for (BlockPos pos : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    private static void assertOneCompanionAtEveryRotation(GameTestHelper helper, String name, PieceFactory factory) {
        ServerLevel level = helper.getLevel();
        BlockPos origin = helper.absolutePos(new BlockPos(ORIGIN_X, ORIGIN_Y, ORIGIN_Z));
        for (Rotation rotation : Rotation.values()) {
            TemplateStructurePiece piece = factory.create(level.getStructureManager(), origin, rotation);
            BoundingBox pieceBox = piece.getBoundingBox();
            List<CompanionEntity> spawned = List.of();
            try {
                postProcessEveryChunkOf(level, piece);
                spawned = companionsAround(level, pieceBox);
                String where = name + " rotated " + rotation + " (box " + pieceBox + ")";
                helper.assertTrue(spawned.size() == 1, where + ": expected exactly one companion across every chunk it covers, found " + spawned.size());
                CompanionEntity companion = spawned.get(0);
                BlockPos feet = companion.blockPosition();
                helper.assertTrue(companion.getOwnerUUID() == null, where + ": she should belong to nobody");
                helper.assertTrue(companion.isAutoSkinEnabled(), where + ": she should pick her skin automatically");
                helper.assertTrue(pieceBox.isInside(feet), where + ": she should stand inside the structure, but is at " + feet);
                helper.assertTrue(passable(level, feet) && passable(level, feet.above()), where + ": she was placed inside a wall at " + feet);
                helper.assertTrue(!passable(level, feet.below()), where + ": there is no floor under her at " + feet);
            } finally {
                spawned.forEach(CompanionEntity::discard);
                clear(level, pieceBox);
            }
        }
        helper.succeed();
    }

    private static void assertNobodySpawnsWhenTheChunkLacksTheSpawnPoint(GameTestHelper helper, String name, PieceFactory factory) {
        ServerLevel level = helper.getLevel();
        BlockPos origin = helper.absolutePos(new BlockPos(ORIGIN_X, ORIGIN_Y, ORIGIN_Z));
        TemplateStructurePiece piece = factory.create(level.getStructureManager(), origin, Rotation.NONE);
        BoundingBox pieceBox = piece.getBoundingBox();
        List<CompanionEntity> spawned = List.of();
        try {
            BoundingBox cornerOnly = new BoundingBox(origin.getX(), origin.getY(), origin.getZ(), origin.getX() + 1, origin.getY() + 1, origin.getZ() + 1);
            piece.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), RandomSource.create(SEED), cornerOnly, new ChunkPos(origin), piece.getLocatorPosition());
            spawned = companionsAround(level, pieceBox);
            helper.assertTrue(spawned.isEmpty(), name + ": a chunk that does not hold the spawn point must not spawn her, or a structure over several chunks spawns several companions; found " + spawned.size());
        } finally {
            spawned.forEach(CompanionEntity::discard);
            clear(level, pieceBox);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void theCompanionHouseSpawnsExactlyOneCompanionInsideItAtEveryRotation(GameTestHelper helper) {
        assertOneCompanionAtEveryRotation(helper, "the companion house", HOUSE);
    }

    @GameTest(template = "empty")
    public static void theCompanionCampSpawnsExactlyOneCompanionInsideItAtEveryRotation(GameTestHelper helper) {
        assertOneCompanionAtEveryRotation(helper, "the companion camp", CAMP);
    }

    @GameTest(template = "empty")
    public static void aHouseChunkWithoutTheSpawnPointSpawnsNobody(GameTestHelper helper) {
        assertNobodySpawnsWhenTheChunkLacksTheSpawnPoint(helper, "the companion house", HOUSE);
    }

    @GameTest(template = "empty")
    public static void aCampChunkWithoutTheSpawnPointSpawnsNobody(GameTestHelper helper) {
        assertNobodySpawnsWhenTheChunkLacksTheSpawnPoint(helper, "the companion camp", CAMP);
    }

    @GameTest(template = "empty")
    public static void theDesertHutSpawnsExactlyOneCompanionInsideItAtEveryRotation(GameTestHelper helper) {
        assertOneCompanionAtEveryRotation(helper, "the desert hut", DESERT_HUT);
    }

    @GameTest(template = "empty")
    public static void aDesertHutChunkWithoutTheSpawnPointSpawnsNobody(GameTestHelper helper) {
        assertNobodySpawnsWhenTheChunkLacksTheSpawnPoint(helper, "the desert hut", DESERT_HUT);
    }

    @GameTest(template = "empty")
    public static void theSnowyCabinSpawnsExactlyOneCompanionInsideItAtEveryRotation(GameTestHelper helper) {
        assertOneCompanionAtEveryRotation(helper, "the snowy cabin", SNOWY_CABIN);
    }

    @GameTest(template = "empty")
    public static void aSnowyCabinChunkWithoutTheSpawnPointSpawnsNobody(GameTestHelper helper) {
        assertNobodySpawnsWhenTheChunkLacksTheSpawnPoint(helper, "the snowy cabin", SNOWY_CABIN);
    }
}
