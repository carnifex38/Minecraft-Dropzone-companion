package com.dorosz.dropzone.worksite;

import java.util.Optional;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlastFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.FurnaceBlockEntity;
import net.minecraft.world.level.block.entity.SmokerBlockEntity;

public enum StationKind {
    SMOKER("Smoker", Items.SMOKER, RecipeType.SMOKING, 2, SmokerBlockEntity.class),
    BLAST_FURNACE("Blast Furnace", Items.BLAST_FURNACE, RecipeType.BLASTING, 2, BlastFurnaceBlockEntity.class),
    FURNACE("Furnace", Items.FURNACE, RecipeType.SMELTING, 1, FurnaceBlockEntity.class);

    private final String displayName;
    private final Item icon;
    private final RecipeType<?> recipeType;
    private final int burnDivisor;
    private final Class<? extends BlockEntity> blockEntityClass;

    StationKind(String displayName, Item icon, RecipeType<?> recipeType, int burnDivisor, Class<? extends BlockEntity> blockEntityClass) {
        this.displayName = displayName;
        this.icon = icon;
        this.recipeType = recipeType;
        this.burnDivisor = burnDivisor;
        this.blockEntityClass = blockEntityClass;
    }

    public String displayName() {
        return this.displayName;
    }

    public Item icon() {
        return this.icon;
    }

    public RecipeType<?> recipeType() {
        return this.recipeType;
    }

    public boolean matches(@Nullable BlockEntity blockEntity) {
        return blockEntity != null && this.blockEntityClass.isInstance(blockEntity);
    }

    public int burnTicksPerUnit(ItemStack fuel) {
        return fuel.getBurnTime(this.recipeType) / this.burnDivisor;
    }

    public boolean isFuel(ItemStack stack) {
        return !stack.isEmpty() && stack.getBurnTime(this.recipeType) > 0;
    }

    public static Optional<StationKind> at(Level level, BlockPos pos) {
        if (!level.isAreaLoaded(pos, 0)) {
            return Optional.empty();
        }
        BlockEntity blockEntity = level.getBlockEntity(pos);
        for (StationKind kind : values()) {
            if (kind.matches(blockEntity)) {
                return Optional.of(kind);
            }
        }
        return Optional.empty();
    }
}
