package com.dorosz.dropzone.growth.state;

import java.util.Map;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

public final class CompanionGrowthTag {
    public static final String KEY = "Growth";

    private static final String VERSION = "Version";
    private static final String COMBAT_XP = "CombatXp";
    private static final String TREE = "Tree";
    private static final String PICKS = "Picks";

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
