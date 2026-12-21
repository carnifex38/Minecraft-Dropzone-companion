package com.dorosz.dropzone.worksite;

import java.lang.ref.WeakReference;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.dorosz.dropzone.Dropzone;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.CreativeModeTabRegistry;

public final class CreativeOrder implements StoragePlanner.Catalog<StackKey> {
    public static final int OTHER_GROUP = Integer.MAX_VALUE;

    private static CreativeOrder cached;
    private static WeakReference<Object> cachedFor = new WeakReference<>(null);

    private final Map<Item, Integer> groupOfItem;
    private final Map<Item, Integer> positionOfItem;
    private final Map<StackKey, Integer> positionOfExactStack;
    private final int groupCount;

    private CreativeOrder(Map<Item, Integer> groupOfItem, Map<Item, Integer> positionOfItem, Map<StackKey, Integer> positionOfExactStack, int groupCount) {
        this.groupOfItem = groupOfItem;
        this.positionOfItem = positionOfItem;
        this.positionOfExactStack = positionOfExactStack;
        this.groupCount = groupCount;
    }

    public static synchronized CreativeOrder of(ServerLevel level) {
        Object registries = level.registryAccess();
        if (cached == null || cachedFor.get() != registries) {
            CreativeOrder built = build(level);
            if (built.groupCount == 0) {
                return built;
            }
            cached = built;
            cachedFor = new WeakReference<>(registries);
        }
        return cached;
    }

    private static CreativeOrder build(ServerLevel level) {
        Map<Item, Integer> groupOfItem = new HashMap<>();
        Map<Item, Integer> positionOfItem = new HashMap<>();
        Map<StackKey, Integer> positionOfExactStack = new HashMap<>();
        int groups = 0;
        try {
            CreativeModeTabs.tryRebuildTabContents(level.enabledFeatures(), false, level.registryAccess());
            List<CreativeModeTab> tabs = CreativeModeTabRegistry.getSortedCreativeModeTabs();
            if (tabs.isEmpty()) {
                tabs = CreativeModeTabs.allTabs();
            }
            for (CreativeModeTab tab : tabs) {
                if (tab.getType() != CreativeModeTab.Type.CATEGORY || tab.getDisplayItems().isEmpty()) {
                    continue;
                }
                int position = 0;
                for (ItemStack stack : tab.getDisplayItems()) {
                    Item item = stack.getItem();
                    Integer owningGroup = groupOfItem.putIfAbsent(item, groups);
                    if (owningGroup == null || owningGroup == groups) {
                        positionOfItem.putIfAbsent(item, position);
                        positionOfExactStack.putIfAbsent(StackKey.of(stack), position);
                    }
                    position++;
                }
                groups++;
            }
        } catch (RuntimeException failure) {
            Dropzone.LOGGER.warn("[dropzone-sort] could not read the creative menu order; unlisted items sort by id", failure);
            return new CreativeOrder(new HashMap<>(), new HashMap<>(), new HashMap<>(), 0);
        }
        return new CreativeOrder(groupOfItem, positionOfItem, positionOfExactStack, groups);
    }

    public int groupCount() {
        return this.groupCount;
    }

    public boolean isListed(Item item) {
        return this.groupOfItem.containsKey(item);
    }

    @Override
    public int maxStack(StackKey key) {
        return key.maxStack();
    }

    @Override
    public int group(StackKey key) {
        return this.groupOfItem.getOrDefault(key.item(), OTHER_GROUP);
    }

    @Override
    public int position(StackKey key) {
        Integer exact = this.positionOfExactStack.get(key);
        return exact != null ? exact : this.positionOfItem.getOrDefault(key.item(), 0);
    }

    @Override
    public String name(StackKey key) {
        return BuiltInRegistries.ITEM.getKey(key.item()).toString();
    }
}
