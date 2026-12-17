package com.dorosz.dropzone.ai.farming;

import java.util.Optional;

import javax.annotation.Nullable;

import com.dorosz.dropzone.worksite.FieldCropKind;
import com.dorosz.dropzone.worksite.WorkSiteMarkerBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AttachedStemBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.StemBlock;
import net.minecraft.world.level.block.state.BlockState;

final class FieldHarvestRules {
    private FieldHarvestRules() {}

    enum Method {
        BREAK_AND_REPLANT,
        PICK_BERRIES,
        BREAK_FRUIT
    }

    static Optional<Method> methodAt(Level level, WorkSiteMarkerBlockEntity site, BlockPos pos) {
        return methodAt(level, site, pos, site.cropBlockAboveGround(pos.below()));
    }

    static Optional<Method> methodAt(Level level, WorkSiteMarkerBlockEntity site, BlockPos pos, @Nullable Block planned) {
        BlockState state = level.getBlockState(pos);
        if (state.isAir()) {
            return Optional.empty();
        }
        if (planned != null) {
            if (FieldCropKind.of(planned) == FieldCropKind.TORCHFLOWER && FieldCropKind.isTorchflowerBloom(state)) {
                return Optional.of(Method.BREAK_AND_REPLANT);
            }
            FieldCropKind present = FieldCropKind.of(state.getBlock());
            if (present != null && present.isRipe(state)) {
                boolean berriesOfThePlannedBush = present == FieldCropKind.BERRY_BUSH && state.getBlock() == planned;
                return Optional.of(berriesOfThePlannedBush ? Method.PICK_BERRIES : Method.BREAK_AND_REPLANT);
            }
        }
        return isFruitOfPlannedStem(level, site, pos) ? Optional.of(Method.BREAK_FRUIT) : Optional.empty();
    }

    @Nullable
    static BlockPos fruitBesideAttachedStem(BlockPos stemPos, BlockState stemState) {
        return stemState.getBlock() instanceof AttachedStemBlock ? stemPos.relative(stemState.getValue(AttachedStemBlock.FACING)) : null;
    }

    private static boolean isFruitOfPlannedStem(Level level, WorkSiteMarkerBlockEntity site, BlockPos pos) {
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            BlockPos stemPos = pos.relative(direction);
            BlockState stemState = level.getBlockState(stemPos);
            if (stemState.getBlock() instanceof AttachedStemBlock
                    && stemState.getValue(AttachedStemBlock.FACING) == direction.getOpposite()
                    && site.cropBlockAboveGround(stemPos.below()) instanceof StemBlock) {
                return true;
            }
        }
        return false;
    }
}
