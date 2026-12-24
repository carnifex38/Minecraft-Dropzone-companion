package com.dorosz.dropzone.sparring;

import com.dorosz.dropzone.Dropzone;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModSparring {
    private ModSparring() {}

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(Dropzone.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Dropzone.MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITY_TYPES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, Dropzone.MODID);

    public static final DeferredBlock<SparringBellBlock> SPARRING_BELL = BLOCKS.registerBlock(
            "sparring_bell",
            SparringBellBlock::new,
            BlockBehaviour.Properties.of().strength(2.0F).sound(SoundType.WOOD).noOcclusion()
    );

    public static final DeferredBlock<SparringPadBlock> SPARRING_PAD = BLOCKS.registerBlock(
            "sparring_pad",
            SparringPadBlock::new,
            BlockBehaviour.Properties.of().strength(0.5F).sound(SoundType.WOOL).noOcclusion()
    );

    public static final DeferredItem<BlockItem> SPARRING_BELL_ITEM = ITEMS.registerSimpleBlockItem(
            "sparring_bell", SPARRING_BELL, new Item.Properties()
    );

    public static final DeferredItem<BlockItem> SPARRING_PAD_ITEM = ITEMS.registerSimpleBlockItem(
            "sparring_pad", SPARRING_PAD, new Item.Properties()
    );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SparringBellBlockEntity>> SPARRING_BELL_ENTITY =
            BLOCK_ENTITY_TYPES.register(
                    "sparring_bell",
                    () -> BlockEntityType.Builder.of(SparringBellBlockEntity::new, SPARRING_BELL.get()).build(null)
            );

    public static void register(IEventBus modEventBus) {
        BLOCKS.register(modEventBus);
        ITEMS.register(modEventBus);
        BLOCK_ENTITY_TYPES.register(modEventBus);
    }
}
