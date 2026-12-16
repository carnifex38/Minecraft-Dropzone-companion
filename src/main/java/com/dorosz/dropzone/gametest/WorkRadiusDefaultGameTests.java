package com.dorosz.dropzone.gametest;

import java.util.UUID;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.ModEntityTypes;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Dropzone.MODID)
@PrefixGameTestTemplate(false)
public final class WorkRadiusDefaultGameTests {
    private WorkRadiusDefaultGameTests() {}

    private static final int DEFAULT_WORK_RADIUS = 32;

    private static CompanionEntity newCompanion(GameTestHelper helper) {
        CompanionEntity companion = ModEntityTypes.COMPANION.get().create(helper.getLevel());
        helper.assertTrue(companion != null, "companion entity creation failed");
        companion.setUUID(UUID.randomUUID());
        return companion;
    }

    @GameTest(template = "empty", batch = "workRadiusDefault")
    public static void aNewCompanionStartsWithAThirtyTwoBlockWorkRadius(GameTestHelper helper) {
        helper.assertValueEqual(newCompanion(helper).getWorkRadius(), DEFAULT_WORK_RADIUS, "work radius of a new companion");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "workRadiusDefault")
    public static void releasingACompanionRestoresTheThirtyTwoBlockWorkRadius(GameTestHelper helper) {
        CompanionEntity companion = newCompanion(helper);
        companion.setWorkRadius(100);
        helper.assertValueEqual(companion.getWorkRadius(), 100, "test setup: the radius was not changed");
        companion.release();
        helper.assertValueEqual(companion.getWorkRadius(), DEFAULT_WORK_RADIUS, "work radius after release");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "workRadiusDefault")
    public static void aCompanionSavedWithAFortyEightBlockWorkRadiusKeepsIt(GameTestHelper helper) {
        CompanionEntity saved = newCompanion(helper);
        saved.setWorkRadius(48);
        CompoundTag tag = saved.saveWithoutId(new CompoundTag());
        CompanionEntity loaded = newCompanion(helper);
        loaded.load(tag);
        helper.assertValueEqual(loaded.getWorkRadius(), 48, "a saved work radius must survive the new default");
        helper.succeed();
    }
}
