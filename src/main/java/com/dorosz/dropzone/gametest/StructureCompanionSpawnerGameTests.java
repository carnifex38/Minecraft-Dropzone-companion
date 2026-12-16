package com.dorosz.dropzone.gametest;

import java.util.List;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.worldgen.StructureCompanionSpawner;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Dropzone.MODID)
@PrefixGameTestTemplate(false)
public final class StructureCompanionSpawnerGameTests {
    private StructureCompanionSpawnerGameTests() {}

    private static final long SEED = 7L;
    private static final double TOLERANCE = 0.001D;

    @GameTest(template = "empty")
    public static void aStructureCompanionIsSpawnedUnownedWithAutoSkinFacingTheRandomDirection(GameTestHelper helper) {
        BlockPos spot = helper.absolutePos(new BlockPos(8, 1, 8));
        float expectedYaw = RandomSource.create(SEED).nextFloat() * 360.0F;

        StructureCompanionSpawner.spawnAt(helper.getLevel(), RandomSource.create(SEED), spot);

        List<CompanionEntity> spawned = helper.getLevel().getEntitiesOfClass(CompanionEntity.class, new AABB(spot).inflate(1.5D));
        helper.assertTrue(spawned.size() == 1, "exactly one companion should stand at the spawn spot, found " + spawned.size());
        CompanionEntity companion = spawned.get(0);
        helper.assertTrue(companion.getOwnerUUID() == null, "a structure companion belongs to nobody until a player recruits her");
        helper.assertTrue(companion.isAutoSkinEnabled(), "a structure companion picks her skin automatically");
        helper.assertTrue(Math.abs(companion.getX() - (spot.getX() + 0.5D)) < TOLERANCE && Math.abs(companion.getZ() - (spot.getZ() + 0.5D)) < TOLERANCE,
                "she should stand in the middle of the spawn block, at " + companion.position());
        helper.assertTrue(Math.abs(companion.getYRot() - expectedYaw) < TOLERANCE,
                "her facing should come from the random source it was given: expected " + expectedYaw + " got " + companion.getYRot());
        helper.succeed();
    }
}
