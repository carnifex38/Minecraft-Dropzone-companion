package com.dorosz.dropzone.client.gui;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.dorosz.dropzone.compat.SpellcastingIntegration.Role;
import com.dorosz.dropzone.compat.SpellcastingIntegration.SpellEntry;
import com.dorosz.dropzone.compat.SpellcastingIntegration.SpellListing;
import com.dorosz.dropzone.entity.CombatProfile;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionSpells;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;

final class SpellListText {

    private static final List<Role> ROLE_ORDER = List.of(Role.HEAL, Role.BUFF, Role.ATTACK);

    private SpellListText() {}

    static Component title(CombatProfile profile) {
        return Component.translatable("dropzone.screen.behavior.spells_title", profileName(profile));
    }

    static List<Component> rows(CompanionEntity companion, CombatProfile profile) {
        SpellListing listing = CompanionSpells.listing(companion, profile);
        List<Component> rows = new ArrayList<>();
        if (listing.usable().isEmpty()) {
            return rows;
        }
        rows.add(description(profile));
        boolean carriesUsable = false;
        for (Role role : ROLE_ORDER) {
            MutableComponent line = null;
            for (SpellEntry entry : listing.usable()) {
                if (entry.role() != role) {
                    continue;
                }
                line = line == null ? roleLabel(role).append(": ") : line.append(", ");
                line.append(entryLabel(entry));
                carriesUsable |= entry.level() > 0;
            }
            if (line != null) {
                rows.add(line);
            }
        }
        rows.add(Component.translatable("dropzone.screen.behavior.spells_legend"));
        if (!listing.ignored().isEmpty()) {
            rows.add(Component.translatable("dropzone.screen.behavior.spells_ignored", profileName(profile), names(listing.ignored())).withStyle(ChatFormatting.GOLD));
        }
        if (!carriesUsable) {
            rows.add(Component.translatable("dropzone.screen.behavior.spells_none", profileName(profile)).withStyle(ChatFormatting.YELLOW));
        }
        return rows;
    }

    static Component tooltip(CombatProfile profile) {
        List<SpellEntry> spells = CompanionSpells.classSpells(profile);
        MutableComponent tooltip = description(profile).copy();
        for (Role role : ROLE_ORDER) {
            MutableComponent line = null;
            for (SpellEntry entry : spells) {
                if (entry.role() != role) {
                    continue;
                }
                line = line == null ? roleLabel(role).append(": ") : line.append(", ");
                line.append(spellName(entry.spellId()));
            }
            if (line != null) {
                tooltip.append("\n").append(line);
            }
        }
        return tooltip;
    }

    private static Component profileName(CombatProfile profile) {
        return Component.translatable("dropzone.profile." + key(profile));
    }

    private static Component description(CombatProfile profile) {
        return Component.translatable("dropzone.profile." + key(profile) + ".description");
    }

    private static MutableComponent roleLabel(Role role) {
        return Component.translatable("dropzone.screen.behavior.spells_role." + role.name().toLowerCase(Locale.ROOT));
    }

    private static MutableComponent entryLabel(SpellEntry entry) {
        MutableComponent name = spellName(entry.spellId());
        if (entry.level() > 0) {
            return Component.translatable("dropzone.screen.behavior.spell_carried", name, entry.level()).withStyle(ChatFormatting.GREEN);
        }
        return name.withStyle(ChatFormatting.GRAY);
    }

    private static MutableComponent names(List<String> spellIds) {
        MutableComponent joined = Component.empty();
        for (int i = 0; i < spellIds.size(); i++) {
            if (i > 0) {
                joined.append(", ");
            }
            joined.append(spellName(spellIds.get(i)));
        }
        return joined;
    }

    private static MutableComponent spellName(String spellId) {
        ResourceLocation id = ResourceLocation.parse(spellId);
        return Component.translatable("spell." + id.getNamespace() + "." + id.getPath());
    }

    private static String key(CombatProfile profile) {
        return profile.name().toLowerCase(Locale.ROOT);
    }
}
