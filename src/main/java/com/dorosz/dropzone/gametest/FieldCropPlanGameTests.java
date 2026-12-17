package com.dorosz.dropzone.gametest;

import java.util.List;
import java.util.Set;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.worksite.FieldCropPlan;
import com.dorosz.dropzone.worksite.FieldGeometry;

import io.netty.buffer.Unpooled;
import io.netty.handler.codec.DecoderException;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Dropzone.MODID)
@PrefixGameTestTemplate(false)
public final class FieldCropPlanGameTests {
    private FieldCropPlanGameTests() {}

    private static final ResourceLocation WHEAT = ResourceLocation.withDefaultNamespace("wheat");
    private static final ResourceLocation CARROTS = ResourceLocation.withDefaultNamespace("carrots");
    private static final ResourceLocation MELON_STEM = ResourceLocation.withDefaultNamespace("melon_stem");
    private static final ResourceLocation NETHER_WART = ResourceLocation.withDefaultNamespace("nether_wart");

    private static boolean rejectsWithDecoderException(Runnable read) {
        try {
            read.run();
            return false;
        } catch (DecoderException expected) {
            return true;
        }
    }

    @GameTest(template = "empty")
    public static void planGivesUnassignedSquaresTheDefaultCropAndKeepsPerSquareChoices(GameTestHelper helper) {
        FieldCropPlan plan = FieldCropPlan.unassigned();
        helper.assertFalse(plan.hasOverrides(), "an untouched plan has no overrides");
        helper.assertValueEqual(plan.cropAt(0, 0, WHEAT), WHEAT, "untouched centre");
        helper.assertValueEqual(plan.cropAt(-8, -8, WHEAT), WHEAT, "untouched corner");
        helper.assertValueEqual(plan.cropAt(7, 7, WHEAT), WHEAT, "untouched far corner");
        helper.assertTrue(plan.assignedCrop(2, 2) == null, "nothing is assigned yet");

        helper.assertTrue(plan.assign(1, -2, CARROTS), "assigning inside the grid works");
        helper.assertValueEqual(plan.cropAt(1, -2, WHEAT), CARROTS, "the assigned square");
        helper.assertValueEqual(plan.cropAt(1, -1, WHEAT), WHEAT, "its neighbour keeps the default");
        helper.assertValueEqual(plan.cropAt(0, -2, WHEAT), WHEAT, "its other neighbour keeps the default");
        helper.assertTrue(plan.hasOverrides(), "an assignment is an override");

        plan.leaveEmpty(3, 3);
        helper.assertTrue(plan.cropAt(3, 3, WHEAT) == null, "a square left empty has no crop even with a default");
        helper.assertTrue(plan.isLeftEmpty(3, 3), "the square reports it is left empty");
        helper.assertTrue(plan.assignedCrop(3, 3) == null, "a left-empty square has no assigned crop");
        helper.assertValueEqual(plan.cropAt(3, 2, WHEAT), WHEAT, "the square beside it is unaffected");

        plan.assign(3, 3, MELON_STEM);
        helper.assertValueEqual(plan.cropAt(3, 3, WHEAT), MELON_STEM, "assigning over an empty square fills it again");
        helper.assertFalse(plan.isLeftEmpty(3, 3), "the square is no longer left empty");

        helper.assertFalse(plan.assign(8, 0, CARROTS), "past the grid on the side is refused");
        helper.assertFalse(plan.assign(0, -9, CARROTS), "past the grid on the forward axis is refused");
        helper.assertFalse(FieldCropPlan.contains(8, 0), "side 8 is outside");
        helper.assertTrue(FieldCropPlan.contains(7, 7) && FieldCropPlan.contains(-8, -8), "the corners are inside");

        FieldCropPlan original = FieldCropPlan.unassigned();
        original.assign(0, 0, CARROTS);
        FieldCropPlan copy = original.copy();
        copy.assign(0, 0, MELON_STEM);
        copy.leaveEmpty(1, 1);
        helper.assertValueEqual(original.cropAt(0, 0, WHEAT), CARROTS, "the original keeps its crop");
        helper.assertValueEqual(original.cropAt(1, 1, WHEAT), WHEAT, "the original keeps its default square");
        helper.assertValueEqual(copy.cropAt(0, 0, WHEAT), MELON_STEM, "the copy changed");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void planListsTheCropsInsideTheFieldAndDropsRejectedOnes(GameTestHelper helper) {
        FieldCropPlan plan = FieldCropPlan.unassigned();
        plan.assign(-1, 1, CARROTS);
        plan.assign(1, 1, CARROTS);
        plan.assign(0, 0, MELON_STEM);
        plan.leaveEmpty(1, -1);
        plan.assign(5, 5, NETHER_WART);

        List<ResourceLocation> used = plan.usedCrops(3, 3, WHEAT);
        helper.assertValueEqual(Set.copyOf(used), Set.of(WHEAT, CARROTS, MELON_STEM), "crops inside a 3x3 field");
        helper.assertValueEqual(used.size(), 3, "each crop is listed once");

        FieldCropPlan allEmpty = FieldCropPlan.unassigned();
        for (int forward = -1; forward <= 1; forward++) {
            for (int side = -1; side <= 1; side++) {
                allEmpty.leaveEmpty(side, forward);
            }
        }
        helper.assertTrue(allEmpty.usedCrops(3, 3, WHEAT).isEmpty(), "a field left empty everywhere uses no crops");

        FieldCropPlan mixed = FieldCropPlan.unassigned();
        mixed.assign(0, 0, CARROTS);
        mixed.assign(1, 0, MELON_STEM);
        mixed.leaveEmpty(2, 0);
        FieldCropPlan kept = mixed.retaining(crop -> !crop.equals(CARROTS));
        helper.assertValueEqual(kept.cropAt(0, 0, WHEAT), WHEAT, "a rejected crop falls back to the default");
        helper.assertValueEqual(kept.cropAt(1, 0, WHEAT), MELON_STEM, "an accepted crop stays");
        helper.assertTrue(kept.cropAt(2, 0, WHEAT) == null, "an empty square stays empty");
        helper.assertValueEqual(kept.paletteCrops(), List.of(MELON_STEM), "the palette only keeps accepted crops");

        helper.assertValueEqual(FieldGeometry.sideMin(16), -8, "widest field, left edge");
        helper.assertValueEqual(FieldGeometry.sideMax(16), 7, "widest field, right edge");
        helper.assertValueEqual(FieldGeometry.forwardMin(16), -8, "longest field, back edge");
        helper.assertValueEqual(FieldGeometry.forwardMax(16), 7, "longest field, front edge");
        helper.assertValueEqual(FieldGeometry.sideMin(3), -1, "narrowest field, left edge");
        helper.assertValueEqual(FieldGeometry.sideMax(3), 1, "narrowest field, right edge");
        helper.assertValueEqual(FieldGeometry.forwardMin(4), -2, "even length, back edge");
        helper.assertValueEqual(FieldGeometry.forwardMax(4), 1, "even length, front edge");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void planSurvivesSaveAndLoadAndIgnoresDamagedData(GameTestHelper helper) {
        FieldCropPlan plan = FieldCropPlan.unassigned();
        plan.assign(-3, 2, CARROTS);
        plan.assign(4, -5, NETHER_WART);
        plan.leaveEmpty(0, 0);

        FieldCropPlan loaded = FieldCropPlan.load(plan.save(), crop -> true);
        helper.assertValueEqual(loaded.cropAt(-3, 2, WHEAT), CARROTS, "first crop after a reload");
        helper.assertValueEqual(loaded.cropAt(4, -5, WHEAT), NETHER_WART, "second crop after a reload");
        helper.assertTrue(loaded.cropAt(0, 0, WHEAT) == null, "the empty square after a reload");
        helper.assertValueEqual(loaded.cropAt(1, 1, WHEAT), WHEAT, "an untouched square after a reload");

        FieldCropPlan withGhost = FieldCropPlan.unassigned();
        withGhost.assign(0, 0, ResourceLocation.fromNamespaceAndPath("removedmod", "ghost_crop"));
        withGhost.assign(1, 0, CARROTS);
        FieldCropPlan sanitised = FieldCropPlan.load(withGhost.save(), crop -> crop.getNamespace().equals("minecraft"));
        helper.assertValueEqual(sanitised.cropAt(0, 0, WHEAT), WHEAT, "a crop from a removed mod becomes unassigned");
        helper.assertValueEqual(sanitised.cropAt(1, 0, WHEAT), CARROTS, "a vanilla crop is kept");

        helper.assertFalse(FieldCropPlan.load(new CompoundTag(), crop -> true).hasOverrides(), "an empty tag is an untouched plan");
        CompoundTag wrongSize = new CompoundTag();
        wrongSize.putByteArray("Cells", new byte[] {1, 2, 3});
        helper.assertFalse(FieldCropPlan.load(wrongSize, crop -> true).hasOverrides(), "a cell array of the wrong size is ignored");

        FieldCropPlan single = FieldCropPlan.unassigned();
        single.assign(0, 0, CARROTS);
        CompoundTag damaged = single.save();
        byte[] cells = damaged.getByteArray("Cells");
        cells[5] = 90;
        cells[6] = -50;
        damaged.putByteArray("Cells", cells);
        FieldCropPlan repaired = FieldCropPlan.load(damaged, crop -> true);
        helper.assertValueEqual(repaired.cropAt(0, 0, WHEAT), CARROTS, "the valid square survives damage elsewhere");
        helper.assertValueEqual(repaired.cropAt(-3, -8, WHEAT), WHEAT, "a cell pointing past the palette is treated as unassigned");
        helper.assertValueEqual(repaired.cropAt(-2, -8, WHEAT), WHEAT, "a cell with a nonsense negative value is treated as unassigned");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void planSurvivesTheNetworkAndTheServerRejectsMalformedPackets(GameTestHelper helper) {
        FieldCropPlan plan = FieldCropPlan.unassigned();
        plan.assign(2, 2, MELON_STEM);
        plan.assign(-1, 0, CARROTS);
        plan.leaveEmpty(3, -3);
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        plan.write(buffer);
        FieldCropPlan received = FieldCropPlan.read(buffer);
        helper.assertValueEqual(received.cropAt(2, 2, WHEAT), MELON_STEM, "first crop over the network");
        helper.assertValueEqual(received.cropAt(-1, 0, WHEAT), CARROTS, "second crop over the network");
        helper.assertTrue(received.cropAt(3, -3, WHEAT) == null, "the empty square over the network");
        helper.assertValueEqual(received.cropAt(0, 0, WHEAT), WHEAT, "an untouched square over the network");

        FriendlyByteBuf oversizedPalette = new FriendlyByteBuf(Unpooled.buffer());
        oversizedPalette.writeVarInt(FieldCropPlan.MAX_PALETTE + 1);
        helper.assertTrue(rejectsWithDecoderException(() -> FieldCropPlan.read(oversizedPalette)), "a palette over the limit must be rejected");

        FriendlyByteBuf wrongSquareCount = new FriendlyByteBuf(Unpooled.buffer());
        wrongSquareCount.writeVarInt(0);
        wrongSquareCount.writeByteArray(new byte[10]);
        helper.assertTrue(rejectsWithDecoderException(() -> FieldCropPlan.read(wrongSquareCount)), "the wrong number of squares must be rejected");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void planPaletteStopsGrowingAtItsLimit(GameTestHelper helper) {
        FieldCropPlan plan = FieldCropPlan.unassigned();
        for (int i = 0; i < FieldCropPlan.MAX_PALETTE; i++) {
            helper.assertTrue(
                    plan.assign(i % 16 - 8, i / 16 - 8, ResourceLocation.fromNamespaceAndPath("test", "crop_" + i)),
                    "crop " + i + " fits the palette"
            );
        }
        helper.assertFalse(plan.assign(0, 0, ResourceLocation.fromNamespaceAndPath("test", "one_too_many")), "a crop past the limit is refused");
        helper.assertTrue(plan.assign(0, 0, ResourceLocation.fromNamespaceAndPath("test", "crop_0")), "a crop already in the palette is still accepted");
        helper.succeed();
    }
}
