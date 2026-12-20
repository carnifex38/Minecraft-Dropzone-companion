package com.dorosz.dropzone.growth.state;

import java.util.Map;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;

public final class CompanionGrowthTag {
    public static final String KEY = "Growth";

    private static final String VERSION = "Version";
    private static final String COMBAT_XP = "CombatXp";
    private static final String TREE = "Tree";
    private static final String PICKS = "Picks";
    private static final String KEEPSAKE = "Keepsake";
    private static final String KEEPSAKE_STACK = "Stack";
    private static final String KEEPSAKE_TRACK = "Track";
    private static final String KEEPSAKE_TIER = "Tier";

    private CompanionGrowthTag() {}

    public static CompoundTag save(CompanionGrowth growth) {
        CompoundTag tag = new CompoundTag();
        tag.putInt(VERSION, growth.version());
        tag.putInt(COMBAT_XP, growth.combatXp());
        if (!growth.treeOverride().isEmpty()) {
            tag.putString(TREE, growth.treeOverride());
        }
        CompoundTag picks = new CompoundTag();
        for (Map.Entry<String, Map<Integer, String>> track : growth.picksView().entrySet()) {
            CompoundTag tiers = new CompoundTag();
            for (Map.Entry<Integer, String> pick : track.getValue().entrySet()) {
                tiers.putString(Integer.toString(pick.getKey()), pick.getValue());
            }
            picks.put(track.getKey(), tiers);
        }
        tag.put(PICKS, picks);
        return tag;
    }

    public static void putKeepsake(CompoundTag growthTag, GrowthKeepsake keepsake, HolderLookup.Provider registries) {
        if (keepsake.isEmpty()) {
            return;
        }
        CompoundTag tag = new CompoundTag();
        tag.put(KEEPSAKE_STACK, keepsake.stack().save(registries));
        tag.putString(KEEPSAKE_TRACK, keepsake.trackId());
        tag.putInt(KEEPSAKE_TIER, keepsake.tierIndex());
        growthTag.put(KEEPSAKE, tag);
    }

    public static GrowthKeepsake loadKeepsake(CompoundTag growthTag, HolderLookup.Provider registries) {
        GrowthKeepsake keepsake = new GrowthKeepsake();
        if (!growthTag.contains(KEEPSAKE, Tag.TAG_COMPOUND)) {
            return keepsake;
        }
        CompoundTag tag = growthTag.getCompound(KEEPSAKE);
        Tag stackTag = tag.get(KEEPSAKE_STACK);
        if (stackTag == null) {
            return keepsake;
        }
        ItemStack.parse(registries, stackTag)
                .ifPresent(stack -> keepsake.keep(stack, tag.getString(KEEPSAKE_TRACK), tag.getInt(KEEPSAKE_TIER)));
        return keepsake;
    }

    public static CompanionGrowth load(CompoundTag tag) {
        CompanionGrowth growth = new CompanionGrowth();
        growth.setCombatXp(tag.getInt(COMBAT_XP));
        growth.setTreeOverride(tag.getString(TREE));
        CompoundTag picks = tag.getCompound(PICKS);
        for (String trackId : picks.getAllKeys()) {
            CompoundTag tiers = picks.getCompound(trackId);
            for (String tierKey : tiers.getAllKeys()) {
                if (tiers.getTagType(tierKey) != Tag.TAG_STRING) {
                    continue;
                }
                try {
                    growth.recordPick(trackId, Integer.parseInt(tierKey), tiers.getString(tierKey));
                } catch (NumberFormatException ignored) {
                }
            }
        }
        return growth;
    }
}
